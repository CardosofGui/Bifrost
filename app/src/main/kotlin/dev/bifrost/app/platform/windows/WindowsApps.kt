package dev.bifrost.app.platform.windows

import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Version
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import com.sun.jna.Memory
import dev.bifrost.app.platform.ActiveApp
import java.io.File
import java.util.concurrent.ConcurrentHashMap

private const val STORE_APP_HOST = "applicationframehost.exe"
private const val EMBEDDED_BROWSER = "msedgewebview2.exe"
private const val MAX_ANCESTORS = 6
private const val LIMITED_INFORMATION = 0x1000
private const val OWNER = 4
private const val CLOAKED = 14

internal object WindowsApps {
    private val names = ConcurrentHashMap<String, String>()
    private val electronApps = ConcurrentHashMap<String, Boolean>()

    fun active(): ActiveApp? = user32.GetForegroundWindow()?.let(::appOf)

    fun running(): List<ActiveApp> {
        val windows = mutableListOf<Pointer>()
        user32.EnumWindows({ window, _ -> windows += window; true }, null)
        return windows.filter(::isMainWindow).mapNotNull(::appOf).filter { it.pid != ownPid }.distinctBy { it.bundleId }
    }

    fun isElectron(pid: Int): Boolean {
        val executable = executableOf(pid) ?: return false
        return electronApps.getOrPut(executable.path) {
            val folder = executable.parentFile
            (listOf(folder) + folder.listFiles(File::isDirectory).orEmpty()).any { directory ->
                listOf("resources/app.asar", "resources/app", "resources/default_app.asar").any { directory.resolve(it).exists() }
            }
        }
    }

    fun isEmbeddedBrowserOf(pid: Int, host: Int): Boolean {
        if (!executableOf(pid)?.name.equals(EMBEDDED_BROWSER, ignoreCase = true)) return false
        val ancestors = generateSequence(ProcessHandle.of(pid.toLong()).orElse(null)) { it.parent().orElse(null) }
        return ancestors.take(MAX_ANCESTORS).any { it.pid().toInt() == host }
    }

    private fun appOf(window: Pointer): ActiveApp? {
        val pid = pidOf(window)
        val executable = executableOf(pid) ?: return null
        if (!executable.name.equals(STORE_APP_HOST, ignoreCase = true)) return describe(pid, executable)
        val hosted = hostedPid(window, pid) ?: return null
        return executableOf(hosted)?.let { describe(hosted, it) }
    }

    private fun hostedPid(window: Pointer, hostPid: Int): Int? {
        var found: Int? = null
        user32.EnumChildWindows(window, { child, _ ->
            found = pidOf(child).takeIf { it != hostPid }
            found == null
        }, null)
        return found
    }

    private fun describe(pid: Int, executable: File) =
        ActiveApp(pid, executable.name.lowercase(), names.getOrPut(executable.path) { displayName(executable) })

    private fun executableOf(pid: Int): File? {
        val process = kernel32.OpenProcess(LIMITED_INFORMATION, false, pid) ?: return null
        try {
            val path = CharArray(1024)
            val size = IntByReference(path.size)
            return if (kernel32.QueryFullProcessImageNameW(process, 0, path, size)) File(String(path, 0, size.value)) else null
        } finally {
            kernel32.CloseHandle(process)
        }
    }

    private fun isMainWindow(window: Pointer): Boolean {
        if (!user32.IsWindowVisible(window) || user32.GetWindowTextLengthW(window) == 0) return false
        if (user32.GetWindow(window, OWNER) != null) return false
        val cloaked = IntByReference()
        dwm.DwmGetWindowAttribute(window, CLOAKED, cloaked, 4)
        return cloaked.value == 0
    }

    private fun displayName(executable: File): String = fileDescription(executable.path) ?: executable.nameWithoutExtension

    private fun fileDescription(path: String): String? {
        val size = Version.INSTANCE.GetFileVersionInfoSize(path, IntByReference())
        if (size <= 0) return null
        val data = Memory(size.toLong())
        if (!Version.INSTANCE.GetFileVersionInfo(path, 0, size, data)) return null
        val translation = query(data, "\\VarFileInfo\\Translation") ?: return null
        val table = "%04x%04x".format(translation.getShort(0).toInt() and 0xFFFF, translation.getShort(2).toInt() and 0xFFFF)
        return query(data, "\\StringFileInfo\\$table\\FileDescription")?.getWideString(0)?.trim()?.takeIf(String::isNotEmpty)
    }

    private fun query(data: Memory, block: String): Pointer? {
        val value = PointerByReference()
        val length = IntByReference()
        return value.takeIf { Version.INSTANCE.VerQueryValue(data, block, it, length) && length.value > 0 }?.value
    }
}
