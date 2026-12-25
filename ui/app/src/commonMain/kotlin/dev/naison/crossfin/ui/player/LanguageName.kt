package dev.naison.crossfin.ui.player

/**
 * The name of an ISO 639-2 language in the TV's language, such as "English" for "eng". Null when
 * unknown.
 */
internal expect fun languageName(code: String): String?

/**
 * The code Jellyfin's language list gives (ISO 639-2/B) for the other code of French and German
 * (ISO 639-2/T).
 */
internal fun bibliographic(code: String) =
    when (code.lowercase()) {
        "fra" -> "fre"
        "deu" -> "ger"
        else -> code.lowercase()
    }
