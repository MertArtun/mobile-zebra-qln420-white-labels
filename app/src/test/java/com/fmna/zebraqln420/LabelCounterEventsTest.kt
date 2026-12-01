package com.fmna.zebraqln420

import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class LabelCounterEventsTest {
    private val shipping = LabelJob(
        boxId = "114006", url = "https://labels.example/label.pdf?key=A%2Bb",
        warehouseId = 42, orderId = "FS844169"
    )

    @Test fun openingReportsOncePerPreviewAndUsesWarehouseRowId() {
        val fixture = Fixture(shipping)
        assertTrue(fixture.requests.isEmpty()) // Lookup/render have not displayed a preview.
        repeat(3) { fixture.events.previewShown() }
        assertEquals(1, fixture.requests.size)
        assertEquals("/LaredoWarehouse/increment-label-opened?id=42", fixture.requests.single().path)
        assertNull(fixture.requests.single().body)
        val reopened = Fixture(shipping)
        reopened.events.previewShown()
        assertEquals(1, reopened.requests.size)
    }

    @Test fun failedOrCancelledPrintDoesNotIncrementButNextSuccessfulAttemptDoes() {
        val fixture = Fixture(shipping)
        fixture.events.printFinished(Result.failure(IOException("Bluetooth disconnected")))
        assertTrue(fixture.requests.isEmpty())
        fixture.events.printFinished(Result.success(Unit))
        val request = fixture.requests.single()
        assertEquals("/LaredoWarehouse/increment-label-printed?id=42", request.path)
        assertEquals(mapOf("expectedOrderId" to "FS844169",
            "expectedShippingLabel" to shipping.url), request.body)
    }

    @Test fun pendingOpenConfirmationDoesNotDelayPrintConfirmation() {
        val fixture = Fixture(shipping)
        fixture.events.previewShown()
        fixture.events.printFinished(Result.success(Unit))
        assertEquals(2, fixture.requests.size)
        fixture.requests[1].finish(Result.success(Unit))
        fixture.requests[0].finish(Result.success(Unit))
        assertTrue(fixture.failures.isEmpty())
    }

    @Test fun counterTimeoutIsReportedWithoutRetryingOrRecountingTheSamePreview() {
        val fixture = Fixture(shipping)
        val timeout = IOException("Response lost after possible commit")
        fixture.events.previewShown()
        fixture.requests.single().finish(Result.failure(timeout))
        fixture.events.previewShown()
        assertEquals(1, fixture.requests.size)
        assertEquals(LabelCounterEvents.Event.OPENED to timeout, fixture.failures.single())
        fixture.events.printFinished(Result.success(Unit))
        fixture.requests.last().finish(Result.failure(timeout))
        assertEquals(2, fixture.requests.size)
        assertEquals(LabelCounterEvents.Event.PRINTED to timeout, fixture.failures.last())
    }

    @Test fun eachExplicitSuccessfulPrintActionReportsOnce() {
        val fixture = Fixture(shipping)
        repeat(2) { fixture.events.printFinished(Result.success(Unit)) }
        assertEquals(2, fixture.requests.size)
        assertTrue(fixture.requests.all { it.path.endsWith("increment-label-printed?id=42") })
    }

    @Test fun returnPreviewCountsOpeningButNotOutboundShippingPrint() {
        val fixture = Fixture(shipping.copy(isCustomerReturn = true,
            url = "/LaredoWarehouse/customer-return-label-file?boxId=114006"))
        fixture.events.previewShown()
        fixture.events.printFinished(Result.success(Unit))
        assertEquals(1, fixture.requests.size)
        assertTrue(fixture.requests.single().path.contains("increment-label-opened"))
        assertTrue(fixture.failures.isEmpty())
    }

    @Test fun missingMetadataIsReportedWithoutGuessingBoxIdAsRowId() {
        listOf(shipping.copy(warehouseId = null), shipping.copy(warehouseId = 0)).forEach { job ->
            val fixture = Fixture(job)
            fixture.events.previewShown()
            fixture.events.printFinished(Result.success(Unit))
            assertTrue(fixture.requests.isEmpty())
            assertEquals(2, fixture.failures.size)
        }
        listOf(shipping.copy(orderId = " "), shipping.copy(url = " ")).forEach { job ->
            val fixture = Fixture(job)
            fixture.events.printFinished(Result.success(Unit))
            assertTrue(fixture.requests.isEmpty())
            assertEquals(LabelCounterEvents.Event.PRINTED, fixture.failures.single().first)
        }
    }

    @Test fun synchronousTransportFailureDoesNotEscapeIntoPreviewOrPrinterFlow() {
        val error = IOException("Cannot enqueue counter")
        val failures = mutableListOf<Pair<LabelCounterEvents.Event, Throwable>>()
        val events = LabelCounterEvents(shipping, { _, _, _ -> throw error },
            { event, failure -> failures += event to failure })
        events.previewShown()
        events.printFinished(Result.success(Unit))
        assertEquals(listOf(LabelCounterEvents.Event.OPENED to error,
            LabelCounterEvents.Event.PRINTED to error), failures)
    }

    private data class Request(val path: String, val body: Map<String, String>?,
        val finish: (Result<Unit>) -> Unit)

    private class Fixture(job: LabelJob) {
        val requests = mutableListOf<Request>()
        val failures = mutableListOf<Pair<LabelCounterEvents.Event, Throwable>>()
        val events = LabelCounterEvents(job,
            { path, body, finish -> requests += Request(path, body, finish) },
            { event, error -> failures += event to error })
    }
}
