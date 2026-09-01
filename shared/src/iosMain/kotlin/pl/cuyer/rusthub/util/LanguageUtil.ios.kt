package pl.cuyer.rusthub.util

import dev.icerock.moko.resources.desc.StringDesc
import pl.cuyer.rusthub.domain.model.Language
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

actual fun updateAppLanguage(language: Language) {
    val tag = language.toLanguageTag()
    NSUserDefaults.standardUserDefaults.setObject(tag, forKey = LANGUAGE_KEY)
    NSUserDefaults.standardUserDefaults.setObject(listOf(tag), forKey = APPLE_LANGUAGES_KEY)
    NSUserDefaults.standardUserDefaults.synchronize()
    applyLocaleToResources(tag)
}

/**
 * Point moko-resources at a specific `<tag>.lproj` inside the resource bundle.
 *
 * Writing AppleLanguages is not enough on iOS. moko resolves every string
 * through [StringDesc.localeType], which defaults to `System` — and `System`
 * hands back the root bundle unchanged, so Foundation picks the localization
 * it resolved when the bundle was first touched and never reconsiders. The
 * result was an app that stored "pl", reported Polish in Settings, and drew
 * every screen in English. `Custom` looks up the matching .lproj directly.
 */
private fun applyLocaleToResources(tag: String) {
    StringDesc.localeType = StringDesc.LocaleType.Custom(tag)
}

/**
 * Re-apply the stored language to the resource layer at launch.
 *
 * [StringDesc.localeType] is process state, so it is lost on every cold start
 * and has to be restored before the first string is read. Call this from the
 * host's `init`, ahead of Koin and the first composition.
 */
fun applyStoredAppLanguage() {
    applyLocaleToResources(getCurrentAppLanguage().toLanguageTag())
}

actual fun getCurrentAppLanguage(): Language {
    val storedTag = NSUserDefaults.standardUserDefaults.stringForKey(LANGUAGE_KEY)
    val preferredTag = storedTag
        ?: NSLocale.preferredLanguages.firstOrNull() as? String
        ?: return Language.ENGLISH
    return preferredTag.toLanguage()
}

internal fun Language.toLanguageTag(): String = when (this) {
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
