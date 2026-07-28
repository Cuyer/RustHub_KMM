package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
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
import pl.cuyer.rusthub.domain.model.VendingItem
import pl.cuyer.rusthub.domain.model.VendingOffer
import pl.cuyer.rusthub.domain.model.VendingShop

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentVendingMachinesPage(
    shops: ImmutableList<VendingShop>,
    modifier: Modifier = Modifier,
) {
    var showImage by remember { mutableStateOf<String?>(null) }

    showImage?.let { imageUrl ->
        MapDialog(
            imageUrl = imageUrl,
            contentDescription = stringResource(
                SharedRes.strings.vending_machine_location.resourceId
            ),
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
            items = shops,
            key = { "${it.name.orEmpty()}-${it.photo.orEmpty()}" },
            contentType = { "vending_shop" }
        ) { shop ->
            VendingShopCard(
                shop = shop,
                onPhotoClick = { shop.photo?.let { showImage = it } },
                modifier = Modifier
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VendingShopCard(
    shop: VendingShop,
    onPhotoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val photoRequest = rememberImageRequest(shop.photo)

    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xmedium, vertical = spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.medium)
        ) {
            Text(
                modifier = Modifier.semantics { heading() },
                text = shop.name.orEmpty(),
                style = MaterialTheme.typography.titleLargeEmphasized
            )
            if (shop.photo != null) {
                SubcomposeAsyncImage(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clickable { onPhotoClick() },
                    model = photoRequest,
                    contentScale = ContentScale.Fit,
                    contentDescription = stringResource(
                        SharedRes.strings.vending_machine_location.resourceId
                    ),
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
                                    SharedRes.strings.vending_machine_location.resourceId
                                ),
                                modifier = Modifier.size(96.dp)
                            )
                        }
                    }
                )
            }
            shop.items?.takeIf { it.isNotEmpty() }?.let { offers ->
                Column {
                    HorizontalDivider()
                    offers.forEachIndexed { index, offer ->
                        VendingOfferListItem(offer = offer)
                        if (index < offers.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 76.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VendingOfferListItem(
    offer: VendingOffer,
    modifier: Modifier = Modifier,
) {
    val forSale = offer.forSale
    val hasSupportingContent = forSale?.amount != null || offer.restock != null
    ListItem(
        modifier = modifier,
        leadingContent = forSale?.let { item ->
            { VendingItemImage(item = item, size = 48) }
        },
        overlineContent = {
            Text(stringResource(SharedRes.strings.for_sale.resourceId))
        },
        supportingContent = if (hasSupportingContent) {
            {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)) {
                    forSale?.amount?.let { amount ->
                        Text(
                            text = stringResource(
                                SharedRes.strings.multiplier_format.resourceId,
                                amount,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    offer.restock?.let { restock ->
                        Text(
                            text = stringResource(
                                SharedRes.strings.restock_interval.resourceId,
                            ) + ": $restock",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            null
        },
        trailingContent = offer.cost?.let { cost ->
            { VendingCostContent(cost = cost) }
        },
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        shapes = ListItemDefaults.shapes(),
    ) {
        Text(
            text = forSale?.name.orEmpty(),
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VendingCostContent(
    cost: VendingItem,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.widthIn(max = 112.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
    ) {
        Text(
            text = stringResource(SharedRes.strings.cost.resourceId),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VendingItemImage(item = cost, size = 32)
            Text(
                text = stringResource(
                    SharedRes.strings.multiplier_format.resourceId,
                    cost.amount ?: 0,
                ),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
        }
        Text(
            text = cost.name.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VendingItemImage(
    item: VendingItem,
    size: Int,
) {
    val imageRequest = rememberImageRequest(item.image)
    Box(modifier = Modifier.size(size.dp)) {
        if (item.image != null) {
            SubcomposeAsyncImage(
                modifier = Modifier.matchParentSize(),
                model = imageRequest,
                contentDescription = item.name,
                loading = {
                    Box(modifier = Modifier.matchParentSize().shimmer())
                },
                error = {
                    VendingFallbackImage(item = item)
                },
            )
        } else {
            VendingFallbackImage(item = item)
        }
    }
}

@Composable
private fun VendingFallbackImage(item: VendingItem) {
    Image(
        painter = painterResource(getImageByFileName("ic_fallback").drawableResId),
        contentDescription = item.name,
        modifier = Modifier.fillMaxSize(),
    )
}
