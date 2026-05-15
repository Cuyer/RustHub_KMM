package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.ads.RemoveAdsOfferDialog
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.NativeAdState
import pl.cuyer.rusthub.presentation.features.monument.MonumentDetailsPageUi
import pl.cuyer.rusthub.presentation.features.monument.MonumentDetailsState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonumentDetailsScreen(
    state: State<MonumentDetailsState>,
    onNavigateUp: () -> Unit,
    adState: State<NativeAdState>,
    onAdAction: (AdAction) -> Unit,
) {
    val title by remember(state) { derivedStateOf { state.value.monument?.name.orEmpty() } }
    val pageCount by remember(state) { derivedStateOf { state.value.pages.size } }
    val pageTitleResIds by remember(state) {
        derivedStateOf { state.value.pages.map { it.title.resourceId }.toImmutableList() }
    }
    val pagerState = rememberPagerState { pageCount }
    val scope = rememberCoroutineScope()
    val adSlotState by remember(adState) { derivedStateOf { adState.value.adSlotState } }
    val showRemoveAdsOffer by remember(adState) { derivedStateOf { adState.value.showRemoveAdsOffer } }
    val isRewardedAdReady by remember(adState) { derivedStateOf { adState.value.isRewardedAdReady } }
    if (showRemoveAdsOffer) {
        RemoveAdsOfferDialog(isAdReady = isRewardedAdReady, onAction = onAdAction)
    }

    // Trigger warm-up and acquire when the screen lifecycle reaches START
    // using the native LifecycleEventEffect.
    LifecycleEventEffect(
        Lifecycle.Event.ON_START,
    ) {
        onAdAction(AdAction.WarmUp(AdPlacement.MONUMENT_DETAILS))
        onAdAction(AdAction.Acquire(AdPlacement.MONUMENT_DETAILS))
    }

    DisposableEffect(adSlotState?.activeAdId) {
        // Capture the current activeAdId so that when this effect is
        // disposed it releases the exact ad instance it observed when
        // the effect was created. Referencing `adSlotState` inside
        // onDispose can point to a different id due to recomposition.
        val capturedAdId = adSlotState?.activeAdId
        onDispose {
            capturedAdId?.let { adId ->
                onAdAction(
                    AdAction.Release(
                        placement = AdPlacement.MONUMENT_DETAILS,
                        adInstanceId = adId,
                        destroy = true,
                    )
                )
            }
        }
    }

    Scaffold(
        modifier = Modifier.testTag(TestTags.MONUMENT_DETAILS_ROOT),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        maxLines = 1,
                        fontWeight = FontWeight.SemiBold,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(SharedRes.strings.back.resourceId),
                        )
                    }
                }
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .padding(inner)
                .consumeWindowInsets(inner)
                .fillMaxSize()
        ) {
            if (pageCount > 0) {
                PrimaryScrollableTabRow(selectedTabIndex = pagerState.currentPage) {
                    pageTitleResIds.forEachIndexed { index, pageTitleResId ->
                        key(pageTitleResId) {
                            // Tag the "Map" tab so the monument-details journey
                            // can switch to it deterministically across locales.
                            val isMapTab = pageTitleResId == SharedRes.strings.map.resourceId
                            Tab(
                                modifier = if (isMapTab) {
                                    Modifier.testTag(TestTags.MONUMENT_TAB_MAP)
                                } else {
                                    Modifier
                                },
                                selected = pagerState.currentPage == index,
                                onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                                text = { Text(stringResource(pageTitleResId)) }
                            )
                        }
                    }
                }
                HorizontalPager(
                    modifier = Modifier
                        .fillMaxSize(),
                    state = pagerState
                ) { page ->
                    CurrentMonumentDetailsContent(
                        data = state.value.pages.getOrNull(page),
                        adSlotState = adSlotState.takeIf { page == 0 },
                        onDismissClick = { onAdAction(AdAction.RequestRemoveAds) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CurrentMonumentDetailsContent(
    data: MonumentDetailsPageUi?,
    adSlotState: NativeAdSlotState?,
    onDismissClick: (() -> Unit)? = null,
) {
    data ?: return
    when (data) {
        is MonumentDetailsPageUi.Attributes -> MonumentAttributesPage(
            details = data.details,
            modifier = Modifier.fillMaxSize(),
            adSlotState = adSlotState,
            onDismissClick = onDismissClick,
        )

        is MonumentDetailsPageUi.Spawns -> MonumentSpawnsPage(
            spawns = data.spawns,
            modifier = Modifier.fillMaxSize()
        )

        is MonumentDetailsPageUi.CctvCameras -> MonumentCctvPage(
            cameras = data.cameras,
            modifier = Modifier.fillMaxSize()
        )

        is MonumentDetailsPageUi.UsableEntities -> MonumentUsableEntitiesPage(
            entities = data.entities,
            modifier = Modifier.fillMaxSize()
        )

        is MonumentDetailsPageUi.MiningSection -> MonumentMiningSection(
            page = data,
            modifier = Modifier.fillMaxSize()
        )

        is MonumentDetailsPageUi.PuzzlesSection -> MonumentPuzzlesSection(
            page = data,
            modifier = Modifier.fillMaxSize()
        )

        is MonumentDetailsPageUi.Map -> MonumentMapPage(
            mapUrls = data.mapUrls,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun MonumentMiningSection(
    page: MonumentDetailsPageUi.MiningSection,
    modifier: Modifier = Modifier,
) {
    MonumentMiningPage(
        mining = page.mining,
        modifier = modifier
    )
}

@Composable
private fun MonumentPuzzlesSection(
    page: MonumentDetailsPageUi.PuzzlesSection,
    modifier: Modifier = Modifier,
) {
    MonumentPuzzlesPage(
        puzzles = page.puzzles,
        modifier = modifier
    )
}
