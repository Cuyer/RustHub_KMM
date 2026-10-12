@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.amount
import pl.cuyer.rusthub.chance
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.domain.model.LootAmount
import pl.cuyer.rusthub.domain.model.Looting

/**
 * One loot source: where the item drops, with what chance, in what amount.
 *
 * Built on [ItemSectionRow] like every other icon-and-name row on the item
 * details screen, so the tables cannot drift apart again; only the caption is
 * this row's own.
 */
@Composable
fun LootingListItem(
    modifier: Modifier = Modifier,
    looting: Looting
) {
    val chanceText = looting.chance?.chancePercentText()
    val amountText = looting.amount?.rangeText()
    ItemSectionRow(
        name = looting.from.orEmpty(),
        image = looting.image,
        modifier = modifier,
        // Null when there is nothing to say, so the row measures as a
        // one-line item rather than reserving an empty caption line.
        supportingContent = if (chanceText == null && amountText == null) {
            null
        } else {
            {
                // Chance and amount are two separate facts, so they are spaced
                // a pair apart rather than by the same 6 dp that used to sit
                // between a label and its own number. See [ItemLabelValueDefaults].
                Row(
                    horizontalArrangement = Arrangement.spacedBy(
                        ItemLabelValueDefaults.PairGap
                    )
                ) {
                    chanceText?.let {
                        ItemLabelValue(
                            label = stringResource(SharedRes.strings.chance),
                            value = it,
                        )
                    }
                    amountText?.let {
                        ItemLabelValue(
                            label = stringResource(SharedRes.strings.amount),
                            value = it,
                        )
                    }
                }
            }
        },
    )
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
