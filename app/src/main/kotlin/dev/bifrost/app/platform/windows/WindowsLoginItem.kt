package dev.bifrost.app.platform.windows

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.Win32Exception
import com.sun.jna.platform.win32.WinReg.HKEY_CURRENT_USER
import dev.bifrost.app.platform.LoginItemStatus

private const val RUN = "Software\\Microsoft\\Windows\\CurrentVersion\\Run"
private const val APPROVED = "Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\StartupApproved\\Run"
private const val NAME = "Bifrost"

internal object WindowsLoginItem {
    fun status(): LoginItemStatus = when {
        !Advapi32Util.registryValueExists(HKEY_CURRENT_USER, RUN, NAME) -> LoginItemStatus.DISABLED
        isBlockedByUser() -> LoginItemStatus.NEEDS_APPROVAL
        else -> LoginItemStatus.ENABLED
    }

    fun set(enabled: Boolean): Boolean = try {
        if (enabled) enable() else disable()
    } catch (failure: Win32Exception) {
        System.err.println("Início automático falhou: ${failure.errorCode}")
        false
    }

    private fun enable(): Boolean {
        val executable = ProcessHandle.current().info().command().orElse(null) ?: return false
        Advapi32Util.registryCreateKey(HKEY_CURRENT_USER, RUN)
        Advapi32Util.registrySetStringValue(HKEY_CURRENT_USER, RUN, NAME, "\"$executable\"")
        return true
    }

    private fun disable(): Boolean {
        if (Advapi32Util.registryValueExists(HKEY_CURRENT_USER, RUN, NAME)) {
            Advapi32Util.registryDeleteValue(HKEY_CURRENT_USER, RUN, NAME)
        }
        return true
    }

    private fun isBlockedByUser(): Boolean {
        if (!Advapi32Util.registryValueExists(HKEY_CURRENT_USER, APPROVED, NAME)) return false
        val state = Advapi32Util.registryGetBinaryValue(HKEY_CURRENT_USER, APPROVED, NAME)
        return state.isNotEmpty() && state[0].toInt() and 1 != 0
    }
}
