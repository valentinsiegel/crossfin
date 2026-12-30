package dev.naison.crossfin.ui.player

import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import platform.Foundation.localizedStringForLanguageCode

// iOS names both codes of a language (ISO 639-2/B and T).
internal actual fun languageName(code: String): String? =
    NSLocale.currentLocale.localizedStringForLanguageCode(code.lowercase())?.replaceFirstChar {
        it.titlecase()
    }
