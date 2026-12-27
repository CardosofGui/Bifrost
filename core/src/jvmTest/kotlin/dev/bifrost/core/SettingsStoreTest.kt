package dev.bifrost.core

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsStoreTest {
    private val directory: Path = Files.createTempDirectory("bifrost-settings")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun settingsSurviveReload() {
        val file = directory.resolve("nested/settings.json")
        SettingsStore(file).update { it.copy(engine = EngineKind.CODEX) }
        assertEquals(EngineKind.CODEX, SettingsStore(file).settings.value.engine)
    }

    @Test
    fun corruptSettingsAreBackedUp() {
        val file = directory.resolve("settings.json").apply { writeText("{quebrado") }
        assertEquals(Settings(), SettingsStore(file).settings.value)
        assertEquals("{quebrado", directory.resolve("settings.json.corrupt").readText())
    }

    @Test
    fun unknownKeysAndNewBuiltInsAreTolerated() {
        val file = directory.resolve("settings.json").apply { writeText("""{"futuro":1,"actions":[],"engine":"OUTRO"}""") }
        val settings = SettingsStore(file).settings.value
        assertEquals(BuiltInAction.entries.size, settings.actions.size)
        assertEquals(EngineKind.CLAUDE, settings.engine)
    }
}
