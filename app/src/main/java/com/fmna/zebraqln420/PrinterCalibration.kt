package com.fmna.zebraqln420

import java.io.IOException
import kotlin.math.abs

internal class PrinterCalibrationRejected(val beforeDots: Int, val measuredDots: Int, val expectedDots: Int) :
    IOException("Zebra measured $measuredDots dots; expected about $expectedDots dots")

internal data class PrinterCalibrationResult(val beforeDots: Int, val measuredDots: Int) {
    val changed: Boolean get() = measuredDots != beforeDots
}

/** Explicit calibration: the QLn measures the stock, the app saves only a believable length. */
internal object PrinterCalibration {
    const val POLLS = 6
    const val POLL_MILLIS = 2_500L
    const val READ_SECONDS = 30L

    /** Label plus gap stays within 8 % of the profile height; a 1-inch false page never does. */
    fun isPlausible(measuredDots: Int, expectedDots: Int): Boolean =
        abs(measuredDots - expectedDots) * 100 <= expectedDots * 8
}

internal data class PrinterReadout(val values: List<Pair<String, String>>, val missing: String?)

/** Read-only printer state for diagnosis; never written back or saved. */
internal object PrinterReadback {
    val NAMES = listOf(
        "appl.name",
        "ezpl.media_type",
        "media.type",
        "media.sense_mode",
        "zpl.label_length",
        "ezpl.label_length_max",
        "ezpl.print_mode",
        "media.printmode",
        "ezpl.head_close_action",
        "ezpl.power_up_action",
        "sensor.gap.cur",
        "sensor.gap.thold",
        "sensor.back_bar.cur",
        "sensor.back_bar.thold",
        "odometer.media_marker_count",
        "odometer.label_dot_length",
        "head.latch",
        "device.command_override.list"
    )

    fun query(name: String): String = "! U1 getvar \"$name\"\r\n"

    fun display(value: String): String = value.trim().removeSurrounding("\"")
}
