package pl.cuyer.rusthub.ui.feature.monument

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import pl.cuyer.rusthub.ui.designsystem.AppAdaptiveTopAppBar
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.back
import pl.cuyer.rusthub.map
import pl.cuyer.rusthub.no_additional_details
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.designsystem.AppFigure
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.MonumentDetailsShimmer
import pl.cuyer.rusthub.ui.designsystem.MonumentSectionCard
import pl.cuyer.rusthub.ui.designsystem.appExitUntilCollapsedScrollBehavior
import pl.cuyer.rusthub.ui.designsystem.CollapsingBandState
import pl.cuyer.rusthub.ui.designsystem.collapsingBand
import pl.cuyer.rusthub.ui.designsystem.rememberCollapsingBandConnection
import pl.cuyer.rusthub.ui.designsystem.rememberCollapsingBandState
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.navSharedBounds
import pl.cuyer.rusthub.ui.designsystem.riseIn
import androidx.compose.animation.AnimatedContent
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.feature.mechanics.MechanicsPage
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.ObserveAppLanguage
import pl.cuyer.rusthub.ui.util.rememberIsShortWindow
import pl.cuyer.rusthub.ui.util.rememberIsTwoPane
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.model.UsableEntity
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.presentation.features.monument.MonumentDetailsAction
import pl.cuyer.rusthub.presentation.features.monument.MonumentDetailsPageUi
import pl.cuyer.rusthub.presentation.features.monument.MonumentDetailsState
import pl.cuyer.rusthub.presentation.features.monument.MonumentDetailsTabUi
import pl.cuyer.rusthub.presentation.features.monument.toMonumentDetailsTabs
import pl.cuyer.rusthub.presentation.model.DetailUi
import pl.cuyer.rusthub.util.StringProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

// Matches the cap the Server, Item and Monument list screens each declare.
private val SinglePaneListMaxWidth = 720.dp

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3WindowSizeClassApi::class,
)
@Composable
fun MonumentDetailsScreen(
    state: State<MonumentDetailsState>,
    slug: String?,
    onNavigateUp: () -> Unit,
    onAction: (MonumentDetailsAction) -> Unit,
) {
    // Shared elements are disabled in the two-pane list-detail layout where
    // both ends of the transition are visible at the same time.
    val isTwoPane = rememberIsTwoPane()
    // The identity band repeats the bar's title beside the icon; in a short
    // window that is 100 dp the tabs and the content need more.
    val isShortWindow = rememberIsShortWindow()
    val title by remember(state) { derivedStateOf { state.value.monument?.name.orEmpty() } }
    val iconUrl by remember(state) { derivedStateOf { state.value.monument?.iconUrl } }
    val pageCount by remember(state) { derivedStateOf { state.value.pages.size } }
    val tabs by remember(state) {
        derivedStateOf { state.value.pages.toMonumentDetailsTabs() }
    }
    val pagerState = rememberPagerState { pageCount }
    val scope = rememberCoroutineScope()
    val stringProvider = koinInject<StringProvider>()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onAction(MonumentDetailsAction.OnForeground)
    }

    ObserveAppLanguage { language ->
        onAction(MonumentDetailsAction.OnLanguageChange(language))
    }

    val typeSubtitle = state.value.monument
        ?.attributes
        ?.type
        ?.displayName(stringProvider)

    val scrollBehavior = appExitUntilCollapsedScrollBehavior()
    // The identity band under the bar scrolls away 1:1 with the content once
    // the bar has collapsed, and comes back before it - the same
    // [CollapsingBandState] item details uses.
    val bandState = rememberCollapsingBandState()
    val bandConnection = rememberCollapsingBandConnection(bandState)
    Scaffold(
        // Transparent like item details, so RustHubBackground's gradient shows through; the
        // default painted a flat page over it.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .testTag(TestTags.MONUMENT_DETAILS_ROOT)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppAdaptiveTopAppBar(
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
                            contentDescription = stringResource(SharedRes.strings.back),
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
                // Inside the Scaffold's own nestedScroll on purpose: the bar
                // takes the pre-scroll first, the band the post-scroll first.
                .nestedScroll(bandConnection)
        ) {
            if (!isShortWindow) slug?.let { monumentSlug ->
                MonumentHeader(
                    name = title,
                    iconUrl = iconUrl,
                    imageModifier = Modifier.navSharedBounds(
                        key = "monument-image-$monumentSlug",
                        enabled = !isTwoPane,
                    ),
                    bandState = bandState,
                )
            }
            // Crossfaded, and the tab strip and pager rise into place, the same
            // arrival item details stages: the skeleton used to be swapped for
            // the loaded pane between one frame and the next.
            val isLoading by remember(state) { derivedStateOf { state.value.isLoading } }
            val contentState = when {
                isLoading -> MonumentDetailsContentState.Loading
                pageCount > 0 -> MonumentDetailsContentState.Content
                else -> MonumentDetailsContentState.Empty
            }
            val fadeTransition = defaultFadeTransition()
            AnimatedContent(
                targetState = contentState,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = { fadeTransition },
                label = "MonumentDetailsContentTransition",
            ) { detailsState ->
                when (detailsState) {
                    MonumentDetailsContentState.Loading -> {
                        // The pane is about to hold a tab strip over a column of cards, so
                        // the placeholder shows that instead of a spinner floating in an
                        // empty screen.
                        MonumentDetailsShimmer(modifier = Modifier.fillMaxSize())
                    }

                    MonumentDetailsContentState.Content -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .riseIn(),
                    ) {
                        PrimaryScrollableTabRow(
                            selectedTabIndex = pagerState.currentPage,
                            containerColor = Color.Transparent,
                        ) {
                            tabs.forEachIndexed { index, tab ->
                                key(tab.title) {
                                    // Tag the "Map" tab so the monument-details journey
                                    // can switch to it deterministically across locales.
                                    val isMapTab = tab.title == SharedRes.strings.map
                                    Tab(
                                        modifier = if (isMapTab) {
                                            Modifier.testTag(TestTags.MONUMENT_TAB_MAP)
                                        } else {
                                            Modifier
                                        },
                                        selected = pagerState.currentPage == index,
                                        onClick = {
                                            scope.launch { pagerState.animateScrollToPage(index) }
                                        },
                                        unselectedContentColor =
                                            MaterialTheme.colorScheme.onSurfaceVariant,
                                        text = { MonumentTabLabel(tab = tab) }
                                    )
                                }
                            }
                        }
                        HorizontalPager(
                            modifier = Modifier
                                .fillMaxSize(),
                            state = pagerState
                        ) { page ->
                            // The pager itself stays full width so the swipe target does,
                            // but the page content is capped and centred. Every other
                            // screen caps at SinglePaneListMaxWidth; these ten detail
                            // pages were the only ones that did not, so on a tablet's
                            // detail pane a 300dp ContentScale.Fit map sat marooned in
                            // whitespace and description lines ran far past a comfortable
                            // measure. On a phone the cap never binds.
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                Box(Modifier.widthIn(max = SinglePaneListMaxWidth)) {
                                    CurrentMonumentDetailsContent(
                                        data = state.value.pages.getOrNull(page),
                                    )
                                }
                            }
                        }
                    }

                    MonumentDetailsContentState.Empty -> Column(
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
                            // Decorative kaomoji: a screen reader would otherwise
                            // open this state with "left parenthesis, bullet,
                            // underscore..." before the message that explains it.
                            modifier = Modifier.clearAndSetSemantics {},
                            text = "( •_•)?",
                            style = MaterialTheme.typography.displayLargeEmphasized,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(
                                SharedRes.strings.no_additional_details
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        AppFilledButton(
                            onClick = { onAction(MonumentDetailsAction.OnRetry) },
                        ) {
                            Text(stringResource(SharedRes.strings.refresh))
                        }
                    }
                }
            }
        }
    }
}

private enum class MonumentDetailsContentState {
    Loading,
    Content,
    Empty,
}

/**
 * The monument's identity band: its icon beside its name, between the top bar and the tab row.
 *
 * It exists to give the list row's icon somewhere to land. `MonumentScreen` shares the row image
 * into this screen exactly as the item list shares into `ItemDetailsScreen`'s header, and a
 * shared element needs a receiver that is already composed on the *first* frame of the
 * transition. The monument itself arrives from Room a frame or two later, so the band is gated on
 * the navigation slug rather than on loaded data and [AppAsyncImage] shimmers in place of the
 * icon until the URL lands - which is also what the skeleton below it is doing at that moment.
 *
 * Deliberately only the icon and the name. The top bar directly above already carries the name
 * and the monument type, and the first tab is a fact sheet of the counts, so anything more here
 * would be a third copy of something already on screen. This is the same band the item header
 * degrades to for an item with no description and no categories.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MonumentHeader(
    name: String,
    iconUrl: String?,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
    bandState: CollapsingBandState? = null,
) {
    MonumentSectionCard(
        modifier = modifier
            .then(
                if (bandState != null) Modifier.collapsingBand(bandState) else Modifier,
            )
            .fillMaxWidth()
            .padding(horizontal = spacing.xmedium, vertical = spacing.small),
    ) {
        Row(
            modifier = Modifier.padding(spacing.xmedium),
            horizontalArrangement = Arrangement.spacedBy(spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                AppAsyncImage(
                    imageUrl = iconUrl,
                    // The name is right beside it and the top bar says it again; describing
                    // the icon too would be a third reading of the same word.
                    contentDescription = null,
                    // [imageModifier] first so the shared bounds cover the whole slot, matching
                    // the order the list row applies it in.
                    modifier = imageModifier
                        .padding(spacing.xsmall)
                        .size(64.dp),
                )
            }
            Text(
                modifier = Modifier.weight(1f),
                text = name,
                style = MaterialTheme.typography.titleMediumEmphasized,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * A tab label with the number of entries its page holds beside it.
 *
 * The row can carry up to ten text-only tabs, most of them off-screen, and every one of them
 * looked equally full. The count is what tells a player that "Vending machines" is worth the
 * swipe and "CCTV cameras" holds two stills. It is deliberately a bare figure rather than a
 * labelled one: nothing here may add a user-visible string, and the tab title it sits against
 * already names what is being counted.
 *
 * `onSurfaceVariant` keeps the number secondary to the title in both the selected and the
 * unselected state, where [Tab] would otherwise tint it with the full primary colour and let it
 * compete with the label it annotates.
 */
@Composable
private fun MonumentTabLabel(tab: MonumentDetailsTabUi) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(tab.title))
        tab.count?.let { count ->
            AppFigure(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CurrentMonumentDetailsContent(
    data: MonumentDetailsPageUi?,
) {
    data ?: return
    when (data) {
        is MonumentDetailsPageUi.Mechanics -> MechanicsPage(data.content)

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

        // Blockers carry the same name/icon/count shape as usable entities, so
        // they share the page instead of getting a duplicate of it.
        is MonumentDetailsPageUi.Blockers -> MonumentUsableEntitiesPage(
            entities = data.blockers,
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
            slug = "launch-site",
            onNavigateUp = {},
            onAction = {},
        )
    }
}
