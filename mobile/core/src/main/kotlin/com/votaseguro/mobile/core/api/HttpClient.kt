package com.votaseguro.mobile.core.api

import java.io.IOException
import java.util.UUID
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Small JSON client shared by the service APIs. Every call carries an X-Transaction-Id so the
 * request can be traced in the service logs, and error bodies become [ApiException].
 */
class HttpClient(
    private val okHttp: OkHttpClient = OkHttpClient(),
    private val transactionIds: () -> String = { UUID.randomUUID().toString() },
) {

    internal val json = Json {
        ignoreUnknownKeys = true
        // Fields with a default value (such as clientType = MOBILE) must still be sent.
        encodeDefaults = true
    }

    fun <T> get(url: String, token: String?, responseSerializer: KSerializer<T>): T =
        execute(Request.Builder().url(url).get(), token, responseSerializer)

    fun <B, T> post(url: String, token: String?, body: B, bodySerializer: KSerializer<B>,
                    responseSerializer: KSerializer<T>): T =
        execute(Request.Builder().url(url).post(encode(body, bodySerializer)), token, responseSerializer)

    fun <B, T> patch(url: String, token: String?, body: B, bodySerializer: KSerializer<B>,
                     responseSerializer: KSerializer<T>): T =
        execute(Request.Builder().url(url).patch(encode(body, bodySerializer)), token, responseSerializer)

    /**
     * POST without a body, for heartbeat, refresh and logout. [responseSerializer] null means the answer has no
     * body (204).
     */
    fun <T> postEmpty(url: String, token: String?, responseSerializer: KSerializer<T>?): T? =
        executeRaw(Request.Builder().url(url).post(ByteArray(0).toRequestBody(null)), token) { text ->
            responseSerializer?.let { json.decodeFromString(it, text) }
        }

    private fun <B> encode(body: B, serializer: KSerializer<B>) =
        json.encodeToString(serializer, body).toRequestBody(JSON_MEDIA_TYPE)

    private fun <T> execute(builder: Request.Builder, token: String?, responseSerializer: KSerializer<T>): T =
        executeRaw(builder, token) { text -> json.decodeFromString(responseSerializer, text) }

    private fun <T> executeRaw(builder: Request.Builder, token: String?, decode: (String) -> T): T {
        val transactionId = transactionIds()
        builder.header("Accept", "application/json").header(TRANSACTION_HEADER, transactionId)
        if (token != null) {
            builder.header("Authorization", "Bearer $token")
        }
        try {
            okHttp.newCall(builder.build()).execute().use { response ->
                val text = response.body.string()
                if (!response.isSuccessful) {
                    throw toApiException(response.code, text, response.header(TRANSACTION_HEADER) ?: transactionId)
                }
                return decode(text)
            }
        } catch (ex: IOException) {
            throw ConnectionException(ex)
        }
    }

    private fun toApiException(status: Int, body: String, transactionId: String): ApiException {
        val problem = runCatching { json.decodeFromString(Problem.serializer(), body) }.getOrNull()
        return ApiException(
            status = status,
            code = problem?.code,
            detail = problem?.detail,
            fields = problem?.fields ?: emptyList(),
            transactionId = transactionId,
        )
    }

    @Serializable
    private data class Problem(
        val code: String? = null,
        val detail: String? = null,
        val fields: List<String>? = null,
    )

    companion object {
        const val TRANSACTION_HEADER = "X-Transaction-Id"
        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}
