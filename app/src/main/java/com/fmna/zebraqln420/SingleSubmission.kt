package com.fmna.zebraqln420

/** Main-thread request owner. A completed receipt stays locked until the UI consumes it. */
class SingleSubmission<Q, R>(
    private val send: (Q, (Result<R>) -> Unit) -> Unit,
    private val changed: () -> Unit
) {
    data class Receipt<Q, R>(val request: Q, val result: Result<R>? = null)
    var receipt: Receipt<Q, R>? = null
        private set

    fun submit(request: Q) {
        if (receipt != null) return
        val pending = Receipt<Q, R>(request)
        receipt = pending
        changed()
        send(request) { result ->
            if (receipt === pending) {
                receipt = pending.copy(result = result)
                changed()
            }
        }
    }

    fun acknowledge() {
        if (receipt?.result != null) {
            receipt = null
            changed()
        }
    }
}
