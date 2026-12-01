package com.fmna.zebraqln420

import java.math.BigDecimal
import java.math.RoundingMode

/** The metric, four-photo W intake form, independent of Android and JSON serialization. */
data class WarehouseIntakeInput(
    val inboundTracking: String = "",
    val weight: String = "",
    val height: String = "",
    val length: String = "",
    val width: String = "",
    val cargoStock: String = "",
    val condition: String = "",
    val brand: String = "",
    val warehouseLocation: String = "",
    val message: String = ""
) {
    fun payload(photos: Map<String, String>, addUser: String?, creationDate: String): Map<String, Any?> {
        PHOTO_KEYS.forEach { key ->
            if (photos[key].isNullOrBlank()) {
                throw WarehouseIntakeValidationException(key, "All four photos are required.")
            }
        }
        return linkedMapOf(
            "creationDate" to creationDate,
            "inboundTracking" to inboundTracking.trim(),
            "weight" to optionalNumber(weight, "weight"),
            "height" to optionalNumber(height, "height"),
            "length" to optionalNumber(length, "length"),
            "width" to optionalNumber(width, "width"),
            "dimensionUnit" to "cm",
            "weightUnit" to "kg",
            "image1" to photos[PHOTO_KEYS[0]],
            "image2" to photos[PHOTO_KEYS[1]],
            "image3" to photos[PHOTO_KEYS[2]],
            "image4" to photos[PHOTO_KEYS[3]],
            "cargoStock" to optionalStock(),
            "condition" to condition.trim(),
            "brand" to brand.trim(),
            "addUser" to addUser?.trim()?.takeIf { it.isNotEmpty() },
            "warehouseLocation" to warehouseLocation.trim(),
            "message" to message.trim().takeIf { it.isNotEmpty() }
        )
    }

    /** Safe for a preview while dimensions are still being entered. */
    fun desi(): Double {
        val dimensions = listOf(length, width, height).map {
            normalizedNumber(it).takeIf { value -> NUMBER_PATTERN.matches(value) }
                ?.toDoubleOrNull()?.takeIf { number -> number.isFinite() } ?: return 0.0
        }
        return (dimensions[0] * dimensions[1] * dimensions[2] / 5000.0).takeIf { it.isFinite() } ?: 0.0
    }

    /** Interprets the current weight as pounds for the form's explicit lbs-to-kg action. */
    fun weightInKilograms(): String? {
        val pounds = optionalNumber(weight, "weight") ?: return null
        val kilograms = pounds * 0.453592
        // Round the binary floating-point result, matching the web conversion's toFixed(2).
        val rounded = BigDecimal(kilograms).setScale(2, RoundingMode.HALF_UP).toPlainString()
        return if (kilograms < 0.0 && rounded == "0.00") "-0.00" else rounded
    }

    private fun optionalStock(): Int? {
        val value = normalizedNumber(cargoStock)
        if (value.isEmpty()) return null
        return try {
            value.toBigDecimalOrNull()?.intValueExact()
                ?: throw WarehouseIntakeValidationException("cargoStock", "CargoStock must be a whole number within the supported integer range.")
        } catch (_: ArithmeticException) {
            throw WarehouseIntakeValidationException("cargoStock", "CargoStock must be a whole number within the supported integer range.")
        }
    }

    private fun optionalNumber(value: String, field: String): Double? {
        val normalized = normalizedNumber(value)
        if (normalized.isEmpty()) return null
        return normalized.takeIf { NUMBER_PATTERN.matches(it) }?.toDoubleOrNull()?.takeIf { it.isFinite() }
            ?: throw WarehouseIntakeValidationException(field, "$field must be a finite number.")
    }

    private fun normalizedNumber(value: String): String = value.trim().replace(',', '.')

    companion object {
        val PHOTO_KEYS: List<String> = listOf("warehouseImage1", "warehouseImage2", "warehouseImage3", "warehouseImage4")
        private val NUMBER_PATTERN = Regex("[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][+-]?\\d+)?")
    }
}

class WarehouseIntakeValidationException(val field: String, message: String) : IllegalArgumentException(message)
