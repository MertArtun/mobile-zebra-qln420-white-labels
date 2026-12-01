package com.fmna.zebraqln420

import org.junit.Assert.*
import org.junit.Test

class WarehouseIntakeInputTest {
    private val photos = WarehouseIntakeInput.PHOTO_KEYS.associateWith { "data:image/jpeg;base64,$it" }
    private val creationDate = "2026-10-02T10:20:30Z"

    @Test fun everyWarehousePhotoIsRequiredRegardlessOfOtherIntakePhotos() {
        WarehouseIntakeInput.PHOTO_KEYS.forEach { missing ->
            val incomplete = photos - missing + mapOf("labelPhoto" to "label", "packagePhoto" to "package", "damagePhoto" to "damage")
            assertInvalid(missing) { WarehouseIntakeInput().payload(incomplete, null, creationDate) }
            assertInvalid(missing) { WarehouseIntakeInput().payload(photos + (missing to " \n\t"), null, creationDate) }
        }
    }

    @Test fun eachPhotoMapsToItsOwnApiSlotWithoutTrimmingOrTruncatingData() {
        val fullPhotos = WarehouseIntakeInput.PHOTO_KEYS.associateWith {
            " data:image/jpeg;base64," + it.repeat(30_000) + "\n"
        }
        val payload = WarehouseIntakeInput().payload(fullPhotos, null, creationDate)
        fullPhotos.entries.forEachIndexed { index, entry -> assertEquals(entry.value, payload["image${index + 1}"]) }
        assertEquals(18, payload.size)
        assertFalse(payload.containsKey("orderId"))
        assertFalse(payload.containsKey("forceAdd"))
    }

    @Test fun blankOptionalFieldsRemainEmptyOrNullWithoutDefaultingStockToOne() {
        val payload = WarehouseIntakeInput(
            inboundTracking = " ", weight = " ", height = "\t", length = "\n", width = " ",
            cargoStock = " ", condition = " ", brand = " ", warehouseLocation = " ", message = "\n "
        ).payload(photos, null, creationDate)
        listOf("weight", "height", "length", "width", "cargoStock", "message", "addUser").forEach {
            assertTrue(payload.containsKey(it))
            assertNull(payload[it])
        }
        listOf("inboundTracking", "condition", "brand", "warehouseLocation").forEach { assertEquals("", payload[it]) }
        assertEquals("cm", payload["dimensionUnit"])
        assertEquals("kg", payload["weightUnit"])
        assertEquals(creationDate, payload["creationDate"])
    }

    @Test fun providedValuesAreTrimmedAndCommaDecimalsAreAccepted() {
        val payload = WarehouseIntakeInput(
            inboundTracking = "  001Z123  ", weight = " 2,5 ", height = " 3.75 ", length = " 1e2 ",
            width = " ,5 ", cargoStock = " 2,0 ", condition = " Good ", brand = " FMNA ",
            warehouseLocation = " 2A ", message = " Store upright \n"
        ).payload(photos, " user@example.com ", creationDate)
        assertEquals("001Z123", payload["inboundTracking"])
        assertEquals(2.5, payload["weight"])
        assertEquals(3.75, payload["height"])
        assertEquals(100.0, payload["length"])
        assertEquals(0.5, payload["width"])
        assertEquals(2, payload["cargoStock"])
        assertEquals("Good", payload["condition"])
        assertEquals("FMNA", payload["brand"])
        assertEquals("2A", payload["warehouseLocation"])
        assertEquals("Store upright", payload["message"])
        assertEquals("user@example.com", payload["addUser"])
    }

    @Test fun zeroAndNegativeNumbersAreNotTreatedAsMissingOrRejected() {
        val payload = WarehouseIntakeInput(weight = "0", length = "-1", width = "0", height = "-2.5", cargoStock = "0")
            .payload(photos, null, creationDate)
        assertEquals(0.0, payload["weight"])
        assertEquals(-1.0, payload["length"])
        assertEquals(0.0, payload["width"])
        assertEquals(-2.5, payload["height"])
        assertEquals(0, payload["cargoStock"])
        assertEquals(-3, WarehouseIntakeInput(cargoStock = "-3").payload(photos, null, creationDate)["cargoStock"])
    }

    @Test fun invalidAndNonFiniteProvidedNumbersAreRejectedInsteadOfBecomingNull() {
        listOf("abc", "12kg", "1,2,3", "NaN", "Infinity", "-Infinity", "1e309", "1f", "0x1.0p0").forEach { invalid ->
            listOf(
                "weight" to WarehouseIntakeInput(weight = invalid),
                "height" to WarehouseIntakeInput(height = invalid),
                "length" to WarehouseIntakeInput(length = invalid),
                "width" to WarehouseIntakeInput(width = invalid)
            ).forEach { (field, input) -> assertInvalid(field) { input.payload(photos, null, creationDate) } }
        }
    }

    @Test fun stockMustBeAnExactSupportedInteger() {
        listOf("1.5", "2147483648", "-2147483649", "2147483647.0000001", "NaN", "Infinity", "1e309", "many").forEach {
            assertInvalid("cargoStock") { WarehouseIntakeInput(cargoStock = it).payload(photos, null, creationDate) }
        }
        assertEquals(Int.MAX_VALUE, WarehouseIntakeInput(cargoStock = "2147483647").payload(photos, null, creationDate)["cargoStock"])
        assertEquals(Int.MIN_VALUE, WarehouseIntakeInput(cargoStock = "-2147483648").payload(photos, null, creationDate)["cargoStock"])
    }

    @Test fun desiUsesMetricDimensionsWithoutApplyingAnImperialConversion() {
        assertEquals(1.2, WarehouseIntakeInput(length = "10", width = "20", height = "30").desi(), 0.000001)
        assertEquals(0.6, WarehouseIntakeInput(length = " 2,5 ", width = "40", height = "30").desi(), 0.000001)
        assertEquals(-1.2, WarehouseIntakeInput(length = "-10", width = "20", height = "30").desi(), 0.000001)
    }

    @Test fun desiIsZeroForMissingInvalidOrOverflowingDimensions() {
        assertEquals(0.0, WarehouseIntakeInput().desi(), 0.0)
        assertEquals(0.0, WarehouseIntakeInput(length = "10", width = "20").desi(), 0.0)
        assertEquals(0.0, WarehouseIntakeInput(length = "NaN", width = "20", height = "30").desi(), 0.0)
        assertEquals(0.0, WarehouseIntakeInput(length = "1e308", width = "20", height = "30").desi(), 0.0)
    }

    @Test fun poundsToKilogramsUsesTheWebFactorAndTwoDecimalPlaces() {
        assertNull(WarehouseIntakeInput().weightInKilograms())
        assertEquals("4.54", WarehouseIntakeInput(weight = "10").weightInKilograms())
        assertEquals("1.13", WarehouseIntakeInput(weight = " 2,5 ").weightInKilograms())
        assertEquals("0.00", WarehouseIntakeInput(weight = "0").weightInKilograms())
        assertEquals("-4.54", WarehouseIntakeInput(weight = "-10").weightInKilograms())
        assertInvalid("weight") { WarehouseIntakeInput(weight = "NaN").weightInKilograms() }
    }

    private fun assertInvalid(field: String, action: () -> Any?) {
        try {
            action()
            fail("Expected validation failure for $field")
        } catch (error: WarehouseIntakeValidationException) {
            assertEquals(field, error.field)
            assertFalse(error.message.isNullOrBlank())
        }
    }
}
