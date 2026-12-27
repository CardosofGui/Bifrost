package dev.bifrost.core

import kotlinx.coroutines.future.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.concurrent.CompletionException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

private val http: HttpClient by lazy {
    HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).connectTimeout(10.seconds.toJavaDuration()).build()
}

class ApiClient(
    private val endpoint: ApiEndpoint,
    private val timeout: Duration = 60.seconds,
    private val apiKey: () -> String?,
) {
    suspend fun complete(model: String, prompt: EnginePrompt): String {
        val body = buildJsonObject {
            put("model", model)
            putJsonArray("messages") {
                addJsonObject { put("role", "system"); put("content", prompt.system) }
                addJsonObject { put("role", "user"); put("content", prompt.user) }
            }
        }
        val request = request("/chat/completions").header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build()
        val message = send(request).field("choices").item(0).field("message").field("content")
        return message.text()?.withoutReasoning() ?: throw EngineException(EngineFailure.EMPTY_RESPONSE)
    }

    suspend fun models(): List<String> {
        val data = send(request("/models").GET().build()).field("data") as? JsonArray
        return data.orEmpty().mapNotNull { it.field("id").text() }.sorted()
    }

    private fun request(path: String): HttpRequest.Builder {
        val builder = HttpRequest.newBuilder(URI.create(endpoint.url + path)).header("Accept", "application/json")
        val key = apiKey()?.trim()?.takeIf(String::isNotEmpty) ?: return builder
        return try {
            builder.header("Authorization", "Bearer $key")
        } catch (_: IllegalArgumentException) {
            throw EngineException(EngineFailure.KEY_REJECTED)
        }
    }

    private suspend fun send(request: HttpRequest): JsonElement {
        val response = try {
            withTimeoutOrNull(timeout) { http.sendAsync(request, HttpResponse.BodyHandlers.ofString()).await() }
        } catch (_: IOException) {
            throw EngineException(EngineFailure.UNREACHABLE)
        } catch (_: CompletionException) {
            throw EngineException(EngineFailure.UNREACHABLE)
        } ?: throw EngineException(EngineFailure.TIMED_OUT)
        failureFor(response.statusCode())?.let { throw it }
        return parse(response.body())
            ?: throw EngineException(EngineFailure.INVALID_CONFIGURATION, "o endereço não respondeu como uma API compatível")
    }

    private fun parse(body: String): JsonObject? = try {
        Json.parseToJsonElement(body) as? JsonObject
    } catch (_: SerializationException) {
        null
    }

    private fun failureFor(status: Int): EngineException? = when (status) {
        in 200..299 -> null
        401, 403 -> EngineException(EngineFailure.KEY_REJECTED)
        404 -> EngineException(EngineFailure.MODEL_NOT_FOUND)
        429 -> EngineException(EngineFailure.RATE_LIMITED)
        else -> EngineException(EngineFailure.FAILED, "HTTP $status")
    }

    private fun JsonElement?.field(name: String): JsonElement? = (this as? JsonObject)?.get(name)

    private fun JsonElement?.item(index: Int): JsonElement? = (this as? JsonArray)?.getOrNull(index)

    private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.contentOrNull
}

class ApiEngine(private val client: ApiClient, private val model: String) : TextEngine {
    override fun warmUp() = Unit

    override fun close() = Unit

    override suspend fun complete(prompt: EnginePrompt): String = client.complete(model, prompt)
}
