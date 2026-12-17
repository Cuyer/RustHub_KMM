@file:OptIn(ExperimentalSerializationApi::class)

package pl.cuyer.rusthub

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

@Serializable
enum class ThemeProto {
    @SerialName("THEME_SYSTEM")
    THEME_SYSTEM,
    @SerialName("THEME_LIGHT")
    THEME_LIGHT,
    @SerialName("THEME_DARK")
    THEME_DARK
}

/**
 * Mirrors `commonMain/proto/user_preferences.proto`.
 *
 * Every field pins its proto number explicitly. Without [ProtoNumber] the
 * indices come from declaration order, which makes removing a retired field
 * silently reinterpret every field after it against already-stored payloads.
 * Numbers 6 and 11 are burnt: they held the in-app review request bookkeeping
 * (`review_last_request_version_name`, `review_last_request_suppressed`) and
 * must not be reused. Unknown numbers are skipped on read, so payloads written
 * by older builds still decode.
 */
@Serializable
data class UserPreferencesProto(
    @ProtoNumber(1)
    @SerialName("theme_config")
    val themeConfig: ThemeProto = ThemeProto.THEME_SYSTEM,
    @ProtoNumber(2)
    @SerialName("use_dynamic_color")
    val useDynamicColor: Boolean = false,
    @ProtoNumber(3)
    @SerialName("use_system_colors")
    val useSystemColors: Boolean = true,
    @ProtoNumber(4)
    @SerialName("review_positive_interaction_count")
    val reviewPositiveInteractionCount: Int = 0,
    @ProtoNumber(5)
    @SerialName("review_last_prompt_epoch_millis")
    val reviewLastPromptEpochMillis: Long = 0L,
    /**
     * On by default. The monthly force wipe is the one date the whole player
     * base plans around, and the reminder is a topic broadcast, so it costs
     * the server nothing per user.
     *
     * Defaulting it on cannot surprise anyone: displaying a notification needs
     * POST_NOTIFICATIONS on Android 13+ and authorization on iOS, and the app
     * only asks for those contextually when someone follows a server. A user
     * who never granted them sees nothing change; a user who did granted them
     * for wipe alerts, which is exactly what this is.
     */
    @ProtoNumber(7)
    @SerialName("force_wipe_reminders")
    val forceWipeReminders: Boolean = true,
    // 0 means the limits have not been fetched yet and the client falls back to
    // FreeTierLimits.
    @ProtoNumber(8)
    @SerialName("free_favourites_limit")
    val freeFavouritesLimit: Int = 0,
    @ProtoNumber(9)
    @SerialName("free_subscriptions_limit")
    val freeSubscriptionsLimit: Int = 0,
    @ProtoNumber(10)
    @SerialName("free_raids_limit")
    val freeRaidsLimit: Int = 0,
    // Set once the user answers "Don't ask again", or rates the app, in the
    // rating dialog. Defaults to false so existing payloads stay eligible.
    @ProtoNumber(12)
    @SerialName("review_opted_out")
    val reviewOptedOut: Boolean = false,
    /**
     * The first-follow "Get the wipe alert" sheet has been answered, either
     * way. It explains the notification permission once, at the moment a
     * follow makes it worth having; after that the follow control never
     * interrupts again and the alert state is only ever a snackbar.
     */
    @ProtoNumber(13)
    @SerialName("wipe_alert_prompt_shown")
    val wipeAlertPromptShown: Boolean = false,
    /**
     * The one-time offer to pin the force-wipe countdown widget has been
     * made (Android only; iOS has no widget). Taken or not, it is not repeated.
     */
    @ProtoNumber(14)
    @SerialName("widget_pin_offered")
    val widgetPinOffered: Boolean = false,
    /**
     * The last `GET /console/tabs` answer, so the console list offers Wiping soon offline too.
     * Server-derived, so it is not portable: the Android `PortablePreferencesBackup` allow-list leaves it out.
     */
    @ProtoNumber(15)
    @SerialName("console_wiping_soon")
    val consoleWipingSoon: Boolean = false,
    /** Server-derived Recommended gate; deliberately excluded from portable backup. */
    @ProtoNumber(16)
    @SerialName("console_recommended")
    val consoleRecommended: Boolean = false,
    /** Base opens Farming rather than Electricity; left out of portable backup too. */
    @ProtoNumber(17)
    @SerialName("base_segment_farming")
    val baseSegmentFarming: Boolean = false,
    /** The planner's editor tour has been shown; device-local, left out of portable backup. */
    @ProtoNumber(18)
    @SerialName("electricity_editor_tour_seen")
    val electricityEditorTourSeen: Boolean = false,
    /** The planner's simulation tour has been shown; left out of portable backup too. */
    @ProtoNumber(19)
    @SerialName("electricity_simulation_tour_seen")
    val electricitySimulationTourSeen: Boolean = false,
)
