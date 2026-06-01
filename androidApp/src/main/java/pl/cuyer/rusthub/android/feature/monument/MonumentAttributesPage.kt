package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.android.ads.SquareBannerAdCard
import pl.cuyer.rusthub.android.ads.bannerAdUnitId
import pl.cuyer.rusthub.android.designsystem.DetailsRow
import pl.cuyer.rusthub.android.theme.appDetailsContentPadding
import pl.cuyer.rusthub.android.theme.appElevatedCardColors
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.presentation.model.DetailUi

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentAttributesPage(
    details: ImmutableList<DetailUi>,
    modifier: Modifier = Modifier,
    showAds: Boolean = false,
    onDismissClick: (() -> Unit)? = null,
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = modifier
            .padding(appDetailsContentPadding())
            .verticalScroll(scrollState)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        MonumentAttributesCard(
            details = details,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xmedium)
        )
        if (showAds) {
            SquareBannerAdCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.medium),
                adUnitId = AdPlacement.MONUMENT_DETAILS.bannerAdUnitId(),
                onDismissClick = onDismissClick,
            )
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
        colors = appElevatedCardColors(),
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
