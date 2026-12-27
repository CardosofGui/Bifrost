package dev.bifrost.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

class SettingsStore(private val file: Path) {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
        coerceInputValues = true
    }
    private val state = MutableStateFlow(load())

    val settings: StateFlow<Settings> = state.asStateFlow()

    @Synchronized
    fun update(change: (Settings) -> Settings) {
        val updated = change(state.value)
        if (updated == state.value) return
        save(updated)
        state.value = updated
    }

    private fun load(): Settings {
        if (!file.exists()) return Settings()
        return try {
            json.decodeFromString<Settings>(file.readText()).withMissingBuiltIns()
        } catch (_: IllegalArgumentException) {
            Files.move(file, file.resolveSibling("${file.fileName}.corrupt"), StandardCopyOption.REPLACE_EXISTING)
            Settings()
        }
    }

    private fun save(settings: Settings) {
        val directory = file.toAbsolutePath().parent.createDirectories()
        val temporary = Files.createTempFile(directory, "settings", ".tmp")
        temporary.writeText(json.encodeToString(settings))
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }
}
