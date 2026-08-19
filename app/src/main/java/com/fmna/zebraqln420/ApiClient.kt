package com.fmna.zebraqln420

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class ApiException(val status: Int, message: String) : Exception(message)
data class BinaryResponse(val bytes: ByteArray, val contentType: String?)

class ApiClient {
    private val executor = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())
    @Volatile var token: String? = null

    fun login(email: String, password: String, callback: (Result<UserSession>) -> Unit) {
        val body = JSONObject().put("email", email).put("password", password)
        request("/auth/moderatorlogin", "POST", body) { result ->
            callback(result.mapCatching { root ->
                val data = root.optJSONObjectAny("data", "Data") ?: root
                val accessToken = data.optString("token").takeIf { it.isNotBlank() }
                    ?: throw ApiException(401, root.optStringAny("message", "Message").ifBlank { "Giriş bilgileri kabul edilmedi." })
                UserSession(
                    token = accessToken,
                    email = data.optString("email", email),
                    name = data.optStringAny("name", "userName", "username"),
                    role = data.optJSONArray("roles")?.optString(0)
                        ?: data.optString("role", "staff"),
                    expiration = data.optString("expiration")
                )
            })
        }
    }

    fun get(path: String, callback: (Result<JSONObject>) -> Unit) = request(path, callback = callback)

    fun postArray(path: String, body: JSONArray, callback: (Result<JSONObject>) -> Unit) {
        requestTextBody(path, "POST", body.toString(), callback)
    }

    fun download(urlOrPath: String, callback: (Result<BinaryResponse>) -> Unit) {
        executor.execute {
            val result = runCatching {
                val target = when {
                    urlOrPath.startsWith("http://", true) || urlOrPath.startsWith("https://", true) -> URL(urlOrPath)
                    urlOrPath.startsWith("/api/", true) -> URL("https://api.fmnaship.com$urlOrPath")
                    else -> URL(BASE_URL + if (urlOrPath.startsWith("/")) urlOrPath else "/$urlOrPath")
                }
                val connection = (target.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 20_000
                    readTimeout = 45_000
                    setRequestProperty("Accept", "application/pdf,image/png,image/jpeg,*/*")
                    if (target.host.equals("api.fmnaship.com", true)) {
                        token?.let { setRequestProperty("Authorization", "Bearer $it") }
                    }
                }
                val status = connection.responseCode
                if (status !in 200..299) {
                    val message = connection.errorStream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
                    connection.disconnect()
                    throw ApiException(status, message.ifBlank { "Etiket indirilemedi ($status)" })
                }
                val response = BinaryResponse(connection.inputStream.use { it.readBytes() }, connection.contentType)
                connection.disconnect()
                response
            }
            main.post { callback(result) }
        }
    }

    fun request(
        path: String,
        method: String = "GET",
        body: JSONObject? = null,
        callback: (Result<JSONObject>) -> Unit
    ) {
        requestTextBody(path, method, body?.toString(), callback)
    }

    private fun requestTextBody(
        path: String,
        method: String,
        bodyText: String?,
        callback: (Result<JSONObject>) -> Unit
    ) {
        executor.execute {
            val result = runCatching {
                val connection = (URL(BASE_URL + path).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    token?.let { setRequestProperty("Authorization", "Bearer $it") }
                    if (bodyText != null) {
                        doOutput = true
                        outputStream.use { it.write(bodyText.toByteArray(Charsets.UTF_8)) }
                    }
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
                connection.disconnect()
                if (status !in 200..299) {
                    val message = runCatching { JSONObject(text).optStringAny("message", "Message", "error") }
                        .getOrDefault("").ifBlank { "Sunucu hatası ($status)" }
                    throw ApiException(status, message)
                }
                if (text.isBlank()) JSONObject() else runCatching { JSONObject(text) }
                    .getOrElse { JSONObject().put("data", JSONArray(text)) }
            }
            main.post { callback(result) }
        }
    }

    companion object {
        const val BASE_URL = "https://api.fmnaship.com/api"
        fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
    }
}

fun JSONObject.optStringAny(vararg keys: String): String {
    for (key in keys) if (has(key) && !isNull(key)) return optString(key)
    return ""
}

fun JSONObject.optJSONObjectAny(vararg keys: String): JSONObject? {
    for (key in keys) optJSONObject(key)?.let { return it }
    return null
}

fun JSONObject.findArray(): JSONArray {
    optJSONArray("data")?.let { return it }
    optJSONArray("Data")?.let { return it }
    optJSONArray("items")?.let { return it }
    optJSONObjectAny("data", "Data")?.let { nested ->
        nested.optJSONArray("items")?.let { return it }
        nested.optJSONArray("data")?.let { return it }
    }
    return JSONArray()
}
