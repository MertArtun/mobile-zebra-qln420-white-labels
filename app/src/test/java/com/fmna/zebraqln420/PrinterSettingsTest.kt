package com.fmna.zebraqln420

import org.junit.Assert.*
import org.junit.Test

class PrinterSettingsTest {
    @Test
    fun fourBySixUnitsProduceTheSame203DpiDimensions() {
        assertEquals(812, LabelUnit.INCH.toDots(4.0))
        assertEquals(1218, LabelUnit.INCH.toDots(6.0))
        assertEquals(812, LabelUnit.MM.toDots(101.6))
        assertEquals(1218, LabelUnit.MM.toDots(152.4))
        assertEquals(812, LabelUnit.CM.toDots(10.16))
        assertEquals(1218, LabelUnit.CM.toDots(15.24))
        for (unit in LabelUnit.entries) {
            for (dots in listOf(-120, 0, 120, 203, 812, 832, 1218, 2436)) {
                assertEquals(dots, unit.toDots(unit.fromDots(dots)))
            }
        }
    }

    @Test
    fun decimalMeasurementsAcceptCommaWithoutAcceptingCommandsOrThousandsSyntax() {
        assertEquals(1218, LabelUnit.MM.parseToDots(" 152,4 "))
        assertEquals(1218, LabelUnit.CM.parseToDots("15.24"))
        assertEquals(812, LabelUnit.INCH.parseToDots("+4"))
        assertEquals(-120, LabelUnit.MM.parseToDots("-15"))
        for (value in listOf("", "NaN", "Infinity", "1,000.0", "1.000,0", "4^XZ", "1e3", "--1", "4\n^PW9999")) {
            assertThrows("Measurement should reject $value", IllegalArgumentException::class.java) {
                LabelUnit.INCH.parseToDots(value)
            }
        }
    }

    @Test
    fun conversionRejectsNonFiniteAndOverflowValues() {
        for (unit in LabelUnit.entries) {
            for (value in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.MAX_VALUE, -Double.MAX_VALUE)) {
                assertThrows(IllegalArgumentException::class.java) { unit.toDots(value) }
            }
        }
    }

    @Test
    fun settingsEnforceHardwareAndAppBoundsIncludingCopiedSettings() {
        val defaults = PrinterSettings()
        for (width in listOf(202, 833, Int.MIN_VALUE, Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { defaults.copy(widthDots = width) }
        }
        for (height in listOf(202, 2437, Int.MIN_VALUE, Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { defaults.copy(heightDots = height) }
        }
        for (darkness in listOf(-1, 31)) {
            assertThrows(IllegalArgumentException::class.java) { defaults.copy(darkness = darkness) }
        }
        for (offset in listOf(-121, 121, Int.MIN_VALUE, Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { defaults.copy(tearOffDots = offset) }
            assertThrows(IllegalArgumentException::class.java) { defaults.copy(labelTopDots = offset) }
            assertThrows(IllegalArgumentException::class.java) { defaults.copy(labelShiftDots = offset) }
        }
        defaults.copy(widthDots = 203, heightDots = 203, darkness = 0, tearOffDots = -120, labelTopDots = -120, labelShiftDots = -120)
        defaults.copy(widthDots = 832, heightDots = 2436, darkness = 30, tearOffDots = 120, labelTopDots = 120, labelShiftDots = 120)
    }

    @Test
    fun defaultsResetOriginAndOrientationWithoutForcingHeatMediaOrTearOff() {
        val commands = PrinterSettings().formatCommands()
        assertEquals("^PW812\r\n^LL1218\r\n^LH0,0\r\n^PON\r\n^LT0\r\n^LS0\r\n", commands)
        for (command in listOf("~SD", "^MD", "^MN", "~TA")) assertFalse(commands.contains(command))
    }

    @Test
    fun configuredValuesUseAbsoluteDarknessAndSignedTearOffCommands() {
        val settings = PrinterSettings(609, 1015, 7, PrintOrientation.INVERTED, MediaTracking.GAP, -18, 12, -8)
        assertEquals("^PW609\r\n^LL1015\r\n^LH0,0\r\n^POI\r\n^LT12\r\n^LS-8\r\n~SD07\r\n^MD0\r\n^MNY\r\n~TA-018\r\n", settings.formatCommands())
        assertTrue(settings.copy(darkness = 30, tearOffDots = 120).formatCommands().contains("~SD30\r\n^MD0"))
        for ((offset, command) in mapOf(0 to "~TA000", 7 to "~TA007", -7 to "~TA-007", 120 to "~TA120", -120 to "~TA-120")) {
            assertTrue(settings.copy(tearOffDots = offset).formatCommands().contains("$command\r\n"))
        }
    }

    @Test
    fun explicitMediaTrackingMapsToTheCorrectZplCommand() {
        assertTrue(PrinterSettings(media = MediaTracking.GAP).formatCommands().contains("^MNY"))
        assertTrue(PrinterSettings(media = MediaTracking.MARK).formatCommands().contains("^MNM"))
        assertTrue(PrinterSettings(media = MediaTracking.CONTINUOUS).formatCommands().contains("^MNN"))
    }

    @Test
    fun qlnMediaCommandsUseTheExactQuotedSensorValuesAndCrLfOrder() {
        assertEquals("", PrinterSettings().mediaCommands())
        assertEquals("! U1 setvar \"media.type\" \"label\"\r\n! U1 setvar \"media.sense_mode\" \"gap\"\r\n",
            PrinterSettings(media = MediaTracking.GAP).mediaCommands())
        assertEquals("! U1 setvar \"media.type\" \"label\"\r\n! U1 setvar \"media.sense_mode\" \"bar\"\r\n",
            PrinterSettings(media = MediaTracking.MARK).mediaCommands())
        assertEquals("! U1 setvar \"media.type\" \"journal\"\r\n",
            PrinterSettings(media = MediaTracking.CONTINUOUS).mediaCommands())
    }

    @Test
    fun applyingConfigurationHasNoPrintableFieldsCopiesOrFlashSave() {
        val settings = PrinterSettings(darkness = 20, media = MediaTracking.MARK, tearOffDots = 0)
        val zpl = settings.configurationZpl()
        assertTrue(zpl.startsWith(settings.mediaCommands() + "^XA\r\n"))
        assertTrue(zpl.endsWith("^XZ\r\n" + settings.labelLengthCommand()))
        for (command in listOf("^FO", "^FD", "^GF", "^PQ", "^JUS", "~JC")) assertFalse(zpl.contains(command))
        assertTrue(PrinterSettings().configurationZpl().startsWith("^XA\r\n"))
    }

    @Test
    fun eachPrintAppliesSensorSelectionBeforeTheZplFormatWithoutCalibration() {
        val label = "^XA^PW812^LL1218^FO0,0^FDFMNA^FS^PQ2^XZ"
        for (mode in MediaTracking.entries) {
            val settings = PrinterSettings(media = mode)
            val result = settings.printCommands(label)
            assertEquals(settings.mediaCommands() + settings.labelLengthCommand() + settings.decorate(label), result)
            assertEquals(label.substring(label.indexOf("^FO")), result.substring(result.indexOf("^FO")))
            assertFalse(result.contains("~JC"))
            assertFalse(result.contains("^JUS"))
        }
    }

    @Test
    fun explicitLengthUsesQlnSgdForGapMarkAndUnknownPrinterMediaBeforeAnyPrintableFields() {
        val label = ZplLabelBuilder.qrLabel("0000")
        for (media in MediaTracking.entries) {
            val settings = PrinterSettings(media = media)
            val command = "! U1 setvar \"zpl.label_length\" \"1218\"\r\n"
            val print = settings.printCommands(label)
            assertEquals(1, Regex("zpl\\.label_length").findAll(print).count())
            assertTrue(print.indexOf(command) >= 0)
            assertTrue(print.indexOf(command) < print.indexOf("^XA"))
            assertTrue(settings.configurationZpl().endsWith(command))
            if (media == MediaTracking.GAP || media == MediaTracking.MARK) {
                assertFalse(settings.calibrationCommands().contains("zpl.label_length"))
            }
        }
        assertEquals("! U1 setvar \"zpl.label_length\" \"812\"\r\n",
            PrinterSettings(heightDots = 812).labelLengthCommand())
    }

    @Test
    fun calibrationSelectsTheSelectedSensorBeforeMeasuringAndLeavesSavingToTheVerifiedSession() {
        for ((media, sensor) in listOf(MediaTracking.GAP to "gap", MediaTracking.MARK to "bar")) {
            val settings = PrinterSettings(widthDots = 609, heightDots = 1015, darkness = 20,
                orientation = PrintOrientation.INVERTED, media = media, tearOffDots = 18,
                labelTopDots = 12, labelShiftDots = -8)
            val commands = settings.calibrationCommands()
            assertEquals("! U1 setvar \"media.type\" \"label\"\r\n" +
                "! U1 setvar \"media.sense_mode\" \"$sensor\"\r\n" +
                "~JC\r\n", commands)
            for (command in listOf("^LL", "^PW", "^FO", "^FD", "^GF", "^PQ", "~JA", "~SD", "~TA", "^JUS")) {
                assertFalse("Calibration must not print or overwrite settings: $command", commands.contains(command))
            }
        }
    }

    @Test
    fun calibrationRequiresAnExplicitLabelSensor() {
        for (media in listOf(MediaTracking.PRINTER_DEFAULT, MediaTracking.CONTINUOUS)) {
            assertThrows(IllegalArgumentException::class.java) {
                PrinterSettings(media = media).calibrationCommands()
            }
        }
    }

    @Test
    fun applyingTheSameStockPreservesItsMeasurementAndChangingStockUsesTheNewNominalLength() {
        val calibrated = PrinterSettings(media = MediaTracking.GAP, calibratedLengthDots = 1246)
        val sameStock = PrinterSettings(media = MediaTracking.GAP, darkness = 13)

        assertEquals(1246, sameStock.preserveCalibrationFrom(calibrated).labelLengthDots)
        assertEquals(1218, sameStock.copy(media = MediaTracking.MARK).preserveCalibrationFrom(calibrated).labelLengthDots)
        assertEquals(1219, sameStock.copy(heightDots = 1219).preserveCalibrationFrom(calibrated).labelLengthDots)
    }

    @Test
    fun rollLanguageUsesSavedChoiceBeforeDeviceLanguage() {
        assertEquals("tr", UiText.rollLanguage("tr", "es"))
        assertEquals("es", UiText.rollLanguage("es", "tr"))
        assertEquals("en", UiText.rollLanguage("en", "tr"))
        assertEquals("tr", UiText.rollLanguage(null, "tr"))
        assertEquals("en", UiText.rollLanguage(null, "de"))
        assertEquals("102 × 152 mm · Etiket aralığı · Normal",
            PrinterSettings(media = MediaTracking.GAP).describe("tr"))
    }

    @Test
    fun printDialogSummaryNamesSizeMediaAndOrientation() {
        assertEquals("102 × 152 mm · Separación entre etiquetas · Normal",
            PrinterSettings(media = MediaTracking.GAP).describe(spanish = true))
        assertEquals("102 × 152 mm · Black mark · Rotated 180°",
            PrinterSettings(media = MediaTracking.MARK, orientation = PrintOrientation.INVERTED).describe(spanish = false))
        assertEquals("100 × 150 mm · Printer setting · Normal",
            PrinterSettings(widthDots = 803, heightDots = 1199).describe(spanish = false))
    }

    @Test
    fun profileReplacesAllHeaderOverridesWhilePreservingEveryBodyByte() {
        val body = "^FO10,20^GFA,4,4,2,ABCD1234^FS\r\n^FO4,5^FDliteral ^PW812 ~SD25^FS\r\n^PQ3\r\n^XZ\r\n"
        val input = "^XA\r\n^CI28^PW812^LL1218^LH3,4^POI^LT19^LS-25~SD30^MD12^MNN~TA-9\r\n$body"
        val settings = PrinterSettings(609, 1015, 7, PrintOrientation.NORMAL, MediaTracking.MARK, 18, -12, 8)
        val actual = settings.decorate(input)
        assertEquals("^XA\r\n${settings.formatCommands()}^CI28\r\n$body", actual)
        assertEquals(body, actual.substring(actual.indexOf("^FO")))
        assertEquals(actual, settings.applyTo(actual))
    }

    @Test
    fun unspecifiedHeatDoesNotInheritAnAppTemplateHeatOverride() {
        val zpl = PrinterSettings().decorate("^XA~SD30^MD15^MNY~TA12^FO0,0^FDFMNA^FS^PQ1^XZ")
        for (command in listOf("~SD", "^MD", "^MN", "~TA")) assertFalse(zpl.contains(command))
        assertTrue(zpl.contains("^LT0\r\n^LS0\r\n"))
    }

    @Test
    fun generatedQrAndRasterContentAndCopyCountsRemainUntouched() {
        val qr = ZplLabelBuilder.qrLabel("109983", 4)
        val raster = ZplRasterEncoder.label(IntArray(812 * 1218) { -1 }, 812, 1218, 7)
        val settings = PrinterSettings(orientation = PrintOrientation.INVERTED, labelTopDots = -10)
        for (input in listOf(qr, raster)) {
            val actual = settings.decorate(input)
            assertEquals(input.substring(input.indexOf("^FO")), actual.substring(actual.indexOf("^FO")))
            assertTrue(actual.contains("^POI\r\n^LT-10\r\n"))
            assertEquals(1, Regex("\\^PW").findAll(actual).count())
            assertEquals(1, Regex("\\^LL").findAll(actual).count())
        }
    }

    @Test
    fun decoratorRejectsIncompleteMultipleOrUnsupportedFormats() {
        for (input in listOf(
            "~JA^XA^FO0,0^FDtext^FS^XZ",
            "^XA^FO0,0^FDtext^FS",
            "^XA^PW812^XZ",
            "^XA^FO0,0^FDtext^FS^XZ^XA^FO0,0^FDother^FS^XZ",
            "^XA^CC!^FO0,0^FDtext^FS^XZ",
            "^XA^FDtext^FO0,0^FDother^FS^XZ",
            "^XA^PW812garbage^FO0,0^FDtext^FS^XZ",
            "^XAnot-a-command^FO0,0^FDtext^FS^XZ"
        )) {
            assertThrows("Should reject unsupported format", IllegalArgumentException::class.java) {
                PrinterSettings().decorate(input)
            }
        }
    }
}
