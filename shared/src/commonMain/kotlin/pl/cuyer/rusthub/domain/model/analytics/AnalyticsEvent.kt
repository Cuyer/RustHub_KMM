package pl.cuyer.rusthub.domain.model.analytics

import pl.cuyer.rusthub.presentation.model.SubscriptionPlan

/**
 * Every analytics event the app can emit.
 *
 * Names and parameter keys are declared once here so they cannot drift between
 * platforms. Constraints imposed by Firebase Analytics, which both actuals
 * target: event names are <= 40 chars, alphanumeric + underscore, and must not
 * collide with a reserved name. Parameter values are truncated to 100 chars by
 * the platform actual.
 *
 * Deliberately absent: `session_start` (Firebase collects sessions
 * automatically).
 *
 * `ad_impression` is logged by hand, behind the `ADS_REVENUE_EVENTS_ENABLED`
 * remote-config switch. The AdMob app is linked to this Firebase project, and
 * that link is documented to collect AdMob revenue automatically, but only for
 * the legacy Google Mobile Ads SDK (`play-services-ads` 19+); on the next-gen
 * SDK Android ships with, the Firebase console showed no ad revenue at all.
 * Google Analytics does not de-duplicate: when both the link and a hand-logged
 * `ad_impression` carry revenue, every impression counts twice, which is why
 * the AdMob data-flow help page says not to link when logging from the paid
 * callback. So: Android logs [AdImpression] (switch on by default, turn it off
 * if Analytics ever starts doubling AdMob's own figures); iOS, still on the
 * classic SDK the link supports, leaves it off and lets the link collect. The
 * event uses the shape Google Analytics sums as ad revenue (`ad_platform`,
 * `ad_source`, `ad_format`, `ad_unit_name`, `value`, `currency`). The former
 * custom `ad_paid` event carried `value_micros` and never counted as revenue.
 */
sealed class AnalyticsEvent(
    val name: String,
    val params: Map<String, Any> = emptyMap(),
) {

    // ---- Lifecycle ----------------------------------------------------------

    /** Emitted from the host navigation root whenever the destination changes. */
    data class ScreenView(val screenName: String) : AnalyticsEvent(
        name = "screen_view",
        params = mapOf(PARAM_SCREEN_NAME to screenName),
    )

    // ---- Auth funnel --------------------------------------------------------

    data class AuthStarted(val method: String) : AnalyticsEvent(
        name = "auth_started",
        params = mapOf(PARAM_METHOD to method),
    )

    /**
     * [isNewUser] is whether this sign-in created the account, as the backend
     * reports it in the token response's `created` flag. Null when that cannot be
     * known - a social sign-in answered by a backend that predates the flag - and
     * then `is_new_user` is left out rather than guessed: the hard-coded `false`
     * it replaced counted every social sign-up as a returning user.
     */
    data class AuthCompleted(val method: String, val isNewUser: Boolean?) : AnalyticsEvent(
        name = "auth_completed",
        params = buildMap<String, Any> {
            put(PARAM_METHOD, method)
            isNewUser?.let { put(PARAM_IS_NEW_USER, it) }
        },
    )

    data class AuthFailed(val method: String, val reason: String) : AnalyticsEvent(
        name = "auth_failed",
        params = mapOf(PARAM_METHOD to method, PARAM_REASON to reason),
    )

    data class AccountUpgraded(val toMethod: String) : AnalyticsEvent(
        name = "account_upgraded",
        params = mapOf(PARAM_METHOD to toMethod),
    )

    /**
     * A guest's upgrade met an account the identity already had, and after
     * being told what would not carry over the guest chose to sign in to it.
     * Counts how often the merge the backend does not do is being asked for.
     */
    data class ExistingAccountSignIn(val method: String) : AnalyticsEvent(
        name = "existing_account_sign_in",
        params = mapOf(PARAM_METHOD to method),
    )

    // ---- Engagement ---------------------------------------------------------

    /**
     * [feature] is one of `servers`, `items`, `monuments`.
     *
     * Deliberately carries no result count: all three catalogs are Paging3
     * flows, so no count exists at the moment the search is submitted. The raw
     * query is also omitted — it is free-form user input.
     */
    data class SearchPerformed(val feature: String) : AnalyticsEvent(
        name = "search_performed",
        params = mapOf(PARAM_FEATURE to feature),
    )

    /**
     * The filter sheet closed - Apply or a dismissal; it saves each change as it
     * is made - with a filter dimension different from when it opened.
     * [dimensionCount] is how many dimensions were active when it closed.
     *
     * Once per visit to the sheet, not once per chip. The All/Favourites tab and
     * the sort are not filter dimensions and never log it. Builds before
     * 2026-09-15 logged it on every saved change instead - each chip, and the
     * tab and sort with a count of 0 - so earlier data overstates filter use.
     */
    data class FilterApplied(val dimensionCount: Int) : AnalyticsEvent(
        name = "filter_applied",
        params = mapOf(PARAM_DIMENSION_COUNT to dimensionCount),
    )

    data class ServerViewed(val serverId: Long) : AnalyticsEvent(
        name = "server_viewed",
        params = mapOf(PARAM_SERVER_ID to serverId),
    )

    data class ItemViewed(val slug: String) : AnalyticsEvent(
        name = "item_viewed",
        params = mapOf(PARAM_SLUG to slug),
    )

    data class MonumentViewed(val slug: String) : AnalyticsEvent(
        name = "monument_viewed",
        params = mapOf(PARAM_SLUG to slug),
    )

    data class RaidCreated(
        val playerCount: Int,
        val hasStartReminder: Boolean,
    ) : AnalyticsEvent(
        name = "raid_created",
        params = mapOf(
            PARAM_PLAYER_COUNT to playerCount,
            PARAM_HAS_START_REMINDER to hasStartReminder,
        ),
    )

    // ---- Farming ------------------------------------------------------------

    /**
     * Clones reached the library.
     *
     * [method] is `keypad` or `paste`, which is the only way to learn whether
     * the gene pad or the paste field is what people actually reach for.
     * [count] is how many landed in that one gesture — a fifteen-genome paste
     * is one event, not fifteen, and it should not read as one clone.
     *
     * Deliberately not emitted for a genome saved off a finished plan: that is
     * the feature feeding itself, not somebody entering data.
     */
    data class FarmingClonesAdded(val method: String, val count: Int) : AnalyticsEvent(
        name = "farming_clones_added",
        params = mapOf(PARAM_METHOD to method, PARAM_COUNT to count),
    )

    /**
     * A calculation finished and its plan went on screen.
     *
     * This is the event that answers whether the feature is used, rather than
     * merely opened — `screen_view` already covers opening it, and clones
     * entered but never solved is exactly the drop-off worth seeing.
     *
     * [reachedTarget] is the quality signal: a plan can be complete and still
     * miss the requested composition, and a run of those means either the pool
     * advice or the solver is failing people. [durationMs] is the only
     * measurement of the solver on real pools — everything in the design note
     * was benchmarked against synthetic ones.
     */
    data class FarmingPlanSolved(
        val poolSize: Int,
        val target: String,
        val reachedTarget: Boolean,
        val generations: Int,
        val durationMs: Long,
    ) : AnalyticsEvent(
        name = "farming_plan_solved",
        params = mapOf(
            PARAM_POOL_SIZE to poolSize,
            PARAM_TARGET to target,
            PARAM_REACHED_TARGET to reachedTarget,
            PARAM_GENERATIONS to generations,
            PARAM_DURATION_MS to durationMs,
        ),
    )

    /**
     * Leaving Farming after a calculation was a chance to show the result
     * interstitial, and [outcome] says what became of it: `shown`, or why not -
     * `first_plans` (the install's free plans, when Remote Config sets any), `cooldown`
     * (inside the minimum interval), `daily_cap` (the rolling 24-hour limit) or
     * `not_ready` (no ad had loaded yet).
     *
     * Logged only for players ads may be shown to, so the share of `shown` is
     * the placement's real show rate and the rest is what the pacing costs -
     * the numbers to tune the ADS_FARMING_* Remote Config keys against.
     */
    data class FarmingInterstitialOpportunity(val outcome: String) : AnalyticsEvent(
        name = "farming_interstitial_opportunity",
        params = mapOf(PARAM_OUTCOME to outcome),
    )

    // ---- Electricity --------------------------------------------------------

    /**
     * A saved plan opened in the electricity editor. [elementCount] says how big plans
     * get: a few parts to check one circuit, or a whole base.
     */
    data class ElectricityPlanOpened(val elementCount: Int) : AnalyticsEvent(
        name = "electricity_plan_opened",
        params = mapOf(PARAM_ELEMENT_COUNT to elementCount),
    )

    /**
     * The player started simulation mode. [speed] is the speed it starts at, by its analytics
     * name ("1x", "10x", "60x", "1h_per_s"); [elementCount] as in [ElectricityPlanOpened].
     */
    data class ElectricitySimulationStarted(val speed: String, val elementCount: Int) :
        AnalyticsEvent(
            name = "electricity_simulation_started",
            params = mapOf(PARAM_SPEED to speed, PARAM_ELEMENT_COUNT to elementCount),
        )

    /**
     * The player went through a guided tour of the planner, or [skipped] it. [tour] is
     * "editor" or "simulation".
     */
    data class ElectricityTourFinished(val tour: String, val skipped: Boolean) :
        AnalyticsEvent(
            name = "electricity_tour_finished",
            params = mapOf(PARAM_TOUR to tour, PARAM_SKIPPED to skipped),
        )

    /**
     * The player inserted a ready-made circuit (doc §10.12). [partsLeftOut] counts the parts
     * the cached catalog lacked, which the insert skipped.
     */
    data class ElectricityCircuitInserted(val circuit: String, val partsLeftOut: Int) :
        AnalyticsEvent(
            name = "electricity_circuit_inserted",
            params = mapOf(PARAM_CIRCUIT to circuit, PARAM_PARTS_LEFT_OUT to partsLeftOut),
        )

    /**
     * Plan sync found a plan changed on this phone and elsewhere and kept both: the other
     * version under the plan's id and this phone's edit as a "(conflict)" copy.
     */
    data object ElectricityPlanConflict : AnalyticsEvent(name = "electricity_plan_conflict")

    /**
     * The player left the electricity editor after a session that changed the plan or ran a
     * simulation: an interstitial opportunity. [outcome] is the pacing verdict, as Farming's.
     */
    data class ElectricityInterstitialOpportunity(val outcome: String) : AnalyticsEvent(
        name = "electricity_interstitial_opportunity",
        params = mapOf(PARAM_OUTCOME to outcome),
    )

    /**
     * A plan was made. [source] is [SOURCE_NEW] for an empty plan from the plans list, or
     * [SOURCE_DUPLICATE] for a copy made in the editor.
     */
    data class ElectricityPlanCreated(val source: String) : AnalyticsEvent(
        name = "electricity_plan_created",
        params = mapOf(PARAM_SOURCE to source),
    ) {
        companion object {
            const val SOURCE_NEW = "new"
            const val SOURCE_DUPLICATE = "duplicate"
        }
    }

    // ---- Retention ----------------------------------------------------------

    data class FavouriteAdded(val serverId: Long) : AnalyticsEvent(
        name = "favourite_added",
        params = mapOf(PARAM_SERVER_ID to serverId),
    )

    data class NotificationSubscribed(val serverId: Long) : AnalyticsEvent(
        name = "notification_subscribed",
        params = mapOf(PARAM_SERVER_ID to serverId),
    )

    /**
     * The first-follow "Get the wipe alert" sheet. [answer] is one of
     * [ANSWER_SHOWN], [ANSWER_ALLOWED], [ANSWER_DECLINED], [ANSWER_DISMISSED]
     * or [ANSWER_BLOCKED] (the OS refused for good and only Settings can undo it).
     * Shown-to-allowed is the activation funnel the wipe-cycle retention
     * thesis rests on, so it is measured rather than assumed.
     */
    data class WipeAlertPrompt(val answer: String) : AnalyticsEvent(
        name = "wipe_alert_prompt",
        params = mapOf(PARAM_ANSWER to answer),
    )

    /**
     * The user switched the force-wipe reminder, from [source]: [SOURCE_CARD]
     * (the bell on the countdown card) or [SOURCE_SETTINGS]. Settings' on-resume
     * permission reconcile rewrites the preference too, but that is the system
     * correcting it rather than a choice, and it is not logged.
     */
    data class ForceWipeReminderChanged(val enabled: Boolean, val source: String) : AnalyticsEvent(
        name = "force_wipe_reminder_changed",
        params = mapOf(PARAM_ENABLED to enabled, PARAM_SOURCE to source),
    )

    /** The home-screen widget offer: [step] is `offered` or `requested`. */
    data class WidgetPin(val step: String) : AnalyticsEvent(
        name = "widget_pin",
        params = mapOf(PARAM_STEP to step),
    )

    /**
     * Named `push_*` rather than `notification_*` because Firebase reserves
     * `notification_receive` / `notification_open` for its own FCM-generated
     * events; keeping ours distinct avoids conflating the two in reporting.
     *
     * One per delivery of a known type, shown or not. [displayed] is whether a
     * notification could reach the screen: false when the payload lacked a
     * field, when the app's notifications are off (on Android 13+ that includes
     * POST_NOTIFICATIONS never granted) or when the type's channel is blocked.
     * The backend keeps sending to those devices, so an open rate divides
     * `push_opened` by the `displayed` = 1 deliveries, not by all of them.
     */
    data class PushReceived(val type: String, val displayed: Boolean) : AnalyticsEvent(
        name = "push_received",
        params = mapOf(PARAM_TYPE to type, PARAM_DISPLAYED to displayed),
    )

    /**
     * [hadDeepLink] is what proves the deep-link work landed.
     *
     * Once per tap, logged when MainActivity is resumed. Logged any earlier, a
     * tap that brought the app back after the session timeout reached the SDK
     * before the resume that starts the new session, and carried no session id.
     */
    data class PushOpened(val type: String, val hadDeepLink: Boolean) : AnalyticsEvent(
        name = "push_opened",
        params = mapOf(PARAM_TYPE to type, PARAM_HAD_DEEP_LINK to hadDeepLink),
    )

    // ---- Session ------------------------------------------------------------

    /**
     * Keeps one visit in one session. Not a user action: leave it out of event
     * counts and funnels.
     *
     * Automatic screen reporting is off, and with it off only a destination
     * change refreshed the SDK's session clock while the app was in front —
     * banner impressions did not. After half an hour on one screen the next
     * pause and resume (a rotation, an ad closing) started a second
     * `session_start` mid-visit. `extend_session` = 1 extends the current
     * session, or starts one when none is active, so Android sends this only
     * while MainActivity is resumed, about every 20 minutes.
     */
    data object SessionKeepalive : AnalyticsEvent(
        name = "session_keepalive",
        params = mapOf(PARAM_EXTEND_SESSION to 1L),
    )

    // ---- Review prompt ------------------------------------------------------

    /**
     * The store's own rating prompt was requested (Play's In-App Review API,
     * StoreKit's `AppStore.requestReview`). Neither store says whether the
     * prompt appeared or what was chosen, and both keep a quota, so this
     * counts asks, never impressions. `review_prompt_shown` and
     * `review_prompt_answered` belonged to the app-owned dialog retired
     * 2026-09-02 and are not sent any more. [trigger] is the lowercase
     * `ReviewTrigger` name.
     */
    data class ReviewPromptRequested(val trigger: String) : AnalyticsEvent(
        name = "review_prompt_requested",
        params = mapOf(PARAM_TRIGGER to trigger),
    )


    // ---- Monetization -------------------------------------------------------

    /** Which free-tier ceiling the user ran into. */
    enum class Limit(val analyticsName: String) {
        FAVOURITE("favourite"),
        NOTIFICATION("notification"),
        RAID("raid"),
    }

    data class LimitHit(val limit: Limit, val isAnonymous: Boolean) : AnalyticsEvent(
        name = "limit_hit",
        params = mapOf(PARAM_LIMIT to limit.analyticsName, PARAM_IS_ANONYMOUS to isAnonymous),
    )

    data class SubscriptionScreenView(val source: String) : AnalyticsEvent(
        name = "subscription_screen_view",
        params = mapOf(PARAM_SOURCE to source),
    )

    data class SubscriptionPurchaseStarted(
        val plan: SubscriptionPlan,
        val source: String,
    ) : AnalyticsEvent(
        name = "subscription_purchase_started",
        params = mapOf(PARAM_PLAN to plan.name.lowercase(), PARAM_SOURCE to source),
    )

    data class SubscriptionPurchaseCompleted(
        val plan: SubscriptionPlan,
        val source: String,
    ) : AnalyticsEvent(
        name = "subscription_purchase_completed",
        params = mapOf(PARAM_PLAN to plan.name.lowercase(), PARAM_SOURCE to source),
    )

    data object RewardedAdLoaded : AnalyticsEvent(name = "rewarded_ad_loaded")

    data class RewardedAdFailedToLoad(val reason: String) : AnalyticsEvent(
        name = "rewarded_ad_failed_to_load",
        params = mapOf(PARAM_REASON to reason),
    )

    data object RewardedAdShown : AnalyticsEvent(name = "rewarded_ad_shown")

    data object RewardedAdDismissed : AnalyticsEvent(name = "rewarded_ad_dismissed")

    data class RewardedAdEarned(val suppressionDurationMs: Long) : AnalyticsEvent(
        name = "rewarded_ad_earned",
        params = mapOf(PARAM_SUPPRESSION_DURATION_MS to suppressionDurationMs),
    )

    /**
     * One paid impression, from the ad SDK's paid-event callback. [valueMicros]
     * is what the network reports for this impression (5_000 = $0.005);
     * `value` goes out in whole currency units because that is what Google
     * Analytics sums as ad revenue. [precision] is the network's confidence
     * (PRECISE, ESTIMATED, PUBLISHER_PROVIDED, UNKNOWN), so reports can leave
     * the guesses out.
     */
    data class AdImpression(
        val adFormat: String,
        val adUnitId: String,
        val adSource: String?,
        val valueMicros: Long,
        val currencyCode: String,
        val precision: String,
    ) : AnalyticsEvent(
        name = "ad_impression",
        params = mapOf(
            PARAM_AD_PLATFORM to AD_PLATFORM_ADMOB,
            PARAM_AD_SOURCE to (adSource?.takeIf { it.isNotBlank() } ?: AD_SOURCE_UNKNOWN),
            PARAM_AD_FORMAT to adFormat,
            PARAM_AD_UNIT_NAME to adUnitId,
            PARAM_VALUE to valueMicros / 1_000_000.0,
            PARAM_CURRENCY to currencyCode,
            PARAM_PRECISION to precision,
        ),
    )

    data object InterstitialAdLoaded : AnalyticsEvent(name = "interstitial_ad_loaded")

    data class InterstitialAdFailedToLoad(val reason: String) : AnalyticsEvent(
        name = "interstitial_ad_failed_to_load",
        params = mapOf(PARAM_REASON to reason),
    )

    data object InterstitialAdShown : AnalyticsEvent(name = "interstitial_ad_shown")

    data object InterstitialAdDismissed : AnalyticsEvent(name = "interstitial_ad_dismissed")

    /**
     * A stage of the remove-ads chain could not deliver its ad and the flow
     * moved on to the next stage. [fromFormat] is the stage that failed:
     * `rewarded` (older versions also report `rewarded_interstitial` and
     * `interstitial`); [reason] is `not_ready` (no fill / still loading) or
     * `show_failed` (SDK error while presenting). Both causes are the loader's
     * fault, never the user's.
     */
    data class RemoveAdsFallback(val fromFormat: String, val reason: String) : AnalyticsEvent(
        name = "remove_ads_fallback",
        params = mapOf(PARAM_FROM_FORMAT to fromFormat, PARAM_REASON to reason),
    )

    /**
     * Terminal event of the remove-ads chain when suppression was granted.
     * [source] is which stage delivered (`rewarded`; older versions also report
     * `rewarded_interstitial` and `interstitial`) or `grace` when every stage
     * failed through no fault of the user and the app granted the ad-free
     * window anyway. [reason] is
     * `earned` / `watched` for ad-backed grants, otherwise the final failure
     * cause (`no_ad_available`, `show_failed`).
     */
    data class RemoveAdsGranted(val source: String, val reason: String) : AnalyticsEvent(
        name = "remove_ads_granted",
        params = mapOf(PARAM_SOURCE to source, PARAM_REASON to reason),
    )

    /**
     * The user closed a rewarded-format ad before earning the reward — the one
     * outcome that is the user's own choice, so no suppression is granted.
     */
    data class RemoveAdsDeclined(val format: String) : AnalyticsEvent(
        name = "remove_ads_declined",
        params = mapOf(PARAM_FORMAT to format),
    )

    companion object {
        // Google Analytics' own ad-revenue parameters; the names are theirs.
        const val PARAM_AD_PLATFORM = "ad_platform"
        const val PARAM_AD_SOURCE = "ad_source"
        const val PARAM_AD_FORMAT = "ad_format"
        const val PARAM_AD_UNIT_NAME = "ad_unit_name"
        const val PARAM_VALUE = "value"
        const val PARAM_CURRENCY = "currency"
        const val PARAM_PRECISION = "precision"
        const val AD_PLATFORM_ADMOB = "AdMob"
        const val AD_SOURCE_UNKNOWN = "unknown"
        const val AD_FORMAT_BANNER = "banner"
        const val AD_FORMAT_REWARDED = "rewarded"
        const val AD_FORMAT_INTERSTITIAL = "interstitial"
        const val PARAM_SCREEN_NAME = "screen_name"
        const val PARAM_METHOD = "method"
        const val PARAM_IS_NEW_USER = "is_new_user"
        const val PARAM_REASON = "reason"
        const val PARAM_OUTCOME = "outcome"
        const val PARAM_FEATURE = "feature"
        const val PARAM_DIMENSION_COUNT = "dimension_count"
        const val PARAM_SERVER_ID = "server_id"
        const val PARAM_SLUG = "slug"
        const val PARAM_PLAYER_COUNT = "player_count"
        const val PARAM_HAS_START_REMINDER = "has_start_reminder"
        const val PARAM_TYPE = "type"
        const val PARAM_HAD_DEEP_LINK = "had_deep_link"
        const val PARAM_DISPLAYED = "displayed"
        // FirebaseAnalytics.Param.EXTEND_SESSION; the name is the SDK's.
        const val PARAM_EXTEND_SESSION = "extend_session"
        const val PARAM_LIMIT = "limit"
        const val PARAM_IS_ANONYMOUS = "is_anonymous"
        const val PARAM_SOURCE = "source"
        const val PARAM_PLAN = "plan"
        const val PARAM_SUPPRESSION_DURATION_MS = "suppression_duration_ms"
        const val PARAM_FORMAT = "format"
        const val PARAM_FROM_FORMAT = "from_format"
        const val PARAM_TRIGGER = "trigger"
        const val PARAM_COUNT = "count"
        const val PARAM_ELEMENT_COUNT = "element_count"
        const val PARAM_SPEED = "speed"
        const val PARAM_POOL_SIZE = "pool_size"
        const val PARAM_TARGET = "target"
        const val PARAM_REACHED_TARGET = "reached_target"
        const val PARAM_GENERATIONS = "generations"
        const val PARAM_DURATION_MS = "duration_ms"
        const val PARAM_ANSWER = "answer"
        const val PARAM_ENABLED = "enabled"
        const val PARAM_STEP = "step"
        const val PARAM_TOUR = "tour"
        const val PARAM_SKIPPED = "skipped"
        const val PARAM_CIRCUIT = "circuit"
        const val PARAM_PARTS_LEFT_OUT = "parts_left_out"

        const val ANSWER_SHOWN = "shown"
        const val ANSWER_ALLOWED = "allowed"
        const val ANSWER_DECLINED = "declined"
        const val ANSWER_DISMISSED = "dismissed"
        const val ANSWER_BLOCKED = "blocked"

        const val SOURCE_CARD = "card"
        const val SOURCE_SETTINGS = "settings"

        const val STEP_OFFERED = "offered"
        const val STEP_REQUESTED = "requested"

        /** Firebase truncates string parameter values beyond this length. */
        const val MAX_PARAM_VALUE_LENGTH = 100
    }
}
