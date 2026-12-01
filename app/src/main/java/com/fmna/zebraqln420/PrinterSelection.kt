package com.fmna.zebraqln420

internal object PrinterSelection {
    /** A missing saved printer requires an explicit choice, never a different printer. */
    fun preferredIndex(addresses: List<String>, savedAddress: String?, connectedAddress: String?): Int {
        val preferred = savedAddress?.takeIf { it.isNotBlank() }
            ?: connectedAddress?.takeIf { it.isNotBlank() }
        return if (preferred != null) addresses.indexOfFirst { it.equals(preferred, ignoreCase = true) }
        else if (addresses.isEmpty()) -1 else 0
    }
}
