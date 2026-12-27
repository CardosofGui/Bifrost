package dev.bifrost.core

import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class WindowsCliTest {
    private val directory: Path = Files.createTempDirectory("bifrost windows")
    private val windowsLocator = ExecutableLocator(listOf(directory), listOf(".exe", ".cmd"))
    private val prompt = EnginePrompt("sistema \"citado\"\nfim\\", "ação ñ 👍 100% ^ & \"x\\\" \\\\")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    private fun program(name: String): Path = directory.resolve(name).apply {
        writeText("x")
        toFile().setExecutable(true)
    }

    private fun failureOf(config: EngineConfig) =
        assertFailsWith<EngineException> { createEngine(config, locator = windowsLocator) }.failure

    @Test
    fun prefersExeOverCmd() {
        program("claude.cmd")
        val exe = program("claude.exe")
        assertEquals(exe, windowsLocator.find("claude"))
        assertEquals(exe, windowsLocator.find("claude.exe"))
        assertEquals(exe, windowsLocator.find(directory.resolve("claude").toString()))
    }

    @Test
    fun claudeRequiresExe() {
        program("claude.cmd")
        assertEquals(EngineFailure.UNSAFE_SCRIPT, failureOf(EngineConfig.Claude))
    }

    @Test
    fun refusesPromptArgumentInCmd() {
        program("ia.cmd")
        assertEquals(EngineFailure.UNSAFE_SCRIPT, failureOf(EngineConfig.Cli(CustomCli("1", "IA", "ia.cmd {prompt}"))))
        createEngine(EngineConfig.Cli(CustomCli("1", "IA", "ia.cmd --texto")), locator = windowsLocator).close()
    }

    @Test
    fun refusesPromptArgumentThroughShell() {
        program("cmd.exe")
        program("node.exe")
        listOf("cmd /c ia {prompt}", "node ia.cmd {prompt}").forEach {
            assertEquals(EngineFailure.UNSAFE_SCRIPT, failureOf(EngineConfig.Cli(CustomCli("1", "IA", it))), it)
        }
    }

    @Test
    fun invalidNamesAreNotFound() {
        assertEquals(null, windowsLocator.find("ia?|<x>"))
        assertEquals(null, windowsLocator.find("ia\u0000"))
    }

    @Test
    fun quotesArgumentsForWindows() {
        assertEquals("simples", quoteForWindows("simples"))
        assertEquals("\"\"", quoteForWindows(""))
        assertEquals("\"a b\\\\\"", quoteForWindows("a b\\"))
        assertEquals("\"diz \\\"oi\\\"\"", quoteForWindows("diz \"oi\""))
    }

    @Test
    fun keepsAccentsAndEmoji() = runBlocking {
        val source = directory.resolve("Echo.java")
        source.writeText(
            """
            import java.nio.charset.StandardCharsets;
            public class Echo {
                public static void main(String[] args) throws Exception {
                    byte[] input = args.length > 0 ? args[0].getBytes(StandardCharsets.UTF_8) : System.in.readAllBytes();
                    System.out.write(input);
                    System.out.flush();
                }
            }
            """.trimIndent(),
        )
        val java = Path(System.getProperty("java.home"), "bin", if (isWindows) "java.exe" else "java").toString()
        val expected = "${prompt.system}\n\n${prompt.user}"
        assertEquals(expected, OneShotCliEngine(listOf(java, source.toString())).complete(prompt))
        val latin = EnginePrompt(prompt.system, prompt.user.replace("👍", "ü"))
        assertEquals("${latin.system}\n\n${latin.user}", OneShotCliEngine(listOf(java, source.toString(), PROMPT_PLACEHOLDER)).complete(latin))
    }
}
