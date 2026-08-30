@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.LootAmount
import pl.cuyer.rusthub.domain.model.Looting

@Composable
fun LootingListItem(
    modifier: Modifier = Modifier,
    looting: Looting
) {
    AppListItem(
        modifier = modifier.fillMaxWidth(),
        leadingContent = {
            AppAsyncImage(
                imageUrl = looting.image,
                contentDescription = null,
                modifier = Modifier.size(48.dp)
            )
        },
        supportingContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.small)) {
                looting.chance?.let {
                    val percent = if (it <= 1) it * 100 else it
                    val label = stringResource(SharedRes.strings.chance)
                    Text(
                        text = "$label ${(percent * 10).roundToInt() / 10.0}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                looting.amount?.let { amount ->
                    val amountText = when {
                        amount.min != null && amount.max != null && amount.min != amount.max -> "x${amount.min}-${amount.max}"
                        amount.min != null -> "x${amount.min}"
                        amount.max != null -> "x${amount.max}"
                        else -> null
                    }
                    amountText?.let { value ->
                        val label = stringResource(SharedRes.strings.amount)
                        Text(
                            text = "$label $value",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
    ) {
        Text(
            text = looting.from.orEmpty(),
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LootingListItemPreview() {
    RustHubTheme {
        LootingListItem(
            looting = Looting(
                from = "Barrel",
                image = "",
                chance = 0.25,
                amount = LootAmount(1, 2)
            )
        )
    }
}
