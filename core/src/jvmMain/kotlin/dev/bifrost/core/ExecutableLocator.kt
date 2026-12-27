package dev.bifrost.core

import java.io.File
import java.nio.file.InvalidPathException
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.isExecutable
import kotlin.io.path.isRegularFile

private val windowsExtensions = listOf(".exe", ".cmd", ".bat")

internal fun Path.isBatchScript() = toString().lowercase().let { it.endsWith(".cmd") || it.endsWith(".bat") }

class ExecutableLocator(
    private val directories: List<Path> = defaultDirectories(),
    private val extensions: List<String> = if (isWindows) windowsExtensions else listOf(""),
) {
    fun find(command: String): Path? {
        val expanded = command.replaceFirst(Regex("^~(?=[/\\\\])"), Regex.escapeReplacement(System.getProperty("user.home")))
        val requested = pathOrNull(expanded) ?: return null
        val isPath = '/' in expanded || File.separatorChar in expanded
        val bases = if (isPath) listOf(requested) else directories.map { it.resolve(requested) }
        return suffixesFor(expanded).firstNotNullOfOrNull { suffix ->
            bases.filter { it.fileName != null }.map { it.resolveSibling("${it.fileName}$suffix") }.firstOrNull(::isUsable)
        }
    }

    private fun suffixesFor(command: String) =
        if (extensions.any { it.isNotEmpty() && command.endsWith(it, ignoreCase = true) }) listOf("") else extensions

    private fun isUsable(path: Path) = path.isAbsolute && path.isRegularFile() && path.isExecutable()

    private companion object {
        fun defaultDirectories(): List<Path> {
            val home = Path(System.getProperty("user.home"))
            val fromPath = System.getenv("PATH").orEmpty().split(File.pathSeparatorChar)
                .map { it.trim('"') }.filter(String::isNotBlank).mapNotNull(::pathOrNull)
            val known = if (isWindows) {
                listOfNotNull(home.resolve(".local/bin"), System.getenv("APPDATA")?.let { Path(it, "npm") })
            } else {
                listOf(home.resolve(".local/bin"), Path("/opt/homebrew/bin"), Path("/usr/local/bin"))
            }
            return (fromPath + known).distinct()
        }

        fun pathOrNull(text: String): Path? = try {
            Path(text)
        } catch (_: InvalidPathException) {
            null
        }
    }
}
