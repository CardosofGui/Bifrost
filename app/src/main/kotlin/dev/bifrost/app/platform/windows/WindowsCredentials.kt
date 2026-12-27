package dev.bifrost.app.platform.windows

import com.sun.jna.Memory
import com.sun.jna.WString
import com.sun.jna.ptr.PointerByReference
import java.lang.ref.Reference

private const val GENERIC = 1
private const val LOCAL_MACHINE = 2
private const val STRUCTURE_SIZE = 80L

internal object WindowsCredentials {
    private fun target(origin: String) = "dev.bifrost.app.api-key:$origin"

    fun read(origin: String): String? {
        val result = PointerByReference()
        if (!credentials.CredReadW(WString(target(origin)), GENERIC, 0, result)) return null
        val credential = result.value
        return try {
            credential.getPointer(40)?.getByteArray(0, credential.getInt(32))?.toString(Charsets.UTF_8)
        } finally {
            credentials.CredFree(credential)
        }
    }

    fun save(origin: String, secret: String): Boolean {
        val bytes = secret.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) return false
        val name = wideString(target(origin))
        val user = wideString("Bifrost")
        val content = Memory(bytes.size.toLong()).apply { write(0, bytes, 0, bytes.size) }
        val credential = Memory(STRUCTURE_SIZE).apply {
            clear()
            setInt(4, GENERIC)
            setPointer(8, name)
            setInt(32, bytes.size)
            setPointer(40, content)
            setInt(48, LOCAL_MACHINE)
            setPointer(72, user)
        }
        return try {
            credentials.CredWriteW(credential, 0)
        } finally {
            content.clear()
            Reference.reachabilityFence(name)
            Reference.reachabilityFence(user)
        }
    }

    fun delete(origin: String) {
        credentials.CredDeleteW(WString(target(origin)), GENERIC, 0)
    }
}
