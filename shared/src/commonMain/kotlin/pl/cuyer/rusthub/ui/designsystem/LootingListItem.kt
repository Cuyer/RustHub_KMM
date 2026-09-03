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
            // Chance and amount are two separate facts, so they are spaced a
            // pair apart rather than by the same 6 dp that used to sit between
            // a label and its own number. See [ItemLabelValueDefaults].
            Row(
                horizontalArrangement = Arrangement.spacedBy(
                    ItemLabelValueDefaults.PairGap
                )
            ) {
                looting.chance?.let {
                    val percent = if (it <= 1) it * 100 else it
                    ItemLabelValue(
                        label = stringResource(SharedRes.strings.chance),
                        value = "${(percent * 10).roundToInt() / 10.0}%",
                    )
                }
                looting.amount?.let { amount ->
                    val amountText = when {
                        amount.min != null && amount.max != null &&
                            amount.min != amount.max -> "x${amount.min}-${amount.max}"

                        amount.min != null -> "x${amount.min}"
                        amount.max != null -> "x${amount.max}"
                        else -> null
                    }
                    amountText?.let { value ->
                        ItemLabelValue(
                            label = stringResource(SharedRes.strings.amount),
                            value = value,
                        )
                    }
                }
            }
        },
    ) {
        Text(
            text = looting.from.orEmpty(),
            style = MaterialTheme.typography.titleMedium,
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
