package dev.bifrost.app.platform.windows

import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import com.sun.jna.win32.StdCallLibrary
import dev.bifrost.core.Language
import java.lang.ref.Reference

@Suppress("FunctionName")
internal interface LinguisticServices : StdCallLibrary {
    fun MappingGetServices(options: Pointer, services: PointerByReference, count: IntByReference): Int
    fun MappingRecognizeText(service: Pointer, text: WString, length: Int, index: Int, options: Pointer?, result: Pointer): Int
    fun MappingFreePropertyBag(result: Pointer): Int
}

private const val SHORT_TEXT = 40

internal object WindowsLanguageDetector {
    private val library by lazy { Native.load("elscore", LinguisticServices::class.java) }
    private val service: Pointer? by lazy {
        val identifier = guidMemory("{CF7E00B1-909B-4D95-A8F4-611F7C377702}")
        val options = Memory(80).apply {
            clear()
            setLong(0, 80)
            setPointer(64, identifier)
        }
        val found = PointerByReference()
        val count = IntByReference()
        val status = library.MappingGetServices(options, found, count)
        Reference.reachabilityFence(identifier)
        if (status >= 0 && count.value > 0) found.value else null
    }

    fun detect(text: String, preferred: Collection<Language>): Language? = choose(candidates(text), text, preferred)

    fun candidates(text: String): List<Language> {
        val detector = service ?: return emptyList()
        val result = Memory(64).apply {
            clear()
            setLong(0, 64)
        }
        if (library.MappingRecognizeText(detector, WString(text), text.length, 0, null, result) < 0) return emptyList()
        try {
            if (result.getInt(16) == 0) return emptyList()
            val range = result.getPointer(8) ?: return emptyList()
            val names = range.getPointer(24) ?: return emptyList()
            return names.wideStrings(range.getInt(32)).mapNotNull(::languageOf).distinct()
        } finally {
            library.MappingFreePropertyBag(result)
        }
    }

    private fun Pointer.wideStrings(bytes: Int) =
        String(getCharArray(0, bytes / 2)).split('\u0000').filter(String::isNotEmpty)

    private fun languageOf(tag: String) =
        Language.fromCode(tag) ?: Language.entries.firstOrNull { it.code.substringBefore('-') == tag.substringBefore('-') }
}

private val portugueseWords = setOf(
    "blz", "vc", "vcs", "tb", "tbm", "obg", "vlw", "flw", "hj", "né", "tá", "cê", "valeu", "beleza", "fechou", "obrigado", "obrigada",
)

private fun markedLanguage(text: String): Language? {
    val words = text.lowercase().split(Regex("[^\\p{L}]+"))
    return when {
        text.any { it in "ñÑ¿¡" } -> Language.SPANISH
        text.any { it in "ãõÃÕ" } || words.any { it in portugueseWords } -> Language.PORTUGUESE
        else -> null
    }.takeIf { text.length <= SHORT_TEXT }
}

internal fun choose(candidates: List<Language>, text: String, preferred: Collection<Language>): Language? {
    val best = markedLanguage(text) ?: candidates.firstOrNull()
    if (best in preferred || text.length > SHORT_TEXT) return best
    return candidates.firstOrNull { it in preferred } ?: best
}
