package pl.cuyer.rusthub.presentation.features.settings

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.domain.model.Language

@Immutable
sealed interface SettingsAction {
    @Immutable
    data object OnChangePasswordClick : SettingsAction
    @Immutable
    data object OnNotificationsClick : SettingsAction
    @Immutable
    data object OnLogout : SettingsAction
    @Immutable
    data object OnSubscriptionClick : SettingsAction
    @Immutable
    data object OnDismissSubscriptionDialog : SettingsAction
    @Immutable
    data object OnSubscribe : SettingsAction
    @Immutable
    data object OnPrivacyPolicy : SettingsAction
    @Immutable
    data object OnTerms : SettingsAction
    @Immutable
    data class OnManagePrivacy(val activity: Any) : SettingsAction
    @Immutable
    data object OnDeleteAccount : SettingsAction
    @Immutable
    data object OnUpgradeAccount : SettingsAction
    @Immutable
    data object OnResume : SettingsAction
    @Immutable
    data object OnAbout : SettingsAction
    @Immutable
    data class OnThemeChange(val theme: Theme) : SettingsAction
    @Immutable
    data class OnDynamicColorsChange(val enabled: Boolean) : SettingsAction
    @Immutable
    data class OnUseSystemColorsChange(val enabled: Boolean) : SettingsAction

    @Immutable
    data class OnForceWipeRemindersChange(val enabled: Boolean) : SettingsAction
    /** The permanent way to the force-wipe widget, after the one-time offer. */
    @Immutable
    data object OnAddWidgetClick : SettingsAction
    @Immutable
    data class OnLanguageChange(val language: Language) : SettingsAction
    @Immutable
    data class OnWatchRewardedAd(val activity: Any) : SettingsAction
}
