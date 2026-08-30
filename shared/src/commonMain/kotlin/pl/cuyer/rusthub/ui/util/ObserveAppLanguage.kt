package pl.cuyer.rusthub.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.util.getCurrentAppLanguage

/**
 * Reports the current app language to [onLanguageChange] whenever it changes.
 * See the ViewModel/StringProvider rationale in git history; ON_RESUME covers
 * a switch made on the Settings screen. [onLanguageChange] must be idempotent.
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
