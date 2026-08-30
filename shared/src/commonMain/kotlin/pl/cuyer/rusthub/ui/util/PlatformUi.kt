package pl.cuyer.rusthub.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import dev.icerock.moko.permissions.PermissionsController
import pl.cuyer.rusthub.domain.model.Language

/** OS-level reduced-motion preference. */
@Composable
expect fun prefersReducedMotion(): Boolean

/**
 * Current app language as compose state. Android derives it from
 * AppCompatDelegate per-app locales; iOS from NSLocale.
 */
@Composable
expect fun rememberCurrentLanguage(): State<Language>

/**
 * moko-permissions needs its controller bound to the Activity on Android;
 * the iOS controller needs no binding. Same call site either way.
 */
@Composable
expect fun PermissionsBindEffect(controller: PermissionsController)

/**
 * The platform "activity" handle shared actions carry as `Any` (billing flow,
 * consent forms, rewarded ads). Android: the current Activity. iOS: the root
 * UIViewController.
 */
@Composable
expect fun rememberPlatformActivity(): Any

internal fun String.toLanguage(): Language = when (this) {
    "pl" -> Language.POLISH
    "de" -> Language.GERMAN
    "fr" -> Language.FRENCH
    "ru" -> Language.RUSSIAN
    "pt" -> Language.PORTUGUESE
    "es" -> Language.SPANISH
    "uk" -> Language.UKRAINIAN
    else -> Language.ENGLISH
}
