package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.android.ads.NativeAdDetailCard
import pl.cuyer.rusthub.android.designsystem.DetailsRow

import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.presentation.model.DetailUi

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentAttributesPage(
    details: ImmutableList<DetailUi>,
    modifier: Modifier = Modifier,
    adSlotState: NativeAdSlotState? = null,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        item(key = "attributes", contentType = "attributes") {
            MonumentAttributesCard(
                details = details,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            )
        }
        if (adSlotState?.activeAd != null) {
            item(key = "monument-details-ad", contentType = "native_ad") {
                NativeAdDetailCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.medium),
                    ad = adSlotState.activeAd,
                    adId = adSlotState.activeAdId,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MonumentAttributesCard(
    details: ImmutableList<DetailUi>,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = spacing.xmedium,
                vertical = spacing.medium
            )
        ) {
            DetailsRow(
                maxItemsInColumn = 5,
                details = details
            )
        }
    }
}
