package dev.bifrost.app.windows

import dev.bifrost.app.platform.LoginItemStatus
import dev.bifrost.app.platform.ReplaceMethod
import dev.bifrost.app.platform.Selection
import dev.bifrost.app.platform.WatchEvent
import dev.bifrost.app.platform.windows.ClipboardFormat
import dev.bifrost.app.platform.windows.ClipboardSnapshot
import dev.bifrost.app.platform.windows.WindowsClipboard
import dev.bifrost.app.platform.windows.WindowsPlatform
import dev.bifrost.core.isWindows
import java.awt.Rectangle
import java.awt.event.KeyEvent
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WindowsFlowTest {
    private val enabled = isWindows && System.getenv("BIFROST_WINDOWS") == "1"
    private val events = CopyOnWriteArrayList<WatchEvent>()

    private fun read(allowCopy: Boolean = true, preferCopy: Boolean = false): Selection? {
        val app = assertNotNull(WindowsPlatform.activeApp())
        val started = System.nanoTime()
        val selection = WindowsPlatform.readSelection(app, allowCopy, preferCopy)
        println("READ ${app.bundleId} '${app.name}' length=${selection?.text?.length} editable=${selection?.editable} ms=${(System.nanoTime() - started) / 1_000_000}")
        return selection
    }

    private fun onDesktop(name: String, scenario: WindowsDesktop.() -> Unit) {
        if (!enabled) return
        WindowsPlatform.watch { events += it }
        WindowsDesktop().use { desktop ->
            try {
                desktop.scenario()
            } finally {
                desktop.screenshot(name)
            }
        }
    }

    private fun Rectangle.assertNear(selection: Selection) =
        assertTrue(intersects(selection.x, selection.y, maxOf(1.0, selection.width), maxOf(1.0, selection.height)), "$selection fora de $this")

    @Test
    fun readsAndReplacesInNotepad() = onDesktop("notepad") {
        val file = File.createTempFile("bifrost-notepad", ".txt").apply { writeText(DRAFT) }
        launch("notepad.exe", file.path)
        val area = place(window(file.nameWithoutExtension))
        click(area.centerX.toInt(), area.centerY.toInt())
        assertNull(read())
        events.clear()
        press(KeyEvent.VK_CONTROL, KeyEvent.VK_A)
        assertTrue(WatchEvent.SELECTED_ALL in events, "$events")
        val selection = assertNotNull(read())
        assertEquals(DRAFT, selection.text)
        assertTrue(selection.editable)
        area.assertNear(selection)
        val clipboard = WindowsClipboard { null }
        clipboard.setText("antes", temporary = false)
        events.clear()
        assertEquals(ReplaceMethod.PASTE, WindowsPlatform.replace(selection, "Enviaré el informe\nesta tarde ñ 👍"))
        Thread.sleep(300)
        assertTrue(events.isEmpty(), "eventos próprios não foram ignorados: $events")
        assertEquals("antes", clipboard.text())
        press(KeyEvent.VK_CONTROL, KeyEvent.VK_A)
        assertEquals("Enviaré el informe\nesta tarde ñ 👍", read()?.text)
    }

    private fun WindowsDesktop.checkPage(area: Rectangle, offset: Int) {
        val clipboard = WindowsClipboard { null }
        clipboard.setText("antes", temporary = false)
        val x = area.x + 150
        click(x, area.y + offset + 15, times = 3)
        val message = waitFor("mensagem", 15) { read() }
        assertEquals(MESSAGE, message.text.trim())
        assertFalse(message.editable)
        area.assertNear(message)
        assertEquals("antes", clipboard.text())
        click(x, area.y + offset + 190)
        assertNull(read())
        press(KeyEvent.VK_CONTROL, KeyEvent.VK_A)
        val draft = assertNotNull(read())
        assertEquals(DRAFT, draft.text)
        assertTrue(draft.editable)
        val copied = assertNotNull(read(preferCopy = true))
        assertEquals(DRAFT, copied.text)
        assertTrue(copied.editable)
        assertEquals("antes", clipboard.text())
        assertEquals(ReplaceMethod.PASTE, WindowsPlatform.replace(draft, "Enviaré el informe ñ 👍"))
        press(KeyEvent.VK_CONTROL, KeyEvent.VK_A)
        assertEquals("Enviaré el informe ñ 👍", read()?.text)
        assertEquals("antes", clipboard.text())
        click(x, area.y + offset + 320)
        press(KeyEvent.VK_CONTROL, KeyEvent.VK_A)
        assertNull(read(), "campo de senha foi lido")
    }

    @Test
    fun readsAndReplacesInBrowser() = onDesktop("browser") {
        val profile = File("build/windows/profile").absolutePath
        launch(
            "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe", "--app=${page().toURI()}",
            "--user-data-dir=$profile", "--no-first-run", "--no-default-browser-check",
        )
        checkPage(place(window("bifrost-page")), offset = 32)
    }

    @Test
    fun readsAndReplacesInElectron() = onDesktop("electron") {
        val electron = System.getenv("BIFROST_ELECTRON") ?: return@onDesktop
        launch(electron, electronPage().path)
        checkPage(place(window("bifrost-electron")), offset = 0)
    }

    @Test
    fun clipboardKeepsEveryFormat() {
        if (!enabled) return
        val clipboard = WindowsClipboard { null }
        val bitmap = ByteArray(44).apply {
            this[0] = 40
            this[4] = 1
            this[8] = 1
            this[12] = 1
            this[14] = 32
            this[40] = 7
        }
        val text = "olá\u0000".toByteArray(Charsets.UTF_16LE)
        clipboard.restore(ClipboardSnapshot(listOf(ClipboardFormat(8, bitmap), ClipboardFormat(13, text)), isComplete = true))
        val saved = assertNotNull(clipboard.snapshot())
        assertTrue(saved.isComplete)
        clipboard.setText("outro", temporary = true)
        clipboard.restore(saved)
        val restored = assertNotNull(clipboard.snapshot())
        assertContentEquals(bitmap, restored.formats.first { it.id == 8 }.data.copyOf(44))
        assertEquals("olá", clipboard.text())
    }

    @Test
    fun loginItemTurnsOnAndOff() {
        if (!enabled) return
        try {
            assertTrue(WindowsPlatform.setLoginItem(true))
            assertEquals(LoginItemStatus.ENABLED, WindowsPlatform.loginItemStatus())
        } finally {
            assertTrue(WindowsPlatform.setLoginItem(false))
        }
        assertEquals(LoginItemStatus.DISABLED, WindowsPlatform.loginItemStatus())
    }
}
