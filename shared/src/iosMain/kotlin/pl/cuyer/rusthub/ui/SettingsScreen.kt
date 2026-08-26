package pl.cuyer.rusthub.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.model.isPasswordBased
import pl.cuyer.rusthub.presentation.features.settings.SettingsAction
import pl.cuyer.rusthub.presentation.features.settings.SettingsState

/**
 * Settings, ported to Compose Multiplatform.
 *
 * Rows are gated on the same state the Android screen uses — password-based
 * accounts get "Change password", anonymous ones get "Upgrade account" — so the
 * shared ViewModel remains the single source of that logic.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    state: SettingsState,
    onAction: (SettingsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.isLoading) {
        Column(modifier = modifier.fillMaxSize().padding(24.dp)) {
            LoadingIndicator()
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        state.username?.let { username ->
            ListItem(
                headlineContent = { Text(username) },
                supportingContent = { Text(stringRes(SharedRes.strings.account)) },
            )
            HorizontalDivider()
        }

        ListItem(
            headlineContent = { Text(stringRes(SharedRes.strings.subscription)) },
            modifier = Modifier.clickableRow { onAction(SettingsAction.OnSubscriptionClick) },
        )

        if (state.provider?.isPasswordBased == true) {
            ListItem(
                headlineContent = { Text(stringRes(SharedRes.strings.change_password)) },
                modifier = Modifier.clickableRow { onAction(SettingsAction.OnChangePasswordClick) },
            )
        }

        if (state.provider?.isAnonymous == true) {
            ListItem(
                headlineContent = { Text(stringRes(SharedRes.strings.upgrade_account)) },
                modifier = Modifier.clickableRow { onAction(SettingsAction.OnUpgradeAccount) },
            )
        }

        ListItem(
            headlineContent = { Text(stringRes(SharedRes.strings.notifications)) },
            trailingContent = {
                Switch(
                    checked = state.forceWipeReminders,
                    onCheckedChange = { onAction(SettingsAction.OnForceWipeRemindersChange(it)) },
                )
            },
        )

        HorizontalDivider()

        ListItem(
            headlineContent = { Text(stringRes(SharedRes.strings.privacy_policy)) },
            modifier = Modifier.clickableRow { onAction(SettingsAction.OnPrivacyPolicy) },
        )
        ListItem(
            headlineContent = { Text(stringRes(SharedRes.strings.about)) },
            modifier = Modifier.clickableRow { onAction(SettingsAction.OnAbout) },
        )
        ListItem(
            headlineContent = { Text(stringRes(SharedRes.strings.delete_account)) },
            colors = androidx.compose.material3.ListItemDefaults.colors(
                headlineColor = MaterialTheme.colorScheme.error,
            ),
            modifier = Modifier.clickableRow { onAction(SettingsAction.OnDeleteAccount) },
        )
    }
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier =
    this.fillMaxWidth().clickable(onClick = onClick)
