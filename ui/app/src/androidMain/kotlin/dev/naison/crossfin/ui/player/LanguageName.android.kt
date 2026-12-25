package dev.naison.crossfin.ui.player

import java.util.Locale
import java.util.MissingResourceException

/** ISO 639-2/B codes the server stores that differ from the T codes of [Locale.getISO3Language]. */
private val BIBLIOGRAPHIC =
    mapOf(
        "alb" to "sqi",
        "arm" to "hye",
        "baq" to "eus",
        "bur" to "mya",
        "chi" to "zho",
        "cze" to "ces",
        "dut" to "nld",
        "fre" to "fra",
        "geo" to "kat",
        "ger" to "deu",
        "gre" to "ell",
        "ice" to "isl",
        "mac" to "mkd",
        "mao" to "mri",
        "may" to "msa",
        "per" to "fas",
        "rum" to "ron",
        "slo" to "slk",
        "tib" to "bod",
        "wel" to "cym",
    )

/** Three-letter codes to the two-letter ones, which every Locale names. */
private val TWO_LETTERS by lazy {
    Locale.getISOLanguages().associateBy {
        try {
            Locale.forLanguageTag(it).isO3Language
        } catch (_: MissingResourceException) {
            ""
        }
    }
}

internal actual fun languageName(code: String): String? {
    val lower = code.lowercase()
    val three = BIBLIOGRAPHIC[lower] ?: lower
    val tag = TWO_LETTERS[three] ?: three
    val name = Locale.forLanguageTag(tag).getDisplayLanguage(Locale.getDefault())
    // An unknown code comes back as itself.
    if (name.isEmpty() || name.equals(tag, ignoreCase = true)) return null
    return name.replaceFirstChar { it.titlecase(Locale.getDefault()) }
}
