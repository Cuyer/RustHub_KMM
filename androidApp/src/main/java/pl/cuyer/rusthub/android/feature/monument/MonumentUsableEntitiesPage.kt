package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppAsyncImage
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.appDetailsContentPadding
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.UsableEntity

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentUsableEntitiesPage(
    entities: ImmutableList<UsableEntity>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
        verticalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        items(
            items = entities,
            key = { "${it.name.orEmpty()}-${it.image.orEmpty()}-${it.amount}" },
            contentType = { "usable_entity" }
        ) { entity ->
            UsableEntityListItem(
                entity = entity,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UsableEntityListItem(
    entity: UsableEntity,
    modifier: Modifier = Modifier,
) {
    ListItem(
        modifier = modifier,
        leadingContent = {
            AppAsyncImage(
                imageUrl = entity.image,
                contentDescription = entity.name,
                modifier = Modifier.size(48.dp),
            )
        },
        trailingContent = entity.amount?.let { amount ->
            {
                Text(
                    text = stringResource(
                        SharedRes.strings.multiplier_format.resourceId,
                        amount,
                    ),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
            }
        },
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        shapes = ListItemDefaults.shapes(),
    ) {
        Text(
            text = entity.name.orEmpty(),
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview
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
