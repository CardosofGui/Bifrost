package dev.bifrost.app.windows

import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.ptr.IntByReference
import dev.bifrost.app.platform.windows.WindowsPlatform
import dev.bifrost.core.AppRef
import dev.bifrost.core.AppScope
import dev.bifrost.core.CustomCli
import dev.bifrost.core.EngineKind
import dev.bifrost.core.SettingsStore
import java.awt.Rectangle
import java.awt.event.KeyEvent
import java.io.File
import kotlin.system.exitProcess

private fun WindowsDesktop.windowsOf(pids: Set<Int>): List<Rectangle> {
    val found = mutableListOf<HWND>()
    User32.INSTANCE.EnumWindows({ window, _ ->
        val pid = IntByReference()
        User32.INSTANCE.GetWindowThreadProcessId(window, pid)
        if (pid.value in pids && User32.INSTANCE.IsWindowVisible(window)) found += window
        true
    }, null)
    return found.map(::bounds).filter { it.width > 30 && it.x > -5_000 }
}

private const val ANSWER = "Enviaré el informe esta tarde, ¿vale?"

private const val EDITED = "texto editado"

private fun prepareSettings() {
    val folder = File("build/windows").apply { mkdirs() }
    val answer = File(folder, "answer.txt").absoluteFile.apply { writeText(ANSWER) }
    val script = File(folder, "fake.cmd").absoluteFile.apply { writeText("@echo off\r\nfindstr x >nul\r\ntype \"${answer.path}\"\r\n") }
    SettingsStore(WindowsPlatform.settingsFile).update {
        it.copy(
            scope = AppScope(allowed = listOf(AppRef("electron.exe", "Electron"))),
            customClis = listOf(CustomCli("t", "Teste", "\"${script.path}\"")), selectedCliId = "t", engine = EngineKind.CUSTOM_CLI,
        )
    }
}

fun main(args: Array<String>) {
    prepareSettings()
    val (bifrost, electron) = args
    val outcome = runCatching {
        WindowsDesktop().use { desktop ->
            desktop.launch(bifrost)
            Thread.sleep(12_000)
            fun pids() = ProcessHandle.allProcesses().filter { it.info().command().orElse("").endsWith("Bifrost.exe") }.map { it.pid().toInt() }.toList().toSet()
            println("TOUR processos=${pids().size}")
            desktop.press(KeyEvent.VK_CONTROL, KeyEvent.VK_ALT, KeyEvent.VK_SPACE)
            Thread.sleep(2_500)
            desktop.screenshot("tour-1-painel")
            println("TOUR painel=${desktop.windowsOf(pids())}")
            desktop.press(KeyEvent.VK_CONTROL, KeyEvent.VK_ALT, KeyEvent.VK_SPACE)
            desktop.launch(electron, desktop.electronPage().path)
            val area = desktop.place(desktop.window("bifrost-electron"))
            desktop.click(area.x + 150, area.y + 190)
            desktop.press(KeyEvent.VK_CONTROL, KeyEvent.VK_A)
            val offer = desktop.waitFor("sugestão", 10) { desktop.windowsOf(pids()).firstOrNull() }
            Thread.sleep(500)
            desktop.screenshot("tour-2-sugestao")
            println("TOUR sugestao=$offer ativo=${WindowsPlatform.activeApp()?.bundleId}")
            desktop.click(offer.x + 90, offer.y + offer.height / 2)
            Thread.sleep(3_000)
            desktop.screenshot("tour-3-resultado")
            println("TOUR resultado=${desktop.windowsOf(pids())} ativo=${WindowsPlatform.activeApp()?.bundleId}")
            val result = desktop.windowsOf(pids()).first()
            desktop.click(result.x + 169, result.y + result.height - 38)
            Thread.sleep(1_500)
            desktop.screenshot("tour-3a-editando")
            desktop.press(KeyEvent.VK_CONTROL, KeyEvent.VK_A)
            EDITED.forEach { desktop.press(KeyEvent.getExtendedKeyCodeForChar(it.code)) }
            val editor = desktop.windowsOf(pids()).first()
            desktop.click(editor.x + editor.width - 70, editor.y + editor.height - 38)
            Thread.sleep(1_500)
            desktop.screenshot("tour-3b-editado")
            println("TOUR editor ativo=${WindowsPlatform.activeApp()?.bundleId}")
            val edited = desktop.windowsOf(pids()).first()
            desktop.click(edited.x + edited.width - 75, edited.y + edited.height - 38)
            Thread.sleep(2_000)
            desktop.screenshot("tour-3c-substituido")
            desktop.click(area.x + 150, area.y + 190)
            desktop.press(KeyEvent.VK_CONTROL, KeyEvent.VK_A)
            val field = WindowsPlatform.activeApp()?.let { WindowsPlatform.readSelection(it, allowCopy = false) }
            check(field?.text == EDITED) { "campo ficou com ${field?.text?.length} caracteres" }
            println("TOUR substituido=ok")
            desktop.click(area.x + 150, area.y + 60, times = 3)
            Thread.sleep(1_500)
            desktop.screenshot("tour-4-mensagem")
            println("TOUR mensagem=${desktop.windowsOf(pids())}")
        }
    }
    outcome.exceptionOrNull()?.printStackTrace()
    exitProcess(if (outcome.isSuccess) 0 else 1)
}
