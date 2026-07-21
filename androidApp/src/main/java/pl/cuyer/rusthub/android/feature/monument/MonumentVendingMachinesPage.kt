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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ElevatedCard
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
                VendingOffersHeader()
                HorizontalDivider()
                offers.forEach { offer ->
                    VendingOfferRow(offer = offer)
                }
            }
        }
    }
}

@Composable
private fun VendingOffersHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(SharedRes.strings.for_sale.resourceId),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            modifier = Modifier.weight(0.5f),
            text = stringResource(SharedRes.strings.cost.resourceId),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            modifier = Modifier.weight(0.35f),
            text = stringResource(SharedRes.strings.restock_interval.resourceId),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VendingOfferRow(
    offer: VendingOffer,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            offer.forSale?.let { VendingItemCell(item = it, showName = true) }
        }
        Box(modifier = Modifier.weight(0.5f)) {
            offer.cost?.let { VendingItemCell(item = it, showName = false) }
        }
        Text(
            modifier = Modifier.weight(0.35f),
            text = offer.restock.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VendingItemCell(
    item: VendingItem,
    showName: Boolean,
    modifier: Modifier = Modifier,
) {
    val imageRequest = rememberImageRequest(item.image)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(40.dp)) {
            if (item.image != null) {
                SubcomposeAsyncImage(
                    modifier = Modifier.matchParentSize(),
                    model = imageRequest,
                    contentDescription = item.name,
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
                            contentDescription = item.name,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                )
            } else {
                Image(
                    painter = painterResource(
                        getImageByFileName("ic_fallback").drawableResId
                    ),
                    contentDescription = item.name,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
        Column {
            if (showName) {
                Text(
                    text = item.name.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            item.amount?.takeIf { it > 1 || !showName }?.let { amount ->
                Text(
                    text = "x$amount",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (showName) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }
    }
}
