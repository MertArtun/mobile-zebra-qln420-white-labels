package com.fmna.zebraqln420

import android.util.Base64
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.min

/** Dedicated authenticated HTTP client; no device Ollama address or worker credential. */
internal class AutoFsApi {
    class Operation(timeoutMs: Long) {
        @Volatile var cancelled = false; private set
        @Volatile var connection: HttpURLConnection? = null
        private val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        private val timeout = timer.schedule({ cancel() }, timeoutMs, TimeUnit.MILLISECONDS)
        fun remaining(): Int {
            if (cancelled) throw CancellationException("cancelled")
            val left = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime())
            if (left <= 0) throw AutoFsReadException("timeout")
            return left.coerceAtMost(Int.MAX_VALUE.toLong()).toInt().coerceAtLeast(1)
        }
        fun cancel() { cancelled = true; connection?.disconnect() }
        fun finish() { timeout.cancel(false); connection = null }
    }

    fun checkPhoto(dataUrl: String, token: String, operation: Operation, stage: (String) -> Unit): AutoFsPhotoResult {
        var jobId: String? = null
        var terminal = false
        try {
            stage("preparing")
            val marker = dataUrl.indexOf(";base64,")
            if (!dataUrl.startsWith("data:image/") || marker < 0 || dataUrl.length > 12 * 1024 * 1024)
                throw AutoFsReadException("invalid_file")
            val contentType = dataUrl.substring(5, marker)
            if (contentType !in setOf("image/jpeg", "image/png", "image/webp")) throw AutoFsReadException("invalid_file")
            val bytes = try { Base64.decode(dataUrl.substring(marker + 8), Base64.DEFAULT) }
                catch (_: IllegalArgumentException) { throw AutoFsReadException("invalid_file") }
            if (bytes.isEmpty() || bytes.size > 8 * 1024 * 1024) throw AutoFsReadException("invalid_file")
            val boundary = "fmna-${UUID.randomUUID()}"
            val start = "--$boundary\r\nContent-Disposition: form-data; name=\"photo\"; filename=\"label.jpg\"\r\nContent-Type: $contentType\r\n\r\n".toByteArray()
            val end = "\r\n--$boundary--\r\n".toByteArray()
            var snapshot = request(JOBS, "POST", token, start + bytes + end,
                "multipart/form-data; boundary=$boundary", operation)
            val createdId = snapshot.optString("jobId")
            if (!Regex("^[a-fA-F0-9-]{36}$").matches(createdId)) throw AutoFsReadException("read_error")
            jobId = createdId
            while (true) {
                operation.remaining()
                if (snapshot.optString("jobId") != jobId) throw AutoFsReadException("read_error")
                when (val status = snapshot.optString("status")) {
                    "completed" -> {
                        val result = parsePhotoResult(snapshot.optJSONObject("result"))
                        terminal = true
                        return result
                    }
                    "failed", "cancelled" -> { terminal = true; throw AutoFsReadException(mapError(snapshot.optString("errorCode"))) }
                    "queued", "processing" -> stage(status)
                    else -> throw AutoFsReadException("read_error")
                }
                Thread.sleep(min(2_000, operation.remaining()).toLong())
                operation.remaining()
                try { snapshot = request("$JOBS/$jobId", "GET", token, null, null, operation) }
                catch (error: IOException) {
                    // A failed GET can be retried; creation and cancellation are never replayed.
                    operation.remaining()
                }
            }
        } finally {
            operation.finish()
            if (!terminal && jobId != null) {
                val capturedId = jobId
                cleanup.execute {
                    val cancel = Operation(5_000)
                    try { request("$JOBS/$capturedId", "DELETE", token, null, null, cancel) }
                    catch (_: Exception) { /* The bounded server TTL is the final cleanup fallback. */ }
                    finally { cancel.finish() }
                }
            }
        }
    }

    fun createPackage(payload: JSONObject, token: String): JSONObject = jsonRequest(
        "/LaredoWarehouse/addpackagewarehouse", payload, token, 45_000)

    fun decideLabel(identity: AutoFsIdentity, token: String): AutoFsLabelDecision {
        val body = JSONObject().put("expectedBoxId", identity.boxId)
            .put("expectedOrderId", identity.orderId ?: JSONObject.NULL)
        val result = jsonRequest("/LaredoWarehouse/${identity.id}/intake-auto-label", body, token, 120_000)
        val returned = parseIdentity(result) ?: throw IllegalArgumentException("invalid_intake_label_identity")
        return AutoFsLabelDecision(result.optString("outcome"), returned, nullableString(result, "shippingLabel"),
            nullableString(result, "carrierName"), nullableString(result, "reason")).validate(identity)
    }

    private fun jsonRequest(path: String, body: JSONObject, token: String, timeout: Long): JSONObject {
        val operation = Operation(timeout)
        return try { request(path, "POST", token, body.toString().toByteArray(), "application/json; charset=utf-8", operation) }
        finally { operation.finish() }
    }

    private fun request(path: String, method: String, token: String, body: ByteArray?, contentType: String?, operation: Operation): JSONObject {
        if (token.isBlank()) throw AutoFsReadException("auth_required")
        val connection = (URL(ApiClient.BASE_URL + path).openConnection() as HttpURLConnection)
        operation.connection = connection
        try {
            val remaining = operation.remaining()
            connection.requestMethod = method
            connection.connectTimeout = min(15_000, remaining)
            connection.readTimeout = remaining
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Cache-Control", "no-store")
            connection.instanceFollowRedirects = false
            if (body != null) {
                connection.setRequestProperty("Content-Type", contentType)
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { reader ->
                val result = StringBuilder(); val buffer = CharArray(4096)
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    if (result.length + count > 1024 * 1024) throw IOException("API response too large")
                    result.append(buffer, 0, count)
                }
                result.toString()
            }.orEmpty()
            val json = if (text.isBlank()) JSONObject() else runCatching { JSONObject(text) }.getOrNull()
            if (status !in 200..299) {
                val code = when (status) {
                    401, 403 -> "auth_required"
                    404, 410 -> "job_expired"
                    413, 415 -> "invalid_file"
                    429 -> "queue_full"
                    else -> mapError(json?.optString("errorCode").orEmpty())
                }
                throw ApiException(status, json?.optStringAny("message", "Message")?.takeIf { it.isNotBlank() } ?: code, json)
            }
            return json ?: throw AutoFsReadException("read_error")
        } finally { operation.connection = null; connection.disconnect() }
    }

    companion object {
        private const val JOBS = "/LaredoWarehouse/fs-photo-check/jobs"
        private val timer = Executors.newSingleThreadScheduledExecutor()
        private val cleanup = Executors.newSingleThreadExecutor()
        fun mapError(code: String): String = when (code) {
            "ollama_unavailable" -> "worker_unavailable"
            "read_timeout", "worker_timeout" -> "timeout"
            "invalid_photo" -> "invalid_file"
            "auth_required", "worker_unavailable", "queue_full", "timeout", "job_expired", "invalid_file", "verification_unavailable" -> code
            else -> "read_error"
        }

        fun nullableString(json: JSONObject, name: String): String? =
            if (!json.has(name) || json.isNull(name)) null else json.get(name) as? String

        fun parseIdentity(json: JSONObject): AutoFsIdentity? {
            fun field(lower: String, upper: String) = if (json.has(lower)) lower else upper
            fun id(name: String): Int? = json.opt(name)?.toString()?.takeIf { Regex("^[1-9][0-9]*$").matches(it) }?.toIntOrNull()
            val id = id(field("id", "Id")) ?: return null
            val box = id(field("boxId", "BoxId")) ?: return null
            val orderKey = field("orderId", "OrderId")
            if (!json.has(orderKey) || (!json.isNull(orderKey) && json.opt(orderKey) !is String)) return null
            return AutoFsIdentity(id, box, nullableString(json, orderKey))
        }

        fun createdEntity(response: JSONObject): JSONObject {
            val root = response.optJSONObjectAny("data", "Data") ?: response
            return root.optJSONObjectAny("newEntity", "NewEntity") ?: root
        }

        fun parsePhotoResult(json: JSONObject?): AutoFsPhotoResult {
            requireNotNull(json) { "read_error" }
            val array = json.optJSONArray("fsCodes") ?: throw AutoFsReadException("read_error")
            if (array.length() > 20) throw AutoFsReadException("read_error")
            val codes = (0 until array.length()).map {
                (array.opt(it) as? String)?.takeIf { value -> Regex("^FS[0-9]{6,30}$").matches(value) }
                    ?: throw AutoFsReadException("read_error")
            }.distinct()
            val status = json.optString("status")
            val coherent = when (status) { "detected" -> codes.size == 1; "multiple" -> codes.size > 1; "not_detected", "unreadable" -> codes.isEmpty(); else -> false }
            if (!coherent) throw AutoFsReadException("read_error")
            val verification = json.optJSONObject("verification")?.let { value ->
                val verified = value.opt("verified") as? Boolean ?: throw AutoFsReadException("read_error")
                val reason = value.optString("reason")
                val observed = nullableString(value, "observedCustomerName")
                val customer = nullableString(value, "customerName")
                if (status != "detected" || reason !in setOf("matched", "order_not_found", "customer_name_missing", "customer_name_mismatch", "customer_not_found")
                    || verified != (reason == "matched") || (observed?.length ?: 0) > 500 || (customer?.length ?: 0) > 500
                    || (verified && (observed.isNullOrBlank() || customer.isNullOrBlank()))) throw AutoFsReadException("read_error")
                AutoFsVerification(verified, reason, observed, customer)
            }
            return AutoFsPhotoResult(status, codes, verification)
        }
    }
}

internal class AutoFsReadException(val code: String) : Exception(code)
