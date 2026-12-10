package com.fmna.zebraqln420

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputType
import android.view.View
import android.widget.*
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
                "For labels with gaps. Selects gap sensing and feeds a few blank labels. Use after changing label size or to correct feeding.",
                "Para etiquetas con separación. Activa el sensor de separación y avanza unas etiquetas en blanco. Úsalo al cambiar el tamaño o corregir el avance.")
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
        val settings = runCatching(::readSettings).getOrElse {
            showMessage(text("Check dimensions, darkness (0–30), and offsets (±15 mm).",
                "Revisa las medidas, intensidad (0–30) y desplazamientos (±15 mm)."), true)
            return
        }
        sending = true
        updateButtons()
        showMessage(text("Applying settings and checking label length…", "Aplicando ajustes y comprobando el largo…"))
        printer.configure(selected, settings) { result ->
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
                        val length = "${format(unit.fromDots(settings.heightDots))} ${unit.name.lowercase(Locale.ROOT)}"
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
        sending = true
        updateButtons()
        showMessage(text("Sending calibration…", "Enviando calibración…"))
        printer.calibrateGapLabels(selected) { result ->
            sending = false
            updateButtons()
            if (device?.address == selected.address) {
                if (result.isSuccess) {
                    mediaChoice.setSelection(MediaTracking.entries.indexOf(MediaTracking.GAP))
                    showMessage(text(
                        "Calibration command sent. Wait until feeding stops, then turn Zebra off and on. Press FEED: one label should advance. Check the label dimensions before printing a test.",
                        "Comando de calibración enviado. Espera a que termine el avance y apaga y enciende Zebra. Pulsa FEED: debe avanzar una etiqueta. Revisa las medidas antes de imprimir una prueba."))
                } else {
                    showMessage(text(
                        "Calibration could not be confirmed. Check Zebra and the connection before trying again.",
                        "No se pudo confirmar la calibración. Revisa Zebra y la conexión antes de volver a intentarlo."), true)
                }
            }
        }
    }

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
        val enabled = device != null && !sending
        applyButton.isEnabled = enabled
        testButton.isEnabled = enabled
        calibrateButton.isEnabled = enabled
        tearOffButton.isEnabled = enabled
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
}
