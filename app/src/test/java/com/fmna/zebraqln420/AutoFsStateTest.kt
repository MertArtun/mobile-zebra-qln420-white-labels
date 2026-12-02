package com.fmna.zebraqln420

import org.junit.Assert.*
import org.junit.Test

class AutoFsStateTest {
    private fun detected(code: String = "FS884516", verified: Boolean = true) = AutoFsPhotoResult("detected", listOf(code),
        AutoFsVerification(verified, if (verified) "matched" else "customer_name_mismatch", "YIGITCAN", "Yiğitcan"))

    @Test fun verifiedSingleFsFillsAnUntouchedEmptyField() {
        val policy = AutoFsOrderPolicy(); val operation = policy.changePhoto()
        assertTrue(policy.accept(operation, detected(), false))
        assertEquals("FS884516", policy.orderId); assertTrue(policy.applied)
    }

    @Test fun missingOrMismatchingCustomerNeverAutoFills() {
        for (result in listOf(detected(verified = false), AutoFsPhotoResult("detected", listOf("FS884516"), null))) {
            val policy = AutoFsOrderPolicy()
            policy.accept(policy.changePhoto(), result, false)
            assertEquals("", policy.orderId); assertFalse(policy.applied)
        }
    }

    @Test fun manualValueCannotBeOverwrittenByLatePhotoResult() {
        val policy = AutoFsOrderPolicy(); val operation = policy.changePhoto()
        policy.manualEdit("FS999999")
        policy.accept(operation, detected(), false)
        assertEquals("FS999999", policy.orderId); assertEquals("manual", policy.blockedReason)
    }

    @Test fun manualDeletionDuringReadIsNotRefilled() {
        val policy = AutoFsOrderPolicy(); val operation = policy.changePhoto()
        policy.manualEdit("FS999999"); policy.manualEdit("")
        policy.accept(operation, detected(), false)
        assertEquals("", policy.orderId); assertEquals("manual", policy.blockedReason)
    }

    @Test fun replacedPhotoRejectsEarlierResult() {
        val policy = AutoFsOrderPolicy(); val old = policy.changePhoto(); val fresh = policy.changePhoto()
        assertFalse(policy.accept(old, detected("FS999999"), false))
        assertTrue(policy.accept(fresh, detected(), false)); assertEquals("FS884516", policy.orderId)
    }

    @Test fun retakeClearsOnlyThePreviousAutomaticallyOwnedCode() {
        val policy = AutoFsOrderPolicy(); policy.accept(policy.changePhoto(), detected(), false)
        policy.changePhoto(); assertEquals("", policy.orderId)
        policy.accept(policy.changePhoto(), detected(), false)
        policy.manualEdit("FS884516")
        policy.changePhoto(); assertEquals("FS884516", policy.orderId)
    }

    @Test fun multipleUnreadableAndNotDetectedDoNotFill() {
        val results = listOf(AutoFsPhotoResult("multiple", listOf("FS884516", "FS999999"), null),
            AutoFsPhotoResult("unreadable", emptyList(), null), AutoFsPhotoResult("not_detected", emptyList(), null))
        for (result in results) {
            val policy = AutoFsOrderPolicy(); policy.accept(policy.changePhoto(), result, false)
            assertEquals("", policy.orderId); assertFalse(policy.applied)
        }
    }

    @Test fun IntakeCodeLengthAllowsSixToEightDigitsOnly() {
        for (code in listOf("FS12345", "FS123456789", "FS12345A")) {
            val policy = AutoFsOrderPolicy(); policy.accept(policy.changePhoto(), detected(code), false)
            assertEquals("", policy.orderId); assertEquals("unsupported_format", policy.blockedReason)
        }
        val policy = AutoFsOrderPolicy(); policy.accept(policy.changePhoto(), detected("FS12345678"), false)
        assertEquals("FS12345678", policy.orderId)
    }

    @Test fun SavingAndResetInvalidateLateReaders() {
        val policy = AutoFsOrderPolicy(); val first = policy.changePhoto()
        policy.accept(first, detected(), true); assertEquals("", policy.orderId)
        val second = policy.changePhoto(); policy.invalidate()
        assertFalse(policy.accept(second, detected(), false))
        val third = policy.changePhoto(); policy.reset()
        assertFalse(policy.accept(third, detected(), false))
    }

    @Test fun RapidSaveAndRotationCannotStartAnotherCreation() {
        val guard = AutoFsSaveGuard(); assertTrue(guard.begin()); repeat(100) { assertFalse(guard.begin()) }
        guard.created(); repeat(100) { assertFalse(guard.begin()) }
        guard.complete(); assertFalse(guard.begin())
        guard.consume(); assertTrue(guard.begin())
    }

    @Test fun DuplicateRequiresExplicitConfirmationAndAllowsItOnlyOnce() {
        val guard = AutoFsSaveGuard(); guard.begin(); guard.duplicate()
        assertFalse(guard.begin()); assertTrue(guard.confirmDuplicate()); assertFalse(guard.confirmDuplicate())
        guard.created(); guard.complete(); assertFalse(guard.begin())
    }

    @Test fun DecliningDuplicateAndFailedCreateCanBeRetriedExplicitly() {
        val guard = AutoFsSaveGuard(); guard.begin(); guard.duplicate(); guard.consume()
        assertTrue(guard.begin()); guard.failed(); assertTrue(guard.begin())
    }

    @Test fun LabelDecisionMustUseTheSavedRowAndOrderNotEditableValues() {
        val saved = AutoFsIdentity(17, 126075, "FS884516")
        val decision = AutoFsLabelDecision("label", saved, "https://example.test/label.pdf", "imile", null)
        assertEquals(decision, decision.validate(saved))
        for (wrong in listOf(saved.copy(id = 126075), saved.copy(boxId = 17), saved.copy(orderId = "FS999999"))) {
            assertThrows(IllegalArgumentException::class.java) { decision.validate(wrong) }
        }
    }

    @Test fun LabelDecisionRejectsMissingOrderAndUnsafeUrls() {
        val saved = AutoFsIdentity(17, 126075, "FS884516")
        for (url in listOf("javascript:alert(1)", "file:///tmp/label.pdf", "https://user:pass@example.test/file.pdf", "https:///file")) {
            assertThrows(IllegalArgumentException::class.java) {
                AutoFsLabelDecision("label", saved, url, null, null).validate(saved)
            }
        }
        val noOrder = saved.copy(orderId = null)
        assertThrows(IllegalArgumentException::class.java) {
            AutoFsLabelDecision("label", noOrder, "https://example.test/label.pdf", null, null).validate(noOrder)
        }
        assertEquals("qr", AutoFsLabelDecision("qr", noOrder, null, null, "Review").validate(noOrder).outcome)
    }
}
