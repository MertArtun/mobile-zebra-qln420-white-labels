package com.fmna.zebraqln420

/** One complete Setup directory, independent of pairing order, printer profiles and calibration. */
internal object ZebraNumbers {
    private const val PREFIX = "FMNA-ZEBRA:1:"
    private val entry = Regex("[0-9]{2}[0-9A-F]{12}")

    fun encode(numbers: Map<String, Int>): String {
        require(numbers.size in 1..99 && numbers.values.toSet().size == numbers.size)
        return PREFIX + numbers.entries.sortedBy { it.value }.joinToString(":") { (address, number) ->
            require(number in 1..99 && address.matches(Regex("(?:[0-9A-F]{2}:){5}[0-9A-F]{2}")))
            number.toString().padStart(2, '0') + address.replace(":", "")
        }
    }

    /** Reject the entire scan on duplicate stickers, duplicate addresses or malformed entries. */
    fun decode(value: String): Map<String, Int>? {
        if (!value.startsWith(PREFIX) || value.length > PREFIX.length + 99 * 15 - 1) return null
        val numbers = mutableMapOf<String, Int>()
        for (part in value.removePrefix(PREFIX).split(':')) {
            if (!entry.matches(part)) return null
            val number = part.take(2).toInt()
            val address = part.drop(2).chunked(2).joinToString(":")
            if (number == 0 || number in numbers.values || address in numbers) return null
            numbers[address] = number
        }
        return numbers
    }

    fun combine(local: Map<String, Int>, imported: Map<String, Int>): Map<String, Int> =
        local + imported.filter { (address, number) -> address !in local && number !in local.values }

    fun displayName(numbers: Map<String, Int>, address: String, bluetoothName: String?): String =
        numbers[address.uppercase()]?.let { "Zebra $it" } ?: bluetoothName ?: "Bluetooth Yazıcı"
}
