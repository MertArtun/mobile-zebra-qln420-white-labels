package com.fmna.zebraqln420

/** One preview opening, with independent confirmations for each successful print action. */
internal class LabelCounterEvents(
    private val job: LabelJob,
    private val post: (String, Map<String, String>?, (Result<Unit>) -> Unit) -> Unit,
    private val onFailure: (Event, Throwable) -> Unit
) {
    enum class Event { OPENED, PRINTED }

    private var opened = false

    fun previewShown() {
        if (opened) return
        opened = true
        report(Event.OPENED)
    }

    fun printFinished(result: Result<Unit>) {
        if (result.isSuccess && !job.isCustomerReturn) report(Event.PRINTED)
    }

    private fun report(event: Event) {
        val id = job.warehouseId?.takeIf { it > 0 }
        if (id == null) {
            onFailure(event, IllegalArgumentException("Missing warehouse row ID for label counter"))
            return
        }
        val body = if (event == Event.PRINTED) {
            if (job.orderId.isNullOrBlank() || job.url.isBlank()) {
                onFailure(event, IllegalArgumentException("Missing printed-label confirmation"))
                return
            }
            mapOf("expectedOrderId" to job.orderId, "expectedShippingLabel" to job.url)
        } else null
        val operation = if (event == Event.OPENED) "opened" else "printed"
        // A timeout can follow a committed increment. Do not retry a non-idempotent POST.
        try {
            post("/LaredoWarehouse/increment-label-$operation?id=$id", body) { result ->
                result.onFailure { onFailure(event, it) }
            }
        } catch (error: Exception) {
            onFailure(event, error)
        }
    }
}
