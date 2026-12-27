package dev.bifrost.app

import dev.bifrost.core.ApiClient
import dev.bifrost.core.ApiEndpoint
import dev.bifrost.core.EngineException
import kotlinx.coroutines.runBlocking
import kotlin.system.exitProcess

object HttpsProbe {
    @JvmStatic
    fun main(args: Array<String>) {
        val endpoint = checkNotNull(ApiEndpoint.parse(args.first()))
        val outcome = try {
            runBlocking { "models=${ApiClient(endpoint) { null }.models().size}" }
        } catch (failure: EngineException) {
            "failure=${failure.failure}"
        }
        println(outcome)
        exitProcess(0)
    }
}
