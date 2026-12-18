package com.fmna.zebraqln420

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.*
import com.fmna.zebraqln420.SetupPolicy.Status
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Operator screens. No write or print is resumed from a persisted screen or a saved status. */
internal class ZebraSetup(
    private val activity: Activity,
    private val view: LinearLayout,
    private val printer: BluetoothPrinterManager,
    private val language: String,
    private val version: String,
    private val primary: (String) -> Button,
    private val secondary: (String, () -> Unit) -> Button,
    private val technical: () -> Unit
) {
    private val store = activity.getSharedPreferences("zebra_setup", Context.MODE_PRIVATE)
    private val numbers get() = ZebraNumberProvider.assigned(activity)
    private val diagnostics = activity.getSharedPreferences("fmna_printer_diagnostics", Context.MODE_PRIVATE)
    private val log = DiagnosticLog({ diagnostics.getString("log", "").orEmpty() },
        { diagnostics.edit().putString("log", it).apply() })
    var inProgress = false
        private set
    var atHome = false
        private set
    private var generation = 0
    private var nextTap = 0L
    private var waiting = false
    private lateinit var device: PrinterDevice
    private val address get() = device.address
    private val title get() = SetupPolicy.name(numbers.getValue(address))
    private val alive get() = !activity.isFinishing && !activity.isDestroyed
    private fun text(en: String, es: String, tr: String) = UiText.localized(language, en, es, tr)
    private fun dp(n: Int) = (view.resources.displayMetrics.density * n).toInt()
    private fun now() = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
    private fun label(status: Status) = when (status) {
        Status.NEW -> text("New", "Nueva", "Yeni")
        Status.CHECK -> text("Test needed", "Falta la prueba", "Test gerekli")
        Status.RECOVER -> text("Stop • restore", "Alto • restaurar", "Durun • geri yükleyin")
        Status.RESTART -> text("Restart needed", "Falta reiniciar", "Yeniden başlatın")
        Status.READY -> text("Settings verified", "Ajustes verificados", "Ayar doğrulandı")
        Status.HELP -> text("Check printer", "Revisar impresora", "Kontrol gerekli")
    }

    private fun status(key: String): Status {
        if (printer.hasPendingGap(key)) return Status.RECOVER
        val saved = store.getString("state:$key", null)
        return Status.values().firstOrNull { it.name == saved } ?: Status.NEW
    }

    private fun record(state: Status, detail: String, lines: List<String> = emptyList()) {
        val time = now()
        store.edit().putString("state:$address", state.name).putString("time:$address", time).apply()
        log.append("$time · $title (…" + address.takeLast(5) + ") · $version · " + state.name + " · $detail", lines)
    }

    private fun line(value: String, heading: Boolean = false) = TextView(activity).apply {
        text = value
        textSize = if (heading) 23f else 17f
        if (heading) setTypeface(typeface, Typeface.BOLD)
        setTextColor(Color.rgb(26, 47, 70))
        setPadding(0, dp(6), 0, dp(10))
        view.addView(this)
    }

    private fun page(heading: String, body: String, locked: Boolean = false) {
        generation++
        inProgress = locked
        waiting = false
        atHome = false
        view.removeAllViews()
        (view.parent as? ScrollView)?.scrollTo(0, 0)
        line(heading, true)
        line(body)
    }

    private fun button(value: String, main: Boolean = false, action: () -> Unit) {
        val screen = generation
        val control = if (main) primary(value) else secondary(value, action)
        control.apply {
            textSize = 16f
            minHeight = dp(56)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setOnClickListener {
                val time = android.os.SystemClock.elapsedRealtime()
                if (alive && screen == generation && !waiting && time >= nextTap) {
                    nextTap = time + 500
                    action()
                }
            }
        }
        view.addView(control, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
    }

    private fun listButton() = button(text("All printers", "Ver impresoras", "Tüm yazıcılar")) { home() }
    private fun pair() = button(text("Pair in Bluetooth", "Vincular por Bluetooth", "Bluetooth ile eşleştir")) {
        activity.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    }
    private fun devices() = runCatching { if (printer.isEnabled()) printer.pairedDevices() else emptyList() }
        .getOrDefault(emptyList())

    fun home() {
        printer.disconnect()
        page(text("Choose your Zebra", "Elige tu Zebra", "Zebra’yı seçin"),
            text("Match the sticker. Last check on this phone.", "Busca el número de la pegatina. Última revisión en este teléfono.",
                "Yazıcıdaki numarayı seçin. Bu telefondaki son kontrol gösterilir."))
        atHome = true
        val paired = devices().associateBy { it.address }
        if (numbers.isNotEmpty()) {
            button(text("Warehouse • Share printer numbers", "Warehouse • Compartir números de impresora",
                "Warehouse • Yazıcı numaralarını paylaş")) { shareNumbers() }
        }
        for ((key, number) in numbers.entries.sortedBy { it.value }) {
            val target = paired[key]
            val state = status(key)
            val date = store.getString("time:$key", "").orEmpty()
            val hint = if (target == null) text("Check Bluetooth", "Revisa Bluetooth", "Bluetooth’u kontrol edin") else date
            button(SetupPolicy.name(number) + "  ·  " + label(state) + "\n" + hint, main = true) {
                if (target == null) add() else select(target)
            }
        }
        button(text("+ Add a Zebra", "+ Agregar una Zebra", "+ Zebra ekle"), numbers.isEmpty()) { add() }
        if (numbers.isNotEmpty()) report()
        button(text("Technical tools", "Herramientas técnicas", "Teknik araçlar")) {
            printer.disconnect()
            technical()
        }
    }

    private fun shareNumbers() {
        val directory = ZebraNumbers.encode(numbers)
        val qr = ImageView(activity).apply {
            setImageBitmap(QrCodeGenerator.create(directory, 960, margin = 4))
            adjustViewBounds = true
            setBackgroundColor(Color.WHITE)
        }
        AlertDialog.Builder(activity).setTitle("Zebra Setup → Warehouse")
            .setMessage(text("On the other phone, open Warehouse → Zebra Printer → Scan Zebra Setup QR.",
                "En el otro teléfono, abre Warehouse → Impresora Zebra → Escanear QR de Zebra Setup.",
                "Diğer telefonda Warehouse → Zebra Yazıcı → Zebra Setup QR kodunu tara seçeneğini açın."))
            .setView(qr).setPositiveButton(android.R.string.ok, null).show()
    }

    private fun add() {
        page(text("Add a Zebra", "Agregar una Zebra", "Zebra ekle"),
            text("Supervisor • Turn on just one Zebra. Pair it, then refresh and select its Bluetooth name.",
                "Supervisor • Enciende solo una Zebra. Vincúlala, actualiza y elige su nombre Bluetooth.",
                "Sorumlu • Tek bir Zebra açın. Eşleştirin, listeyi yenileyin ve Bluetooth adını seçin."))
        pair()
        button(text("Refresh", "Actualizar lista", "Listeyi yenile")) { add() }
        devices().filter { it.address !in numbers }.forEach { target ->
            button(target.name + "  ·  …" + target.address.takeLast(5), true) { assign(target) }
        }
        listButton()
    }

    private fun assign(target: PrinterDevice) {
        val input = EditText(activity).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(android.text.InputFilter.LengthFilter(2))
            hint = "01 – 99"
        }
        val dialog = AlertDialog.Builder(activity).setTitle(target.name)
            .setMessage(text("Sticker number (01–99)", "Número de la pegatina (01–99)", "Etiket numarası (01–99)"))
            .setView(input).setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(text("Assign", "Asignar", "Ata"), null).show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val id = input.text.toString().toIntOrNull() ?: 0
            if (!SetupPolicy.available(numbers, target.address, id)) {
                input.error = text("Use a free number from 01 to 99", "Elige un número libre del 01 al 99", "01–99 arasında boş numara seçin")
            } else {
                store.edit().putInt("id:" + target.address, id).apply()
                dialog.dismiss()
                select(target)
            }
        }
    }

    private fun select(target: PrinterDevice) {
        device = target
        printer.rememberSelection(target)
        if (printer.pendingGap(target) != null) return recovery()
        if (status(address) == Status.RESTART) return restart()
        page(title, text("Disconnect Warehouse. Load white 4 × 6 in labels with gaps. Close the lid. Do not press FEED.",
            "Desconecta Warehouse. Usa etiquetas blancas de 4 × 6 pulgadas con separación. Cierra la tapa. No pulses FEED.",
            "Warehouse bağlantısını kesin. Aralıklı, beyaz 4 × 6 inç etiket takın. Kapağı kapatın. FEED’e basmayın."))
        button(text("Ready • check printer", "Listo • revisar impresora", "Hazır • yazıcıyı kontrol et"), true) { inspect(false) }
        listButton()
        button(text("Supervisor • change number", "Supervisor • cambiar número", "Sorumlu • numarayı değiştir")) { assign(target) }
    }

    private fun working() = page(title, text("Keep this screen open…", "Mantén esta pantalla abierta…", "Bu ekranı açık tutun…"), true)

    private fun inspect(restarted: Boolean) {
        working()
        printer.disconnect()
        printer.readSettings(device, SetupPolicy.keys) { result ->
            if (!alive) return@readSettings
            val readout = result.getOrNull() ?: return@readSettings errorPage()
            val state = SetupPolicy.inspect(readout, printer.savedGapOriginal(device) != null, restarted)
            record(state, if (restarted) "restart" else "check",
                readout.values.map { it.first + " = " + it.second.take(64) } + listOfNotNull(readout.missing))
            when (state) {
                Status.CHECK -> offer(RollDiagnostic.D)
                Status.RESTART -> restart()
                Status.READY -> ready()
                else -> errorPage(unsupported = readout.missing == null)
            }
        }
    }

    private fun offer(test: RollDiagnostic) {
        val count = test.count
        page(title, if (test == RollDiagnostic.D)
            text("We’ll test the alignment. Wait until the paper stops.", "Vamos a probar la alineación. Espera a que se detenga el papel.",
                "Hizalamayı kontrol edeceğiz. Kağıt durana kadar bekleyin.")
        else text("Both labels passed. Now check all ten.", "Las dos salieron bien. Ahora revisa las diez.",
            "İki etiket doğru çıktı. Şimdi on etiketi kontrol edin."))
        button(text("Print $count labels", "Imprimir $count etiquetas", "$count etiket yazdır"), true) {
            working()
            record(Status.CHECK, test.name + " requested")
            printer.startGapTrial(device, test, guided = true) { result ->
                if (!alive) return@startGapTrial
                result.fold({ observe(test, it) }, { errorPage() })
            }
        }
        listButton()
    }

    private fun observe(test: RollDiagnostic, before: PrinterReadout) {
        val count = test.count
        page("$title  ·  " + test.name + "1 – " + test.name + count,
            text("Wait until it stops. Are there exactly $count labels, with matching numbers and both lines on each?",
                "Espera a que se detenga. ¿Hay exactamente $count etiquetas, cada una con dos líneas y el mismo número arriba y abajo?",
                "Durmasını bekleyin. Tam $count etiket var mı? Her birinde iki çizgi ve üstte ve altta aynı numara olmalı."), true)
        view.addView(StripGuide(activity, test.name), LinearLayout.LayoutParams(-1, dp(128)))
        fun answer(value: String) {
            working()
            printer.readSettings(device, RollDiagnostic.readings) { result ->
                if (!alive) return@readSettings
                val after = result.getOrNull() ?: PrinterReadout(emptyList(), "connection")
                record(Status.RECOVER, test.name + " • " + value, RollDiagnostic.compare(before, after))
                val aligned = value == "aligned"
                val approval = GapThresholdTrial.Approval.assess(address, test, aligned, before, after)
                if (approval != null) confirmSave(approval)
                else restore(test == RollDiagnostic.D && SetupPolicy.pairPassed(aligned, before, after))
            }
        }
        button(text("Yes • all $count are correct", "Sí • las $count están bien", "Evet • $count etiket de doğru"), true) { answer("aligned") }
        button(text("Split or shifted", "Cortadas o movidas", "Bölünmüş veya kaymış")) { answer("split") }
        button(text("Blank or extra labels", "En blanco o de más", "Boş veya fazla etiket")) { answer("blank") }
        button(text("Nothing printed / unsure", "No imprimió / tengo dudas", "Çıkmadı / emin değilim")) { answer("unsure") }
    }

    private fun restore(advance: Boolean) {
        working()
        printer.restoreGap(device) { result ->
            if (!alive) return@restoreGap
            if (result.isFailure) return@restoreGap recovery()
            record(Status.CHECK, "Restored " + result.getOrNull())
            if (advance) offer(RollDiagnostic.E) else {
                page(title, text("Previous setting restored. Keep the paper in place. Check again or send a report.",
                    "Ajuste anterior restaurado. No muevas el papel. Revisa otra vez o envía un informe.",
                    "Önceki ayar geri yüklendi. Kağıdı oynatmayın. Tekrar kontrol edin veya rapor gönderin."))
                button(text("Check again", "Volver a revisar", "Tekrar kontrol et"), true) { inspect(false) }
                report()
                listButton()
            }
        }
    }

    private fun recovery() {
        val ambiguous = printer.savedGapOriginal(device) != null
        record(Status.RECOVER, "Recovery needed")
        page(title, text("Stop. Do not print. Disconnect Warehouse and turn on this Zebra.",
            "Alto. No imprimas. Desconecta Warehouse y enciende esta Zebra.",
            "Durun. Baskı yapmayın. Warehouse bağlantısını kesin ve bu Zebra’yı açın."))
        if (ambiguous) line(text("Ask a supervisor to undo the save in Technical tools.",
            "Pide al supervisor que revierta el guardado en Herramientas técnicas.",
            "Sorumludan Teknik araçlar bölümünde kaydı geri almasını isteyin."))
        else button(text("Restore previous setting", "Restaurar ajuste anterior", "Önceki ayarı geri yükle"), true) { restore(false) }
        report()
        listButton()
    }

    private fun confirmSave(approval: GapThresholdTrial.Approval) {
        page(title, text("10 of 10 passed. Save on this Zebra? Other active settings may also be saved.",
            "10 de 10 correctas. ¿Guardar en esta Zebra? También se pueden guardar otros ajustes activos.",
            "10 etiket de doğru. Bu Zebra’ya kaydedilsin mi? Diğer etkin ayarlar da kaydedilebilir."), true)
        button(text("Save and verify", "Guardar y verificar", "Kaydet ve doğrula"), true) {
            working()
            printer.saveGap(device, approval) { result ->
                if (!alive) return@saveGap
                if (result.isFailure) errorPage() else {
                    record(Status.RESTART, "GAP 90 saved, awaiting restart")
                    restart()
                }
            }
        }
        button(text("Restore instead", "Restaurar sin guardar", "Kaydetmeden geri yükle")) { restore(false) }
    }

    private fun restart() {
        printer.disconnect()
        page(title, text("Turn this Zebra off, then back on. Wait until it is ready.",
            "Apaga esta Zebra y vuelve a encenderla. Espera hasta que esté lista.",
            "Bu Zebra’yı kapatıp tekrar açın. Hazır olmasını bekleyin."))
        button(text("I restarted it • verify", "Ya la reinicié • verificar", "Kapatıp açtım • doğrula"), true) { inspect(true) }
        listButton()
    }

    private fun ready(stickerSent: Boolean = false) {
        page("✓  $title", if (stickerSent)
            text("Number sent. Cut out the number and attach it to the matching printer.",
                "Número enviado. Recorta el número y pégalo en la impresora correcta.",
                "Numara gönderildi. Numarayı kesip ilgili yazıcının üzerine yapıştırın.")
        else text("Settings verified. Check one real label in Warehouse before a batch.",
            "Ajustes verificados. Revisa una etiqueta real en Warehouse antes de imprimir el lote.",
            "Ayar doğrulandı. Toplu baskıdan önce Warehouse’da bir gerçek etiketi kontrol edin."))
        if (!stickerSent) button(text("Print sticker", "Imprimir pegatina", "Numara etiketini yazdır") + " • " + title, true) {
            working()
            printer.printNumber(device, numbers.getValue(address)) { result ->
                if (alive) {
                    if (result.isSuccess) ready(true) else errorPage()
                }
            }
        }
        report()
        button(text("Disconnect and open Warehouse", "Desconectar y abrir Warehouse", "Bağlantıyı kes ve Warehouse’u aç"), stickerSent) {
            working()
            printer.releasePrinter { result ->
                if (!alive) return@releasePrinter
                if (result.isFailure) return@releasePrinter errorPage()
                val intent = activity.packageManager.getLaunchIntentForPackage("com.fmna.zebraqln420")
                home()
                if (intent == null || runCatching { activity.startActivity(intent) }.isFailure)
                    line(text("Open Warehouse manually.", "Abre Warehouse manualmente.", "Warehouse’u elle açın."))
            }
        }
        listButton()
    }

    private fun errorPage(unsupported: Boolean = false) {
        if (printer.pendingGap(device) != null) return recovery()
        record(Status.HELP, if (unsupported) "Preflight stopped" else "Operation unconfirmed")
        printer.disconnect()
        page(title, if (unsupported) text("Settings need review. Stop and send a report.",
            "Hay que revisar los ajustes. Detente y envía un informe.", "Ayarlar incelenmeli. Durun ve rapor gönderin.")
        else text("Could not confirm. Check power and Bluetooth. Disconnect Warehouse. Do not repeat a print.",
            "Sin confirmar. Revisa la alimentación y Bluetooth. Desconecta Warehouse. No repitas la impresión.",
            "Doğrulanamadı. Gücü ve Bluetooth’u kontrol edin. Warehouse bağlantısını kesin. Baskıyı tekrarlamayın."))
        if (!unsupported) button(text("Reconnect and check", "Reconectar y revisar", "Yeniden bağlan ve kontrol et"), true) { inspect(false) }
        report()
        listButton()
    }

    private fun report() {
        val delivery = TextView(activity).apply { textSize = 16f }
        button(text("Send status to support", "Enviar estado a soporte", "Durumu desteğe gönder")) {
            RollReportSender(activity, language, delivery, { waiting = it; inProgress = it }) {
                val summary = numbers.entries.sortedBy { it.value }.joinToString("\n") { (key, number) ->
                    SetupPolicy.name(number) + " · " + status(key).name + " · " + store.getString("time:$key", "")
                }
                val header = "FMNA+ Zebra ROLL · $version\n$summary\n"
                header + log.text().takeLast(DiagnosticLog.MAX_CHARS - header.length)
            }.start()
        }
        view.addView(delivery)
    }
}
