package com.fmna.zebraqln420

import android.app.Activity
import android.app.AlertDialog
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.annotation.MainThread
import org.json.JSONObject
import java.util.concurrent.Executors

/** Distribution updates download inside the app and use Android's signed APK installer. */
internal class AppUpdater(
    private val activity: Activity,
    private val source: UpdateSource = UpdateSource.PRODUCTION,
    private val canPrompt: () -> Boolean = { true },
    private val language: () -> String
) {
    private val installer = AppUpdateInstaller(activity, source, language)
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    @Suppress("DEPRECATION")
    private val installedPackage = activity.packageManager.getPackageInfo(activity.packageName, 0)
    val installedVersionName: String = installedPackage.versionName.orEmpty().ifBlank { "?" }
    @Suppress("DEPRECATION")
    val installedVersionCode: Long = if (android.os.Build.VERSION.SDK_INT >= 28) {
        installedPackage.longVersionCode
    } else {
        installedPackage.versionCode.toLong()
    }
    private val developmentBuild = activity.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
    var status = AppUpdateStatus(if (developmentBuild) AppUpdateState.DEVELOPMENT else AppUpdateState.NOT_CHECKED)
        private set
    private val observers = mutableSetOf<(AppUpdateStatus) -> Unit>()
    private var checking = false
    private var manualRequested = false
    private var notifyAvailableRequested = false
    private var updatePrompt: AlertDialog? = null
    private var lastRollPromptVersion: Long? = null
    @Volatile
    private var closed = false
    private fun text(en: String, es: String, tr: String) = UiText.localized(language(), en, es, tr)

    /** Observers run immediately and on later changes, on the activity's main thread. */
    @MainThread
    fun observeStatus(listener: (AppUpdateStatus) -> Unit): () -> Unit {
        if (inactive()) return {}
        observers.add(listener)
        listener(status)
        return { observers.remove(listener) }
    }

    @MainThread
    fun check(manual: Boolean = false, notifyAvailable: Boolean = true) {
        if (inactive()) return
        if (developmentBuild) {
            if (manual) Toast.makeText(activity, text(
                "Development build. Install the signed distribution APK once to receive updates.",
                "Versión de desarrollo. Instala el APK de distribución firmado para recibir actualizaciones.",
                "Geliştirme sürümü. Güncellemeleri almak için imzalı APK’yı bir kez kurun."), Toast.LENGTH_LONG).show()
            return
        }
        // A menu action may arrive while the silent drawer check is still in flight.
        // Keep that intent so its result still opens the update dialog or confirmation.
        manualRequested = manualRequested || manual
        notifyAvailableRequested = notifyAvailableRequested || notifyAvailable || manual
        if (checking) return
        checking = true
        publish(AppUpdateStatus(AppUpdateState.CHECKING))
        if (inactive()) return
        val notesKey = text("notes", "notesEs", "notesTr")
        executor.execute {
            val result = runCatching {
                val connection = source.connect(UpdateDownloadRequest.manifestUrl(source), 10_000)
                try {
                    val bytes = connection.inputStream.use { it.readBytesLimited(65536) }
                    val json = JSONObject(String(bytes, Charsets.UTF_8))
                    val version = json.getLong("versionCode")
                    val url = json.getString("apkUrl")
                    require(url == source.apkUrl(version)) { "Unexpected APK URL" }
                    require(version > 0)
                    val name = json.getString("versionName").trim().take(80)
                    require(name.isNotEmpty()) { "Missing version name" }
                    val sha256 = json.getString("sha256").trim().lowercase(java.util.Locale.ROOT)
                    require(Regex("[0-9a-f]{64}").matches(sha256)) { "Invalid update checksum" }
                    Update(version, name, url,
                        json.optString(notesKey).take(2000), sha256)
                } finally { connection.disconnect() }
            }
            if (closed) return@execute
            main.post {
                checking = false
                if (inactive()) return@post
                val showResult = manualRequested
                val showAvailable = notifyAvailableRequested
                manualRequested = false
                notifyAvailableRequested = false
                result.onSuccess { update ->
                    val nextStatus = AppUpdateStatus.fromVersions(installedVersionCode, update.version, update.name)
                    publish(nextStatus)
                    if (inactive()) return@onSuccess
                    val shouldPrompt = source != UpdateSource.ROLL || showResult || lastRollPromptVersion != update.version
                    if (nextStatus.state == AppUpdateState.AVAILABLE && showAvailable && shouldPrompt &&
                        canPrompt() && !installer.isBusy && updatePrompt?.isShowing != true) {
                        if (source == UpdateSource.ROLL) lastRollPromptVersion = update.version
                        val prompt = AlertDialog.Builder(activity)
                            .setTitle(text("Update available", "Actualización disponible", "Güncelleme var") + " · ${update.name}")
                            .setMessage(update.notes + "\n\n" + text(
                                "The update will download here, then Android will ask you to confirm. Your app data and printer selection are kept. The first time, allow this app to install updates.",
                                "La actualización se descargará aquí y Android te pedirá confirmarla. Se conservan tus datos y la impresora seleccionada. La primera vez, permite que esta app instale actualizaciones.",
                                "Güncelleme indirildikten sonra Android onayınızı isteyecek. Verileriniz ve yazıcı seçiminiz korunacak. İlk güncellemede uygulamaya yükleme izni verin."))
                            .setPositiveButton(text("Update now", "Actualizar ahora", "Şimdi güncelle")) { _, _ ->
                                installer.install(update.version, update.name, update.url, update.sha256)
                            }.setNegativeButton(text("Later", "Más tarde", "Daha sonra"), null).create()
                        updatePrompt = prompt
                        prompt.setOnDismissListener { if (updatePrompt === prompt) updatePrompt = null }
                        prompt.show()
                    } else if (nextStatus.state == AppUpdateState.CURRENT && showResult) {
                        Toast.makeText(activity, text("You have the latest version", "Tienes la última versión", "En güncel sürümü kullanıyorsunuz"), Toast.LENGTH_LONG).show()
                    }
                }.onFailure {
                    publish(AppUpdateStatus(AppUpdateState.FAILED))
                    if (!inactive() && showResult) Toast.makeText(activity, text("Could not check updates. Try again later.", "No se pudo comprobar la actualización. Inténtalo más tarde.", "Güncellemeler kontrol edilemedi. Daha sonra tekrar deneyin."), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun inactive() = closed || activity.isFinishing || activity.isDestroyed

    private fun publish(nextStatus: AppUpdateStatus) {
        if (inactive()) return
        status = nextStatus
        observers.toList().forEach { listener ->
            if (!inactive() && listener in observers) listener(nextStatus)
        }
    }

    @MainThread
    fun resumePendingInstall() = installer.resumePendingInstall()

    @MainThread
    fun close() {
        closed = true
        updatePrompt?.dismiss()
        updatePrompt = null
        installer.close()
        observers.clear()
        main.removeCallbacksAndMessages(null)
        executor.shutdownNow()
    }
    private data class Update(val version: Long, val name: String, val url: String, val notes: String, val sha256: String)
    companion object {
        const val MANIFEST_URL = "https://desktop.fmnaship.com/desktopapp/mobile-update.json"
        const val APK_URL = "https://desktop.fmnaship.com/desktopapp/mobileapp.apk"
    }
}

private fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
    val output = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(4096)
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        require(output.size() + count <= limit) { "Update manifest too large" }
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}
