package pl.cuyer.rusthub.ui.feature.monument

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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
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
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.cost
import pl.cuyer.rusthub.for_sale
import pl.cuyer.rusthub.ic_fallback
import pl.cuyer.rusthub.multiplier_format
import pl.cuyer.rusthub.restock_interval
import pl.cuyer.rusthub.vending_machine_location
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.MapDialog
import pl.cuyer.rusthub.ui.designsystem.MonumentSectionCard
import pl.cuyer.rusthub.ui.designsystem.rememberImageRequest
import pl.cuyer.rusthub.ui.designsystem.shimmer
import pl.cuyer.rusthub.ui.theme.appDetailsContentPadding
import pl.cuyer.rusthub.ui.theme.spacing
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
                SharedRes.strings.vending_machine_location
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
    // "Vending machine location" alone is identical for every shop on the page, so the shop's
    // own name is what makes the label tell one photo from the next.
    val locationLabel = stringResource(SharedRes.strings.vending_machine_location)
    val shopName = shop.name?.trim().orEmpty()
    val photoDescription = if (shopName.isNotBlank()) {
        "$shopName — $locationLabel"
    } else {
        locationLabel
    }

    // Was the one ElevatedCard among ten pages of tonal Surfaces; its shadow is what made
    // this page look like it belonged to a different screen than its nine siblings.
    MonumentSectionCard(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                        .height(MonumentPreviewImageHeight)
                        .clickable { onPhotoClick() },
                    model = photoRequest,
                    contentScale = ContentScale.Fit,
                    contentDescription = photoDescription,
                    loading = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(MonumentPreviewImageHeight)
                                .shimmer()
                        )
                    },
                    error = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(MonumentPreviewImageHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(
                                    SharedRes.images.ic_fallback
                                ),
                                // The enclosing SubcomposeAsyncImage already carries the
                                // description; repeating it here announces it twice.
                                contentDescription = null,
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
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
    AppListItem(
        modifier = modifier,
        leadingContent = forSale?.let { item ->
            { VendingItemImage(item = item, size = 48) }
        },
        overlineContent = {
            Text(stringResource(SharedRes.strings.for_sale))
        },
        supportingContent = if (hasSupportingContent) {
            {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)) {
                    forSale?.amount?.let { amount ->
                        Text(
                            text = stringResource(
                                SharedRes.strings.multiplier_format,
                                amount,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    offer.restock?.let { restock ->
                        Text(
                            text = stringResource(
                                SharedRes.strings.restock_interval,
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
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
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
            text = stringResource(SharedRes.strings.cost),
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
                    SharedRes.strings.multiplier_format,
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
                // Both call sites already render item.name as text right next to the image
                // (row headline for the offer, caption under the cost), so labelling the
                // image with it too makes the row announce the name twice.
                contentDescription = null,
                loading = {
                    Box(modifier = Modifier.matchParentSize().shimmer())
                },
                error = {
                    VendingFallbackImage()
                },
            )
        } else {
            VendingFallbackImage()
        }
    }
}

@Composable
private fun VendingFallbackImage() {
    Image(
        painter = painterResource(SharedRes.images.ic_fallback),
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
    )
}
