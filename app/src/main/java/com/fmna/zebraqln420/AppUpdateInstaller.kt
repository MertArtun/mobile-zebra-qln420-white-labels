package com.fmna.zebraqln420

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.MainThread
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.Future

@Suppress("DEPRECATION")
internal fun archiveSigningFlags(sdk: Int): Int {
    // Android 9/10 only collect APK certificates when GET_SIGNATURES is present.
    // Also request SigningInfo so we compare the current signers, not the signing history.
    return if (sdk >= 28) PackageManager.GET_SIGNATURES or PackageManager.GET_SIGNING_CERTIFICATES
        else PackageManager.GET_SIGNATURES
}

/** User-requested updates stay inside the app until Android asks for installation consent. */
internal class AppUpdateInstaller(
    private val activity: Activity,
    private val source: UpdateSource,
    private val language: () -> String
) {
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var closed = false
    private var resumed = false
    private var activeJob: DownloadJob? = null
    private var progressDialog: AlertDialog? = null
    private var permissionDialog: AlertDialog? = null
    private var progressBar: ProgressBar? = null
    private var progressText: TextView? = null
    private var pendingApk: File? = null
    private var waitingForPermission = false
    val isBusy: Boolean
        get() = activeJob != null || pendingApk != null || waitingForPermission || permissionDialog != null

    private val lifecycle = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityPaused(current: Activity) {
            if (current === activity) resumed = false
        }
        override fun onActivityResumed(current: Activity) {
            if (current === activity) resumePendingInstall()
        }
        override fun onActivityCreated(current: Activity, state: Bundle?) = Unit
        override fun onActivityStarted(current: Activity) = Unit
        override fun onActivityStopped(current: Activity) = Unit
        override fun onActivitySaveInstanceState(current: Activity, state: Bundle) = Unit
        override fun onActivityDestroyed(current: Activity) = Unit
    }

    init { activity.application.registerActivityLifecycleCallbacks(lifecycle) }

    private fun text(en: String, es: String, tr: String) = UiText.localized(language(), en, es, tr)
    private fun inactive() = closed || activity.isFinishing || activity.isDestroyed

    @MainThread
    fun install(versionCode: Long, versionName: String, apkUrl: String, sha256: String) {
        if (inactive() || activeJob != null || waitingForPermission || permissionDialog != null) return
        val checksum = runCatching {
            require(versionCode > 0 && apkUrl == source.apkUrl(versionCode)) { "Unexpected update source" }
            UpdateArtifactValidation.normalizeSha256(sha256)
        }.getOrElse { showFailure(UpdateStep.PACKAGE, it); return }
        pendingApk = null
        val job = DownloadJob(versionCode, checksum)
        activeJob = job
        showProgress(job, versionName)
        job.future = executor.submit {
            val result = runCatching { prepareApk(job) }
            main.post {
                if (inactive() || activeJob !== job || job.cancelled) return@post
                activeJob = null
                dismissProgress()
                result.onSuccess { file ->
                    pendingApk = file
                    if (resumed) continueInstall()
                }.onFailure { showFailure(job.step, it) }
            }
        }
    }

    @MainThread
    fun resumePendingInstall() {
        if (inactive()) return
        resumed = true
        if (waitingForPermission) {
            waitingForPermission = false
            if (!activity.packageManager.canRequestPackageInstalls()) {
                // Keep the verified cache, but never repeatedly reopen Settings after a denial.
                pendingApk = null
                Toast.makeText(activity, text(
                    "Update saved. Allow app updates in Settings, then tap Update now again.",
                    "Actualización guardada. Permite las actualizaciones en Ajustes y vuelve a pulsar Actualizar ahora.",
                    "Güncelleme kaydedildi. Ayarlar’dan yüklemeye izin verip “Şimdi güncelle”ye tekrar dokunun."
                ), Toast.LENGTH_LONG).show()
                return
            }
        }
        if (pendingApk != null && permissionDialog == null) continueInstall()
    }

    private fun continueInstall() {
        if (inactive() || !resumed || pendingApk == null || permissionDialog != null || waitingForPermission) return
        if (activity.packageManager.canRequestPackageInstalls()) {
            openAndroidInstaller()
            return
        }
        permissionDialog = AlertDialog.Builder(activity)
            .setTitle(text("Allow app updates", "Permitir actualizaciones", "Güncellemelere izin ver"))
            .setMessage(text(
                "Enable Allow from this source on the next screen, then return here. Android will ask before updating your existing app.",
                "Activa Permitir de esta fuente en la siguiente pantalla y vuelve aquí. Android te pedirá confirmar la actualización de tu app.",
                "Sonraki ekranda “Bu kaynaktan izin ver” seçeneğini açıp buraya dönün. Android güncellemeden önce onayınızı isteyecek."
            ))
            .setPositiveButton(text("Open settings", "Abrir ajustes", "Ayarları aç")) { _, _ ->
                permissionDialog = null
                waitingForPermission = true
                runCatching {
                    activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${activity.packageName}")))
                }.onFailure {
                    waitingForPermission = false
                    pendingApk = null
                    showFailure(UpdateStep.PERMISSION, it)
                }
            }
            .setNegativeButton(text("Later", "Más tarde", "Daha sonra")) { _, _ -> pendingApk = null }
            .setOnCancelListener { pendingApk = null }
            .create().also { dialog ->
                dialog.setOnDismissListener { if (permissionDialog === dialog) permissionDialog = null }
                dialog.show()
            }
    }

    @Suppress("DEPRECATION")
    private fun openAndroidInstaller() {
        val file = pendingApk ?: return
        // Clear before leaving: returning from a canceled installer must not reopen it.
        pendingApk = null
        runCatching {
            require(file.isFile) { "Update cache was removed" }
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.updates", file)
            val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                clipData = ClipData.newRawUri("App update", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(intent)
            // Do not delete the APK: Android may still be reading this granted content URI.
        }.onFailure { showFailure(UpdateStep.INSTALLER, it) }
    }

    private fun prepareApk(job: DownloadJob): File {
        val directory = File(activity.cacheDir, "updates")
        check(directory.isDirectory || directory.mkdirs()) { "Could not create update cache" }
        val target = File(directory, "update-${job.versionCode}.apk")
        job.checkCancelled()
        if (target.isFile) {
            try {
                target.inputStream().use { input ->
                    UpdateArtifactValidation.copyAndVerify(input, null, job.sha256,
                        expectedLength = target.length(), checkCancelled = job::checkCancelled)
                }
                verifyPackage(target, job.versionCode)
                job.checkCancelled()
                return target
            } catch (error: Exception) {
                job.checkCancelled()
                check(target.delete()) { "Could not replace invalid update cache" }
            }
        }
        // A previous Activity's canceled worker must never remove a new worker's partial file.
        val partial = File.createTempFile("update-${job.versionCode}-pending-", ".apk", directory)
        try {
            UpdateDownloadRequest.download(job.versionCode, job.sha256, job::checkCancelled, source) { url ->
                downloadApk(job, url, partial)
            }
            job.checkCancelled()
            job.step = UpdateStep.PACKAGE
            verifyPackage(partial, job.versionCode)
            job.checkCancelled()
            job.step = UpdateStep.STORAGE
            check(partial.renameTo(target)) { "Could not save verified update" }
            return target
        } finally {
            partial.delete()
        }
    }

    private fun downloadApk(job: DownloadJob, url: String, partial: File) {
        var connection: HttpURLConnection? = null
        try {
            job.checkCancelled()
            job.step = UpdateStep.DOWNLOAD
            connection = source.connect(url, 30_000) {
                job.connection = it
                job.checkCancelled()
            }
            val length = connection.contentLengthLong.takeIf { it >= 0 }
            var lastProgressAt = 0L
            connection.inputStream.use { input ->
                job.step = UpdateStep.STORAGE
                // Opening without append truncates any stale bytes before a checksum retry.
                val destination = partial.outputStream()
                job.step = UpdateStep.DOWNLOAD
                destination.use { output ->
                    val cacheOutput = object : OutputStream() {
                        override fun write(value: Int) {
                            job.step = UpdateStep.STORAGE
                            output.write(value)
                            job.step = UpdateStep.DOWNLOAD
                        }
                        override fun write(bytes: ByteArray, offset: Int, count: Int) {
                            job.step = UpdateStep.STORAGE
                            output.write(bytes, offset, count)
                            job.step = UpdateStep.DOWNLOAD
                        }
                    }
                    UpdateArtifactValidation.copyAndVerify(input, cacheOutput, job.sha256, length,
                        checkCancelled = job::checkCancelled,
                        onProgress = { downloaded, total ->
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastProgressAt >= 150 || downloaded == total) {
                                lastProgressAt = now
                                main.post { updateProgress(job, downloaded, total) }
                            }
                        })
                    job.step = UpdateStep.STORAGE
                    output.fd.sync()
                }
            }
        } finally {
            job.connection = null
            connection?.disconnect()
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyPackage(file: File, expectedVersion: Long) {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val manager = activity.packageManager
        val installed = manager.getPackageInfo(activity.packageName, flags)
        val archive = manager.getPackageArchiveInfo(file.absolutePath, archiveSigningFlags(Build.VERSION.SDK_INT))
            ?: throw IOException("Invalid APK package")
        UpdateArtifactValidation.requireCompatible(identity(installed), identity(archive), expectedVersion)
    }

    @Suppress("DEPRECATION")
    private fun identity(info: PackageInfo): UpdateArtifactValidation.Identity {
        val signatures = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures
        val signers = signatures.orEmpty().map { signature ->
            UpdateArtifactValidation.hex(MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()))
        }.toSet()
        val version = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        return UpdateArtifactValidation.Identity(info.packageName, version, signers)
    }

    private fun showProgress(job: DownloadJob, versionName: String) {
        val padding = (24 * activity.resources.displayMetrics.density).toInt()
        val label = TextView(activity).apply {
            text = text("Preparing update…", "Preparando actualización…", "Güncelleme hazırlanıyor…")
            setPadding(0, 0, 0, padding / 2)
        }
        val bar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            max = 100
        }
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding / 2, padding, 0)
            addView(label)
            addView(bar)
        }
        progressText = label
        progressBar = bar
        progressDialog = AlertDialog.Builder(activity)
            .setTitle(text("Updating app", "Actualizando app", "Uygulama güncelleniyor") + " · ${versionName.take(80)}")
            .setView(content)
            .setNegativeButton(text("Cancel", "Cancelar", "İptal")) { _, _ -> cancelJob(job) }
            .setOnCancelListener { cancelJob(job) }
            .create().also {
                it.setCanceledOnTouchOutside(false)
                it.show()
            }
    }

    private fun updateProgress(job: DownloadJob, downloaded: Long, total: Long?) {
        if (inactive() || activeJob !== job || job.cancelled) return
        val percentage = total?.takeIf { it > 0 }?.let { ((downloaded * 100) / it).toInt().coerceIn(0, 100) }
        progressBar?.isIndeterminate = percentage == null
        if (percentage != null) progressBar?.progress = percentage
        progressText?.text = text("Downloading update", "Descargando actualización", "Güncelleme indiriliyor") +
            if (percentage != null) " · $percentage%" else " · ${downloaded / 1024} KB"
    }

    private fun cancelJob(job: DownloadJob) {
        job.cancelled = true
        job.future?.cancel(true)
        runCatching { job.connection?.disconnect() }
        if (activeJob === job) {
            activeJob = null
            dismissProgress()
        }
    }

    private fun dismissProgress() {
        progressDialog?.dismiss()
        progressDialog = null
        progressBar = null
        progressText = null
    }

    private fun showFailure(step: UpdateStep, error: Throwable) {
        Log.w("FmnaAppUpdate", "Update failed at $step", error)
        if (inactive()) return
        val message = when {
            error is UpdateArtifactValidation.ChecksumMismatchException -> text(
                "The server returned a different update file. Check for updates again in a few minutes.",
                "El servidor devolvió un archivo de actualización diferente. Busca actualizaciones de nuevo en unos minutos.",
                "Sunucu farklı bir güncelleme dosyası gönderdi. Birkaç dakika sonra tekrar kontrol edin.")
            step == UpdateStep.PACKAGE || (step == UpdateStep.DOWNLOAD && error is IllegalArgumentException) -> text(
                "The downloaded update could not be verified for this app. Contact support.",
                "No se pudo verificar la actualización descargada para esta app. Contacta con soporte.",
                "İndirilen güncelleme bu uygulama için doğrulanamadı. Destek ekibiyle iletişime geçin.")
            step == UpdateStep.DOWNLOAD -> text(
                "Could not download the update. Check your connection and try again.",
                "No se pudo descargar la actualización. Revisa tu conexión e inténtalo de nuevo.",
                "Güncelleme indirilemedi. Bağlantınızı kontrol edip tekrar deneyin.")
            step == UpdateStep.STORAGE -> text(
                "Could not save the update on this phone. Check free storage and try again.",
                "No se pudo guardar la actualización en este teléfono. Revisa el espacio libre e inténtalo de nuevo.",
                "Güncelleme kaydedilemedi. Telefondaki boş alanı kontrol edip tekrar deneyin.")
            step == UpdateStep.PERMISSION -> text(
                "Could not open Android settings. Allow FMNA to install unknown apps in your phone settings.",
                "No se pudieron abrir los ajustes de Android. Permite que FMNA instale apps desconocidas en los ajustes del teléfono.",
                "Android ayarları açılamadı. Telefon ayarlarından FMNA’ya bilinmeyen uygulamaları yükleme izni verin.")
            else -> text(
                "The update downloaded, but Android could not open the installer. Contact support.",
                "La actualización se descargó, pero Android no pudo abrir el instalador. Contacta con soporte.",
                "Güncelleme indirildi ancak Android yükleyiciyi açamadı. Destek ekibiyle iletişime geçin.")
        }
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
    }

    @MainThread
    fun close() {
        closed = true
        activity.application.unregisterActivityLifecycleCallbacks(lifecycle)
        activeJob?.let { cancelJob(it) }
        dismissProgress()
        permissionDialog?.dismiss()
        permissionDialog = null
        pendingApk = null
        main.removeCallbacksAndMessages(null)
        executor.shutdownNow()
    }

    private enum class UpdateStep { DOWNLOAD, STORAGE, PACKAGE, PERMISSION, INSTALLER }

    private class DownloadJob(val versionCode: Long, val sha256: String) {
        @Volatile var cancelled = false
        @Volatile var step = UpdateStep.STORAGE
        @Volatile var connection: HttpURLConnection? = null
        var future: Future<*>? = null
        fun checkCancelled() {
            if (cancelled || Thread.currentThread().isInterrupted) throw InterruptedIOException("Update canceled")
        }
    }
}
