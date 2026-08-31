package pl.cuyer.rusthub.ui.feature.monument

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.presentation.features.monument.SpawnOptionUi
import pl.cuyer.rusthub.ui.util.format1

/**
 * Height every "preview image inside a card" slot on the monument detail pages reserves.
 *
 * The maps, the legend, the CCTV stills, the NPC photos, the vending-machine photos and the
 * rentable previews all fill the same role, so they share one height instead of the four
 * different hard-coded values (200/240/300 dp) they used to declare independently.
 */
internal val MonumentPreviewImageHeight = 240.dp

/**
 * Start inset for dividers between rows whose leading slot holds a 48.dp image, so the rule
 * begins under the text rather than under the icon:
 * 12.dp [AppListItemDefaults.ContentPadding] + 48.dp image + 16.dp gap.
 */
internal val MonumentRowDividerInset = 76.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SpawnOptionRow(
    option: SpawnOptionUi,
    modifier: Modifier = Modifier,
) {
    val chanceText = option.chance?.let { chance ->
        val percent = if (chance <= 1) chance * 100 else chance
        percent.toDouble().format1() + "%"
    }
    AppListItem(
        modifier = modifier.fillMaxWidth(),
        leadingContent = {
            AppAsyncImage(
                imageUrl = option.image,
                // The row headline already announces option.name; labelling the image with
                // the same string makes the merged row read it twice.
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
        },
        trailingContent = chanceText?.let { value ->
            {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    Text(
                        text = stringResource(SharedRes.strings.chance),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Text(
            text = option.name.orEmpty(),
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SpawnOptionRowPreview() {
    RustHubTheme {
        SpawnOptionRow(
            option = SpawnOptionUi(
                key = "scientist",
                name = "Scientist",
                chance = 0.45
            )
        )
    }
}
