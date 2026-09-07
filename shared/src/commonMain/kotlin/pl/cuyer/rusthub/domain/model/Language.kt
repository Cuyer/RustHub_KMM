package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
enum class Language {
    ENGLISH,
    POLISH,
    GERMAN,
    FRENCH,
    RUSSIAN,
    PORTUGUESE,
    SPANISH,
    UKRAINIAN;

    companion object {
        fun fromDisplayName(displayName: String): Language? {
            return entries.firstOrNull { it.displayName == displayName }
        }
    }
}

// Each language is shown as its own endonym so every user can find their
// language in the picker regardless of the currently selected app language.
val Language.displayName: String
    get() = when (this) {
        Language.ENGLISH -> "English"
        Language.POLISH -> "Polski"
        Language.GERMAN -> "Deutsch"
        Language.FRENCH -> "Français"
        Language.RUSSIAN -> "Русский"
        Language.PORTUGUESE -> "Português"
        Language.SPANISH -> "Español"
        Language.UKRAINIAN -> "Українська"
    }

// Value sent as the `language` query parameter to api.rusthub.me. The backend
// normalizes these (e.g. es -> es-ES, pt -> pt-BR, pl -> en) in its
// `normalizeLanguageCode`; keep this in sync with that mapping. Putting the
// language in the URL (rather than only the Accept-Language header) is what lets
// Cloudflare cache /items and /monuments per language — its default cache key
// includes the query string but ignores request headers.
fun Language.toApiValue(): String = when (this) {
    Language.ENGLISH -> "en"
    Language.POLISH -> "pl"
    Language.GERMAN -> "de"
    Language.FRENCH -> "fr"
    Language.RUSSIAN -> "ru"
    Language.PORTUGUESE -> "pt"
    Language.SPANISH -> "es"
    Language.UKRAINIAN -> "uk"
}

// BCP-47 primary subtag for the selected language. Deliberately separate from
// [toApiValue]: that one is a contract with api.rusthub.me's `normalizeLanguageCode`
// and is free to diverge (pl -> en today), whereas this one has to keep saying which
// language the user is actually reading. Used where the tag describes the app rather
// than addresses the backend — currently the ad report's diagnostics block.
fun Language.toLanguageTag(): String = when (this) {
    Language.ENGLISH -> "en"
    Language.POLISH -> "pl"
    Language.GERMAN -> "de"
    Language.FRENCH -> "fr"
    Language.RUSSIAN -> "ru"
    Language.PORTUGUESE -> "pt"
    Language.SPANISH -> "es"
    Language.UKRAINIAN -> "uk"
}
