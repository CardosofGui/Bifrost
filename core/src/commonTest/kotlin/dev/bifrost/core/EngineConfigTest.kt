package dev.bifrost.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EngineConfigTest {
    @Test
    fun eachCliKeepsItsOwnModel() {
        val settings = Settings().withModel(EngineKind.CLAUDE, "sonnet").withModel(EngineKind.CODEX, "gpt-x")
        assertEquals(EngineConfig.Claude.copy(model = "sonnet"), settings.engineConfig)
        assertEquals(EngineConfig.Codex.copy(model = "gpt-x"), settings.copy(engine = EngineKind.CODEX).engineConfig)
        assertEquals("haiku", Settings().claudeModel)
    }

    @Test
    fun modelNamesCannotCarryOptionsOrCommands() {
        listOf("sonnet", "claude-opus-5-6", "opus[1m]", "openai/gpt-x:latest").forEach { assertEquals(true, isValidModel(it), it) }
        listOf("", "--tools", "a b", "a&calc", "a\"b", "%PATH%").forEach { assertEquals(false, isValidModel(it), it) }
    }

    @Test
    fun remoteApisNeedHttps() {
        assertNull(ApiEndpoint.parse("http://api.exemplo.com/v1"))
        assertNull(ApiEndpoint.parse("http://localhost.exemplo.com/v1"))
        assertNull(ApiEndpoint.parse("https://usuario:senha@api.exemplo.com"))
        assertNull(ApiEndpoint.parse("api.exemplo.com"))
        assertEquals("https://api.exemplo.com/v1", ApiEndpoint.parse(" https://API.exemplo.com/v1/ ")?.url)
        assertTrue(ApiEndpoint.parse("http://localhost:11434/v1")?.isLocal == true)
    }

    @Test
    fun originSeparatesKeysByServer() {
        assertEquals("https://a.com", ApiEndpoint.parse("https://a.com/v1")?.origin)
        assertEquals("https://a.com:8443", ApiEndpoint.parse("https://a.com:8443/v1")?.origin)
        assertFalse(ApiConfig("https://a.com/v1", " ").isComplete)
    }

    @Test
    fun commandLineRespectsQuotes() {
        assertEquals(listOf("ollama", "run", "llama3.2"), parseCommandLine("  ollama run  llama3.2 "))
        assertEquals(listOf("/a b/cli", "--x", "", "{prompt}"), parseCommandLine("'/a b/cli' --x \"\" {prompt}"))
        assertNull(parseCommandLine("cli 'aberto"))
        assertNull(parseCommandLine("   "))
    }

    @Test
    fun removingSelectedCliFallsBackToClaude() {
        val cli = CustomCli("1", "Ollama", "ollama run llama3.2")
        val settings = Settings().withCli(cli).usingCli("1")
        assertEquals(EngineConfig.Cli(cli), settings.engineConfig)
        assertEquals(EngineConfig.Claude, settings.withoutCli("1").engineConfig)
        assertEquals("Ollama", settings.engineLabel)
    }
}
