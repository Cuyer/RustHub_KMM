@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.style.TextOverflow
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.LootAmount
import pl.cuyer.rusthub.domain.model.LootContent

@Composable
fun LootContentListItem(
    modifier: Modifier = Modifier,
    content: LootContent
) {
    AppListItem(
        modifier = modifier.fillMaxWidth(),
        leadingContent = content.image?.let { imageUrl ->
            {
                val stackText = lootAmountText(content.stack)
                ItemTooltipImage(
                    imageUrl = imageUrl,
                    tooltipText = content.spawn,
                    overlayText = stackText
                )
            }
        },
        supportingContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.small)) {
                content.chance?.let {
                    val percent = if (it <= 1) it * 100 else it
                    val label = stringResource(SharedRes.strings.chance)
                    Text(
                        text = "$label ${(percent * 10).roundToInt() / 10.0}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                lootAmountText(content.amount)?.let { value ->
                    val label = stringResource(SharedRes.strings.amount)
                    Text(
                        text = "$label $value",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
    ) {
        Text(
            text = content.spawn.orEmpty(),
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun lootAmountText(amount: LootAmount?): String? {
    val min = amount?.min
    val max = amount?.max
    return when {
        min != null && max != null && min != max -> "x${min}-${max}"
        min != null -> "x$min"
        max != null -> "x$max"
        else -> null
    }
}

@Composable
private fun LootContentListItemPreview() {
    RustHubTheme {
        LootContentListItem(
            content = LootContent(
                spawn = "Item",
                image = "",
                stack = LootAmount(1, 2),
                chance = 0.5,
                amount = LootAmount(1, 1)
            )
        )
    }
}
