package com.fmna.zebraqln420

import kotlin.math.roundToInt

internal enum class PrintOrientation { NORMAL, INVERTED }

internal enum class MediaTracking { PRINTER_DEFAULT, GAP, MARK, CONTINUOUS }

internal enum class LabelUnit(private val inchesPerUnit: Double) {
    INCH(1.0),
    MM(1.0 / 25.4),
    CM(1.0 / 2.54);

    fun toDots(value: Double): Int {
        require(value.isFinite()) { "Label measurement must be finite" }
        val dots = value * inchesPerUnit * PrinterSettings.DPI
        require(dots.isFinite() && dots >= Int.MIN_VALUE.toDouble() && dots <= Int.MAX_VALUE.toDouble()) {
            "Label measurement is too large"
        }
        return dots.roundToInt()
    }

    fun fromDots(dots: Int): Double = dots.toDouble() / PrinterSettings.DPI / inchesPerUnit

    /** A decimal comma is accepted as a decimal separator, never as a thousands separator. */
    fun parseToDots(value: String): Int {
        val text = value.trim()
        require(DECIMAL.matches(text)) { "Enter a valid label measurement" }
        return toDots(text.replace(',', '.').toDouble())
    }

    companion object {
        private val DECIMAL = Regex("[+-]?(?:[0-9]+(?:[.,][0-9]+)?|[.,][0-9]+)")
    }
}

/** QLn420 dimensions and offsets are stored as integer dots at 203 dpi. */
internal data class PrinterSettings(
    val widthDots: Int = 812,
    val heightDots: Int = 1218,
    val darkness: Int? = null,
    val orientation: PrintOrientation = PrintOrientation.NORMAL,
    val media: MediaTracking = MediaTracking.PRINTER_DEFAULT,
    val tearOffDots: Int? = null,
    val labelTopDots: Int = 0,
    val labelShiftDots: Int = 0,
    val calibratedLengthDots: Int? = null
) {
    val labelLengthDots: Int get() = calibratedLengthDots ?: heightDots

    init {
        require(widthDots in MIN_WIDTH_DOTS..MAX_WIDTH_DOTS) { "Label width is outside the supported range" }
        require(heightDots in MIN_HEIGHT_DOTS..MAX_HEIGHT_DOTS) { "Label height is outside the supported range" }
        require(calibratedLengthDots == null ||
            ((media == MediaTracking.GAP || media == MediaTracking.MARK) &&
                PrinterCalibration.isPlausible(calibratedLengthDots, heightDots))) {
            "Calibrated length is outside the supported range for this label"
        }
        require(darkness == null || darkness in 0..30) { "Darkness must be between 0 and 30" }
        require(tearOffDots == null || tearOffDots in -MAX_OFFSET_DOTS..MAX_OFFSET_DOTS) {
            "Tear-off adjustment is outside the supported range"
        }
        require(labelTopDots in -MAX_OFFSET_DOTS..MAX_OFFSET_DOTS) { "Top adjustment is outside the supported range" }
        require(labelShiftDots in -MAX_OFFSET_DOTS..MAX_OFFSET_DOTS) { "Left adjustment is outside the supported range" }
    }

    fun formatCommands(): String = buildString {
        append("^PW$widthDots\r\n^LL$labelLengthDots\r\n^LH0,0\r\n")
        append(if (orientation == PrintOrientation.NORMAL) "^PON\r\n" else "^POI\r\n")
        append("^LT$labelTopDots\r\n^LS$labelShiftDots\r\n")
        darkness?.let { append("~SD${it.toString().padStart(2, '0')}\r\n^MD0\r\n") }
        when (media) {
            MediaTracking.PRINTER_DEFAULT -> Unit
            MediaTracking.GAP -> append("^MNY\r\n")
            MediaTracking.MARK -> append("^MNM\r\n")
            MediaTracking.CONTINUOUS -> append("^MNN\r\n")
        }
        tearOffDots?.let {
            val magnitude = kotlin.math.abs(it).toString().padStart(3, '0')
            append("~TA${if (it < 0) "-" else ""}$magnitude\r\n")
        }
    }

    /** QLn printers use SGD to select the media sensor as well as ZPL media tracking. */
    fun mediaCommands(): String = when (media) {
        MediaTracking.PRINTER_DEFAULT -> ""
        MediaTracking.GAP -> "! U1 setvar \"media.type\" \"label\"\r\n! U1 setvar \"media.sense_mode\" \"gap\"\r\n"
        MediaTracking.MARK -> "! U1 setvar \"media.type\" \"label\"\r\n! U1 setvar \"media.sense_mode\" \"bar\"\r\n"
        MediaTracking.CONTINUOUS -> "! U1 setvar \"media.type\" \"journal\"\r\n"
    }

    /** ^LL alone can leave a QLn's previously measured Gap/Mark length unchanged. */
    fun labelLengthCommand(): String = "! U1 setvar \"zpl.label_length\" \"$labelLengthDots\"\r\n"

    fun preserveCalibrationFrom(applied: PrinterSettings): PrinterSettings = copy(
        calibratedLengthDots = applied.calibratedLengthDots.takeIf { heightDots == applied.heightDots && media == applied.media }
    )

    /** Apply the explicit length after media selection; the caller verifies it before saving. */
    fun configurationZpl(): String = "${mediaCommands()}^XA\r\n${formatCommands()}^XZ\r\n${labelLengthCommand()}"

    /** Explicit user action only. Select the sensor and measure; the caller saves after reading the result. */
    fun calibrationCommands(): String {
        require(media == MediaTracking.GAP || media == MediaTracking.MARK) {
            "Calibration requires gap or black-mark labels"
        }
        // Do not send ^LL afterwards: that would replace the measured label length.
        return "${mediaCommands()}~JC\r\n"
    }

    /** One line for print dialogs, so the operator sees which profile a job will use. */
    fun describe(spanish: Boolean): String = describe(if (spanish) "es" else "en")

    fun describe(language: String): String {
        fun mm(dots: Int) = (dots * 25.4 / DPI).roundToInt()
        val mediaName = when (media) {
            MediaTracking.PRINTER_DEFAULT -> UiText.localized(language, "Printer setting", "Ajuste de impresora", "Yazıcı ayarı")
            MediaTracking.GAP -> UiText.localized(language, "Gap", "Separación entre etiquetas", "Etiket aralığı")
            MediaTracking.MARK -> UiText.localized(language, "Black mark", "Marca negra", "Siyah işaret")
            MediaTracking.CONTINUOUS -> UiText.localized(language, "Continuous", "Continuo", "Sürekli")
        }
        val orientationName = when (orientation) {
            PrintOrientation.NORMAL -> "Normal"
            PrintOrientation.INVERTED -> UiText.localized(language, "Rotated 180°", "Girado 180°", "180° döndürülmüş")
        }
        return "${mm(widthDots)} × ${mm(heightDots)} mm · $mediaName · $orientationName"
    }

    fun printCommands(zpl: String): String = mediaCommands() + labelLengthCommand() + decorate(zpl)

    /**
     * For this app's generated single-format labels only. The header is replaced before the first
     * field origin, so graphic bytes, field data, positions and the requested copy count stay intact.
     * It deliberately rejects other header grammars instead of treating arbitrary ZPL as a template.
     */
    fun decorate(zpl: String): String {
        require(zpl.startsWith("^XA")) { "Expected a generated ZPL label" }
        val firstField = zpl.indexOf("^FO", startIndex = 3)
        require(firstField >= 3 && zpl.trimEnd().endsWith("^XZ")) { "Expected a complete ZPL label" }
        require(zpl.indexOf("^XA", startIndex = 3) == -1 && zpl.indexOf("^XZ") == zpl.lastIndexOf("^XZ")) {
            "Only one ZPL label format can be configured"
        }

        val header = zpl.substring(3, firstField)
        val retained = StringBuilder()
        var offset = 0
        while (offset < header.length) {
            while (offset < header.length && header[offset].isWhitespace()) offset++
            if (offset == header.length) break
            require(offset + 3 <= header.length && (header[offset] == '^' || header[offset] == '~')) {
                "Unsupported ZPL header"
            }
            val command = header.substring(offset, offset + 3)
            val parameterStart = offset + 3
            var end = parameterStart
            while (end < header.length && header[end] != '^' && header[end] != '~') end++
            val parameters = header.substring(parameterStart, end).trim()
            when (command) {
                "^PW", "^LL", "^LT", "^LS", "^MD", "~SD", "~TA" ->
                    require(NUMBER.matches(parameters)) { "Unsupported ZPL header parameter" }
                "^LH" -> require(ORIGIN.matches(parameters)) { "Unsupported ZPL header origin" }
                "^PO" -> require(parameters == "N" || parameters == "I") { "Unsupported ZPL orientation" }
                "^MN" -> require(parameters in setOf("N", "Y", "M", "W", "A")) { "Unsupported ZPL media" }
                "^CI" -> {
                    require(UNSIGNED_NUMBER.matches(parameters)) { "Unsupported ZPL character encoding" }
                    retained.append(command).append(parameters).append("\r\n")
                }
                else -> throw IllegalArgumentException("Unsupported ZPL header command")
            }
            offset = end
        }
        return "^XA\r\n${formatCommands()}$retained${zpl.substring(firstField)}"
    }

    fun applyTo(zpl: String): String = decorate(zpl)

    companion object {
        const val DPI = 203
        const val MIN_WIDTH_DOTS = 203
        const val MAX_WIDTH_DOTS = 832
        const val MIN_HEIGHT_DOTS = 203
        const val MAX_HEIGHT_DOTS = 2436
        const val MAX_OFFSET_DOTS = 120
        private val NUMBER = Regex("[+-]?[0-9]+(?:\\.[0-9]+)?")
        private val UNSIGNED_NUMBER = Regex("[0-9]+")
        private val ORIGIN = Regex("[+-]?[0-9]+,[+-]?[0-9]+")
    }
}
