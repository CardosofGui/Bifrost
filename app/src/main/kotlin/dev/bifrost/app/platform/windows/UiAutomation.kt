package dev.bifrost.app.platform.windows

import com.sun.jna.Pointer
import com.sun.jna.ptr.PointerByReference
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.concurrent.thread

private const val MAX_TEXT = 20_100
private const val MAX_ANCESTORS = 40
private const val READY_ATTEMPTS = 4
private const val READY_DELAY_MILLIS = 120L
private const val TIMEOUT_MILLIS = 700L

internal data class Bounds(val left: Double, val top: Double, val width: Double, val height: Double)

internal data class SelectedText(val text: String, val bounds: Bounds?, val editable: Boolean)

internal data class FocusReport(
    val secure: Boolean = false,
    val editable: Boolean = false,
    val selection: SelectedText? = null,
    val isReady: Boolean = false,
)

internal class UiAutomation {
    private val worker = Executors.newSingleThreadExecutor { task -> Thread(task, "bifrost-uia").apply { isDaemon = true } }
    private val automation: ComObject? by lazy(::create)

    fun warmUp() {
        worker.execute { automation?.child(GET_FOCUSED_ELEMENT)?.close() }
    }

    fun awaken(pid: Int) {
        thread(isDaemon = true) { inspect(pid) }
    }

    fun inspectWhenReady(pid: Int): FocusReport? {
        repeat(READY_ATTEMPTS) {
            inspect(pid)?.takeIf { it.isReady || it.secure }?.let { return it }
            Thread.sleep(READY_DELAY_MILLIS)
        }
        return inspect(pid)
    }

    fun inspect(pid: Int): FocusReport? = onWorker {
        val root = automation ?: return@onWorker null
        val focused = root.child(GET_FOCUSED_ELEMENT)?.use { element -> inspectFocused(root, element, pid) }
        if (focused?.secure == true || focused?.selection != null) return@onWorker focused
        val underPointer = root.child(ELEMENT_FROM_POINT, pointerLocation().packed)?.use { selectionAround(root, it, pid) }
        (focused ?: FocusReport()).copy(selection = underPointer)
    }

    fun isFocusSafe(): Boolean = onWorker { automation?.child(GET_FOCUSED_ELEMENT)?.use { !isPassword(it) } } ?: false

    private fun <T> onWorker(task: () -> T?): T? {
        val pending = worker.submit(Callable(task))
        return try {
            pending.get(TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            pending.cancel(false)
            null
        } catch (failure: ExecutionException) {
            System.err.println("UI Automation: ${failure.cause?.javaClass?.simpleName}")
            null
        }
    }

    private fun create(): ComObject? {
        ole32.CoInitializeEx(null, MULTITHREADED)
        val result = PointerByReference()
        val status = ole32.CoCreateInstance(guidMemory(CLASS_ID), null, IN_PROCESS, guidMemory(INTERFACE_ID), result)
        return result.value?.takeIf { status >= 0 }?.let(::ComObject)
    }

    private fun inspectFocused(root: ComObject, element: ComObject, pid: Int): FocusReport? {
        if (!belongsTo(element, pid)) return null
        if (isPassword(element)) return FocusReport(secure = true)
        return FocusReport(
            editable = isEditable(element),
            selection = selectionAround(root, element, pid) ?: classicSelection(element),
            isReady = element.intResult(CONTROL_TYPE) !in containerControls,
        )
    }

    private fun selectionAround(root: ComObject, start: ComObject, pid: Int): SelectedText? {
        if (!belongsTo(start, pid) || isPassword(start)) return null
        selectionOf(start)?.let { return it }
        return root.child(RAW_VIEW_WALKER)?.use { walker -> selectionAbove(walker, start) }
    }

    private fun selectionAbove(walker: ComObject, start: ComObject): SelectedText? {
        val visited = mutableListOf<ComObject>()
        try {
            var current = start
            repeat(MAX_ANCESTORS) {
                current = walker.pointerResult(PARENT_ELEMENT, current.address)?.let(::ComObject) ?: return null
                visited += current
                selectionOf(current)?.let { return it }
            }
            return null
        } finally {
            visited.forEach(ComObject::close)
        }
    }

    private fun selectionOf(element: ComObject): SelectedText? =
        element.pattern(TEXT_PATTERN, TEXT_PATTERN_ID)?.use { pattern ->
            pattern.child(GET_SELECTION)?.use { ranges -> firstText(ranges, isEditable(element)) }
        }

    private fun firstText(ranges: ComObject, editable: Boolean): SelectedText? {
        val count = ranges.intResult(RANGE_COUNT) ?: 0
        return (0 until count).firstNotNullOfOrNull { index ->
            ranges.child(RANGE_AT, index.toLong())?.use { range ->
                val text = range.text(RANGE_TEXT, MAX_TEXT.toLong()).orEmpty().normalized()
                if (text.isBlank()) null else SelectedText(text, unionOf(range.doubles(RANGE_BOUNDS)), editable)
            }
        }
    }

    private fun classicSelection(element: ComObject): SelectedText? {
        if (element.text(CLASS_NAME) != "Edit") return null
        val window = element.pointerResult(NATIVE_WINDOW) ?: return null
        return selectedTextOf(window)?.let { SelectedText(it.normalized().take(MAX_TEXT), null, isEditable(element)) }
    }

    private fun belongsTo(element: ComObject, pid: Int): Boolean {
        val owner = element.intResult(PROCESS_ID) ?: return false
        return owner == pid || WindowsApps.isEmbeddedBrowserOf(owner, pid)
    }

    private fun isPassword(element: ComObject) = element.intResult(IS_PASSWORD).let { it != null && it != 0 }

    private fun isEditable(element: ComObject): Boolean {
        val readOnly = element.pattern(VALUE_PATTERN, VALUE_PATTERN_ID)?.use { it.intResult(IS_READ_ONLY) }
        if (readOnly != null) return readOnly == 0
        return element.intResult(CONTROL_TYPE).let { it == EDIT_CONTROL || it == DOCUMENT_CONTROL }
    }

    private fun ComObject.pattern(id: Long, interfaceId: String): ComObject? =
        guidMemory(interfaceId).use { child(PATTERN_AS, id, Pointer.nativeValue(it)) }

    private companion object {
        const val MULTITHREADED = 0
        const val IN_PROCESS = 1
        const val CLASS_ID = "{FF48DBA4-60EF-4201-AA87-54103EEF594E}"
        const val INTERFACE_ID = "{30CBE57D-D9D0-452A-AB13-7AC5AC4825EE}"
        const val TEXT_PATTERN_ID = "{32EBA289-3583-42C9-9C59-3B6D9A1E9B6A}"
        const val VALUE_PATTERN_ID = "{A94CD8B1-0844-4CD6-9D2D-640537AB39E9}"
        const val TEXT_PATTERN = 10014L
        const val VALUE_PATTERN = 10002L
        const val EDIT_CONTROL = 50004
        const val DOCUMENT_CONTROL = 50030
        val containerControls = setOf(null, 50032, 50033)
        const val ELEMENT_FROM_POINT = 7
        const val GET_FOCUSED_ELEMENT = 8
        const val RAW_VIEW_WALKER = 16
        const val PARENT_ELEMENT = 3
        const val PATTERN_AS = 14
        const val PROCESS_ID = 20
        const val CONTROL_TYPE = 21
        const val CLASS_NAME = 30
        const val IS_PASSWORD = 35
        const val NATIVE_WINDOW = 36
        const val GET_SELECTION = 5
        const val RANGE_COUNT = 3
        const val RANGE_AT = 4
        const val RANGE_BOUNDS = 10
        const val RANGE_TEXT = 12
        const val IS_READ_ONLY = 5
    }
}

internal fun String.normalized() = replace("\r\n", "\n").replace('\r', '\n').replace("\uFFFC", "")

internal fun unionOf(rectangles: DoubleArray): Bounds? {
    val lines = rectangles.toList().chunked(4).filter { it.size == 4 && it[2] > 0 && it[3] > 0 }
    if (lines.isEmpty()) return null
    val left = lines.minOf { it[0] }
    val top = lines.minOf { it[1] }
    return Bounds(left, top, lines.maxOf { it[0] + it[2] } - left, lines.maxOf { it[1] + it[3] } - top)
}
