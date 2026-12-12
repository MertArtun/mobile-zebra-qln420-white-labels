package com.fmna.zebraqln420

import android.content.Context
import java.util.Locale

/** App-side profiles are isolated by the paired printer's Bluetooth address. */
internal class PrinterSettingsStore(context: Context) {
    private val preferences = context.getSharedPreferences("fmna_printer_settings", Context.MODE_PRIVATE)

    fun load(address: String?): PrinterSettings {
        val prefix = address?.uppercase(Locale.ROOT)?.plus(".") ?: return PrinterSettings()
        return runCatching {
            PrinterSettings(
                widthDots = preferences.getInt(prefix + "width", 812),
                heightDots = preferences.getInt(prefix + "height", 1218),
                darkness = if (preferences.contains(prefix + "darkness")) preferences.getInt(prefix + "darkness", 0) else null,
                orientation = PrintOrientation.valueOf(preferences.getString(prefix + "orientation", "NORMAL")!!),
                media = MediaTracking.valueOf(preferences.getString(prefix + "media", "PRINTER_DEFAULT")!!),
                tearOffDots = if (preferences.contains(prefix + "tear")) preferences.getInt(prefix + "tear", 0) else null,
                labelTopDots = preferences.getInt(prefix + "top", 0),
                labelShiftDots = preferences.getInt(prefix + "shift", 0),
                calibratedLengthDots = if (preferences.contains(prefix + "calibrated_length"))
                    preferences.getInt(prefix + "calibrated_length", 0) else null
            )
        }.getOrElse { PrinterSettings() }
    }

    fun save(address: String, settings: PrinterSettings) {
        val prefix = address.uppercase(Locale.ROOT) + "."
        preferences.edit().apply {
            putInt(prefix + "width", settings.widthDots)
            putInt(prefix + "height", settings.heightDots)
            putString(prefix + "orientation", settings.orientation.name)
            putString(prefix + "media", settings.media.name)
            putInt(prefix + "top", settings.labelTopDots)
            putInt(prefix + "shift", settings.labelShiftDots)
            settings.darkness?.let { putInt(prefix + "darkness", it) } ?: remove(prefix + "darkness")
            settings.tearOffDots?.let { putInt(prefix + "tear", it) } ?: remove(prefix + "tear")
            settings.calibratedLengthDots?.let { putInt(prefix + "calibrated_length", it) }
                ?: remove(prefix + "calibrated_length")
        }.apply()
    }
}
