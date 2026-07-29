package pl.cuyer.rusthub

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ThemeProto {
    @SerialName("THEME_SYSTEM")
    THEME_SYSTEM,
    @SerialName("THEME_LIGHT")
    THEME_LIGHT,
    @SerialName("THEME_DARK")
    THEME_DARK
}

@Serializable
data class UserPreferencesProto(
    @SerialName("theme_config")
    val themeConfig: ThemeProto = ThemeProto.THEME_SYSTEM,
    @SerialName("use_dynamic_color")
    val useDynamicColor: Boolean = true,
    @SerialName("use_system_colors")
    val useSystemColors: Boolean = true,
    @SerialName("review_positive_interaction_count")
    val reviewPositiveInteractionCount: Int = 0,
    @SerialName("review_last_request_epoch_millis")
    val reviewLastRequestEpochMillis: Long = 0L,
    @SerialName("review_last_request_version_name")
    val reviewLastRequestVersionName: String = "",
    // Appended last so it takes proto field 7 and existing stored payloads
    // keep deserializing - kotlinx protobuf derives indices from declaration
    // order.
    @SerialName("force_wipe_reminders")
    val forceWipeReminders: Boolean = false,
    // Appended in declaration order so these take fields 8 and 9. 0 means the
    // limits have not been fetched yet and the client falls back to
    // FreeTierLimits.
    @SerialName("free_favourites_limit")
    val freeFavouritesLimit: Int = 0,
    @SerialName("free_subscriptions_limit")
    val freeSubscriptionsLimit: Int = 0,
    @SerialName("free_raids_limit")
    val freeRaidsLimit: Int = 0,
    // Appended in declaration order so this takes field 11. True only when the
    // last review request provably never displayed a dialog, so payloads
    // written by older builds default to false and keep the full cooldown.
    @SerialName("review_last_request_suppressed")
    val reviewLastRequestSuppressed: Boolean = false,
)
