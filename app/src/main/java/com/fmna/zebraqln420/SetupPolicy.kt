package com.fmna.zebraqln420

internal object SetupPolicy {
    enum class Status { NEW, CHECK, RECOVER, RESTART, READY, HELP }

    val keys = listOf("device.product_name", "appl.name", "media.type", "media.sense_mode",
        "zpl.label_length", "head.latch", "sensor.gap.thold", "sensor.gap.cur", "odometer.media_marker_count")

    fun name(number: Int): String {
        require(number in 1..99)
        return "Zebra " + number.toString().padStart(2, '0')
    }

    fun available(numbers: Map<String, Int>, address: String, number: Int) =
        number in 1..99 && numbers.none { it.key != address && it.value == number }

    fun inspect(readout: PrinterReadout, saved: Boolean, restarted: Boolean): Status {
        val v = readout.values.toMap()
        if (readout.missing != null || !v.keys.containsAll(keys) ||
            !Regex("""\bQLn\s*420\b""", RegexOption.IGNORE_CASE).containsMatchIn(v["device.product_name"].orEmpty()) ||
            v["appl.name"] != "V68.20.15" || v["head.latch"] != "ok" ||
            v["media.type"] != "label" || v["media.sense_mode"] != "gap" ||
            v["zpl.label_length"] != "1218" || v["sensor.gap.cur"]?.toIntOrNull() !in 91..255 ||
            (v["odometer.media_marker_count"]?.toLongOrNull() ?: -1L) !in 0L..4294967295L) return Status.HELP
        return when (v["sensor.gap.thold"]?.toIntOrNull()) {
            90 -> if (restarted) Status.READY else Status.RESTART
            in 30..89 -> if (saved || restarted) Status.HELP else Status.CHECK
            else -> Status.HELP
        }
    }

    fun pairPassed(aligned: Boolean, before: PrinterReadout, after: PrinterReadout): Boolean {
        if (!aligned || before.missing != null || after.missing != null) return false
        val a = before.values.toMap()
        val b = after.values.toMap()
        val start = a["odometer.media_marker_count"]?.toLongOrNull() ?: return false
        val end = b["odometer.media_marker_count"]?.toLongOrNull() ?: return false
        return start in 0..4294967293L && end == start + 2 &&
            a["sensor.gap.thold"]?.toIntOrNull() in 30..89 && b["sensor.gap.thold"] == "90" &&
            listOf(a, b).all { it["media.sense_mode"] == "gap" && it["zpl.label_length"] == "1218" }
    }

    fun sticker(number: Int): String =
        "^XA^PW812^LH0,0^PON^LT0^LS0^FO36,50^GB740,250,5^FS^FO70,119^A0N,136,114^FD" +
            name(number) + "^FS^PQ1^XZ\r\n"
}
