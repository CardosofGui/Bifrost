package dev.bifrost.app.platform.windows

import com.sun.jna.Function
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Guid.GUID
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import com.sun.jna.win32.StdCallLibrary

@Suppress("FunctionName")
internal interface Ole32 : StdCallLibrary {
    fun CoInitializeEx(reserved: Pointer?, model: Int): Int
    fun CoCreateInstance(classId: Pointer, outer: Pointer?, context: Int, interfaceId: Pointer, result: PointerByReference): Int
}

@Suppress("FunctionName")
internal interface OleAut32 : StdCallLibrary {
    fun SysFreeString(text: Pointer)
    fun SafeArrayGetUBound(array: Pointer, dimension: Int, bound: IntByReference): Int
    fun SafeArrayAccessData(array: Pointer, data: PointerByReference): Int
    fun SafeArrayUnaccessData(array: Pointer): Int
    fun SafeArrayDestroy(array: Pointer): Int
}

internal val ole32: Ole32 = Native.load("ole32", Ole32::class.java)
internal val oleAut32: OleAut32 = Native.load("oleaut32", OleAut32::class.java)

internal fun guidMemory(text: String): Memory = Memory(16).apply { write(0, GUID.fromString(text).toByteArray().toNativeGuid(), 0, 16) }

private fun ByteArray.toNativeGuid(): ByteArray =
    byteArrayOf(this[3], this[2], this[1], this[0], this[5], this[4], this[7], this[6]) + copyOfRange(8, 16)

internal class ComObject(private val pointer: Pointer) : AutoCloseable {
    val address: Long get() = Pointer.nativeValue(pointer)

    fun call(method: Int, vararg words: Long): Boolean {
        val address = pointer.getPointer(0).getPointer(method * 8L)
        val arguments = longArrayOf(Pointer.nativeValue(pointer), *words).toTypedArray()
        return Function.getFunction(address, Function.ALT_CONVENTION).invokeInt(arguments) >= 0
    }

    fun child(method: Int, vararg words: Long): ComObject? = pointerResult(method, *words)?.let(::ComObject)

    fun pointerResult(method: Int, vararg words: Long): Pointer? {
        val result = PointerByReference()
        val succeeded = call(method, *words, Pointer.nativeValue(result.pointer))
        return result.value?.takeIf { succeeded }
    }

    fun intResult(method: Int): Int? {
        val result = IntByReference()
        return if (call(method, Pointer.nativeValue(result.pointer))) result.value else null
    }

    fun text(method: Int, vararg words: Long): String? {
        val text = pointerResult(method, *words) ?: return null
        return try {
            text.getWideString(0)
        } finally {
            oleAut32.SysFreeString(text)
        }
    }

    fun doubles(method: Int): DoubleArray {
        val array = pointerResult(method) ?: return doubleArrayOf()
        try {
            val bound = IntByReference()
            val data = PointerByReference()
            if (oleAut32.SafeArrayGetUBound(array, 1, bound) < 0 || bound.value < 0) return doubleArrayOf()
            if (oleAut32.SafeArrayAccessData(array, data) < 0) return doubleArrayOf()
            return data.value.getDoubleArray(0, bound.value + 1).also { oleAut32.SafeArrayUnaccessData(array) }
        } finally {
            oleAut32.SafeArrayDestroy(array)
        }
    }

    override fun close() {
        call(RELEASE)
    }

    private companion object {
        const val RELEASE = 2
    }
}
