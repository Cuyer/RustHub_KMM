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
            // Same pair spacing as the looting rows: the gap inside "Chance
            // 4.0%" is a quarter of the gap that separates it from "Amount x1",
            // so the two facts group by proximity. See [ItemLabelValueDefaults].
            Row(
                horizontalArrangement = Arrangement.spacedBy(
                    ItemLabelValueDefaults.PairGap
                )
            ) {
                content.chance?.let {
                    val percent = if (it <= 1) it * 100 else it
                    ItemLabelValue(
                        label = stringResource(SharedRes.strings.chance),
                        value = "${(percent * 10).roundToInt() / 10.0}%",
                    )
                }
                lootAmountText(content.amount)?.let { value ->
                    ItemLabelValue(
                        label = stringResource(SharedRes.strings.amount),
                        value = value,
                    )
                }
            }
        },
    ) {
        Text(
            text = content.spawn.orEmpty(),
            style = MaterialTheme.typography.titleMedium,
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
