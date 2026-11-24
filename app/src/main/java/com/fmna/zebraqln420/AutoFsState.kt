package com.fmna.zebraqln420

import java.net.URI

data class AutoFsVerification(val verified: Boolean, val reason: String,
    val observedCustomerName: String?, val customerName: String?)
data class AutoFsPhotoResult(val status: String, val fsCodes: List<String>, val verification: AutoFsVerification?)
data class AutoFsIdentity(val id: Int, val boxId: Int, val orderId: String?)
data class AutoFsLabelDecision(val outcome: String, val identity: AutoFsIdentity,
    val shippingLabel: String?, val carrierName: String?, val reason: String?) {
    fun validate(expected: AutoFsIdentity): AutoFsLabelDecision {
        require(identity == expected && outcome in setOf("qr", "label")) { "stale_intake_label_result" }
        if (outcome == "label") {
            require(!identity.orderId.isNullOrBlank() && !shippingLabel.isNullOrBlank()) { "invalid_intake_label_result" }
            val uri = URI(shippingLabel)
            require(uri.scheme?.lowercase() in setOf("http", "https") && !uri.host.isNullOrBlank() && uri.userInfo == null) {
                "invalid_intake_label_url"
            }
        }
        return this
    }
}

/** Only the UI's current photo and untouched empty FS field may accept a verified result. */
internal class AutoFsOrderPolicy {
    data class Operation(val generation: Long, val manualRevision: Long)
    var orderId = ""; private set
    var applied = false; private set
    var blockedReason: String? = null; private set
    private var generation = 0L
    private var manualRevision = 0L
    private var ownedCode: String? = null

    fun manualEdit(value: String) {
        manualRevision++
        orderId = value
        ownedCode = null
        if (applied) blockedReason = "manual"
        applied = false
    }

    fun changePhoto(): Operation {
        generation++
        if (ownedCode != null && orderId == ownedCode) orderId = ""
        ownedCode = null
        applied = false
        blockedReason = null
        return Operation(generation, manualRevision)
    }

    fun isCurrent(operation: Operation) = operation.generation == generation
    fun invalidate() { generation++ }

    fun accept(operation: Operation, result: AutoFsPhotoResult, saving: Boolean): Boolean {
        if (!isCurrent(operation)) return false
        applied = false
        blockedReason = null
        if (result.status == "detected" && result.fsCodes.size == 1 && result.verification?.verified == true) {
            val code = result.fsCodes.single()
            if (!Regex("^FS[0-9]{6,8}$").matches(code)) blockedReason = "unsupported_format"
            else if (operation.manualRevision != manualRevision || orderId.isNotBlank() || saving) blockedReason = "manual"
            else { orderId = code; ownedCode = code; applied = true }
        }
        return true
    }

    fun reset() { generation++; manualRevision++; orderId = ""; ownedCode = null; applied = false; blockedReason = null }
}

/** A successful creation is a receipt, even when a later label lookup fails. */
internal class AutoFsSaveGuard {
    var phase = "idle"; private set
    val busy get() = phase in setOf("saving", "duplicate", "checking_label", "completed")
    fun begin(): Boolean {
        if (busy) return false
        phase = "saving"
        return true
    }
    fun duplicate() { check(phase == "saving"); phase = "duplicate" }
    fun confirmDuplicate(): Boolean {
        if (phase != "duplicate") return false
        phase = "saving"
        return true
    }
    fun created() { check(phase == "saving"); phase = "checking_label" }
    fun complete() { check(phase == "checking_label"); phase = "completed" }
    fun failed() { check(phase == "saving"); phase = "failed" }
    fun consume() { if (phase in setOf("completed", "failed", "duplicate")) phase = "idle" }
}
