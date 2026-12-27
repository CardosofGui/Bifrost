package dev.bifrost.core

enum class Language(val code: String, val label: String, val promptName: String) {
    PORTUGUESE("pt", "Português", "Brazilian Portuguese"),
    SPANISH("es", "Espanhol", "Spanish"),
    ENGLISH("en", "Inglês", "English"),
    FRENCH("fr", "Francês", "French"),
    GERMAN("de", "Alemão", "German"),
    ITALIAN("it", "Italiano", "Italian"),
    DUTCH("nl", "Holandês", "Dutch"),
    POLISH("pl", "Polonês", "Polish"),
    RUSSIAN("ru", "Russo", "Russian"),
    UKRAINIAN("uk", "Ucraniano", "Ukrainian"),
    TURKISH("tr", "Turco", "Turkish"),
    ARABIC("ar", "Árabe", "Arabic"),
    HINDI("hi", "Hindi", "Hindi"),
    JAPANESE("ja", "Japonês", "Japanese"),
    KOREAN("ko", "Coreano", "Korean"),
    CHINESE("zh-Hans", "Chinês", "Simplified Chinese");

    companion object {
        fun fromCode(code: String): Language? = entries.firstOrNull { it.code == code }
    }
}
