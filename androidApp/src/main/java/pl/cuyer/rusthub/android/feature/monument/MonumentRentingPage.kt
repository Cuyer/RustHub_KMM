package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.MapDialog
import pl.cuyer.rusthub.android.designsystem.rememberImageRequest
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.theme.appDetailsContentPadding
import pl.cuyer.rusthub.android.theme.appElevatedCardColors
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.common.getImageByFileName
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
            contentDescription = stringResource(SharedRes.strings.renting_preview.resourceId),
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
                    .animateItem()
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

    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = MaterialTheme.shapes.extraSmall
                    )
                    .padding(spacing.xmedium),
                horizontalArrangement = Arrangement.spacedBy(spacing.small),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)
                ) {
                    Text(
                        text = type.name.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    type.unitsAvailable?.let { units ->
                        Text(
                            text = "${stringResource(SharedRes.strings.units_available.resourceId)}: $units",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) {
                        Icons.Default.KeyboardArrowUp
                    } else {
                        Icons.Default.KeyboardArrowDown
                    },
                    contentDescription = if (expanded) {
                        stringResource(SharedRes.strings.expanded.resourceId)
                    } else {
                        stringResource(SharedRes.strings.collapsed.resourceId)
                    }
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.xmedium),
                horizontalArrangement = Arrangement.spacedBy(spacing.large)
            ) {
                type.purchaseCost?.let { cost ->
                    RentingCostColumn(
                        label = stringResource(SharedRes.strings.initial_purchase_cost.resourceId),
                        cost = cost,
                        modifier = Modifier.weight(1f)
                    )
                }
                type.rentCostPerDay?.let { cost ->
                    RentingCostColumn(
                        label = stringResource(SharedRes.strings.rent_cost_per_day.resourceId),
                        cost = cost,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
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
                            onClick = onPhotoClick
                        )
                    }
                    type.storageSlots?.let { slots ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(SharedRes.strings.storage_slots.resourceId),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$slots",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    type.entities?.takeIf { it.isNotEmpty() }?.let { entities ->
                        HorizontalDivider()
                        entities.forEach { entity ->
                            RentingEntityRow(entity = entity)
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
    val imageRequest = rememberImageRequest(cost.image)
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.small),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (cost.image != null) {
                SubcomposeAsyncImage(
                    modifier = Modifier.size(32.dp),
                    model = imageRequest,
                    contentDescription = cost.name,
                    loading = {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .shimmer()
                        )
                    },
                    error = {
                        Image(
                            painter = painterResource(
                                getImageByFileName("ic_fallback").drawableResId
                            ),
                            contentDescription = cost.name,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                )
            }
            Text(
                text = "x${cost.amount ?: 0}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun RentingPhoto(
    image: String,
    onClick: () -> Unit,
) {
    val photoRequest = rememberImageRequest(image)
    SubcomposeAsyncImage(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clickable { onClick() },
        model = photoRequest,
        contentScale = ContentScale.Fit,
        contentDescription = stringResource(SharedRes.strings.renting_preview.resourceId),
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .shimmer()
            )
        },
        error = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(
                        getImageByFileName("ic_fallback").drawableResId
                    ),
                    contentDescription = stringResource(
                        SharedRes.strings.renting_preview.resourceId
                    ),
                    modifier = Modifier.size(96.dp)
                )
            }
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RentingEntityRow(
    entity: UsableEntity,
    modifier: Modifier = Modifier,
) {
    val imageRequest = rememberImageRequest(entity.image)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(40.dp)) {
            if (entity.image != null) {
                SubcomposeAsyncImage(
                    modifier = Modifier.matchParentSize(),
                    model = imageRequest,
                    contentDescription = entity.name,
                    loading = {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .shimmer()
                        )
                    },
                    error = {
                        Image(
                            painter = painterResource(
                                getImageByFileName("ic_fallback").drawableResId
                            ),
                            contentDescription = entity.name,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                )
            } else {
                Image(
                    painter = painterResource(
                        getImageByFileName("ic_fallback").drawableResId
                    ),
                    contentDescription = entity.name,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
        Text(
            modifier = Modifier.weight(1f),
            text = entity.name.orEmpty(),
            style = MaterialTheme.typography.bodyLarge
        )
        entity.amount?.let { amount ->
            Text(
                text = "x$amount",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}
