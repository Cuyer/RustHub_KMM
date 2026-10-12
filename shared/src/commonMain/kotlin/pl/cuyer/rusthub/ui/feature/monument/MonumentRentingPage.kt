package pl.cuyer.rusthub.ui.feature.monument

import pl.cuyer.rusthub.ui.designsystem.AppFigure
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.collapse
import pl.cuyer.rusthub.collapsed
import pl.cuyer.rusthub.entities
import pl.cuyer.rusthub.expand
import pl.cuyer.rusthub.expanded
import pl.cuyer.rusthub.initial_purchase_cost
import pl.cuyer.rusthub.multiplier_format
import pl.cuyer.rusthub.rent_cost_per_day
import pl.cuyer.rusthub.renting_preview
import pl.cuyer.rusthub.storage_slots
import pl.cuyer.rusthub.units_available
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.designsystem.AppExpandCollapseChevron
import pl.cuyer.rusthub.ui.designsystem.AppExpandableContent
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.MapDialog
import pl.cuyer.rusthub.ui.designsystem.MonumentSectionCard
import pl.cuyer.rusthub.ui.theme.appDetailsContentPadding
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.RentingCost
import pl.cuyer.rusthub.domain.model.RentingType
import pl.cuyer.rusthub.domain.model.UsableEntity

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentRentingPage(
    types: ImmutableList<RentingType>,
    modifier: Modifier = Modifier,
) {
    var showImage by remember { mutableStateOf<String?>(null) }

    showImage?.let { imageUrl ->
        MapDialog(
            imageUrl = imageUrl,
            contentDescription = stringResource(SharedRes.strings.renting_preview),
        ) {
            showImage = null
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        items(
            items = types,
            key = { "${it.type.orEmpty()}-${it.name.orEmpty()}" },
            contentType = { "renting_type" }
        ) { type ->
            RentingTypeCard(
                type = type,
                onPhotoClick = { type.image?.let { showImage = it } },
                modifier = Modifier
                    // Fade only — the card expands to its own animated height,
                    // and a placement spring re-targeting the cards below on
                    // each frame of that is what makes the list flicker. See
                    // MonumentPuzzlesPage and the raid cost cards.
                    .animateItem(placementSpec = null)
                    .padding(horizontal = spacing.xmedium)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RentingTypeCard(
    type: RentingType,
    onPhotoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    // The chevron used to carry "Expanded"/"Collapsed" as its contentDescription, which merges
    // into the row's *name* — TalkBack read "Garage, collapsed, double tap to activate" and said
    // nothing at all when the state flipped. State belongs in stateDescription (re-announced on
    // change), the affordance in the role, and the verb in the click label.
    val expandedState = stringResource(
        if (expanded) SharedRes.strings.expanded else SharedRes.strings.collapsed,
    )
    val toggleLabel = stringResource(
        if (expanded) SharedRes.strings.collapse else SharedRes.strings.expand,
    )

    MonumentSectionCard(modifier = modifier.fillMaxWidth()) {
        Column {
            AppListItem(
                onClick = { expanded = !expanded },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        role = Role.Button
                        stateDescription = expandedState
                        onClick(label = toggleLabel) {
                            expanded = !expanded
                            true
                        }
                    },
                supportingContent = type.unitsAvailable?.let { units ->
                    {
                        Text(
                            text = stringResource(
                                SharedRes.strings.units_available
                            ) + ": $units",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                trailingContent = {
                    AppExpandCollapseChevron(
                        expanded = expanded,
                        contentDescription = null,
                    )
                },
                colors = AppListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Text(
                    modifier = Modifier.semantics { heading() },
                    text = type.name.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (type.purchaseCost != null || type.rentCostPerDay != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.xmedium),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
                ) {
                    type.purchaseCost?.let { cost ->
                        RentingCostColumn(
                            label = stringResource(
                                SharedRes.strings.initial_purchase_cost
                            ),
                            cost = cost,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    type.rentCostPerDay?.let { cost ->
                        RentingCostColumn(
                            label = stringResource(
                                SharedRes.strings.rent_cost_per_day
                            ),
                            cost = cost,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            AppExpandableContent(expanded = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = spacing.xmedium,
                            end = spacing.xmedium,
                            bottom = spacing.xmedium
                        ),
                    verticalArrangement = Arrangement.spacedBy(spacing.medium)
                ) {
                    type.image?.let { image ->
                        RentingPhoto(
                            image = image,
                            typeName = type.name?.trim().orEmpty(),
                            onClick = onPhotoClick
                        )
                    }
                    type.storageSlots?.let { slots ->
                        AppListItem(
                            modifier = Modifier.fillMaxWidth(),
                            trailingContent = {
                                AppFigure(text = "$slots")
                            },
                            colors = AppListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                        ) {
                            Text(
                                text = stringResource(SharedRes.strings.storage_slots),
                                style = MaterialTheme.typography.titleMediumEmphasized,
                            )
                        }
                    }
                    type.entities?.takeIf { it.isNotEmpty() }?.let { entities ->
                        Text(
                            modifier = Modifier.semantics { heading() },
                            text = stringResource(SharedRes.strings.entities),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
                            entities.forEach { entity ->
                                RentingEntityRow(entity = entity)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RentingCostColumn(
    label: String,
    cost: RentingCost,
    modifier: Modifier = Modifier,
) {
    MonumentSectionCard(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(spacing.xmedium),
            verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.small),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (cost.image != null) {
                    AppAsyncImage(
                        imageUrl = cost.image,
                        contentDescription = cost.name,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Text(
                    text = stringResource(
                        SharedRes.strings.multiplier_format,
                        cost.amount ?: 0,
                    ),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
            }
        }
    }
}

@Composable
private fun RentingPhoto(
    image: String,
    typeName: String,
    onClick: () -> Unit,
) {
    // Same reason as the CCTV stills: "Rentable preview" on its own is identical for every
    // rentable on the page, so the rentable's own name is what makes the label informative.
    val previewLabel = stringResource(SharedRes.strings.renting_preview)
    AppAsyncImage(
        modifier = Modifier
            .fillMaxWidth()
            .height(MonumentPreviewImageHeight)
            .clip(MaterialTheme.shapes.extraSmall)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .clickable { onClick() },
        imageUrl = image,
        contentDescription = if (typeName.isNotBlank()) {
            "$typeName — $previewLabel"
        } else {
            previewLabel
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RentingEntityRow(
    entity: UsableEntity,
    modifier: Modifier = Modifier,
) {
    AppListItem(
        modifier = modifier.fillMaxWidth(),
        leadingContent = {
            AppAsyncImage(
                imageUrl = entity.image,
                // The row headline already announces entity.name; labelling the image with
                // the same string makes the merged row read it twice.
                contentDescription = null,
                modifier = Modifier.size(40.dp),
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Text(
            text = entity.name.orEmpty(),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
