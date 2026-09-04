@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import pl.cuyer.rusthub.domain.model.LootAmount
import pl.cuyer.rusthub.ui.theme.RustHubTheme

/**
 * The "x1", "x20-25" figure every amount on the item screens prints.
 *
 * Lives here rather than beside any one row because five sections now report an
 * amount this way — looting, where-to-find, obtaining, detecting and
 * detected-from — and two of them had already grown their own copy of this
 * `when`. Null when the payload
 * carries no usable figure, so a caller can drop the label entirely instead of
 * printing a bare "x".
 */
fun LootAmount.rangeText(): String? {
    return when {
        min != null && max != null && min != max -> "x$min-$max"
        min != null -> "x$min"
        max != null -> "x$max"
        else -> null
    }
}

/**
 * A 0..1 chance as a one-decimal percentage: 0.204 becomes "20.4%".
 *
 * Tolerates a payload that already sent a whole number, which is the same
 * hedge [pl.cuyer.rusthub.domain.model.Looting.chance] has always needed and
 * the reason this is one function rather than a reading each caller invents.
 */
fun Double.chancePercentText(): String {
    val percent = if (this <= 1) this * 100 else this
    return "${(percent * 10).roundToInt() / 10.0}%"
}

/**
 * The row shape shared by the icon+name sections of the item details screen.
 *
 * A thin wrapper over [AppListItem] that fixes the two things those sections
 * must agree on — a 48 dp leading icon and a `titleMedium` headline — and
 * leaves everything below the name to the caller, because that is the only
 * part that genuinely differs between them (a chance and an amount on loot, a
 * consumed and a produced count on a recipe, nothing at all on a blocker).
 *
 * The image is deliberately undescribed: [name] is rendered as the row's own
 * headline and [AppListItem] merges its descendants, so labelling the icon with
 * the same string makes a screen reader say it twice.
 *
 * [overlineContent] is for the sections whose rows repeat one value and vary
 * another - "detected from" lists the same detector against six locations - so
 * the varying half can take the headline and the constant half sits above it
 * rather than producing six identical-looking rows.
 */
@Composable
fun ItemSectionRow(
    name: String,
    image: String?,
    modifier: Modifier = Modifier,
    overlineContent: (@Composable () -> Unit)? = null,
    supportingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    AppListItem(
        modifier = modifier.fillMaxWidth(),
        overlineContent = overlineContent,
        leadingContent = {
            // A missing icon resolves through AppAsyncImage's error slot to the
            // app fallback, which is what the roughly 3% of skin-variant icons
            // that are not in the scrape set land on.
            AppAsyncImage(
                imageUrl = image,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
        },
        supportingContent = supportingContent,
        trailingContent = trailingContent,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ItemSectionRowPreview() {
    RustHubTheme {
        ItemSectionRow(
            name = "Tiger",
            image = "",
            supportingContent = {
                ItemLabelValue(label = "Amount", value = "x32-70")
            },
        )
    }
}
