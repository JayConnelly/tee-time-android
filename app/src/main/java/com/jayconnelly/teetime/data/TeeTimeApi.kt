package com.jayconnelly.teetime.data

import com.jayconnelly.teetime.model.ApiError
import com.jayconnelly.teetime.model.BookRequest
import com.jayconnelly.teetime.model.BookResult
import com.jayconnelly.teetime.model.CancelRequest
import com.jayconnelly.teetime.model.CancelResult
import com.jayconnelly.teetime.model.Health
import com.jayconnelly.teetime.model.Preview
import com.jayconnelly.teetime.model.Status
import com.jayconnelly.teetime.model.TeeTimeSnapshot
import com.jayconnelly.teetime.model.jsonParser
import kotlinx.serialization.KSerializer
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(message: String) : IOException(message)

class TeeTimeApi {
    private val quick = client(timeoutSeconds = 20)
    private val slow = client(timeoutSeconds = 120)
    private val jsonMedia = "application/json".toMediaType()

    fun health(baseUrl: String, token: String): Health =
        get(quick, baseUrl, token, "/api/health", Health.serializer())

    fun status(baseUrl: String, token: String): Status =
        get(quick, baseUrl, token, "/api/status", Status.serializer())

    fun preview(baseUrl: String, token: String, course: String, date: String): Preview {
        val url = endpoint(baseUrl, "/api/preview").newBuilder()
            .addQueryParameter("course", course)
            .addQueryParameter("date", date)
            .build()
        return execute(quick, authorized(url.toString(), token).get().build(), Preview.serializer())
    }

    fun book(baseUrl: String, token: String, request: BookRequest): BookResult =
        post(slow, baseUrl, token, "/api/book", request, BookRequest.serializer(), BookResult.serializer())

    fun cancel(baseUrl: String, token: String, request: CancelRequest): CancelResult =
        post(slow, baseUrl, token, "/api/cancel", request, CancelRequest.serializer(), CancelResult.serializer())

    fun teeTimes(baseUrl: String, token: String): TeeTimeSnapshot =
        get(quick, baseUrl, token, "/api/tee-times", TeeTimeSnapshot.serializer())

    fun refreshTeeTimes(baseUrl: String, token: String): TeeTimeSnapshot =
        postEmpty(slow, baseUrl, token, "/api/tee-times/refresh", TeeTimeSnapshot.serializer())

    private fun <T> get(
        http: OkHttpClient,
        baseUrl: String,
        token: String,
        path: String,
        serializer: KSerializer<T>,
    ): T {
        val request = authorized(endpoint(baseUrl, path).toString(), token).get().build()
        return execute(http, request, serializer)
    }

    private fun <B, T> post(
        http: OkHttpClient,
        baseUrl: String,
        token: String,
        path: String,
        body: B,
        bodySerializer: KSerializer<B>,
        responseSerializer: KSerializer<T>,
    ): T {
        val payload = jsonParser.encodeToString(bodySerializer, body)
        val request = authorized(endpoint(baseUrl, path).toString(), token)
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return execute(http, request, responseSerializer)
    }

    private fun <T> postEmpty(
        http: OkHttpClient,
        baseUrl: String,
        token: String,
        path: String,
        serializer: KSerializer<T>,
    ): T {
        val request = authorized(endpoint(baseUrl, path).toString(), token)
            .post("{}".toRequestBody(jsonMedia))
            .build()
        return execute(http, request, serializer)
    }

    private fun <T> execute(http: OkHttpClient, request: Request, serializer: KSerializer<T>): T {
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching {
                    jsonParser.decodeFromString(ApiError.serializer(), text).error
                }.getOrNull()
                throw ApiException(message ?: "The PC returned HTTP ${response.code}.")
            }
            if (text.isBlank()) {
                throw ApiException("The PC returned an empty response.")
            }
            return jsonParser.decodeFromString(serializer, text)
        }
    }

    private fun authorized(url: String, token: String): Request.Builder {
        val secret = token.trim()
        if (secret.isEmpty()) {
            throw ApiException("Add the API token in settings.")
        }
        return Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $secret")
            .header("Accept", "application/json")
            .header("User-Agent", "TeeTimeAndroid/0.1")
    }

    private fun endpoint(baseUrl: String, path: String): okhttp3.HttpUrl {
        val root = baseUrl.trim().trimEnd('/')
        if (root.isEmpty()) {
            throw ApiException("Add the PC address in settings.")
        }
        val url = "$root$path".toHttpUrlOrNull()
            ?: throw ApiException("That PC address is not a URL.")
        return url
    }

    private fun client(timeoutSeconds: Long): OkHttpClient =
        OkHttpClient.Builder()
            .callTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .build()
}
