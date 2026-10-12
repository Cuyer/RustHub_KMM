package pl.cuyer.rusthub.util

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import dev.icerock.moko.resources.desc.StringDesc
import dev.icerock.moko.resources.desc.Utils
import platform.Foundation.NSBundle
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.app_name
import pl.cuyer.rusthub.domain.model.Language

/**
 * iOS language switching.
 *
 * ## Why writing NSUserDefaults was not enough
 *
 * Every string on this platform is read through moko-resources, and its Apple
 * `stringResource` is `StringDesc.Resource(res).localized()`, which ends in
 * `Utils.localizedString`:
 *
 *     val bundle = StringDesc.localeType.getLocaleBundle(stringRes.bundle)
 *
 * `StringDesc.localeType` defaults to `LocaleType.System`, whose
 * `getLocaleBundle` returns the root bundle UNCHANGED - so every lookup went
 * through the localization iOS picked for the process at launch. This app never
 * assigned `localeType` anywhere, so the picker wrote a preference that nothing
 * read: the translations shipped in the bundle and the app did not use them.
 * `AppleLanguages` is not a substitute, because a value written into
 * NSUserDefaults at runtime only affects the NEXT launch.
 *
 * Android has the equivalent and always did - `StringProvider.android` re-reads
 * every string through `AppCompatDelegate.getApplicationLocales()`. This is the
 * missing other half, not a new mechanism.
 */
actual fun updateAppLanguage(language: Language) {
    val tag = language.toLanguageTag()
    NSUserDefaults.standardUserDefaults.setObject(tag, forKey = LANGUAGE_KEY)
    // Kept, but it is NOT what localizes the app. It aligns the OS-drawn
    // surfaces we do not render - permission alerts, the share sheet,
    // NSLocale-driven date and number formatting - with the in-app choice, and
    // it only takes effect from the next launch.
    NSUserDefaults.standardUserDefaults.setObject(listOf(tag), forKey = APPLE_LANGUAGES_KEY)
    NSUserDefaults.standardUserDefaults.synchronize()
    applyLanguage(language)
}

actual fun applyStoredAppLanguage() {
    applyLanguage(getCurrentAppLanguage())
}

actual fun getCurrentAppLanguage(): Language {
    val storedTag = NSUserDefaults.standardUserDefaults.stringForKey(LANGUAGE_KEY)
    val preferredTag = storedTag
        ?: NSLocale.preferredLanguages.firstOrNull() as? String
        ?: return Language.ENGLISH
    return preferredTag.toLanguage()
}

/**
 * Points moko-resources at [language]'s strings and tells the UI to re-read
 * them. Idempotent; safe to call on every launch.
 *
 * Called from the main thread only (the settings ViewModel's `viewModelScope`
 * is `Dispatchers.Main.immediate`, and `applyStoredAppLanguage` runs during
 * `initKoin`), which is what keeps the `localeType` global and the Compose
 * state write free of any cross-thread ordering question.
 */
private fun applyLanguage(language: Language) {
    StringDesc.localeType = localeTypeFor(language)
    IosAppLanguage.set(language)
}

/**
 * The `.lproj` moko-resources actually ships for [language].
 *
 * Not simply the language tag. moko writes the `base` source set as
 * `Base.lproj` and emits no `en.lproj`, and `LocaleType.Custom` degrades
 * SILENTLY for a directory that is not there: `getLocaleBundle` returns the
 * ROOT bundle, which answers in whatever language the process launched in.
 * Switching to English inside a session that started in Polish would therefore
 * have kept showing Polish - the same class of bug as the one above, one layer
 * down, and just as invisible.
 *
 * So the candidates are tried against moko's own resolution rather than
 * guessed at: `getLocaleBundle` returning something other than the root bundle
 * IS the proof that the directory exists. Asking the library rather than the
 * filesystem also means the tag is canonicalized exactly as the real lookup
 * will canonicalize it. An `en` source set added later is picked up with no
 * code change, because it is tried first.
 */
private fun localeTypeFor(language: Language): StringDesc.LocaleType {
    val root: NSBundle = SharedRes.strings.app_name.bundle
    val candidates = if (language == Language.ENGLISH) {
        listOfNotNull(
            language.toLanguageTag(),
            root.developmentLocalization,
            Utils.BASE_LOCALIZATION,
        )
    } else {
        listOf(language.toLanguageTag())
    }
    return candidates
        .map { StringDesc.LocaleType.Custom(it) }
        .firstOrNull { it.getLocaleBundle(root) !== root }
        ?: StringDesc.LocaleType.Custom(language.toLanguageTag())
}

/**
 * Process-wide, snapshot-backed view of the current app language.
 *
 * The compose read path needs a real state object. `rememberCurrentLanguage`
 * used to be `rememberUpdatedState(getCurrentAppLanguage())`, which re-reads
 * NSUserDefaults on every recomposition but can never CAUSE one, so nothing
 * redrew when the language changed. Android gets that for free from
 * `LocalConfiguration`; iOS has no equivalent, so the setter publishes here.
 *
 * Same shape as `ReducedMotionMonitor` in `PlatformUi.ios.kt`: one holder for
 * the life of the process, nothing to register and nothing to leak.
 */
object IosAppLanguage {
    private val backing = mutableStateOf(Language.ENGLISH)

    /** Read by `rememberCurrentLanguage()`; also drives `ObserveAppLanguage`. */
    val state: State<Language> get() = backing

    internal fun set(language: Language) {
        backing.value = language
    }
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
