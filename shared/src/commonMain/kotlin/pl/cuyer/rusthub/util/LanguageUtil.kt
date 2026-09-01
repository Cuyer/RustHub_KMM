package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.Language

expect fun updateAppLanguage(language: Language)
expect fun getCurrentAppLanguage(): Language

/**
 * Re-applies the stored language choice to whatever the platform resolves
 * strings against, before the first string is read.
 *
 * Android needs nothing: `AppCompatDelegate` persists per-app locales itself
 * (`autoStoreLocales`, see the AndroidManifest) and the system restores them
 * ahead of the process drawing anything.
 *
 * iOS holds the selected locale in PROCESS state - moko-resources'
 * `StringDesc.localeType` - which is lost on every launch, so it has to be
 * restored from the stored preference explicitly. Without this call the
 * picker's choice survives a relaunch on disk and is ignored on screen.
 */
expect fun applyStoredAppLanguage()
