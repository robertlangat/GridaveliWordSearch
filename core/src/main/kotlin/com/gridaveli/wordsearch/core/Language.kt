package com.gridaveli.wordsearch.core

/**
 * The 16 puzzle languages. [code] is the BCP-47 tag used for word bank files,
 * save files and Android resource qualifiers (Norwegian Bokmål is "nb").
 */
enum class Language(val code: String, val nativeName: String, val englishName: String) {
    ENGLISH("en", "English", "English"),
    SPANISH("es", "Español", "Spanish"),
    FRENCH("fr", "Français", "French"),
    PORTUGUESE("pt", "Português", "Portuguese"),
    RUSSIAN("ru", "Русский", "Russian"),
    GERMAN("de", "Deutsch", "German"),
    ITALIAN("it", "Italiano", "Italian"),
    SWEDISH("sv", "Svenska", "Swedish"),
    POLISH("pl", "Polski", "Polish"),
    CZECH("cs", "Čeština", "Czech"),
    SLOVAK("sk", "Slovenčina", "Slovak"),
    UKRAINIAN("uk", "Українська", "Ukrainian"),
    DUTCH("nl", "Nederlands", "Dutch"),
    DANISH("da", "Dansk", "Danish"),
    NORWEGIAN_BOKMAL("nb", "Norsk bokmål", "Norwegian Bokmål"),
    FINNISH("fi", "Suomi", "Finnish");

    companion object {
        fun fromCode(code: String?): Language? {
            if (code == null) return null
            val c = code.lowercase().replace('_', '-')
            entries.firstOrNull { it.code == c }?.let { return it }
            // Map common variants: "no", "nn" -> Bokmål, "pt-BR" -> pt, etc.
            val base = c.substringBefore('-')
            if (base == "no" || base == "nn") return NORWEGIAN_BOKMAL
            return entries.firstOrNull { it.code == base }
        }
    }
}
