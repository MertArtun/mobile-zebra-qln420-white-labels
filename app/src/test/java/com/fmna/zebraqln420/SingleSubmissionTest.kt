package com.fmna.zebraqln420

import org.junit.Assert.*
import org.junit.Test

class SingleSubmissionTest {
    @Test fun rapidTapsSendOnceUntilTheReceiptIsConsumed() {
        val sent = mutableListOf<String>()
        lateinit var complete: (Result<Int>) -> Unit
        val submission = SingleSubmission<String, Int>({ request, callback ->
            sent += request
            complete = callback
        }, {})

        repeat(100) { submission.submit("same package") }
        assertEquals(listOf("same package"), sent)
        // Recreated screens cannot unlock a request that has not finished.
        submission.acknowledge()
        submission.submit("same package")
        assertEquals(1, sent.size)
        complete(Result.success(101))
        submission.submit("same package")
        assertEquals(1, sent.size)
        assertEquals(101, submission.receipt?.result?.getOrNull())
        submission.acknowledge()
        submission.submit("next package")
        assertEquals(listOf("same package", "next package"), sent)
    }

    @Test fun failureAllowsAnExplicitRetryButNeverAutomaticallyResends() {
        val callbacks = mutableListOf<(Result<Int>) -> Unit>()
        val submission = SingleSubmission<String, Int>({ _, callback -> callbacks += callback }, {})
        submission.submit("package")
        callbacks[0](Result.failure(IllegalStateException("connection lost")))
        assertEquals(1, callbacks.size)
        assertTrue(submission.receipt?.result?.isFailure == true)
        submission.acknowledge()
        submission.submit("package")
        assertEquals(2, callbacks.size)
        // A late callback from the old request must not release/overwrite the retry.
        callbacks[0](Result.success(100))
        assertNull(submission.receipt?.result)
        callbacks[1](Result.success(101))
        assertEquals(101, submission.receipt?.result?.getOrNull())
    }

    @Test fun observersSeeTheLockBeforeTheyCanTriggerAnotherSubmit() {
        var sends = 0
        lateinit var submission: SingleSubmission<String, Int>
        submission = SingleSubmission({ _, _ -> sends++ }, {
            submission.submit("reentrant tap")
        })
        submission.submit("first tap")
        assertEquals(1, sends)
        assertEquals("first tap", submission.receipt?.request)
    }
}
