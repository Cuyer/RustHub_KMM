@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.not_now
import pl.cuyer.rusthub.wipe_alert_prompt_body
import pl.cuyer.rusthub.wipe_alert_prompt_confirm
import pl.cuyer.rusthub.wipe_alert_prompt_title
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * The first-follow moment: "Get the wipe alert".
 *
 * Shown once per install, right after the first heart lands and before the OS
 * asks for the notification permission. It exists because the OS dialog cannot
 * say what the permission is for, and on Android 13+ and iOS nothing is shown
 * without it - the alert the welcome screen promised would silently never
 * come. The same icon tile as the welcome screen's rows, so this reads as that
 * promise coming due rather than a new interruption.
 *
 * A sheet rather than a dialog: it can be swiped away without answering, and
 * the follow it sits on has already landed. Swiping away counts as "Not now";
 * the caller records the answer and never brings it back unasked.
 */
@Composable
fun WipeAlertPromptSheet(
    serverName: String,
    onAllow: () -> Unit,
    onNotNow: () -> Unit,
    body: StringResource = SharedRes.strings.wipe_alert_prompt_body,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(
        onDismissRequest = onNotNow,
        sheetState = sheetState,
        modifier = Modifier.testTag(TestTags.WIPE_ALERT_PROMPT),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.medium)
                .padding(bottom = spacing.large),
            verticalArrangement = Arrangement.spacedBy(spacing.medium),
        ) {
            Box(
                modifier = Modifier
                    .size(WipeAlertIconTileSize)
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.extraSmall,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(WipeAlertIconSize),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxmedium)) {
                Text(
                    modifier = Modifier.semantics { heading() },
                    text = stringResource(SharedRes.strings.wipe_alert_prompt_title),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                Text(
                    text = stringResource(body, serverName),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxmedium)) {
                AppFilledButton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.WIPE_ALERT_PROMPT_ALLOW),
                    onClick = onAllow,
                ) {
                    Text(stringResource(SharedRes.strings.wipe_alert_prompt_confirm))
                }
                AppTextButton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.WIPE_ALERT_PROMPT_NOT_NOW),
                    onClick = onNotNow,
                ) {
                    Text(stringResource(SharedRes.strings.not_now))
                }
            }
        }
    }
}

private val WipeAlertIconTileSize = 56.dp
private val WipeAlertIconSize = 28.dp
