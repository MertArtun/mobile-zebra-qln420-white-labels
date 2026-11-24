package com.fmna.zebraqln420

import android.os.Handler
import android.os.Looper
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import org.json.JSONObject
import java.util.concurrent.CancellationException
import java.util.concurrent.Executors

data class AutoFsSaveReceipt(val payload: JSONObject, val boxId: String, val identity: AutoFsIdentity?,
    val label: AutoFsLabelDecision?, val reason: String?)

data class AutoFsIntakeState(
    val orderId: String = "",
    val photoPhase: String = "idle",
    val photoResult: AutoFsPhotoResult? = null,
    val photoError: String? = null,
    val applied: Boolean = false,
    val blockedReason: String? = null,
    val savePhase: String = "idle",
    val saveError: String? = null,
    val receipt: AutoFsSaveReceipt? = null
) {
    val busy get() = savePhase in setOf("saving", "duplicate", "checking_label", "completed")
    val reading get() = photoPhase in setOf("preparing", "queued", "processing")
}

/** Oto FS's requests/receipt survive Activity recreation, independently of the legacy intake. */
class AutoFsIntakeViewModel : ViewModel() {
    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newFixedThreadPool(2)
    private val api = AutoFsApi()
    private val policy = AutoFsOrderPolicy()
    private val saveGuard = AutoFsSaveGuard()
    private val mutable = MutableLiveData(AutoFsIntakeState())
    val state: LiveData<AutoFsIntakeState> = mutable
    private var photo: String? = null
    private var photoToken: String? = null
    private var photoOperation: AutoFsApi.Operation? = null
    private var submittedPayload: JSONObject? = null
    private var submittedToken: String? = null
    private var previewOpenedClaimed = false
    @Volatile private var cleared = false

    fun setOrderId(value: String) {
        if (saveGuard.busy) return
        policy.manualEdit(value)
        publish()
    }

    fun setLabelPhoto(dataUrl: String?, token: String) {
        if (saveGuard.busy || (photo == dataUrl && photoToken == token)) return
        photo = dataUrl
        photoToken = token
        readPhoto()
    }

    fun retryPhoto(token: String) {
        if (saveGuard.busy || photo == null) return
        photoToken = token
        readPhoto()
    }

    private fun readPhoto() {
        photoOperation?.cancel()
        val revision = policy.changePhoto()
        val data = photo
        val token = photoToken.orEmpty()
        mutable.value = current().copy(photoPhase = if (data == null) "idle" else "preparing",
            photoResult = null, photoError = null)
        publish()
        if (data == null) return
        val operation = AutoFsApi.Operation(4 * 60_000L)
        photoOperation = operation
        executor.execute {
            val result = runCatching { api.checkPhoto(data, token, operation) { phase ->
                deliver { if (policy.isCurrent(revision)) mutable.value = current().copy(photoPhase = phase) }
            } }
            deliver {
                if (!policy.isCurrent(revision)) return@deliver
                photoOperation = null
                result.onSuccess { value ->
                    policy.accept(revision, value, saveGuard.busy)
                    mutable.value = current().copy(photoPhase = "ready", photoResult = value, photoError = null)
                    publish()
                }.onFailure { error ->
                    mutable.value = current().copy(photoPhase = "error", photoError = photoError(error))
                }
            }
        }
    }

    /** Returns false for duplicate taps or while an unanswered photo read owns an empty FS. */
    fun save(payload: JSONObject, token: String): Boolean {
        if (current().reading && policy.orderId.isBlank()) return false
        if (!saveGuard.begin()) return false
        previewOpenedClaimed = false
        submittedPayload = JSONObject(payload.toString())
        submittedToken = token
        photoOperation?.cancel(); photoOperation = null; policy.invalidate()
        mutable.value = current().copy(savePhase = "saving", saveError = null, receipt = null,
            photoPhase = if (current().reading) "idle" else current().photoPhase)
        executeCreate(force = false)
        return true
    }

    fun confirmDuplicate() {
        if (!saveGuard.confirmDuplicate()) return
        mutable.value = current().copy(savePhase = "saving", saveError = null)
        executeCreate(force = true)
    }

    fun dismissDuplicate() {
        if (saveGuard.phase != "duplicate") return
        saveGuard.consume(); submittedPayload = null; submittedToken = null
        mutable.value = current().copy(savePhase = "idle", saveError = null)
    }

    private fun executeCreate(force: Boolean) {
        val payload = JSONObject(requireNotNull(submittedPayload).toString())
        val token = requireNotNull(submittedToken)
        if (force) payload.put("forceAdd", true)
        executor.execute {
            val created = runCatching { api.createPackage(payload, token) }
            created.onFailure { error -> deliver {
                if (!force && error is ApiException && error.status == 409 && error.body?.optBoolean("duplicate") == true) {
                    saveGuard.duplicate()
                    mutable.value = current().copy(savePhase = "duplicate", saveError = error.message)
                } else {
                    saveGuard.failed()
                    mutable.value = current().copy(savePhase = "failed", saveError = error.message ?: "Package could not be saved.")
                }
            } }
            created.onSuccess { response ->
                // From this point on, failures produce a saved receipt and NEVER a create retry.
                val entity = AutoFsApi.createdEntity(response)
                val identity = AutoFsApi.parseIdentity(entity)
                val boxId = entity.optStringAny("boxId", "BoxId", "boxID", "BoxID")
                    .takeIf { Regex("^[1-9][0-9]*$").matches(it) }.orEmpty()
                deliver { saveGuard.created(); mutable.value = current().copy(savePhase = "checking_label") }
                var reason: String? = null
                val decision = if (identity == null) {
                    reason = if (boxId.isBlank()) "Package saved, but its Box ID is missing. Check inventory; do not save again."
                        else "Package saved. Automatic label identity could not be confirmed; use its QR."
                    null
                } else runCatching { api.decideLabel(identity, token) }.getOrElse {
                    reason = "Package saved. Automatic label could not be confirmed; use its QR."
                    null
                }
                val receipt = AutoFsSaveReceipt(payload, boxId, identity,
                    decision?.takeIf { it.outcome == "label" }, reason ?: decision?.reason)
                deliver {
                    saveGuard.complete()
                    mutable.value = current().copy(savePhase = "completed", receipt = receipt, saveError = null)
                }
            }
        }
    }

    fun isForSession(token: String) = submittedToken == null || submittedToken == token

    /** A recreated preview belongs to the same receipt and must not increment opened again. */
    fun claimPreviewOpened(): Boolean {
        if (saveGuard.phase != "completed" || current().receipt == null || previewOpenedClaimed) return false
        previewOpenedClaimed = true
        return true
    }

    fun consumeSaveResult() {
        if (saveGuard.phase !in setOf("completed", "failed")) return
        previewOpenedClaimed = false
        saveGuard.consume(); submittedPayload = null; submittedToken = null
        mutable.value = current().copy(savePhase = "idle", saveError = null, receipt = null)
    }

    fun reset() {
        if (saveGuard.busy) return
        previewOpenedClaimed = false
        photoOperation?.cancel(); photoOperation = null
        photo = null; photoToken = null; policy.reset()
        saveGuard.consume(); submittedPayload = null; submittedToken = null
        mutable.value = AutoFsIntakeState()
    }

    /** Leaving the page cancels only the disposable photo read, never an accepted save. */
    fun cancelPhoto() {
        photoOperation?.cancel(); photoOperation = null; policy.invalidate()
        if (current().reading) mutable.value = current().copy(photoPhase = "idle")
    }

    private fun current() = mutable.value ?: AutoFsIntakeState()
    private fun publish() { mutable.value = current().copy(orderId = policy.orderId, applied = policy.applied, blockedReason = policy.blockedReason) }
    private fun deliver(action: () -> Unit) { if (!cleared) main.post { if (!cleared) action() } }
    private fun photoError(error: Throwable): String = when (error) {
        is AutoFsReadException -> error.code
        is CancellationException -> "timeout"
        is ApiException -> when (error.status) {
            401, 403 -> "auth_required"; 404, 410 -> "job_expired"; 413, 415 -> "invalid_file"; 429 -> "queue_full"
            else -> AutoFsApi.mapError(error.body?.optString("errorCode") ?: error.message.orEmpty())
        }
        else -> "read_error"
    }

    override fun onCleared() {
        cleared = true; photoOperation?.cancel(); executor.shutdown(); main.removeCallbacksAndMessages(null)
        super.onCleared()
    }
}
