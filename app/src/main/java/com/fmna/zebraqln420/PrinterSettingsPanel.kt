package com.fmna.zebraqln420

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputType
import android.view.View
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.concurrent.thread

/** Edits a paired printer's profile and sends it over the same serialized Bluetooth connection. */
@SuppressLint("ViewConstructor") // Created programmatically with the active Bluetooth manager.
internal class PrinterSettingsPanel(
    context: Context,
    private val language: String,
    private val printer: BluetoothPrinterManager,
    private val onBusyChange: (Boolean) -> Unit = {}
) : LinearLayout(context) {
    private fun text(en: String, es: String, tr: String) = UiText.localized(language, en, es, tr)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private val unitOptions = listOf(LabelUnit.INCH, LabelUnit.MM, LabelUnit.CM)
    private val displayPreferences = context.getSharedPreferences("fmna_printer_display", Context.MODE_PRIVATE)
    private var unit = runCatching { LabelUnit.valueOf(displayPreferences.getString("unit", "INCH")!!) }.getOrDefault(LabelUnit.INCH)
    private var bound = false
    private var binding = false
    private var sending = false
    val inProgress get() = sending || pendingAnswer != null
    private var device: PrinterDevice? = null
    private val target = TextView(context)
    private val units = spinner(listOf(text("inch", "pulg.", "inç"), "mm", "cm"))
    private val widthInput = number()
    private val heightInput = number()
    private val darkness = number(integer = true)
    private val orientationChoice = spinner(listOf(text("Normal", "Normal", "Normal"), text("Rotated 180°", "Girar 180°", "180° döndürülmüş")))
    private val mediaChoice = spinner(listOf(
        text("Use printer setting", "Usar ajuste de impresora", "Yazıcı ayarını kullan"),
        text("Gap / web sensing", "Separación entre etiquetas", "Etiket aralığını algıla"),
        text("Black mark sensing", "Marca negra", "Siyah işareti algıla"),
        text("Continuous", "Continuo", "Sürekli")
    ))
    private val top = number(signed = true)
    private val shift = number(signed = true)
    private val tear = number(signed = true)
    private val message = TextView(context)
    private val applyButton = Button(context)
    private val testButton = Button(context)
    private val calibrateButton = Button(context)
    private val tearOffButton = Button(context)
    private val printModeMessage = TextView(context)
    private val diagnosticsPreferences = context.getSharedPreferences("fmna_printer_diagnostics", Context.MODE_PRIVATE)
    private val log = DiagnosticLog({ diagnosticsPreferences.getString("log", "").orEmpty() },
        { diagnosticsPreferences.edit().putString("log", it).apply() })
    private val readButton = Button(context)
    private val feedTestButton = Button(context)
    private val printTestButton = Button(context)
    private val prompt = TextView(context)
    private val answerYes = Button(context)
    private val answerNo = Button(context)
    private var pendingAnswer: ((String) -> Unit)? = null
    private val noteInput = EditText(context)
    private val noteButton = Button(context)
    private val logView = TextView(context)
    private val copyButton = Button(context)
    private val shareButton = Button(context)
    private val clearButton = Button(context)
    private val sendReportButton = Button(context)
    private val delivery = TextView(context)
    private val rollTest = context.packageName.endsWith(".rolltest")
    private val rollButtons = mutableListOf<Button>()
    private val gapButtons = mutableListOf<Button>()
    private val restoreButton = Button(context)

    init {
        orientation = VERTICAL
        setPadding(0, dp(22), 0, dp(18))
        addView(TextView(context).apply {
            text = text("Label & print settings", "Ajustes de etiqueta e impresión", "Etiket ve baskı ayarları")
            textSize = 19f
            setTextColor(Color.rgb(24, 24, 27))
            setTypeface(typeface, Typeface.BOLD)
        })
        target.textSize = 12f
        target.setPadding(0, dp(6), 0, dp(10))
        addView(target)
        addDiagnostics()
        addField(text("Units (dimensions and offsets)", "Unidades (medidas y desplazamientos)", "Birim (ölçüler ve kaydırmalar)"), units)
        addField(text("Label width", "Ancho de etiqueta", "Etiket genişliği"), widthInput)
        addField(text("Label height", "Alto de etiqueta", "Etiket yüksekliği"), heightInput)
        addView(Button(context).apply {
            text = text("4 × 6 inch preset", "Medida 4 × 6 pulgadas", "4 × 6 inç ölçüsünü kullan")
            isAllCaps = false
            setOnClickListener {
                widthInput.setText(format(unit.fromDots(812)))
                heightInput.setText(format(unit.fromDots(1218)))
            }
        }, LayoutParams(-1, dp(48)))
        addField(text("Orientation", "Orientación", "Yön"), orientationChoice)
        addField(text("Darkness (0–30)", "Intensidad (0–30)", "Baskı koyuluğu (0–30)"), darkness)
        darkness.hint = text("Blank: keep printer setting", "Vacío: mantener ajuste de impresora", "Boş bırakırsanız yazıcı ayarı korunur")
        addField(text("Media type", "Tipo de papel", "Kağıt türü"), mediaChoice)
        addView(TextView(context).apply {
            text = text("Print mode", "Modo de impresión", "Baskı modu")
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(18), 0, dp(4))
        })
        addView(TextView(context).apply {
            text = text("Switch from CUTTER to manual tear-off, then check alignment with FEED.",
                "Cambia de CORTADOR a corte manual y comprueba la alineación con FEED.",
                "Kesici modundan elle koparma moduna geçin. Ardından FEED ile hizalamayı kontrol edin.")
            textSize = 13f
        })
        tearOffButton.text = text("Activate TEAR OFF", "Activar CORTE MANUAL", "Elle koparmayı etkinleştir")
        tearOffButton.isAllCaps = false
        tearOffButton.setOnClickListener { enableTearOff() }
        addView(tearOffButton, LayoutParams(-1, dp(52)))
        printModeMessage.textSize = 13f
        printModeMessage.setPadding(0, dp(4), 0, dp(4))
        addView(printModeMessage)
        addField(text("Vertical shift (+ down / − up)", "Desplazamiento vertical (+ abajo / − arriba)", "Dikey kaydırma (+ aşağı / − yukarı)"), top)
        addField(text("Horizontal shift (+ left / − right)", "Desplazamiento horizontal (+ izquierda / − derecha)", "Yatay kaydırma (+ sola / − sağa)"), shift)
        addField(text("Tear-off position", "Posición de corte manual", "Koparma konumu"), tear)
        tear.hint = text("Blank: keep printer setting", "Vacío: mantener ajuste de impresora", "Boş bırakırsanız yazıcı ayarı korunur")
        addView(TextView(context).apply {
            text = text("QLn420 · 203 dpi. Width: 1–4.09 in; height: 1–12 in. Offsets: ±15 mm.",
                "QLn420 · 203 ppp. Ancho: 1–4,09 pulg.; alto: 1–12 pulg. Desplazamientos: ±15 mm.",
                "QLn420 · 203 dpi. Genişlik 1–4,09 inç, yükseklik 1–12 inç. Kaydırma ±15 mm.")
            textSize = 12f
            setPadding(0, dp(8), 0, dp(6))
        })
        message.textSize = 13f
        message.setPadding(0, dp(6), 0, dp(6))
        addView(message)
        applyButton.text = text("Apply to Zebra", "Aplicar a Zebra", "Zebra’ya uygula")
        applyButton.isAllCaps = false
        applyButton.setOnClickListener { applySettings(printTest = false) }
        addView(applyButton, LayoutParams(-1, dp(52)))
        testButton.text = text("Apply & print test", "Aplicar e imprimir prueba", "Uygula ve test etiketi yazdır")
        testButton.isAllCaps = false
        testButton.setOnClickListener { applySettings(printTest = true) }
        addView(testButton, LayoutParams(-1, dp(50)))
        calibrateButton.text = text("Calibrate labels", "Calibrar etiquetas", "Etiketleri kalibre et")
        calibrateButton.isAllCaps = false
        calibrateButton.setOnClickListener { calibrateLabels() }
        addView(calibrateButton, LayoutParams(-1, dp(50)))
        addView(TextView(context).apply {
            text = text(
                "Uses the selected media type (gap or black mark). Feeds a few blank labels, shows the measured length and saves it only if it fits the label size. Use once after changing the roll type.",
                "Usa el tipo de papel seleccionado (separación o marca negra). Avanza unas etiquetas en blanco, muestra el largo medido y lo guarda solo si coincide con la medida. Úsalo una vez al cambiar el tipo de rollo.",
                "Yazıcı seçilen kağıt türüne göre birkaç boş etiket ilerletir. Ölçtüğü uzunluğu gösterir ve etiket boyutuna uyuyorsa kaydeder. Rulo türünü değiştirdiğinizde bir kez çalıştırın.")
            textSize = 12f
            setPadding(0, dp(4), 0, dp(8))
        })
        units.setSelection(unitOptions.indexOf(unit))
        units.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val next = unitOptions[position]
                if (binding || next == unit) return
                val fields = listOf(widthInput, heightInput, top, shift, tear)
                val converted = runCatching { fields.map { input ->
                    input.text.toString().takeIf(String::isNotBlank)?.let { format(next.fromDots(unit.parseToDots(it))) }.orEmpty()
                } }
                binding = true
                converted.onSuccess { values ->
                    fields.zip(values).forEach { (input, value) -> input.setText(value) }; unit = next
                    displayPreferences.edit().putString("unit", next.name).apply()
                }
                    .onFailure { units.setSelection(unitOptions.indexOf(unit)); showMessage(text("Enter valid numbers before changing units.", "Introduce números válidos antes de cambiar unidades.", "Birimi değiştirmeden önce geçerli sayılar girin."), true) }
                binding = false
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    fun restoreDraft(previous: PrinterSettingsPanel) {
        if (device?.address != previous.device?.address) return
        widthInput.setText(previous.widthInput.text)
        heightInput.setText(previous.heightInput.text)
        darkness.setText(previous.darkness.text)
        top.setText(previous.top.text)
        shift.setText(previous.shift.text)
        tear.setText(previous.tear.text)
        noteInput.setText(previous.noteInput.text)
        mediaChoice.setSelection(previous.mediaChoice.selectedItemPosition)
        orientationChoice.setSelection(previous.orientationChoice.selectedItemPosition)
    }

    fun bind(nextDevice: PrinterDevice?) {
        // The initial spinner callback can follow a draft restored during a language change.
        if (bound && device?.address == nextDevice?.address) return
        bound = true
        device = nextDevice
        binding = true
        val settings = printer.settingsFor(nextDevice?.address)
        target.text = nextDevice?.let { "${it.name} • ${it.address}" }
            ?: text("Select a paired Zebra above.", "Selecciona una Zebra vinculada arriba.", "Yukarıdan eşleştirilmiş bir Zebra seçin.")
        widthInput.setText(format(unit.fromDots(settings.widthDots)))
        heightInput.setText(format(unit.fromDots(settings.heightDots)))
        darkness.setText(settings.darkness?.toString().orEmpty())
        orientationChoice.setSelection(if (settings.orientation == PrintOrientation.NORMAL) 0 else 1)
        mediaChoice.setSelection(MediaTracking.entries.indexOf(settings.media))
        top.setText(format(unit.fromDots(settings.labelTopDots)))
        shift.setText(format(unit.fromDots(settings.labelShiftDots)))
        tear.setText(settings.tearOffDots?.let { format(unit.fromDots(it)) }.orEmpty())
        message.text = ""
        printModeMessage.text = ""
        hidePrompt()
        binding = false
        updateButtons()
    }

    private fun readSettings(): PrinterSettings = PrinterSettings(
        widthDots = unit.parseToDots(widthInput.text.toString()),
        heightDots = unit.parseToDots(heightInput.text.toString()),
        darkness = darkness.text.toString().trim().takeIf(String::isNotEmpty)?.toInt(),
        orientation = if (orientationChoice.selectedItemPosition == 0) PrintOrientation.NORMAL else PrintOrientation.INVERTED,
        media = MediaTracking.entries[mediaChoice.selectedItemPosition],
        tearOffDots = tear.text.toString().takeIf(String::isNotBlank)?.let(unit::parseToDots),
        labelTopDots = unit.parseToDots(top.text.toString()),
        labelShiftDots = unit.parseToDots(shift.text.toString())
    )

    private fun applySettings(printTest: Boolean) {
        if (sending) return
        val selected = device ?: return
        val requested = runCatching(::readSettings).getOrElse {
            showMessage(text("Check dimensions, darkness (0–30), and offsets (±15 mm).",
                "Revisa las medidas, intensidad (0–30) y desplazamientos (±15 mm).",
                "Ölçüleri, baskı koyuluğunu (0–30) ve kaydırmaları (±15 mm) kontrol edin."), true)
            return
        }
        sending = true
        updateButtons()
        showMessage(text("Applying settings and checking label length…", "Aplicando ajustes y comprobando el largo…", "Ayarlar uygulanıyor ve etiket uzunluğu kontrol ediliyor…"))
        printer.configure(selected, requested) { result ->
            val settings = if (result.isSuccess) printer.settingsFor(selected.address) else requested
            record(selected, text("Apply to Zebra", "Aplicar a Zebra", "Zebra’ya uygula") + " · " + settings.describe(language), listOf(result.fold(
                { "ok, length ${settings.labelLengthDots} dots verified and saved" },
                { error -> if (error is PrinterLabelLengthMismatch) "Zebra reports ${error.actualDots} dots; NOT saved" else "failed: ${error.message ?: error.javaClass.simpleName}" })))
            result.onFailure { error ->
                sending = false; updateButtons()
                if (device?.address == selected.address) {
                    val explanation = if (error is PrinterLabelLengthMismatch) {
                        val actual = format(unit.fromDots(error.actualDots))
                        val expected = format(unit.fromDots(error.expectedDots))
                        val symbol = unitSymbol
                        text("Zebra reports a label length of $actual $symbol; expected $expected $symbol. No test label was sent.",
                            "Zebra informa un largo de $actual $symbol; se esperaba $expected $symbol. No se envió una etiqueta de prueba.",
                            "Zebra $actual $symbol uzunluk bildirdi. Beklenen uzunluk $expected $symbol. Test etiketi gönderilmedi.")
                    } else text(
                        "Could not verify the label length on Zebra. Check the connection and reconnect before trying again. No test label was sent.",
                        "No se pudo verificar el largo en Zebra. Revisa la conexión y vuelve a conectar antes de intentarlo. No se envió una etiqueta de prueba.",
                        "Etiket uzunluğu doğrulanamadı. Bağlantıyı kontrol edip yeniden bağlanın. Test etiketi gönderilmedi.")
                    showMessage(explanation, true)
                }
            }.onSuccess {
                if (printTest) {
                    printer.printTo(selected, ZplLabelBuilder.qrLabel("0000", settings = settings), settings) { printed ->
                        sending = false; updateButtons()
                        if (device?.address == selected.address) showMessage(
                            if (printed.isSuccess) text("Settings and test label sent to Zebra.", "Ajustes y etiqueta de prueba enviados a Zebra.", "Ayarlar ve test etiketi Zebra’ya gönderildi.")
                            else text("Settings sent; test failed. Check Zebra before retrying.", "Ajustes enviados; falló la prueba. Revisa Zebra antes de reintentar.", "Ayarlar gönderildi. Test başarısız oldu. Tekrar denemeden önce Zebra’yı kontrol edin."), printed.isFailure)
                    }
                } else {
                    sending = false; updateButtons()
                    if (device?.address == selected.address) {
                        val length = "${format(unit.fromDots(settings.labelLengthDots))} $unitSymbol"
                        showMessage(text("Label length verified on Zebra: $length. Press FEED to check alignment.",
                            "Largo verificado en Zebra: $length. Pulsa FEED para comprobar la alineación.",
                            "Etiket uzunluğu $length olarak doğrulandı. Hizalamayı kontrol etmek için FEED’e basın."))
                    }
                }
            }
        }
    }

    private fun calibrateLabels() {
        if (sending) return
        val selected = device ?: return
        val settings = runCatching(::readSettings).getOrElse {
            showMessage(text("Check dimensions and offsets.", "Revisa las medidas y desplazamientos.", "Ölçüleri ve kaydırmaları kontrol edin."), true)
            return
        }
        val media = settings.media
        if (media != MediaTracking.GAP && media != MediaTracking.MARK) {
            showMessage(text("Select \"Gap / web sensing\" or \"Black mark sensing\" as media type first.",
                "Primero elige \"Separación entre etiquetas\" o \"Marca negra\" en Tipo de papel.",
                "Önce kağıt türünden “Etiket aralığını algıla” veya “Siyah işareti algıla” seçeneğini seçin."), true)
            return
        }
        sending = true
        updateButtons()
        showMessage(text("Calibrating… Zebra feeds a few labels. Wait for the result.",
            "Calibrando… Zebra avanza unas etiquetas. Espera el resultado.",
            "Kalibrasyon sürüyor. Zebra birkaç etiket ilerletecek. Sonucu bekleyin."))
        printer.calibrate(selected, settings) { result ->
            sending = false
            updateButtons()
            if (device?.address != selected.address) return@calibrate
            record(selected, text("Calibrate", "Calibrar", "Kalibrasyon") + " · " + media.name, result.fold(
                { listOf("before: ${it.beforeDots} dots, measured: ${it.measuredDots} dots, save command sent") },
                { error -> listOf(if (error is PrinterCalibrationRejected)
                    "before: ${error.beforeDots} dots, measured: ${error.measuredDots} dots, NOT saved (expected about ${error.expectedDots})"
                    else if (error is PrinterCalibrationUnconfirmed) "unchanged: ${error.measuredDots} dots, NOT saved"
                    else "failed: ${error.message ?: error.javaClass.simpleName}") }))
            result.onSuccess { measured ->
                val now = length(measured.measuredDots)
                val before = length(measured.beforeDots)
                showMessage(text(
                    "Zebra measured $now (before: $before). Save command sent. Restart Zebra, reconnect, then check with FEED.",
                    "Zebra midió $now (antes: $before). Se envió la orden de guardar. Reinicia Zebra, conecta y comprueba con FEED.",
                    "Zebra $now ölçtü (önceki ölçüm $before). Kaydetme komutu gönderildi. Zebra’yı yeniden başlatın, bağlanın ve FEED ile kontrol edin."))
            }.onFailure { error ->
                showMessage(when (error) {
                    is PrinterCalibrationUnconfirmed -> text(
                        "Length unchanged at ${length(error.measuredDots)}. Calibration unconfirmed. Not saved. Restart Zebra and check FEED.",
                        "Largo sin cambio: ${length(error.measuredDots)}. Calibración sin confirmar. No se guardó. Reinicia Zebra y comprueba FEED.",
                        "Uzunluk ${length(error.measuredDots)} olarak kaldı. Kalibrasyon doğrulanamadı ve kaydedilmedi. Zebra’yı yeniden başlatıp FEED ile kontrol edin.")
                    is PrinterCalibrationRejected -> text(
                        "Measured ${length(error.measuredDots)} for artwork ${length(error.expectedDots)}. Not saved. Restart Zebra, then check dimensions.",
                        "Medida de ${length(error.measuredDots)} para un diseño de ${length(error.expectedDots)}. No se guardó. Reinicia Zebra y revisa las medidas.",
                        "Ölçülen uzunluk ${length(error.measuredDots)}, beklenen ${length(error.expectedDots)}. Kaydedilmedi. Zebra’yı yeniden başlatıp ölçüleri kontrol edin.")
                    else -> text(
                    "Calibration could not be confirmed. Check Zebra and the connection before trying again.",
                    "No se pudo confirmar la calibración. Revisa Zebra y la conexión antes de volver a intentarlo.",
                    "Kalibrasyon doğrulanamadı. Tekrar denemeden önce Zebra’yı ve bağlantıyı kontrol edin.")
                }, true)
            }
        }
    }

    private fun addDiagnostics() {
        addView(TextView(context).apply {
            text = text("Diagnostics", "Diagnóstico", "Tanılama")
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(2))
        })
        addView(TextView(context).apply {
            text = if (rollTest) text(
                "Send the full record, including device details, tests and notes, to the private ROLL inbox. Leave out customer data.",
                "Envía el registro completo con datos del dispositivo, pruebas y notas al buzón privado ROLL. Omite los datos de clientes.",
                "Rapor, cihaz bilgilerini, testleri ve notları özel ROLL kutusuna gönderir. Müşteri bilgisi eklemeyin."
            ) else text("Each step is added to the record below. At the end tap \"Copy all\" and send it in a message.",
                "Cada paso se agrega al registro de abajo. Al final pulsa \"Copiar todo\" y envíalo en un mensaje.",
                "Her adım aşağıdaki kayda eklenir. Sonunda “Tümünü kopyala”ya dokunup kaydı mesajla gönderin.")
            textSize = 12f
            setPadding(0, 0, 0, dp(6))
        })
        fun button(view: Button, en: String, es: String, tr: String, action: () -> Unit) {
            view.text = text(en, es, tr)
            view.isAllCaps = false
            view.setOnClickListener { action() }
            addView(view, LayoutParams(-1, dp(48)))
        }
        button(readButton, "1. Read Zebra settings", "1. Leer ajustes de Zebra", "1. Zebra ayarlarını oku") { readPrinterSettings() }
        button(feedTestButton, "2. FEED test", "2. Prueba de FEED", "2. FEED testi") { feedTest() }
        if (rollTest) {
            fun diagnostic(test: RollDiagnostic, en: String, es: String, tr: String) {
                val view = Button(context)
                rollButtons.add(view)
                if (test.gapTrial) gapButtons.add(view)
                button(view, en, es, tr) { confirmRollDiagnostic(test, view.text.toString()) }
                view.layoutParams.height = LayoutParams.WRAP_CONTENT
                view.minimumHeight = dp(48)
            }
            addView(TextView(context).apply {
                text = text("4 × 6 in · A–D send two prints. E sends ten.",
                    "4 × 6 pulg. · A–D envían dos impresiones. E envía diez.",
                    "4 × 6 inç · A–D iki baskı, E on baskı gönderir.")
                setPadding(0, dp(10), 0, dp(4))
            })
            diagnostic(RollDiagnostic.A, "A · Use printer settings", "A · Ajustes de Zebra", "A · Yazıcının kendi ayarı")
            diagnostic(RollDiagnostic.B, "B · Gap sensing", "B · Detección de separación", "B · Etiket aralığı (GAP)")
            diagnostic(RollDiagnostic.C, "C · Gap + short pattern", "C · Separación + patrón corto", "C · GAP + kısa desen")
            diagnostic(RollDiagnostic.D, "D · Test GAP threshold (90)", "D · Probar umbral GAP (90)", "D · GAP eşiğini dene (90)")
            diagnostic(RollDiagnostic.E, "E · GAP 90 · 10 labels", "E · GAP 90 · 10 etiquetas", "E · GAP 90 · 10 etiket")
            button(restoreButton, "Restore GAP threshold", "Restaurar umbral GAP", "GAP eşiğini geri yükle") {
                val selected = device ?: return@button
                val original = printer.savedGapOriginal(selected)
                if (original == null) restoreGap(selected) else confirmUndo(selected, original)
            }
            restoreButton.setTextColor(Color.rgb(185, 28, 28))
            restoreButton.layoutParams.height = LayoutParams.WRAP_CONTENT
        }
        if (rollTest) {
            button(printTestButton, "3. Phone profile · 10 labels", "3. Perfil del teléfono · 10 etiquetas",
                "3. Telefon profili · 10 etiket") { confirmPrintTest() }
        } else button(printTestButton, "3. Print 10 test labels", "3. Imprimir 10 etiquetas de prueba", "3. 10 test etiketi yazdır") { confirmPrintTest() }
        if (rollTest) {
            val graph = Button(context)
            rollButtons.add(graph)
            button(graph, "Print sensor graph", "Imprimir perfil del sensor", "Sensör grafiği yazdır") {
                confirmRollDiagnostic(RollDiagnostic.SENSOR_GRAPH, graph.text.toString())
            }
            button(sendReportButton, "Send report", "Enviar informe", "Raporu gönder") {
                if (diagnosticsPreferences.getBoolean("paired", false)) sendReport(null) else requestPairingCode()
            }
            delivery.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            delivery.setPadding(0, dp(4), 0, dp(4))
            addView(delivery)
        }
        prompt.textSize = 14f
        prompt.setTypeface(prompt.typeface, Typeface.BOLD)
        prompt.setPadding(0, dp(8), 0, dp(4))
        addView(prompt)
        val answers = LinearLayout(context).apply { orientation = HORIZONTAL }
        for (view in listOf(answerYes, answerNo)) {
            view.isAllCaps = false
            view.setOnClickListener { answer(view.text.toString()) }
            answers.addView(view, LayoutParams(0, dp(52), 1f))
        }
        addView(answers)
        hidePrompt()
        noteInput.hint = text("Note: ruler measurements, roll code, what you saw…", "Nota: medidas con regla, código del rollo, lo que viste…", "Ölçümler, rulo kodu, gözlemleriniz…")
        noteInput.textSize = 14f
        addView(noteInput, LayoutParams(-1, LayoutParams.WRAP_CONTENT))
        button(noteButton, "Add note", "Agregar nota", "Not ekle") {
            val note = noteInput.text.toString().trim()
            if (note.isNotEmpty()) { record(device, text("Note", "Nota", "Not"), listOf(note)); noteInput.setText("") }
        }
        logView.textSize = 11f
        logView.typeface = Typeface.MONOSPACE
        logView.setTextIsSelectable(true)
        logView.setPadding(dp(8), dp(8), dp(8), dp(8))
        logView.setBackgroundColor(Color.rgb(244, 244, 245))
        addView(logView, LayoutParams(-1, LayoutParams.WRAP_CONTENT))
        val actions = LinearLayout(context).apply { orientation = HORIZONTAL }
        for ((view, label) in listOf(copyButton to text("Copy all", "Copiar todo", "Tümünü kopyala"),
            shareButton to text("Share", "Compartir", "Paylaş"), clearButton to text("Clear", "Borrar", "Temizle"))) {
            view.text = label
            view.isAllCaps = false
            actions.addView(view, LayoutParams(0, dp(48), 1f))
        }
        copyButton.setOnClickListener {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Zebra", log.text()))
            Toast.makeText(context, text("Copied. Paste it into the message.", "Copiado. Pégalo en el mensaje.", "Kopyalandı. Mesaja yapıştırabilirsiniz."), Toast.LENGTH_SHORT).show()
        }
        shareButton.setOnClickListener {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, log.text())
            context.startActivity(Intent.createChooser(send, text("Share", "Compartir", "Paylaş")))
        }
        clearButton.setOnClickListener {
            AlertDialog.Builder(context)
                .setMessage(text("Delete the whole record?", "¿Borrar todo el registro?", "Tüm kayıt silinsin mi?"))
                .setPositiveButton(text("Delete", "Borrar", "Sil")) { _, _ -> log.clear(); refreshLog() }
                .setNegativeButton(text("Cancel", "Cancelar", "İptal"), null)
                .show()
        }
        addView(actions)
        refreshLog()
    }

    private fun requestPairingCode() {
        val input = EditText(context).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(android.text.InputFilter.LengthFilter(10))
            hint = text("10 digits", "10 dígitos", "10 haneli kod")
        }
        val dialog = AlertDialog.Builder(context)
            .setTitle(text("Pair phone", "Vincular teléfono", "Telefonu eşleştir"))
            .setMessage(text("Enter the code from the ROLL inbox. It expires in 10 minutes.",
                "Introduce el código del buzón ROLL. Caduca en 10 minutos.",
                "ROLL rapor kutusundaki kodu girin. Kod 10 dakika geçerlidir."))
            .setView(input)
            .setNegativeButton(text("Cancel", "Cancelar", "İptal"), null)
            .setPositiveButton(text("Send", "Enviar", "Gönder"), null)
            .show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val code = input.text.toString()
            if (code.matches(Regex("[0-9]{10}"))) {
                dialog.dismiss()
                sendReport(code)
            } else input.error = input.hint
        }
    }

    private fun sendReport(code: String?) {
        val record = log.text()
        if (!rollTest || inProgress || record.isBlank()) return
        // Older entries keep their original app version after an in-place update.
        val header = "FMNA+ Zebra ROLL · " + installedVersion(context.packageName).orEmpty() + "\n"
        val report = if (header.length + record.length <= DiagnosticLog.MAX_CHARS) header + record else record
        val token = diagnosticsPreferences.getString("sender", null) ?: UUID.randomUUID().toString().replace("-", "").also {
            diagnosticsPreferences.edit().putString("sender", it).apply()
        }
        busy(true)
        delivery.text = text("Sending…", "Enviando…", "Gönderiliyor…")
        thread(name = "roll-report") {
            val result = runCatching { RollReports.send(report, token, code) }
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                busy(false)
                delivery.text = result.fold({ receipt ->
                    diagnosticsPreferences.edit().putBoolean("paired", true).apply()
                    text("Report sent", "Informe enviado", "Rapor gönderildi") + " · " + receipt
                }, { error ->
                    if (error is RollReports.PairingRequired) {
                        diagnosticsPreferences.edit().putBoolean("paired", false).apply()
                        text("Request a new code and try again.", "Pide un código nuevo y vuelve a intentarlo.",
                            "Yeni bir eşleştirme kodu alıp tekrar deneyin.")
                    } else text("Delivery not confirmed. Check your connection and retry.",
                        "Envío sin confirmar. Comprueba tu conexión y vuelve a intentarlo.",
                        "Gönderim doğrulanamadı. Bağlantıyı kontrol edip tekrar deneyin.")
                })
            }
        }
    }

    private fun record(printerDevice: PrinterDevice?, title: String, lines: List<String>) {
        if (log.text().isEmpty()) {
            log.append("FMNA Zebra " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()), listOf(
                text("Phone", "Teléfono", "Telefon") + ": ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}",
                text("This app", "Esta aplicación", "Bu uygulama") + ": ${context.packageName} ${installedVersion(context.packageName) ?: "?"}",
                "FMNA+ Warehouse: ${installedVersion(MAIN_PACKAGE) ?: text("not found", "no encontrada", "bulunamadı")}"))
        }
        val time = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val printerName = printerDevice?.let { " · ${it.name} (…${it.address.takeLast(5)})" }.orEmpty()
        log.append("$time$printerName · $title", lines)
        refreshLog()
    }

    private fun refreshLog() {
        delivery.text = ""
        val current = log.text()
        logView.text = current.ifEmpty { text("(empty record)", "(registro vacío)", "(Kayıt boş)") }
        listOf(copyButton, shareButton).forEach { it.isEnabled = current.isNotEmpty() }
        updateButtons()
    }

    private fun ask(question: String, yes: String, no: String, onAnswer: (String) -> Unit) {
        prompt.text = question
        prompt.visibility = View.VISIBLE
        answerYes.text = yes
        answerNo.text = no
        (answerYes.parent as View).visibility = View.VISIBLE
        pendingAnswer = onAnswer
        updateButtons()
    }

    private fun answer(choice: String) {
        val callback = pendingAnswer ?: return
        hidePrompt()
        updateButtons()
        callback(choice)
    }

    private fun hidePrompt() {
        pendingAnswer = null
        prompt.text = ""
        prompt.visibility = View.GONE
        (answerYes.parent as? View)?.visibility = View.GONE
    }

    private fun busy(value: Boolean) {
        sending = value
        if (rollTest) onBusyChange(value)
        updateButtons()
    }

    private fun readPrinterSettings() {
        if (sending) return
        val selected = device ?: return
        busy(true)
        val names = if (rollTest) PrinterReadback.NAMES + RollDiagnostic.position else PrinterReadback.NAMES
        printer.readSettings(selected, names) { result ->
            busy(false)
            if (device?.address != selected.address) return@readSettings
            val settings = printer.settingsFor(selected.address)
            val profile = text("Phone profile: ", "Perfil del teléfono: ", "Telefondaki profil: ") + settings.describe(language) +
                " · ${settings.labelLengthDots} dots"
            record(selected, text("Zebra settings", "Ajustes de Zebra", "Zebra ayarları"), listOf(profile) + result.fold(
                { reply -> reply.values.map { (name, value) -> "$name: $value" } + listOfNotNull(reply.missing?.let { "no reply: $it" }) },
                { listOf(text("Could not connect to Zebra.", "No se pudo conectar con Zebra.", "Zebra’ya bağlanılamadı.")) }))
        }
    }

    private fun confirmRollDiagnostic(test: RollDiagnostic, title: String) {
        if (!rollTest || inProgress) return
        val selected = device ?: return
        val explanation = when (test) {
            RollDiagnostic.E -> text(
                "Disconnect Warehouse. Use 4 × 6 in gap labels. Wait for E1–E10 to finish without pressing FEED. Check both marks on every label. Saving 90 requires ten aligned prints, ten detected gaps and your separate approval.",
                "Desconecta Warehouse. Usa etiquetas con separación de 4 × 6 pulg. Espera E1–E10 sin pulsar FEED. Revisa ambas marcas en cada etiqueta. Guardar 90 requiere diez impresiones alineadas, diez separaciones detectadas y tu confirmación.",
                "Warehouse bağlantısını kesin. Aralıklı 4 × 6 inç etiket kullanın. FEED’e basmadan E1–E10 bitene kadar bekleyin. Her etikette aynı numaranın TOP ve END çizgilerini kontrol edin. 90’ı kaydetmek için 10 hizalı baskı, 10 algılanan aralık ve ayrıca onayınız gerekir.")
            RollDiagnostic.D -> text(
                "4 × 6 in, V68.20.15. Disconnect Warehouse. ROLL backs up the GAP threshold and verifies it can switch to 90 and back before two prints at 90. Stay here, skip FEED and wait for motion to stop. Select the result to restore the original value.",
                "4 × 6 pulg., V68.20.15. Desconecta Warehouse. ROLL guarda el umbral GAP y verifica el cambio a 90 y la vuelta al original antes de dos impresiones a 90. No salgas ni pulses FEED. Cuando se detenga, elige el resultado para restaurar el valor.",
                "4 × 6 inç, V68.20.15. Warehouse bağlantısını kesin. ROLL, GAP eşiğini yedekler. 90’a geçişi ve geri dönüşü doğrularsa 90 ile iki baskı gönderir. Ekrandan ayrılmayın, FEED’e basmayın. Yazıcı durunca sonucu seçin. Eski değer geri yüklenecek.")
            RollDiagnostic.SENSOR_GRAPH -> text(
                "This may recalibrate the sensors and use several labels. Wait for the printer to stop. Photograph the graph if printed.",
                "Puede recalibrar los sensores y gastar varias etiquetas. Espera a que se detenga. Fotografía el gráfico si se imprime.",
                "Sensörler yeniden kalibre edilebilir ve birkaç etiket harcanabilir. Yazıcının durmasını bekleyin. Grafik çıkarsa fotoğrafını çekin.")
            else -> text(
                "Use 4 × 6 in labels with gaps. Two prints, no length command. Wait for both. Do not press FEED.",
                "Usa etiquetas de 4 × 6 pulg. con separación. Dos impresiones sin fijar el largo. Espera ambas sin pulsar FEED.",
                "Aralıklı 4 × 6 inç etiket kullanın. Uzunluk komutu olmadan iki baskı gönderilecek. FEED’e basmadan ikisini de bekleyin.") +
                if (test == RollDiagnostic.A) "" else text(
                    " This selects gap sensing.", " Activa la detección de separación.", " GAP algılama seçilir.")
        }
        AlertDialog.Builder(context)
            .setTitle(title)
            .setMessage("${selected.name}\n\n$explanation")
            .setNegativeButton(text("Cancel", "Cancelar", "İptal"), null)
            .setPositiveButton(text("Print", "Imprimir", "Yazdır")) { _, _ ->
                if (isAttachedToWindow && !inProgress && selected.address == device?.address)
                    runRollDiagnostic(selected, test, title)
            }.show()
    }

    private fun runRollDiagnostic(selected: PrinterDevice, test: RollDiagnostic, title: String) {
        busy(true)
        delivery.text = text("Reading Zebra…", "Leyendo Zebra…", "Zebra okunuyor…")
        if (test.gapTrial) {
            printer.startGapTrial(selected, test) { result ->
                result.onSuccess { before ->
                    val original = printer.pendingGap(selected)
                    val labels = if (test == RollDiagnostic.E) "E1–E10" else "D1/D2"
                    record(selected, title, listOf("GAP ✓ $original → 90 → $original → 90 · $labels"))
                    if (isAttachedToWindow && device?.address == selected.address) {
                        askRollResult(selected, test, title, before)
                    } else restoreGap(selected)
                }.onFailure { error ->
                    busy(false)
                    val reason = text("Test stopped. Check Zebra and send the report. Do not reprint.",
                        "Prueba detenida. Revisa Zebra y envía el informe. No repitas.",
                        "Test durdu. Yazıcıyı kontrol edin ve raporu gönderin. Tekrar basmayın.")
                    record(selected, title, listOfNotNull(reason, (error as? GapThresholdTrial.Failure)?.details))
                    delivery.text = if (printer.pendingGap(selected) != null) restoreWarning() else reason
                }
            }
            return
        }
        printer.readSettings(selected, RollDiagnostic.readings) { result ->
            val before = result.getOrNull()
            if (!isAttachedToWindow || selected.address != device?.address) {
                busy(false)
                return@readSettings
            }
            if (before == null || before.values.isEmpty()) {
                busy(false)
                val reason = text("No reply. Nothing sent. Reconnect to Zebra.",
                    "Sin respuesta. No se envió nada. Vuelve a conectar Zebra.",
                    "Yanıt yok. Baskı gönderilmedi. Zebra’ya yeniden bağlanın.")
                record(selected, title, listOf(reason))
                delivery.text = reason
                return@readSettings
            }
            delivery.text = text("Sending…", "Enviando…", "Gönderiliyor…")
            printer.runRollDiagnostic(selected, test) { sent ->
                if (sent.isFailure || !isAttachedToWindow || selected.address != device?.address) {
                    busy(false)
                    val reason = text("Check the printer. Print unconfirmed. No retry.",
                        "Revisa la impresora. Impresión sin confirmar. No se reintentó.",
                        "Yazıcıyı kontrol edin. Baskı doğrulanamadı. Tekrar gönderilmedi.")
                    record(selected, title, listOf(reason))
                    delivery.text = reason
                } else {
                    askRollResult(selected, test, title, before)
                }
            }
        }
    }

    private fun askRollResult(selected: PrinterDevice, test: RollDiagnostic, title: String, before: PrinterReadout) {
        val options = if (test == RollDiagnostic.SENSOR_GRAPH) arrayOf(
            text("Graph printed", "Gráfico impreso", "Grafik çıktı"),
            text("No graph", "Sin gráfico", "Grafik çıkmadı")
        ) else arrayOf(
            if (test == RollDiagnostic.E) text("E1–E10 complete and aligned on exactly 10 labels",
                "E1–E10 completas y alineadas en 10 etiquetas exactas", "E1–E10 tam ve hizalı, toplam 10 etiket")
            else text("Two complete, aligned prints", "Dos impresiones alineadas", "İki baskı da tam ve hizalı"),
            text("Split across labels", "Dividida entre etiquetas", "İki etikete bölündü"),
            text("Blank labels", "Etiquetas en blanco", "Boş etiket çıktı"),
            text("Shifted or clipped", "Desplazada o cortada", "Kaymış veya kesilmiş"),
            text("Nothing printed", "No se imprimió nada", "Baskı çıkmadı")
        )
        fun finish(observation: String, aligned: Boolean = false) {
            delivery.text = text("Reading counters…", "Leyendo contadores…", "Sayaçlar okunuyor…")
            printer.readSettings(selected, RollDiagnostic.readings) { result ->
                val after = result.getOrNull() ?: PrinterReadout(emptyList(), RollDiagnostic.readings.first())
                record(selected, title, listOf(observation) + RollDiagnostic.compare(before, after))
                if (test.gapTrial) {
                    val approval = GapThresholdTrial.Approval.assess(selected.address, test, aligned, before, after)
                    if (approval != null && isAttachedToWindow && device?.address == selected.address) {
                        confirmSave(selected, approval)
                    } else {
                        if (test == RollDiagnostic.E) record(selected, title, listOf(text(
                            "E not verified. No save.", "E sin verificar. No se guarda.", "E doğrulanamadı. Kalıcı kayıt yapılmadı.")))
                        restoreGap(selected)
                    }
                    return@readSettings
                }
                busy(false)
                delivery.text = if (after.missing != null || before.missing != null)
                    text("Partial reading. Send the report without reprinting.",
                        "Lectura parcial. Envía el informe sin volver a imprimir.",
                        "Eksik okuma. Yeniden basmadan raporu gönderin.")
                else text("Result recorded. Send the report.", "Resultado guardado. Envía el informe.",
                    "Sonuç kaydedildi. Raporu gönderin.")
            }
        }
        AlertDialog.Builder(context)
            .setTitle(title + "\n" + text("Wait for printing to stop, then select the result.",
                "Espera a que termine y elige el resultado.", "Baskı durunca sonucu seçin."))
            .setItems(options) { _, index -> finish(options[index], index == 0) }
            .setNegativeButton(text("Unsure", "No sé", "Emin değilim")) { _, _ ->
                finish(text("Unsure", "No sé", "Emin değilim"))
            }
            .setCancelable(false)
            .show()
    }

    private fun saveNotice() = text(
        "This can also save other active Zebra settings. Undo restores only the GAP threshold. Check the value after restarting Zebra.",
        "También pueden guardarse otros ajustes activos de Zebra. Deshacer solo restaura el umbral GAP. Verifica el valor al reiniciar Zebra.",
        "Zebra diğer etkin ayarları da kaydedebilir. Geri alma yalnızca GAP eşiğini eski değerine getirir. Yazıcıyı kapatıp açtıktan sonra değeri kontrol edin.")

    private fun confirmSave(selected: PrinterDevice, approval: GapThresholdTrial.Approval) {
        val old = approval.original
        AlertDialog.Builder(context)
            .setTitle(text("Save GAP 90 on Zebra?", "¿Guardar GAP 90 en Zebra?", "GAP 90 kalıcı kaydedilsin mi?"))
            .setMessage(selected.name + " · E1–E10 ✓ (+10)\n\n" + saveNotice())
            .setNegativeButton(text("Restore $old", "Restaurar $old", "$old değerine dön")) { _, _ -> restoreGap(selected) }
            .setPositiveButton(text("Save 90", "Guardar 90", "90’ı kaydet")) { _, _ ->
                if (isAttachedToWindow && device?.address == selected.address) {
                    busy(true)
                    printer.saveGap(selected, approval) { result ->
                        showSaveResult(selected, GapThresholdTrial.TEST, result.exceptionOrNull())
                    }
                } else restoreGap(selected)
            }
            .setCancelable(false)
            .show()
    }

    private fun confirmUndo(selected: PrinterDevice, original: Int) {
        AlertDialog.Builder(context)
            .setTitle(text("Restore and save GAP $original?", "¿Restaurar y guardar GAP $original?",
                "GAP $original geri yüklenip kaydedilsin mi?"))
            .setMessage(selected.name + "\n\n" + saveNotice())
            .setNegativeButton(text("Cancel", "Cancelar", "İptal"), null)
            .setPositiveButton(text("Restore", "Restaurar", "Geri yükle")) { _, _ ->
                if (!isAttachedToWindow || device?.address != selected.address || inProgress) return@setPositiveButton
                busy(true)
                printer.undoGap(selected) { result -> showSaveResult(selected, original, result.exceptionOrNull()) }
            }.show()
    }

    private fun showSaveResult(selected: PrinterDevice, value: Int, error: Throwable?) {
        busy(false)
        val status = when {
            error == null -> text(
                "Save sent. GAP reads $value. Restart Zebra, reconnect and read settings to verify.",
                "Guardado enviado. GAP indica $value. Reinicia Zebra, vuelve a conectar y lee los ajustes para verificar.",
                "Kayıt komutu gönderildi. GAP $value okundu. Yazıcıyı kapatıp açın, bağlanın ve Zebra ayarlarını okuyun.")
            printer.savedGapOriginal(selected) != null -> text(
                "Save unconfirmed. Stop printing. Reconnect and use Undo saved GAP.",
                "Guardado sin confirmar. No imprimas. Reconecta y pulsa Deshacer GAP guardado.",
                "Kayıt doğrulanamadı. Baskı yapmayın. Tekrar bağlanıp “Kalıcı GAP ayarını geri al”a dokunun.")
            else -> restoreWarning()
        }
        record(selected, "GAP · $value", listOfNotNull(status, (error as? GapThresholdTrial.Failure)?.details))
        delivery.text = status
        if (isAttachedToWindow) AlertDialog.Builder(context).setMessage(status).setPositiveButton(android.R.string.ok, null).show()
    }

    private fun restoreWarning() = text(
        "GAP restore unconfirmed. Stop printing. Reconnect and tap Restore GAP threshold.",
        "Restauración sin confirmar. No imprimas. Reconecta y pulsa Restaurar umbral GAP.",
        "GAP geri yüklemesi doğrulanamadı. Baskı yapmayın. Yeniden bağlanıp GAP eşiğini geri yükle’ye dokunun.")

    private fun restoreGap(selected: PrinterDevice) {
        busy(true)
        delivery.text = text("Restoring GAP…", "Restaurando GAP…", "GAP geri yükleniyor…")
        printer.restoreGap(selected) { result ->
            busy(false)
            val status = result.fold({ value -> text(
                "GAP restored and verified ($value). Send the report.",
                "GAP restaurado y verificado ($value). Envía el informe.",
                "GAP geri yüklendi ve doğrulandı ($value). Raporu gönderin.")
            }, { restoreWarning() })
            record(selected, "GAP", listOfNotNull(status, (result.exceptionOrNull() as? GapThresholdTrial.Failure)?.details))
            delivery.text = status
        }
    }

    /** Reads the gap counter, lets the operator act on the printer, then reads it again. */
    private fun measureAround(selected: PrinterDevice, title: String, action: (done: () -> Unit) -> Unit,
        question: String, yes: String, no: String) {
        busy(true)
        printer.readSettings(selected, PrinterDiagnostics.COUNTERS) { before ->
            busy(false)
            if (device?.address != selected.address) return@readSettings
            val counters = before.getOrElse {
                record(selected, title, listOf(text("Could not connect to Zebra.", "No se pudo conectar con Zebra.", "Zebra’ya bağlanılamadı.")))
                return@readSettings
            }
            action {
                if (device?.address != selected.address) return@action
                ask(question, yes, no) { choice ->
                    busy(true)
                    printer.readSettings(selected, PrinterDiagnostics.COUNTERS) { after ->
                        busy(false)
                        record(selected, title, listOf(text("Answer: ", "Respuesta: ", "Yanıt: ") + choice) + after.fold(
                            { PrinterDiagnostics.counterChanges(counters, it) },
                            { listOf(text("Could not read the counters again.", "No se pudieron leer los contadores otra vez.", "Sayaçlar tekrar okunamadı.")) }))
                    }
                }
            }
        }
    }

    private fun feedTest() {
        if (sending) return
        val selected = device ?: return
        measureAround(selected, text("FEED test", "Prueba de FEED", "FEED testi"), { done -> done() },
            text("Leave the cover closed. Press FEED twice, waiting after each press. Does the perforation line stop exactly at the tear teeth?",
                "Mantén la tapa cerrada. Pulsa FEED dos veces y espera después de cada pulsación. ¿La línea perforada queda justo en los dientes de corte?",
                "Kapağı kapalı tutun. Yazıcıdaki FEED düğmesine iki kez basın. Her basıştan sonra kağıdın durmasını bekleyin. Delikli çizgi tam koparma dişlerinde mi duruyor?"),
            text("Yes, at the teeth", "Sí, en los dientes", "Evet, hizalı"), text("No, it is off", "No, queda corrida", "Hayır, kaymış"))
    }

    private fun confirmPrintTest() {
        if (sending || device == null) return
        val selected = device ?: return
        val settings = printer.settingsFor(selected.address)
        val profile = settings.describe(language) + " · ${settings.labelLengthDots} dots"
        AlertDialog.Builder(context)
            .setMessage(text("Send 10 test labels using the saved profile? Do not touch FEED or the cover.\n$profile",
                "¿Enviar 10 etiquetas con el perfil guardado? No toques FEED ni la tapa.\n$profile",
                "Kayıtlı profille 10 test etiketi yazdırılsın mı? FEED’e basmayın ve kapağı açmayın.\n$profile"))
            .setPositiveButton(text("Print", "Imprimir", "Yazdır")) { _, _ -> printTest(selected, settings) }
            .setNegativeButton(text("Cancel", "Cancelar", "İptal"), null)
            .show()
    }

    private fun printTest(selected: PrinterDevice, settings: PrinterSettings) {
        if (device?.address != selected.address || sending) return
        measureAround(selected, text("10 test labels", "10 etiquetas de prueba", "10 test etiketi") + " · " + settings.describe(language) + " · ${settings.labelLengthDots} dots", { done ->
            busy(true)
            printLabels(selected, settings, TEST_LABELS) { result ->
                busy(false)
                result.onFailure { record(selected, text("10 test labels", "10 etiquetas de prueba", "10 test etiketi"),
                    listOf(text("Printing stopped: ", "La impresión se detuvo: ", "Baskı durdu: ") + (it.message ?: it.javaClass.simpleName))) }
                if (result.isSuccess) done()
            }
        }, text("Wait until all labels are out. Were there blank labels between the printed ones?",
                "Espera a que salgan todas. ¿Salieron etiquetas en blanco entre las impresas?",
                "Tüm etiketlerin çıkmasını bekleyin. Basılı etiketlerin arasında boş etiket çıktı mı?"),
            text("Yes, blank labels", "Sí, hubo en blanco", "Evet, boş çıktı"), text("No blank labels", "No, ninguna en blanco", "Hayır, boş yok"))
    }

    private fun printLabels(selected: PrinterDevice, settings: PrinterSettings, remaining: Int, done: (Result<Unit>) -> Unit) {
        if (remaining == 0) return done(Result.success(Unit))
        if (!isAttachedToWindow || device?.address != selected.address) return done(Result.failure(IllegalStateException("Printer screen closed or selection changed")))
        val label = PrinterDiagnostics.rasterLabel(settings, TEST_LABELS - remaining + 1)
        printer.printTo(selected, label, settings) { result ->
            if (result.isFailure) done(result) else printLabels(selected, settings, remaining - 1, done)
        }
    }

    @Suppress("DEPRECATION")
    private fun installedVersion(packageName: String): String? = runCatching {
        context.packageManager.getPackageInfo(packageName, 0).versionName
    }.getOrNull()

    private val unitSymbol get() = if (unit == LabelUnit.INCH) text("inch", "pulg.", "inç") else unit.name.lowercase(Locale.ROOT)

    private fun length(dots: Int) = "${format(unit.fromDots(dots))} $unitSymbol"

    private fun enableTearOff() {
        if (sending) return
        val selected = device ?: return
        sending = true
        updateButtons()
        showPrintModeMessage(text("Applying and verifying TEAR OFF…", "Aplicando y verificando CORTE MANUAL…", "Elle koparma modu uygulanıyor ve doğrulanıyor…"))
        printer.enableTearOff(selected) { result ->
            sending = false
            updateButtons()
            if (device?.address == selected.address) {
                result.onSuccess {
                    showPrintModeMessage(text(
                        "TEAR OFF verified on Zebra. Turn Zebra off and on, then press FEED to check alignment.",
                        "CORTE MANUAL verificado en Zebra. Apaga y enciende Zebra y pulsa FEED para comprobar la alineación.",
                        "Elle koparma modu doğrulandı. Zebra’yı kapatıp açın ve FEED ile hizalamayı kontrol edin."))
                }.onFailure { error ->
                    val explanation = if (error is PrinterPrintModeMismatch) {
                        text("Zebra still reports: ${error.actualMode}. TEAR OFF was not confirmed. Check the printer before trying again.",
                            "Zebra todavía informa: ${error.actualMode}. No se confirmó CORTE MANUAL. Revisa la impresora antes de reintentar.",
                            "Zebra hâlâ ${error.actualMode} modunu bildiriyor. Elle koparma doğrulanamadı. Tekrar denemeden önce yazıcıyı kontrol edin.")
                    } else text(
                        "Could not verify TEAR OFF on Zebra. Check the printer and reconnect before trying again; its mode may have changed.",
                        "No se pudo verificar CORTE MANUAL en Zebra. Revisa la impresora y vuelve a conectar antes de reintentar; el modo puede haber cambiado.",
                        "Elle koparma modu doğrulanamadı. Mod değişmiş olabilir. Yazıcıyı kontrol edip yeniden bağlanın.")
                    showPrintModeMessage(explanation, true)
                }
            }
        }
    }

    private fun showPrintModeMessage(value: String, error: Boolean = false) {
        printModeMessage.text = value
        printModeMessage.setTextColor(if (error) Color.rgb(185, 28, 28) else Color.rgb(21, 128, 61))
    }

    private fun updateButtons() {
        val pending = device?.let(printer::pendingGap)
        val undo = device?.let(printer::savedGapOriginal)
        val enabled = device != null && !inProgress && pending == null
        restoreButton.visibility = if ((pending != null || undo != null) && !inProgress) View.VISIBLE else View.GONE
        if (undo != null) restoreButton.text = text("Undo saved GAP ($undo)", "Deshacer GAP guardado ($undo)",
            "Kalıcı GAP ayarını geri al ($undo)")
        else if (pending != null) restoreButton.text = text("Restore GAP threshold ($pending)", "Restaurar umbral GAP ($pending)",
            "GAP eşiğini geri yükle ($pending)")
        sendReportButton.isEnabled = rollTest && !inProgress && log.text().isNotBlank()
        clearButton.isEnabled = !inProgress && log.text().isNotEmpty()
        noteButton.isEnabled = !rollTest || !inProgress
        applyButton.isEnabled = enabled
        testButton.isEnabled = enabled
        calibrateButton.isEnabled = enabled
        tearOffButton.isEnabled = enabled
        readButton.isEnabled = device != null && !inProgress
        listOf(feedTestButton, printTestButton).forEach { it.isEnabled = enabled }
        rollButtons.forEach { it.isEnabled = enabled }
        gapButtons.forEach { it.isEnabled = enabled && undo == null }
        answerYes.isEnabled = !sending
        answerNo.isEnabled = !sending
        mediaChoice.isEnabled = !sending
    }
    private fun showMessage(value: String, error: Boolean = false) { message.text = value; message.setTextColor(if (error) Color.rgb(185,28,28) else Color.rgb(21,128,61)) }
    private fun format(value: Double) = String.format(Locale.US, "%.3f", value).trimEnd('0').trimEnd('.')
    private fun number(integer: Boolean = false, signed: Boolean = false) = EditText(context).apply {
        inputType = InputType.TYPE_CLASS_NUMBER or (if (integer) 0 else InputType.TYPE_NUMBER_FLAG_DECIMAL) or (if (signed) InputType.TYPE_NUMBER_FLAG_SIGNED else 0)
        textSize = 16f
        setSingleLine(true)
    }
    private fun spinner(options: List<String>) = Spinner(context).apply { adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, options) }
    private fun addField(title: String, field: View) {
        addView(TextView(context).apply { text = title; textSize = 13f; setPadding(0, dp(12), 0, dp(3)) })
        addView(field, LayoutParams(-1, dp(50)))
    }

    private companion object {
        const val MAIN_PACKAGE = "com.fmna.zebraqln420"
        const val TEST_LABELS = 10
    }
}
