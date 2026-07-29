package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.appTopAppBarColors
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.android.util.composeUtil.ObserveAppLanguage
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.model.UsableEntity
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.presentation.features.monument.MonumentDetailsAction
import pl.cuyer.rusthub.presentation.features.monument.MonumentDetailsPageUi
import pl.cuyer.rusthub.presentation.features.monument.MonumentDetailsState
import pl.cuyer.rusthub.presentation.model.DetailUi
import pl.cuyer.rusthub.util.StringProvider

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentDetailsScreen(
    state: State<MonumentDetailsState>,
    onNavigateUp: () -> Unit,
    onAction: (MonumentDetailsAction) -> Unit,
) {
    val title by remember(state) { derivedStateOf { state.value.monument?.name.orEmpty() } }
    val pageCount by remember(state) { derivedStateOf { state.value.pages.size } }
    val pageTitleResIds by remember(state) {
        derivedStateOf { state.value.pages.map { it.title.resourceId }.toImmutableList() }
    }
    val pagerState = rememberPagerState { pageCount }
    val scope = rememberCoroutineScope()
    val stringProvider = koinInject<StringProvider>()

    ObserveAppLanguage { language ->
        onAction(MonumentDetailsAction.OnLanguageChange(language))
    }

    val typeSubtitle = state.value.monument
        ?.attributes
        ?.type
        ?.displayName(stringProvider)

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier
            .testTag(TestTags.MONUMENT_DETAILS_ROOT)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                colors = appTopAppBarColors(),
                scrollBehavior = scrollBehavior,
                title = {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                subtitle = typeSubtitle?.let { subtitle ->
                    {
                        Text(
                            text = subtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateUp,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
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
            if (state.value.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator()
                }
            } else if (pageCount > 0) {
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
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(spacing.medium),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(
                        spacing.medium,
                        Alignment.CenterVertically,
                    ),
                ) {
                    Text(
                        text = "( •_•)?",
                        style = MaterialTheme.typography.displayLargeEmphasized,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(
                            SharedRes.strings.no_additional_details.resourceId
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    AppFilledButton(
                        onClick = { onAction(MonumentDetailsAction.OnRetry) },
                    ) {
                        Text(stringResource(SharedRes.strings.refresh.resourceId))
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrentMonumentDetailsContent(
    data: MonumentDetailsPageUi?,
) {
    data ?: return
    when (data) {
        is MonumentDetailsPageUi.Attributes -> MonumentAttributesPage(
            details = data.details,
            modifier = Modifier.fillMaxSize(),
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

        is MonumentDetailsPageUi.Npcs -> MonumentNpcsPage(
            npcs = data.npcs,
            modifier = Modifier.fillMaxSize()
        )

        is MonumentDetailsPageUi.VendingMachines -> MonumentVendingMachinesPage(
            shops = data.shops,
            modifier = Modifier.fillMaxSize()
        )

        is MonumentDetailsPageUi.Renting -> MonumentRentingPage(
            types = data.types,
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

@Preview
@Composable
private fun MonumentDetailsScreenPreview() {
    RustHubTheme {
        val state = remember {
            mutableStateOf(
                MonumentDetailsState(
                    monument = Monument(name = "Launch Site"),
                    isLoading = false,
                    pages = persistentListOf(
                        MonumentDetailsPageUi.Attributes(
                            details = persistentListOf(
                                DetailUi("Type", "Large"),
                                DetailUi("Recyclers", "2"),
                                DetailUi("Scientists", "12")
                            )
                        ),
                        MonumentDetailsPageUi.UsableEntities(
                            entities = persistentListOf(
                                UsableEntity(name = "Recycler", amount = 2)
                            )
                        )
                    )
                )
            )
        }
        MonumentDetailsScreen(
            state = state,
            onNavigateUp = {},
            onAction = {},
        )
    }
}
