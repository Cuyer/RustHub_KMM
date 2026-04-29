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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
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
    val pages = state.value.pages
    val pagerState = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val adSlotState = adState.value.adSlotState

    LaunchedEffect(Unit) {
        onAdAction(AdAction.WarmUp(AdPlacement.MONUMENT_DETAILS))
        onAdAction(AdAction.Acquire(AdPlacement.MONUMENT_DETAILS))
    }

    DisposableEffect(adSlotState?.activeAdId) {
        onDispose {
            adSlotState?.activeAdId?.let { adId ->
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
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.value.monument?.name.orEmpty(),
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
                .fillMaxSize()
        ) {
            if (pages.isNotEmpty()) {
                PrimaryScrollableTabRow(selectedTabIndex = pagerState.currentPage) {
                    pages.forEachIndexed { index, page ->
                        key(page.title) {
                            Tab(
                                selected = pagerState.currentPage == index,
                                onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                                text = { Text(stringResource(page.title.resourceId)) }
                            )
                        }
                    }
                }
                HorizontalPager(
                    modifier = Modifier
                        .fillMaxSize(),
                    state = pagerState
                ) { page ->
                    when (val data = pages[page]) {
                        is MonumentDetailsPageUi.Attributes -> MonumentAttributesPage(
                            details = data.details,
                            modifier = Modifier.fillMaxSize(),
                            adSlotState = adSlotState,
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
            }
        }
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
