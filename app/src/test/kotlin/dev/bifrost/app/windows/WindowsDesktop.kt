package dev.bifrost.app.windows

import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.RECT
import java.awt.Rectangle
import java.awt.Robot
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import java.io.File
import javax.imageio.ImageIO

internal const val MESSAGE = "Bom dia, você pode revisar a apresentação até amanhã?"
internal const val DRAFT = "Vou enviar o relatório hoje à tarde."

internal class WindowsDesktop : AutoCloseable {
    val robot = Robot().apply { autoDelay = 40 }
    private val processes = mutableListOf<Process>()
    private val folder = File("build/windows").apply { mkdirs() }

    fun launch(vararg command: String) {
        processes += ProcessBuilder(*command).redirectErrorStream(true).redirectOutput(File(folder, "launch.log")).start()
    }

    fun page(): File = File(folder, "page.html").absoluteFile.apply {
        writeText(
            """<!doctype html><meta charset="utf-8"><title>bifrost-page</title>
            <style>*{box-sizing:border-box}body{margin:0;font:24px sans-serif}p,textarea,input{display:block;width:100%;height:130px;margin:0;font:inherit}</style>
            <p>$MESSAGE</p><textarea>$DRAFT</textarea><input type="password" value="segredo">""",
        )
    }

    fun electronPage(): File {
        val page = page()
        return File(folder, "main.js").absoluteFile.apply {
            writeText(
                """const { app, BrowserWindow } = require('electron')
                app.whenReady().then(() => {
                  const window = new BrowserWindow({ x: 60, y: 60, width: 820, height: 480, frame: false, title: 'bifrost-electron' })
                  window.on('page-title-updated', event => event.preventDefault())
                  window.loadFile(${'"'}${page.path.replace("\\", "\\\\")}${'"'})
                })""",
            )
        }
    }

    fun window(title: String): HWND = waitFor("janela $title") {
        var found: HWND? = null
        User32.INSTANCE.EnumWindows({ window, _ ->
            val text = CharArray(256)
            val length = User32.INSTANCE.GetWindowText(window, text, text.size)
            if (User32.INSTANCE.IsWindowVisible(window) && title in String(text, 0, length)) found = window
            found == null
        }, null)
        found
    }

    fun place(window: HWND): Rectangle {
        User32.INSTANCE.MoveWindow(window, 60, 60, 820, 480, true)
        robot.keyPress(KeyEvent.VK_ALT)
        User32.INSTANCE.SetForegroundWindow(window)
        robot.keyRelease(KeyEvent.VK_ALT)
        Thread.sleep(1_500)
        return bounds(window)
    }

    fun bounds(window: HWND): Rectangle = RECT().also { User32.INSTANCE.GetWindowRect(window, it) }.toRectangle()

    fun click(x: Int, y: Int, times: Int = 1) {
        robot.mouseMove(x, y)
        repeat(times) {
            robot.mousePress(InputEvent.BUTTON1_DOWN_MASK)
            robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK)
        }
        Thread.sleep(300)
    }

    fun press(vararg keys: Int) {
        keys.forEach(robot::keyPress)
        keys.reversed().forEach(robot::keyRelease)
        Thread.sleep(300)
    }

    fun screenshot(name: String) {
        val size = java.awt.Toolkit.getDefaultToolkit().screenSize
        ImageIO.write(robot.createScreenCapture(Rectangle(size)), "png", File(folder, "$name.png"))
    }

    fun <T : Any> waitFor(what: String, seconds: Int = 30, probe: () -> T?): T {
        repeat(seconds * 5) {
            probe()?.let { return it }
            Thread.sleep(200)
        }
        screenshot("falha")
        error("Tempo esgotado: $what")
    }

    override fun close() {
        processes.forEach { process ->
            process.descendants().forEach(ProcessHandle::destroyForcibly)
            process.destroyForcibly()
        }
        Thread.sleep(500)
    }
}
