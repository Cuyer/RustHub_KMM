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

/** Android 12+ wallpaper palette availability; false elsewhere. */
expect val supportsDynamicColor: Boolean

/** 24-hour clock preference. */
@Composable
expect fun platformUses24HourClock(): Boolean

/** Current window height in dp (Configuration on Android, container size on iOS). */
@Composable
expect fun rememberScreenHeightDp(): androidx.compose.ui.unit.Dp

/** Store package/bundle identifier for store deep links. */
expect fun platformPackageName(): String

/** Google Ad Inspector (debug tooling); Android-only. */
expect val adInspectorAvailable: Boolean
expect fun openAdInspector()

/** androidx.activity ReportDrawnWhen on Android; no-op elsewhere. */
@Composable
expect fun ReportFirstDrawWhen(predicate: () -> Boolean)

/** Store build number (versionCode / CFBundleVersion). */
@Composable
expect fun platformVersionCode(): Long

/** Google OSS licenses activity — Android-only feature. */
expect val ossLicensesAvailable: Boolean

/**
 * Whether billing goes through Apple rather than Google Play.
 *
 * Drives store-specific copy: App Store Review Guideline 3.1.2 requires an
 * iOS subscription to document the App Store cancellation path, and the shared
 * paywall used to tell every user - iOS included - to cancel in Google Play.
 */
expect val usesAppleBilling: Boolean

/** Returns an opener bound to the current context; invoke with the screen title. */
@Composable
expect fun rememberOssLicensesOpener(): (String) -> Boolean

/** UIAutomator / baseline-profile run detection; always false on iOS. */
@Composable
expect fun isAutomatedRun(): Boolean

/**
 * Store screenshots: the screen an automated run opens on, such as `item/1234`
 * (see `AutomationScreen` for the vocabulary). Null outside an automated run, and
 * when the driver named none.
 */
@Composable
expect fun automationScreen(): String?

/**
 * Android: `testTagsAsResourceId = true`, exposing Compose testTags to
 * UIAutomator via `By.res(...)`. iOS: identity — XCUITest reads testTag
 * through accessibility identifiers already.
 */
expect fun androidx.compose.ui.Modifier.exposeTestTagsAsResourceIds(): androidx.compose.ui.Modifier
