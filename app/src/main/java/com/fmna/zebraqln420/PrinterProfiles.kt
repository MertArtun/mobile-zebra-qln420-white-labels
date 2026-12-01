package com.fmna.zebraqln420

import java.util.Locale

/** Exposes the latest accepted settings while ordered printer commands are still in flight. */
internal class PrinterProfiles(
    private val read: (String) -> PrinterSettings,
    private val write: (String, PrinterSettings) -> Unit
) {
    class Attempt internal constructor(
        internal val owner: PrinterProfiles,
        val address: String,
        val settings: PrinterSettings
    ) {
        internal var finished = false
    }

    private val pending = mutableMapOf<String, Attempt>()

    @Synchronized
    fun get(address: String?): PrinterSettings {
        val key = normalize(address) ?: return PrinterSettings()
        return pending[key]?.settings ?: read(key)
    }

    @Synchronized
    fun begin(address: String, settings: PrinterSettings): Attempt {
        val key = requireNotNull(normalize(address)) { "A printer address is required" }
        return Attempt(this, key, settings).also { pending[key] = it }
    }

    /** Complete attempts in the same order as the serialized printer command queue. */
    @Synchronized
    fun finish(attempt: Attempt, success: Boolean) {
        require(attempt.owner === this) { "Settings attempt belongs to another printer registry" }
        if (attempt.finished) return
        try {
            if (success) write(attempt.address, attempt.settings)
        } finally {
            attempt.finished = true
            if (pending[attempt.address] === attempt) pending.remove(attempt.address)
        }
    }

    private fun normalize(address: String?): String? =
        address?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(Locale.ROOT)
}
