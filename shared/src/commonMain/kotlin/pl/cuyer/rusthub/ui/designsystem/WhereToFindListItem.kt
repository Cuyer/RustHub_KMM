@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.amount
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.domain.model.LootAmount
import pl.cuyer.rusthub.domain.model.WhereToFind

/**
 * One place an item turns up, and how many of it.
 *
 * A thin call into [ItemSectionRow] rather than a row of its own. It used to
 * carry a private copy of the icon-and-name row and print its figure as one
 * plain "Amount x6" string, while the looting and obtaining tables one tab over
 * set the label and the figure apart through [ItemLabelValue] - the same fact,
 * in two typographic treatments, on adjacent pages of the same screen.
 */
@Composable
fun WhereToFindListItem(
    modifier: Modifier = Modifier,
    item: WhereToFind
) {
    ItemSectionRow(
        name = item.place.orEmpty(),
        image = item.image,
        modifier = modifier,
        supportingContent = item.amount?.rangeText()?.let { value ->
            {
                ItemLabelValue(
                    label = stringResource(SharedRes.strings.amount),
                    value = value,
                )
            }
        },
    )
}

@Composable
private fun WhereToFindListItemPreview() {
    RustHubTheme {
        WhereToFindListItem(
            item = WhereToFind(
                place = "Military Crate",
                image = "",
                amount = LootAmount(6, 6)
            )
        )
    }
}
