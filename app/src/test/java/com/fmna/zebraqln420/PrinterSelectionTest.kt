package com.fmna.zebraqln420

import org.junit.Assert.assertEquals
import org.junit.Test

class PrinterSelectionTest {
    @Test fun savedPrinterWinsOverAnotherLiveConnection() {
        assertEquals(1, PrinterSelection.preferredIndex(listOf("AA:01", "AA:02"), "AA:02", "AA:01"))
    }

    @Test fun selectionFollowsAddressWhenPairedDevicesChangeOrder() {
        assertEquals(0, PrinterSelection.preferredIndex(listOf("AA:02", "AA:01"), "AA:02", null))
        assertEquals(1, PrinterSelection.preferredIndex(listOf("AA:01", "AA:02"), "aa:02", null))
    }

    @Test fun appReopenKeepsSavedPrinterWithoutLiveSocket() {
        assertEquals(1, PrinterSelection.preferredIndex(listOf("AA:01", "AA:02"), "AA:02", null))
    }

    @Test fun removedSavedPrinterDoesNotSilentlySelectAnother() {
        assertEquals(-1, PrinterSelection.preferredIndex(listOf("AA:01"), "AA:02", "AA:01"))
    }

    @Test fun firstUseChoosesExistingConnectionOrFirstPairedDevice() {
        assertEquals(1, PrinterSelection.preferredIndex(listOf("AA:01", "AA:02"), null, "AA:02"))
        assertEquals(0, PrinterSelection.preferredIndex(listOf("AA:01", "AA:02"), null, null))
    }

    @Test fun noPairedDevicesHasNoSelection() {
        assertEquals(-1, PrinterSelection.preferredIndex(emptyList(), "AA:02", null))
        assertEquals(-1, PrinterSelection.preferredIndex(emptyList(), null, null))
    }
}
