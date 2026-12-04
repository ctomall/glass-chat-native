package com.ctomall.glassx.data

import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * HTTP client for the Rust bridge that listens on loopback inside the app process.
 *
 * The bridge is single-threaded and closes every connection, so requests are kept
 * small and never retried blindly (a retry would queue behind a slow one).
 */
class BridgeApi(private val baseUrl: String = "http://127.0.0.1:$PORT") {

    private val client = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(1, 20, TimeUnit.SECONDS))
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    @Throws(IOException::class)
    fun get(path: String): Response = execute(Request.Builder().url(baseUrl + path).get().build())

    @Throws(IOException::class)
    fun getJson(path: String): JSONObject = JSONObject(String(bytes(path)))

    @Throws(IOException::class)
    fun bytes(path: String): ByteArray = get(path).use { it.body.bytes() }

    @Throws(IOException::class)
    fun post(path: String, body: JSONObject?): JSONObject {
        val request = Request.Builder()
            .url(baseUrl + path)
            .post((body?.toString() ?: "{}").toRequestBody(JSON))
            .build()
        return JSONObject(String(execute(request).use { it.body.bytes() }))
    }

    /** Sends one media file through `/api/upload` (base64 JSON). Returns null on success. */
    fun upload(
        chat: String, kind: String, mimetype: String, name: String,
        caption: String, seconds: Int, data: ByteArray,
    ): String? {
        if (data.size > MAX_UPLOAD) return "文件太大（上限 ${MAX_UPLOAD / (1024 * 1024)} MB）"
        val body = JSONObject()
            .put("chat", chat)
            .put("kind", kind)
            .put("mimetype", mimetype)
            .put("name", name)
            .put("caption", caption)
            .put("seconds", seconds)
            .put("base64", java.util.Base64.getEncoder().encodeToString(data))
        return runCatching { post("/api/upload", body); null }.getOrElse { "发送失败：${it.message}" }
    }

    @Throws(IOException::class)
    private fun execute(request: Request): Response {
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            response.close()
            throw IOException("bridge HTTP ${response.code} for ${request.url.encodedPath}")
        }
        return response
    }

    companion object {
        /** Not 8788: the old app binds that port if both are installed. */
        const val PORT = 8790
        private val JSON = "application/json; charset=utf-8".toMediaType()
        private const val MAX_UPLOAD = 12 * 1024 * 1024

        fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }
}
