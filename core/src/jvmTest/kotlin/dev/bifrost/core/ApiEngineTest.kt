package dev.bifrost.core

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds

class ApiEngineTest {
    private var status = 200
    private var response = """{"choices":[{"message":{"content":"<think>x</think>hola"}}]}"""
    private var delayMillis = 0L
    private var seenBody = ""
    private var seenKey: String? = null
    private val executor = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        executor = this@ApiEngineTest.executor
        createContext("/v1") { exchange ->
            seenBody = exchange.requestBody.readBytes().decodeToString()
            seenKey = exchange.requestHeaders.getFirst("Authorization")
            Thread.sleep(delayMillis)
            val bytes = response.encodeToByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        start()
    }
    private val config = ApiConfig("http://127.0.0.1:${server.address.port}/v1", "modelo")
    private val prompt = EnginePrompt("sistema", "texto \"citado\"")

    @AfterTest
    fun stop() {
        server.stop(0)
        executor.shutdownNow()
    }

    private fun failure() = runBlocking {
        assertFailsWith<EngineException> { createEngine(EngineConfig.Api(config)).complete(prompt) }.failure
    }

    @Test
    fun sendsPromptAndKeyOfThatServer() = runBlocking {
        val engine = createEngine(EngineConfig.Api(config), { origin -> "chave-de-$origin" })
        assertEquals("hola", engine.complete(prompt))
        assertEquals("Bearer chave-de-http://127.0.0.1:${server.address.port}", seenKey)
        assertContains(seenBody, """"content":"texto \"citado\"""")
    }

    @Test
    fun localServerWorksWithoutKey() = runBlocking {
        createEngine(EngineConfig.Api(config)).complete(prompt)
        assertNull(seenKey)
    }

    @Test
    fun explainsHttpFailures() {
        val expected = mapOf(
            401 to EngineFailure.KEY_REJECTED, 404 to EngineFailure.MODEL_NOT_FOUND,
            429 to EngineFailure.RATE_LIMITED, 302 to EngineFailure.FAILED, 500 to EngineFailure.FAILED,
        )
        assertEquals(expected, expected.mapValues { status = it.key; failure() })
    }

    @Test
    fun explainsUnexpectedContent() {
        response = "<html>"
        assertEquals(EngineFailure.INVALID_CONFIGURATION, failure())
        response = "{}"
        assertEquals(EngineFailure.EMPTY_RESPONSE, failure())
        server.stop(0)
        assertEquals(EngineFailure.UNREACHABLE, failure())
    }

    @Test
    fun slowServerTimesOut() = runBlocking {
        delayMillis = 2_000
        val endpoint = checkNotNull(config.endpoint)
        val timedOut = assertFailsWith<EngineException> { ApiClient(endpoint, 200.milliseconds) { null }.complete("m", prompt) }
        assertEquals(EngineFailure.TIMED_OUT, timedOut.failure)
    }

    @Test
    fun listsModels() = runBlocking {
        response = """{"data":[{"id":"b"},{"id":"a"},{}]}"""
        assertEquals(listOf("a", "b"), ApiClient(checkNotNull(config.endpoint)) { null }.models())
    }
}
