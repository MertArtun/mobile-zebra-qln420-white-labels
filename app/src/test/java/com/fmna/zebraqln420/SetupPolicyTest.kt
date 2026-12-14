package com.fmna.zebraqln420

import com.fmna.zebraqln420.SetupPolicy.Status
import org.junit.Assert.*
import org.junit.Test

class SetupPolicyTest {
    private val valid = mapOf("device.product_name" to "ZTC QLn420", "appl.name" to "V68.20.15",
        "media.type" to "label", "media.sense_mode" to "gap", "head.latch" to "ok", "sensor.gap.cur" to "148",
        "zpl.label_length" to "1218", "odometer.media_marker_count" to "8910", "sensor.gap.thold" to "50")
    private fun read(vararg changes: Pair<String, String>) = PrinterReadout((valid + changes).toList(), null)

    @Test fun numbersAreUniqueAcrossAddressesEvenAfterReordering() {
        val numbers = mapOf("A" to 3, "B" to 1)
        assertTrue(SetupPolicy.available(numbers, "B", 1))
        assertTrue(SetupPolicy.available(numbers, "C", 2))
        for (id in listOf(0, 1, 3, 100)) assertFalse(SetupPolicy.available(numbers, "C", id))
        assertEquals("Zebra 03", SetupPolicy.name(3))
        assertEquals("Zebra 99", SetupPolicy.name(99))
    }

    @Test fun stickerIsOneFixedFormatWithoutSettingsOrVariableInput() {
        val zpl = SetupPolicy.sticker(1)
        assertTrue(zpl.contains("^FDZebra 01^FS"))
        assertTrue(zpl.endsWith("^PQ1^XZ\r\n"))
        for (bad in listOf("^LL", "^MN", "^JU", "! U1", "~")) assertFalse(zpl.contains(bad))
        assertThrows(IllegalArgumentException::class.java) { SetupPolicy.sticker(100) }
    }

    @Test fun checkingAloneDoesNotProvePersistence() {
        val configured = read("sensor.gap.thold" to "90")
        assertEquals(Status.CHECK, SetupPolicy.inspect(read(), false, false))
        assertEquals(Status.HELP, SetupPolicy.inspect(read(), true, false))
        assertEquals(Status.HELP, SetupPolicy.inspect(read(), false, true))
        for (saved in listOf(false, true)) {
            assertEquals(Status.RESTART, SetupPolicy.inspect(configured, saved, false))
            assertEquals(Status.READY, SetupPolicy.inspect(configured, saved, true))
        }
    }

    @Test fun unsupportedAndIncompleteReadingsNeverAuthorizePrint() {
        assertEquals(valid.keys, SetupPolicy.keys.toSet())
        for ((k, value) in listOf("device.product_name" to "QLn4200", "appl.name" to "V68.20.16",
            "media.type" to "journal", "media.sense_mode" to "bar", "head.latch" to "open",
            "sensor.gap.cur" to "90", "sensor.gap.cur" to "256", "sensor.gap.thold" to "91",
            "sensor.gap.thold" to "29", "zpl.label_length" to "0", "odometer.media_marker_count" to "-1")) {
            assertEquals(k, Status.HELP, SetupPolicy.inspect(read(k to value), false, false))
        }
        for (key in SetupPolicy.keys) {
            assertEquals(Status.HELP, SetupPolicy.inspect(PrinterReadout((valid - key).toList(), null), false, false))
            assertEquals(Status.HELP, SetupPolicy.inspect(read().copy(missing = key), false, false))
        }
    }

    @Test fun twoGoodLabelsAndTwoMarkersRequired() {
        val aligned = read("sensor.gap.thold" to "90", "odometer.media_marker_count" to "8912")
        assertTrue(SetupPolicy.pairPassed(true, read(), aligned))
        assertFalse(SetupPolicy.pairPassed(false, read(), aligned))
        assertFalse(SetupPolicy.pairPassed(true, read(), aligned.copy(missing = "media.tof")))
        for (count in listOf("8909", "8910", "8911", "8913", "?")) {
            assertFalse(SetupPolicy.pairPassed(true, read(), read("sensor.gap.thold" to "90",
                "odometer.media_marker_count" to count)))
        }
        assertFalse(SetupPolicy.pairPassed(true, read("zpl.label_length" to "0"), aligned))
        assertFalse(SetupPolicy.pairPassed(true, read(), read("odometer.media_marker_count" to "8912")))
    }

    @Test fun manifestAndApkShareOnlyTheBinaryChannel() {
        val base = "https://github.com/MertArtun/mobile-zebra-qln420-white-labels/releases/"
        assertEquals(base + "latest/download/roll-update.json", UpdateSource.ROLL.manifestUrl)
        assertEquals(base + "download/roll-9149/FMNA-Zebra-ROLL.apk", UpdateSource.ROLL.apkUrl(9149))
    }
}
