package pl.cuyer.rusthub.android.util.composeUtil

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.util.getCurrentAppLanguage
import java.util.Locale

@Composable
fun rememberCurrentLanguage(): State<Language> {
    val configuration = LocalConfiguration.current // recomposes on locale/config changes
    val language = remember(configuration) {
        val locale = runCatching {
            AppCompatDelegate.getApplicationLocales().takeIf { !it.isEmpty }?.get(0)
        }.getOrNull()
        val code = (locale ?: Locale.getDefault()).language
        when (code) {
            "pl" -> Language.POLISH
            "de" -> Language.GERMAN
            "fr" -> Language.FRENCH
            "ru" -> Language.RUSSIAN
            "pt" -> Language.PORTUGUESE
            "es" -> Language.SPANISH
            "uk" -> Language.UKRAINIAN
            else -> Language.ENGLISH
        }
    }
    return rememberUpdatedState(language)
}

/**
 * Reports the current app language to [onLanguageChange] whenever it changes.
 *
 * Screens need this because a locale switch recreates the Activity but not the shared
 * ViewModels: anything a ViewModel resolved eagerly through `StringProvider` — server
 * row labels, filter sheet labels — keeps the previous language until it is told to
 * re-resolve. The ON_RESUME pass covers the common case where the switch happened on
 * the Settings screen, so this screen was not composed when the locale actually changed
 * and only sees the new one on the way back.
 *
 * [onLanguageChange] must be idempotent; it is called with the unchanged language too.
 */
@Composable
fun ObserveAppLanguage(onLanguageChange: (Language) -> Unit) {
    val currentLanguage by rememberCurrentLanguage()
    val currentOnLanguageChange by rememberUpdatedState(onLanguageChange)
    var observedLanguage by remember { mutableStateOf(currentLanguage) }

    LaunchedEffect(currentLanguage) {
        if (observedLanguage != currentLanguage) {
            observedLanguage = currentLanguage
            currentOnLanguageChange(currentLanguage)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        currentOnLanguageChange(getCurrentAppLanguage())
    }
}
