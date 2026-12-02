package com.fmna.zebraqln420

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Native W intake form. Photo selection and submission remain owned by the activity. */
class WarehouseIntakeDialog(
    private val activity: Activity,
    private val words: (String, String) -> String,
    photoView: (String, String) -> View,
    private val onSubmit: (WarehouseIntakeInput) -> Unit
) : Dialog(activity) {
    private val fields = linkedMapOf<String, EditText>()
    private val photos = linkedMapOf<String, View>()
    private val enabledBeforeBusy = linkedMapOf<View, Boolean>()
    private val card = column()
    private val content = column()
    private val scroll = ScrollView(activity)
    private val errorText = TextView(activity)
    private val submitButton = LoadingButton(activity).apply {
        text = words("Submit", "Enviar")
        textSize = 14f
        isAllCaps = false
        minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
        setPadding(dp(10), 0, dp(10), 0)
        setTextColor(Color.WHITE)
        background = rounded(INDIGO, INDIGO, 9)
        backgroundTintList = null
    }
    private val convertButton = button("lbs→kg")
    private var submitting = false
    val busy: Boolean get() = submitting

    init {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setCanceledOnTouchOutside(false)
        card.background = rounded(Color.WHITE, BORDER, 20)
        card.clipToOutline = true
        card.isFocusableInTouchMode = true

        val header = LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(12), dp(10), dp(12))
        }
        header.addView(TextView(activity).apply {
            text = words("Add Warehouse Package", "Agregar paquete al almacén")
            textSize = 20f
            setTextColor(TEXT)
            setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(button("×").apply {
            textSize = 26f
            background = ColorDrawable(Color.TRANSPARENT)
            contentDescription = words("Close", "Cerrar")
            setOnClickListener { if (!busy) dismiss() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        card.addView(header, matchWrap())
        card.addView(divider(), matchWrap(dp(1)))

        content.setPadding(dp(18), dp(16), dp(18), dp(18))
        content.addView(TextView(activity).apply {
            text = words("SHIPMENT INFO", "INFORMACIÓN DEL ENVÍO")
            textSize = 11f
            letterSpacing = .08f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(MUTED)
        }, matchWrap().apply { bottomMargin = dp(14) })
        content.addView(field("inboundTracking", words("Inbound Tracking", "Rastreo de entrada")), fieldParams())

        val weightGroup = field("weight", words("Weight (kg)", "Peso (kg)"), decimal = true)
        val weightInput = fields.getValue("weight")
        weightGroup.removeView(weightInput)
        val weightRow = LinearLayout(activity).apply { gravity = Gravity.CENTER_VERTICAL }
        weightRow.addView(weightInput, LinearLayout.LayoutParams(0, dp(48), 1f))
        weightRow.addView(convertButton, LinearLayout.LayoutParams(dp(100), dp(48)).apply { leftMargin = dp(8) })
        weightGroup.addView(weightRow, matchWrap())
        weightGroup.addView(TextView(activity).apply {
            text = words("Enter pounds, then tap lbs→kg to convert.", "Ingresa libras y pulsa lbs→kg para convertir.")
            textSize = 12f
            setTextColor(MUTED)
            setPadding(0, dp(5), 0, 0)
        }, matchWrap())
        content.addView(weightGroup, fieldParams())
        convertButton.isEnabled = false
        convertButton.setOnClickListener {
            if (!busy) {
                try {
                    snapshot().weightInKilograms()?.let { converted ->
                        weightInput.setText(converted)
                        weightInput.setSelection(converted.length)
                    }
                } catch (_: WarehouseIntakeValidationException) {
                    showValidation("weight", words("Enter a valid weight.", "Ingresa un peso válido."))
                }
            }
        }
        weightInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                convertButton.isEnabled = !busy && !s.isNullOrBlank()
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        content.addView(field("cargoStock", "CargoStock", integer = true), fieldParams())
        val dimensionRow = LinearLayout(activity)
        listOf(
            "length" to words("Length (cm)", "Largo (cm)"),
            "width" to words("Width (cm)", "Ancho (cm)"),
            "height" to words("Height (cm)", "Alto (cm)")
        ).forEachIndexed { index, (key, title) ->
            dimensionRow.addView(field(key, title, decimal = true),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (index > 0) leftMargin = dp(8)
                })
        }
        content.addView(dimensionRow, fieldParams())
        content.addView(field("condition", words("Condition", "Condición")), fieldParams())
        content.addView(field("brand", words("Brand", "Marca")), fieldParams())
        content.addView(field("warehouseLocation", words("Warehouse Location", "Ubicación en almacén")), fieldParams())
        fields.getValue("warehouseLocation").hint = words("e.g. 2A, 2B", "p. ej. 2A, 2B")
        content.addView(field("message", words("Message", "Mensaje"), multiline = true), fieldParams())

        WarehouseIntakeInput.PHOTO_KEYS.forEachIndexed { index, key ->
            val title = words("Image ${index + 1} *", "Imagen ${index + 1} *")
            content.addView(TextView(activity).apply {
                text = title
                textSize = 12f
                setTextColor(TEXT)
                setTypeface(typeface, Typeface.BOLD)
            }, matchWrap().apply { topMargin = dp(10) })
            val photo = photoView(title, key)
            photos[key] = photo
            content.addView(photo, matchWrap().apply { topMargin = dp(5) })
        }
        errorText.apply {
            textSize = 13f
            setTextColor(Color.rgb(185, 28, 28))
            visibility = View.GONE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            setPadding(0, dp(12), 0, 0)
        }
        content.addView(errorText, matchWrap())
        scroll.apply {
            isFillViewport = true
            clipToPadding = false
            addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        card.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        card.addView(divider(), matchWrap(dp(1)))

        val footer = LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }
        footer.addView(button(words("Cancel", "Cancelar")).apply {
            setOnClickListener { if (!busy) dismiss() }
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        footer.addView(submitButton, LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(12) })
        submitButton.setOnClickListener {
            if (!busy) {
                clearValidation()
                onSubmit(snapshot())
            }
        }
        card.addView(footer, matchWrap())
        setContentView(card)
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = .55f }
        }
    }

    override fun onStart() {
        super.onStart()
        val metrics = activity.resources.displayMetrics
        window?.setLayout((metrics.widthPixels * .94f).toInt(), (metrics.heightPixels * .90f).toInt())
    }

    fun saveState(): Bundle = Bundle().apply {
        fields.forEach { (key, input) -> putString(key, input.text.toString()) }
        putInt("scrollY", scroll.scrollY)
    }

    fun restoreState(state: Bundle) {
        fields.forEach { (key, input) ->
            if (state.containsKey(key)) input.setText(state.getString(key).orEmpty())
        }
        scroll.post { scroll.scrollTo(0, state.getInt("scrollY", 0)) }
    }

    fun setBusy(value: Boolean) {
        if (busy == value) return
        submitting = value
        setCancelable(!value)
        if (value) {
            fun disable(view: View) {
                enabledBeforeBusy[view] = view.isEnabled
                view.isEnabled = false
                if (view is ViewGroup) for (index in 0 until view.childCount) disable(view.getChildAt(index))
            }
            disable(card)
        } else {
            enabledBeforeBusy.forEach { (view, enabled) -> view.isEnabled = enabled }
            enabledBeforeBusy.clear()
            convertButton.isEnabled = fields.getValue("weight").text.isNotBlank()
        }
        submitButton.setLoading(value, if (value) words("Submitting…", "Enviando…") else words("Submit", "Enviar"))
    }

    fun showValidation(field: String, message: String) {
        clearValidation()
        errorText.text = message
        errorText.visibility = View.VISIBLE
        val input = fields[field]
        if (input != null) {
            input.error = message
            input.requestFocus()
            input.post { input.requestRectangleOnScreen(android.graphics.Rect(0, 0, input.width, input.height), false) }
        } else {
            val target = photos[field] ?: errorText
            target.post { target.requestRectangleOnScreen(android.graphics.Rect(0, 0, target.width, target.height), false) }
        }
    }

    private fun snapshot() = WarehouseIntakeInput(
        inboundTracking = value("inboundTracking"), weight = value("weight"),
        height = value("height"), length = value("length"), width = value("width"),
        cargoStock = value("cargoStock"), condition = value("condition"), brand = value("brand"),
        warehouseLocation = value("warehouseLocation"), message = value("message")
    )

    private fun value(key: String) = fields.getValue(key).text.toString()

    private fun clearValidation() {
        fields.values.forEach { it.error = null }
        errorText.text = ""
        errorText.visibility = View.GONE
    }

    private fun field(key: String, title: String, decimal: Boolean = false, integer: Boolean = false, multiline: Boolean = false): LinearLayout {
        val group = column()
        group.addView(TextView(activity).apply {
            text = "$title\n${words("(Optional)", "(Opcional)")}"
            textSize = 12f
            setTextColor(TEXT)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, 0, dp(5))
        }, matchWrap())
        val input = EditText(activity).apply {
            id = View.generateViewId()
            contentDescription = "$title ${words("(Optional)", "(Opcional)")}"
            inputType = when {
                decimal -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
                integer -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
                multiline -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                else -> InputType.TYPE_CLASS_TEXT
            }
            setSingleLine(!multiline)
            if (multiline) gravity = Gravity.TOP or Gravity.START
            textSize = 15f
            setTextColor(TEXT)
            setHintTextColor(MUTED)
            background = rounded(Color.WHITE, BORDER, 9)
            setPadding(dp(11), if (multiline) dp(10) else 0, dp(11), if (multiline) dp(10) else 0)
            isSaveEnabled = false // Explicit field keys preserve values independently of generated view IDs.
        }
        fields[key] = input
        group.addView(input, matchWrap(dp(if (multiline) 88 else 48)))
        return group
    }

    private fun button(title: String, primary: Boolean = false) = Button(activity).apply {
        text = title
        textSize = 14f
        isAllCaps = false
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        setPadding(dp(10), 0, dp(10), 0)
        setTextColor(if (primary) Color.WHITE else INDIGO)
        background = rounded(if (primary) INDIGO else Color.WHITE, if (primary) INDIGO else BORDER, 9)
        backgroundTintList = null
    }

    private fun column() = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private fun divider() = View(activity).apply { setBackgroundColor(BORDER) }
    private fun matchWrap(height: Int = ViewGroup.LayoutParams.WRAP_CONTENT) = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height)
    private fun fieldParams() = matchWrap().apply { bottomMargin = dp(14) }
    private fun dp(value: Int) = (value * activity.resources.displayMetrics.density).toInt()
    private fun rounded(fill: Int, stroke: Int, radius: Int) = GradientDrawable().apply {
        setColor(fill)
        setStroke(dp(1), stroke)
        cornerRadius = dp(radius).toFloat()
    }

    private companion object {
        val INDIGO = Color.rgb(79, 70, 229)
        val TEXT = Color.rgb(24, 24, 27)
        val MUTED = Color.rgb(100, 116, 139)
        val BORDER = Color.rgb(226, 232, 240)
    }
}
