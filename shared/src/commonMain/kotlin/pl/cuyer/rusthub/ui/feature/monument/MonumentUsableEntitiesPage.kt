package pl.cuyer.rusthub.ui.feature.monument

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.multiplier_format
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.MonumentSectionCard
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.appDetailsContentPadding
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.UsableEntity

/**
 * The monument's usable entities, as one grouped surface.
 *
 * This was a flat list of free-standing rows, and once every row became its own rounded
 * [MonumentSectionCard]-toned surface the page read as ten separate cards each holding a single
 * "name, times two" fact - ten containers for one table. Grouping them into a single card with
 * full-bleed rules between the rows is exactly how [MonumentSpawnsPage] presents a spawn group,
 * so the two pages now read the same and the page reads as one table rather than ten cards.
 *
 * No heading above the card, unlike the spawn sections: those exist because one spawns page holds
 * up to five differently-typed groups that have to be told apart, whereas this page is a single
 * undivided set that the tab it sits under already names. (It also may not add a user-visible
 * string.)
 *
 * A scrolling [Column] rather than a `LazyColumn`: everything is inside one card, so a lazy list
 * would compose its entire content in a single item and be pure overhead. This mirrors
 * [MonumentAttributesPage], the other monument page whose content is one container.
 */
@Composable
fun MonumentUsableEntitiesPage(
    entities: ImmutableList<UsableEntity>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(appDetailsContentPadding()),
    ) {
        MonumentSectionCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xmedium),
        ) {
            Column {
                entities.forEachIndexed { index, entity ->
                    key(index, entity.name, entity.image, entity.amount) {
                        UsableEntityListItem(entity = entity)
                    }
                    if (index < entities.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UsableEntityListItem(
    entity: UsableEntity,
    modifier: Modifier = Modifier,
) {
    AppListItem(
        modifier = modifier,
        leadingContent = {
            AppAsyncImage(
                imageUrl = entity.image,
                // The row headline already announces entity.name; labelling the image with
                // the same string makes the merged row read it twice.
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
        },
        trailingContent = entity.amount?.let { amount ->
            {
                Text(
                    text = stringResource(
                        SharedRes.strings.multiplier_format,
                        amount,
                    ),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
            }
        },
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Text(
            text = entity.name.orEmpty(),
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MonumentUsableEntitiesPagePreview() {
    RustHubTheme {
        MonumentUsableEntitiesPage(
            entities = persistentListOf(
                UsableEntity(name = "Recycler", amount = 2),
                UsableEntity(name = "Repair Bench", amount = 1),
                UsableEntity(name = "Small Oil Refinery", amount = 1)
            )
        )
    }
}
