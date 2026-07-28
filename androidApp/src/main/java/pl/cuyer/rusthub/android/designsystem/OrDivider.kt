package pl.cuyer.rusthub.android.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.spacing

/**
 * "— or —" separator used between the primary auth flow and social-login
 * buttons. Single source of truth — Onboarding and UpgradeAccount used to
 * each carry a byte-for-byte copy of this.
 */
@Composable
fun OrDivider() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f))
        Text(stringResource(SharedRes.strings.or_str.resourceId))
        HorizontalDivider(modifier = Modifier.weight(1f))
    }
}

