package dev.bifrost.core

import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.isExecutable
import kotlin.io.path.isRegularFile

class ExecutableLocator(private val directories: List<Path> = defaultDirectories()) {
    fun find(command: String): Path? {
        val expanded = command.replaceFirst(Regex("^~(?=/)"), System.getProperty("user.home"))
        val candidates = if ('/' in expanded) listOf(Path(expanded)) else directories.map { it.resolve(expanded) }
        return candidates.firstOrNull { it.isAbsolute && it.isRegularFile() && it.isExecutable() }
    }

    private companion object {
        fun defaultDirectories(): List<Path> {
            val home = Path(System.getProperty("user.home"))
            val fromPath = System.getenv("PATH").orEmpty().split(':').filter(String::isNotBlank).map(::Path)
            val known = listOf(home.resolve(".local/bin"), Path("/opt/homebrew/bin"), Path("/usr/local/bin"))
            return (fromPath + known).distinct()
        }
    }
}
