package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.Language
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

actual fun updateAppLanguage(language: Language) {
    val tag = language.toLanguageTag()
    NSUserDefaults.standardUserDefaults.setObject(tag, forKey = LANGUAGE_KEY)
    NSUserDefaults.standardUserDefaults.setObject(listOf(tag), forKey = APPLE_LANGUAGES_KEY)
    NSUserDefaults.standardUserDefaults.synchronize()
}

actual fun getCurrentAppLanguage(): Language {
    val storedTag = NSUserDefaults.standardUserDefaults.stringForKey(LANGUAGE_KEY)
    val preferredTag = storedTag
        ?: NSLocale.preferredLanguages.firstOrNull() as? String
        ?: return Language.ENGLISH
    return preferredTag.toLanguage()
}

private fun Language.toLanguageTag(): String = when (this) {
    Language.ENGLISH -> "en"
    Language.POLISH -> "pl"
    Language.GERMAN -> "de"
    Language.FRENCH -> "fr"
    Language.RUSSIAN -> "ru"
    Language.PORTUGUESE -> "pt"
    Language.SPANISH -> "es"
    Language.UKRAINIAN -> "uk"
}

private fun String.toLanguage(): Language = when (substringBefore("-").lowercase()) {
    "pl" -> Language.POLISH
    "de" -> Language.GERMAN
    "fr" -> Language.FRENCH
    "ru" -> Language.RUSSIAN
    "pt" -> Language.PORTUGUESE
    "es" -> Language.SPANISH
    "uk" -> Language.UKRAINIAN
    else -> Language.ENGLISH
}

private const val LANGUAGE_KEY = "RustHubLanguage"
private const val APPLE_LANGUAGES_KEY = "AppleLanguages"
