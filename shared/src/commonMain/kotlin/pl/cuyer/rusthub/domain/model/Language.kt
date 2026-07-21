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
