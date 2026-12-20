package pl.cuyer.rusthub.util

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.domain.model.AuthProvider

expect class RemoteConfig() {
    suspend fun fetchAndActivate(): Boolean
    fun getBoolean(key: String): Boolean
    fun getLong(key: String): Long
    fun getString(key: String): String
}

fun RemoteConfig.getEnabledSocialAuthProviders(): ImmutableList<AuthProvider> {
    return socialAuthProvidersInDisplayOrder
        .filter { isSocialAuthProviderEnabled(it) }
        .toImmutableList()
}

fun RemoteConfig.isSocialAuthProviderEnabled(provider: AuthProvider): Boolean {
    return when (provider) {
        AuthProvider.GOOGLE -> getBoolean(RemoteConfigKeys.GOOGLE_AUTH_ENABLED)
        AuthProvider.VK -> getBoolean(RemoteConfigKeys.VK_AUTH_ENABLED)
        AuthProvider.APPLE -> getBoolean(RemoteConfigKeys.APPLE_AUTH_ENABLED)
        AuthProvider.LOCAL,
        AuthProvider.ANONYMOUS -> false
    }
}

object RemoteConfigKeys {
    const val GOOGLE_AUTH_ENABLED = "GOOGLE_AUTH_ENABLED"
    const val APPLE_AUTH_ENABLED = "APPLE_AUTH_ENABLED"
    const val VK_AUTH_ENABLED = "VK_AUTH_ENABLED"
    const val FEATURE_SUBSCRIPTION_ENABLED = "FEATURE_SUBSCRIPTION_ENABLED"
    const val FEATURE_ADS_ENABLED = "FEATURE_ADS_ENABLED"
    const val ADS_BANNER_ENABLED = "ADS_BANNER_ENABLED"
    const val ADS_FARMING_RESULT_ENABLED = "ADS_FARMING_RESULT_ENABLED"

    /** Shows the PC | Console switch on the server list. On unless the console turns it off. */
    const val CONSOLE_SERVERS_ENABLED = "CONSOLE_SERVERS_ENABLED"

    /** Minutes between two farming result interstitials; 0 turns the interval off. */
    const val ADS_FARMING_MIN_INTERVAL_MINUTES = "ADS_FARMING_MIN_INTERVAL_MINUTES"

    /** Farming result interstitials per rolling 24 hours; 0 turns the cap off. */
    const val ADS_FARMING_MAX_PER_DAY = "ADS_FARMING_MAX_PER_DAY"

    /** Completed calculations on an install that never lead to a farming interstitial. */
    const val ADS_FARMING_FREE_SOLVES = "ADS_FARMING_FREE_SOLVES"

    /** The electricity planner's interstitial, shown on leaving an engaged editor session. */
    const val ADS_ELECTRICITY_ENABLED = "ADS_ELECTRICITY_ENABLED"

    /** Minutes between two planner interstitials; 0 turns the interval off. */
    const val ADS_ELECTRICITY_MIN_INTERVAL_MINUTES = "ADS_ELECTRICITY_MIN_INTERVAL_MINUTES"

    /** Planner interstitials per rolling 24 hours; 0 turns the cap off. */
    const val ADS_ELECTRICITY_MAX_PER_DAY = "ADS_ELECTRICITY_MAX_PER_DAY"

    /** Engaged editor sessions on an install that never lead to a planner interstitial. */
    const val ADS_ELECTRICITY_FREE_SESSIONS = "ADS_ELECTRICITY_FREE_SESSIONS"

    /**
     * Whether the app logs `ad_impression` with the paid value itself. On by
     * default on Android: the AdMob-Firebase link's automatic revenue
     * collection is documented for the legacy SDK only and showed nothing for
     * the next-gen SDK. Google Analytics does not de-duplicate, so if the link
     * ever starts reporting next-gen revenue on its own, turn this OFF or every
     * impression counts twice. iOS (classic SDK, link collects) defaults to off.
     */
    const val ADS_REVENUE_EVENTS_ENABLED = "ADS_REVENUE_EVENTS_ENABLED"

    /**
     * Corrections to the electricity planner's game numbers, so a rule the owner's in-game
     * check finds wrong is fixed without a release: a JSON object of `RuleKeys` names (or
     * `<shortName>.<field>`) to numbers, e.g. `{"Engine.framesPerSecond": 60}`. No in-app
     * default: unset reads as "", which means no overrides. See docs/electricity-planner.md §9.5.
     */
    const val ELECTRICITY_RULES = "ELECTRICITY_RULES"

    /**
     * Turns Farming's tab into Base, with the electricity planner beside Farming. Defaults to
     * on in every build; the shell reads it once per composition.
     */
    const val ELECTRICITY_PLANNER_ENABLED = "ELECTRICITY_PLANNER_ENABLED"

    /**
     * Shows the Industrial tab in the electricity palette. Off by default until the owner has
     * built the reference industrial circuits in game (docs/electricity-planner.md §11.8).
     * Plans that already hold industrial parts open and run either way.
     */
    const val ELECTRICITY_INDUSTRIAL_ENABLED = "ELECTRICITY_INDUSTRIAL_ENABLED"
}

// Apple first on iOS by App Store convention; the remote-config gate keeps it
// off Android, where AppleAuthClient is inert.
private val socialAuthProvidersInDisplayOrder =
    listOf(AuthProvider.APPLE, AuthProvider.GOOGLE, AuthProvider.VK)
