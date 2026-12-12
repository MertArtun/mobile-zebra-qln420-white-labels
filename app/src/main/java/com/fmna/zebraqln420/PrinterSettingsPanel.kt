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

/** Edits a paired printer's profile and sends it over the same serialized Bluetooth connection. */
@SuppressLint("ViewConstructor") // Created programmatically with the active Bluetooth manager.
internal class PrinterSettingsPanel(
    context: Context,
    private val spanish: Boolean,
    private val printer: BluetoothPrinterManager
) : LinearLayout(context) {
    private fun text(en: String, es: String) = if (spanish) es else en
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private val unitOptions = listOf(LabelUnit.INCH, LabelUnit.MM, LabelUnit.CM)
    private val displayPreferences = context.getSharedPreferences("fmna_printer_display", Context.MODE_PRIVATE)
    private var unit = runCatching { LabelUnit.valueOf(displayPreferences.getString("unit", "INCH")!!) }.getOrDefault(LabelUnit.INCH)
    private var binding = false
    private var sending = false
    val inProgress get() = sending || pendingAnswer != null
    private var device: PrinterDevice? = null
    private val target = TextView(context)
    private val units = spinner(listOf("inch", "mm", "cm"))
    private val widthInput = number()
    private val heightInput = number()
    private val darkness = number(integer = true)
    private val orientationChoice = spinner(listOf(text("Normal", "Normal"), text("Rotated 180°", "Girar 180°")))
    private val mediaChoice = spinner(listOf(
        text("Use printer setting", "Usar ajuste de impresora"),
        text("Gap / web sensing", "Separación entre etiquetas"),
        text("Black mark sensing", "Marca negra"),
        text("Continuous", "Continuo")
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

    init {
        orientation = VERTICAL
        setPadding(0, dp(22), 0, dp(18))
        addView(TextView(context).apply {
            text = text("Label & print settings", "Ajustes de etiqueta e impresión")
            textSize = 19f
            setTextColor(Color.rgb(24, 24, 27))
            setTypeface(typeface, Typeface.BOLD)
        })
        target.textSize = 12f
        target.setPadding(0, dp(6), 0, dp(10))
        addView(target)
        addDiagnostics()
        addField(text("Units (dimensions and offsets)", "Unidades (medidas y desplazamientos)"), units)
        addField(text("Label width", "Ancho de etiqueta"), widthInput)
        addField(text("Label height", "Alto de etiqueta"), heightInput)
        addView(Button(context).apply {
            text = text("4 × 6 inch preset", "Medida 4 × 6 pulgadas")
            isAllCaps = false
            setOnClickListener {
                widthInput.setText(format(unit.fromDots(812)))
                heightInput.setText(format(unit.fromDots(1218)))
            }
        }, LayoutParams(-1, dp(48)))
        addField(text("Orientation", "Orientación"), orientationChoice)
        addField(text("Darkness (0–30)", "Intensidad (0–30)"), darkness)
        darkness.hint = text("Blank: keep printer setting", "Vacío: mantener ajuste de impresora")
        addField(text("Media type", "Tipo de papel"), mediaChoice)
        addView(TextView(context).apply {
            text = text("Print mode", "Modo de impresión")
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(18), 0, dp(4))
        })
        addView(TextView(context).apply {
            text = text("Switch from CUTTER to manual tear-off, then check alignment with FEED.",
                "Cambia de CORTADOR a corte manual y comprueba la alineación con FEED.")
            textSize = 13f
        })
        tearOffButton.text = text("Activate TEAR OFF", "Activar CORTE MANUAL")
        tearOffButton.isAllCaps = false
        tearOffButton.setOnClickListener { enableTearOff() }
        addView(tearOffButton, LayoutParams(-1, dp(52)))
        printModeMessage.textSize = 13f
        printModeMessage.setPadding(0, dp(4), 0, dp(4))
        addView(printModeMessage)
        addField(text("Vertical shift (+ down / − up)", "Desplazamiento vertical (+ abajo / − arriba)"), top)
        addField(text("Horizontal shift (+ left / − right)", "Desplazamiento horizontal (+ izquierda / − derecha)"), shift)
        addField(text("Tear-off position", "Posición de corte manual"), tear)
        tear.hint = text("Blank: keep printer setting", "Vacío: mantener ajuste de impresora")
        addView(TextView(context).apply {
            text = text("QLn420 · 203 dpi. Width: 1–4.09 in; height: 1–12 in. Offsets: ±15 mm.",
                "QLn420 · 203 ppp. Ancho: 1–4,09 pulg.; alto: 1–12 pulg. Desplazamientos: ±15 mm.")
            textSize = 12f
            setPadding(0, dp(8), 0, dp(6))
        })
        message.textSize = 13f
        message.setPadding(0, dp(6), 0, dp(6))
        addView(message)
        applyButton.text = text("Apply to Zebra", "Aplicar a Zebra")
        applyButton.isAllCaps = false
        applyButton.setOnClickListener { applySettings(printTest = false) }
        addView(applyButton, LayoutParams(-1, dp(52)))
        testButton.text = text("Apply & print test", "Aplicar e imprimir prueba")
        testButton.isAllCaps = false
        testButton.setOnClickListener { applySettings(printTest = true) }
        addView(testButton, LayoutParams(-1, dp(50)))
        calibrateButton.text = text("Calibrate labels", "Calibrar etiquetas")
        calibrateButton.isAllCaps = false
        calibrateButton.setOnClickListener { calibrateLabels() }
        addView(calibrateButton, LayoutParams(-1, dp(50)))
        addView(TextView(context).apply {
            text = text(
                "Uses the selected media type (gap or black mark). Feeds a few blank labels, shows the measured length and saves it only if it fits the label size. Use once after changing the roll type.",
                "Usa el tipo de papel seleccionado (separación o marca negra). Avanza unas etiquetas en blanco, muestra el largo medido y lo guarda solo si coincide con la medida. Úsalo una vez al cambiar el tipo de rollo.")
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
                    .onFailure { units.setSelection(unitOptions.indexOf(unit)); showMessage(text("Enter valid numbers before changing units.", "Introduce números válidos antes de cambiar unidades."), true) }
                binding = false
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    fun bind(nextDevice: PrinterDevice?) {
        device = nextDevice
        binding = true
        val settings = printer.settingsFor(nextDevice?.address)
        target.text = nextDevice?.let { "${it.name} • ${it.address}" }
            ?: text("Select a paired Zebra above.", "Selecciona una Zebra vinculada arriba.")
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
                "Revisa las medidas, intensidad (0–30) y desplazamientos (±15 mm)."), true)
            return
        }
        sending = true
        updateButtons()
        showMessage(text("Applying settings and checking label length…", "Aplicando ajustes y comprobando el largo…"))
        printer.configure(selected, requested) { result ->
            val settings = if (result.isSuccess) printer.settingsFor(selected.address) else requested
            record(selected, text("Apply to Zebra", "Aplicar a Zebra") + " · " + settings.describe(spanish), listOf(result.fold(
                { "ok, length ${settings.labelLengthDots} dots verified and saved" },
                { error -> if (error is PrinterLabelLengthMismatch) "Zebra reports ${error.actualDots} dots; NOT saved" else "failed: ${error.message ?: error.javaClass.simpleName}" })))
            result.onFailure { error ->
                sending = false; updateButtons()
                if (device?.address == selected.address) {
                    val explanation = if (error is PrinterLabelLengthMismatch) {
                        val actual = format(unit.fromDots(error.actualDots))
                        val expected = format(unit.fromDots(error.expectedDots))
                        val symbol = unit.name.lowercase(Locale.ROOT)
                        text("Zebra reports a label length of $actual $symbol; expected $expected $symbol. No test label was sent.",
                            "Zebra informa un largo de $actual $symbol; se esperaba $expected $symbol. No se envió una etiqueta de prueba.")
                    } else text(
                        "Could not verify the label length on Zebra. Check the connection and reconnect before trying again. No test label was sent.",
                        "No se pudo verificar el largo en Zebra. Revisa la conexión y vuelve a conectar antes de intentarlo. No se envió una etiqueta de prueba.")
                    showMessage(explanation, true)
                }
            }.onSuccess {
                if (printTest) {
                    printer.printTo(selected, ZplLabelBuilder.qrLabel("0000", settings = settings), settings) { printed ->
                        sending = false; updateButtons()
                        if (device?.address == selected.address) showMessage(
                            if (printed.isSuccess) text("Settings and test label sent to Zebra.", "Ajustes y etiqueta de prueba enviados a Zebra.")
                            else text("Settings sent; test failed. Check Zebra before retrying.", "Ajustes enviados; falló la prueba. Revisa Zebra antes de reintentar."), printed.isFailure)
                    }
                } else {
                    sending = false; updateButtons()
                    if (device?.address == selected.address) {
                        val length = "${format(unit.fromDots(settings.labelLengthDots))} ${unit.name.lowercase(Locale.ROOT)}"
                        showMessage(text("Label length verified on Zebra: $length. Press FEED to check alignment.",
                            "Largo verificado en Zebra: $length. Pulsa FEED para comprobar la alineación."))
                    }
                }
            }
        }
    }

    private fun calibrateLabels() {
        if (sending) return
        val selected = device ?: return
        val settings = runCatching(::readSettings).getOrElse {
            showMessage(text("Check dimensions and offsets.", "Revisa las medidas y desplazamientos."), true)
            return
        }
        val media = settings.media
        if (media != MediaTracking.GAP && media != MediaTracking.MARK) {
            showMessage(text("Select \"Gap / web sensing\" or \"Black mark sensing\" as media type first.",
                "Primero elige \"Separación entre etiquetas\" o \"Marca negra\" en Tipo de papel."), true)
            return
        }
        sending = true
        updateButtons()
        showMessage(text("Calibrating… Zebra feeds a few labels. Wait for the result.",
            "Calibrando… Zebra avanza unas etiquetas. Espera el resultado."))
        printer.calibrate(selected, settings) { result ->
            sending = false
            updateButtons()
            if (device?.address != selected.address) return@calibrate
            record(selected, text("Calibrate", "Calibrar") + " · " + media.name, result.fold(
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
                    "Zebra midió $now (antes: $before). Se envió la orden de guardar. Reinicia Zebra, conecta y comprueba con FEED."))
            }.onFailure { error ->
                showMessage(when (error) {
                    is PrinterCalibrationUnconfirmed -> text(
                        "Length unchanged at ${length(error.measuredDots)}. Calibration unconfirmed. Not saved. Restart Zebra and check FEED.",
                        "Largo sin cambio: ${length(error.measuredDots)}. Calibración sin confirmar. No se guardó. Reinicia Zebra y comprueba FEED.")
                    is PrinterCalibrationRejected -> text(
                        "Measured ${length(error.measuredDots)} for artwork ${length(error.expectedDots)}. Not saved. Restart Zebra, then check dimensions.",
                        "Medida de ${length(error.measuredDots)} para un diseño de ${length(error.expectedDots)}. No se guardó. Reinicia Zebra y revisa las medidas.")
                    else -> text(
                    "Calibration could not be confirmed. Check Zebra and the connection before trying again.",
                    "No se pudo confirmar la calibración. Revisa Zebra y la conexión antes de volver a intentarlo.")
                }, true)
            }
        }
    }

    private fun addDiagnostics() {
        addView(TextView(context).apply {
            text = text("Diagnostics", "Diagnóstico")
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(2))
        })
        addView(TextView(context).apply {
            text = text("Each step is added to the record below. At the end tap \"Copy all\" and send it in a message.",
                "Cada paso se agrega al registro de abajo. Al final pulsa \"Copiar todo\" y envíalo en un mensaje.")
            textSize = 12f
            setPadding(0, 0, 0, dp(6))
        })
        fun button(view: Button, en: String, es: String, action: () -> Unit) {
            view.text = text(en, es)
            view.isAllCaps = false
            view.setOnClickListener { action() }
            addView(view, LayoutParams(-1, dp(48)))
        }
        button(readButton, "1. Read Zebra settings", "1. Leer ajustes de Zebra") { readPrinterSettings() }
        button(feedTestButton, "2. FEED test", "2. Prueba de FEED") { feedTest() }
        button(printTestButton, "3. Print 10 test labels", "3. Imprimir 10 etiquetas de prueba") { confirmPrintTest() }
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
        noteInput.hint = text("Note: ruler measurements, roll code, what you saw…", "Nota: medidas con regla, código del rollo, lo que viste…")
        noteInput.textSize = 14f
        addView(noteInput, LayoutParams(-1, LayoutParams.WRAP_CONTENT))
        button(noteButton, "Add note", "Agregar nota") {
            val note = noteInput.text.toString().trim()
            if (note.isNotEmpty()) { record(device, text("Note", "Nota"), listOf(note)); noteInput.setText("") }
        }
        logView.textSize = 11f
        logView.typeface = Typeface.MONOSPACE
        logView.setTextIsSelectable(true)
        logView.setPadding(dp(8), dp(8), dp(8), dp(8))
        logView.setBackgroundColor(Color.rgb(244, 244, 245))
        addView(logView, LayoutParams(-1, LayoutParams.WRAP_CONTENT))
        val actions = LinearLayout(context).apply { orientation = HORIZONTAL }
        for ((view, label) in listOf(copyButton to text("Copy all", "Copiar todo"),
            shareButton to text("Share", "Compartir"), clearButton to text("Clear", "Borrar"))) {
            view.text = label
            view.isAllCaps = false
            actions.addView(view, LayoutParams(0, dp(48), 1f))
        }
        copyButton.setOnClickListener {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Zebra", log.text()))
            Toast.makeText(context, text("Copied. Paste it into the message.", "Copiado. Pégalo en el mensaje."), Toast.LENGTH_SHORT).show()
        }
        shareButton.setOnClickListener {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, log.text())
            context.startActivity(Intent.createChooser(send, text("Share", "Compartir")))
        }
        clearButton.setOnClickListener {
            AlertDialog.Builder(context)
                .setMessage(text("Delete the whole record?", "¿Borrar todo el registro?"))
                .setPositiveButton(text("Delete", "Borrar")) { _, _ -> log.clear(); refreshLog() }
                .setNegativeButton(text("Cancel", "Cancelar"), null)
                .show()
        }
        addView(actions)
        refreshLog()
    }

    private fun record(printerDevice: PrinterDevice?, title: String, lines: List<String>) {
        if (log.text().isEmpty()) {
            log.append("FMNA Zebra " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()), listOf(
                "Phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}",
                "This app: ${context.packageName} ${installedVersion(context.packageName) ?: "?"}",
                "FMNA+ Warehouse: ${installedVersion(MAIN_PACKAGE) ?: "not found"}"))
        }
        val time = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val printerName = printerDevice?.let { " · ${it.name} (…${it.address.takeLast(5)})" }.orEmpty()
        log.append("$time$printerName · $title", lines)
        refreshLog()
    }

    private fun refreshLog() {
        val current = log.text()
        logView.text = current.ifEmpty { text("(empty record)", "(registro vacío)") }
        listOf(copyButton, shareButton, clearButton).forEach { it.isEnabled = current.isNotEmpty() }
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
        updateButtons()
    }

    private fun readPrinterSettings() {
        if (sending) return
        val selected = device ?: return
        busy(true)
        printer.readSettings(selected) { result ->
            busy(false)
            if (device?.address != selected.address) return@readSettings
            val settings = printer.settingsFor(selected.address)
            val profile = text("Phone profile: ", "Perfil del teléfono: ") + settings.describe(spanish) +
                " · ${settings.labelLengthDots} dots"
            record(selected, text("Zebra settings", "Ajustes de Zebra"), listOf(profile) + result.fold(
                { reply -> reply.values.map { (name, value) -> "$name: $value" } + listOfNotNull(reply.missing?.let { "no reply: $it" }) },
                { listOf(text("Could not connect to Zebra.", "No se pudo conectar con Zebra.")) }))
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
                record(selected, title, listOf(text("Could not connect to Zebra.", "No se pudo conectar con Zebra.")))
                return@readSettings
            }
            action {
                if (device?.address != selected.address) return@action
                ask(question, yes, no) { choice ->
                    busy(true)
                    printer.readSettings(selected, PrinterDiagnostics.COUNTERS) { after ->
                        busy(false)
                        record(selected, title, listOf(text("Answer: ", "Respuesta: ") + choice) + after.fold(
                            { PrinterDiagnostics.counterChanges(counters, it) },
                            { listOf(text("Could not read the counters again.", "No se pudieron leer los contadores otra vez.")) }))
                    }
                }
            }
        }
    }

    private fun feedTest() {
        if (sending) return
        val selected = device ?: return
        measureAround(selected, text("FEED test", "Prueba de FEED"), { done -> done() },
            text("Leave the cover closed. Press FEED twice, waiting after each press. Does the perforation line stop exactly at the tear teeth?",
                "Mantén la tapa cerrada. Pulsa FEED dos veces y espera después de cada pulsación. ¿La línea perforada queda justo en los dientes de corte?"),
            text("Yes, at the teeth", "Sí, en los dientes"), text("No, it is off", "No, queda corrida"))
    }

    private fun confirmPrintTest() {
        if (sending || device == null) return
        val selected = device ?: return
        val settings = printer.settingsFor(selected.address)
        val profile = settings.describe(spanish) + " · ${settings.labelLengthDots} dots"
        AlertDialog.Builder(context)
            .setMessage(text("Send 10 test labels using the saved profile? Do not touch FEED or the cover.\n$profile",
                "¿Enviar 10 etiquetas con el perfil guardado? No toques FEED ni la tapa.\n$profile"))
            .setPositiveButton(text("Print", "Imprimir")) { _, _ -> printTest(selected, settings) }
            .setNegativeButton(text("Cancel", "Cancelar"), null)
            .show()
    }

    private fun printTest(selected: PrinterDevice, settings: PrinterSettings) {
        if (device?.address != selected.address || sending) return
        measureAround(selected, text("10 test labels", "10 etiquetas de prueba") + " · " + settings.describe(spanish) + " · ${settings.labelLengthDots} dots", { done ->
            busy(true)
            printLabels(selected, settings, TEST_LABELS) { result ->
                busy(false)
                result.onFailure { record(selected, text("10 test labels", "10 etiquetas de prueba"),
                    listOf(text("Printing stopped: ", "La impresión se detuvo: ") + (it.message ?: it.javaClass.simpleName))) }
                if (result.isSuccess) done()
            }
        }, text("Wait until all labels are out. Were there blank labels between the printed ones?",
                "Espera a que salgan todas. ¿Salieron etiquetas en blanco entre las impresas?"),
            text("Yes, blank labels", "Sí, hubo en blanco"), text("No blank labels", "No, ninguna en blanco"))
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

    private fun length(dots: Int) = "${format(unit.fromDots(dots))} ${unit.name.lowercase(Locale.ROOT)}"

    private fun enableTearOff() {
        if (sending) return
        val selected = device ?: return
        sending = true
        updateButtons()
        showPrintModeMessage(text("Applying and verifying TEAR OFF…", "Aplicando y verificando CORTE MANUAL…"))
        printer.enableTearOff(selected) { result ->
            sending = false
            updateButtons()
            if (device?.address == selected.address) {
                result.onSuccess {
                    showPrintModeMessage(text(
                        "TEAR OFF verified on Zebra. Turn Zebra off and on, then press FEED to check alignment.",
                        "CORTE MANUAL verificado en Zebra. Apaga y enciende Zebra y pulsa FEED para comprobar la alineación."))
                }.onFailure { error ->
                    val explanation = if (error is PrinterPrintModeMismatch) {
                        text("Zebra still reports: ${error.actualMode}. TEAR OFF was not confirmed. Check the printer before trying again.",
                            "Zebra todavía informa: ${error.actualMode}. No se confirmó CORTE MANUAL. Revisa la impresora antes de reintentar.")
                    } else text(
                        "Could not verify TEAR OFF on Zebra. Check the printer and reconnect before trying again; its mode may have changed.",
                        "No se pudo verificar CORTE MANUAL en Zebra. Revisa la impresora y vuelve a conectar antes de reintentar; el modo puede haber cambiado.")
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
        val enabled = device != null && !sending && pendingAnswer == null
        applyButton.isEnabled = enabled
        testButton.isEnabled = enabled
        calibrateButton.isEnabled = enabled
        tearOffButton.isEnabled = enabled
        listOf(readButton, feedTestButton, printTestButton).forEach { it.isEnabled = enabled }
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
