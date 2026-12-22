package pl.cuyer.rusthub.ui.feature.item

import dev.icerock.moko.resources.StringResource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Remove
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import pl.cuyer.rusthub.ui.designsystem.AppAdaptiveTopAppBar
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.amount
import pl.cuyer.rusthub.back
import pl.cuyer.rusthub.chance
import pl.cuyer.rusthub.collapse
import pl.cuyer.rusthub.collapsed
import pl.cuyer.rusthub.connections
import pl.cuyer.rusthub.crafting_recipe
import pl.cuyer.rusthub.decrease_target_amount
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.expand
import pl.cuyer.rusthub.expanded
import pl.cuyer.rusthub.extra_chance_output
import pl.cuyer.rusthub.guaranteed_output
import pl.cuyer.rusthub.hp
import pl.cuyer.rusthub.increase_target_amount
import pl.cuyer.rusthub.io_types
import pl.cuyer.rusthub.most_efficient
import pl.cuyer.rusthub.multiplier_format
import pl.cuyer.rusthub.no_additional_details
import pl.cuyer.rusthub.obtaining_randomized_notice
import pl.cuyer.rusthub.output
import pl.cuyer.rusthub.percentage_format
import pl.cuyer.rusthub.raid_cost
import pl.cuyer.rusthub.raid_hp_slider_label
import pl.cuyer.rusthub.raid_hp_slider_value
import pl.cuyer.rusthub.raw_material_cost
import pl.cuyer.rusthub.recipe
import pl.cuyer.rusthub.recipe_plus
import pl.cuyer.rusthub.recipe_yields
import pl.cuyer.rusthub.recycling_chance_note
import pl.cuyer.rusthub.recycling_quantity_label
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.research_table_cost
import pl.cuyer.rusthub.show_all_recipes
import pl.cuyer.rusthub.stack_size
import pl.cuyer.rusthub.target_amount
import pl.cuyer.rusthub.tech_tree_cost
import pl.cuyer.rusthub.time_to_raid
import pl.cuyer.rusthub.time_to_raid_label
import pl.cuyer.rusthub.total_cost
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.designsystem.AppExpandCollapseChevron
import pl.cuyer.rusthub.ui.designsystem.AppExpandableContent
import pl.cuyer.rusthub.ui.designsystem.AppFigure
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppMetricCell
import pl.cuyer.rusthub.ui.designsystem.AppMetricGrid
import pl.cuyer.rusthub.ui.designsystem.AppMetricGridDefaults
import pl.cuyer.rusthub.ui.designsystem.AppPill
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.ItemLabelValue
import pl.cuyer.rusthub.ui.designsystem.ItemLabelValueDefaults
import pl.cuyer.rusthub.ui.designsystem.ItemLabelValueRow
import pl.cuyer.rusthub.ui.designsystem.ItemSectionRow
import pl.cuyer.rusthub.ui.designsystem.ItemTooltipImage
import pl.cuyer.rusthub.ui.designsystem.LootContentListItem
import pl.cuyer.rusthub.ui.designsystem.LootingListItem
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import pl.cuyer.rusthub.ui.designsystem.SegmentGap
import pl.cuyer.rusthub.ui.designsystem.segmentPosition
import pl.cuyer.rusthub.ui.designsystem.WhereToFindListItem
import pl.cuyer.rusthub.ui.designsystem.appExitUntilCollapsedScrollBehavior
import pl.cuyer.rusthub.ui.designsystem.CollapsingBandState
import pl.cuyer.rusthub.ui.designsystem.collapsingBand
import pl.cuyer.rusthub.ui.designsystem.rememberCollapsingBandConnection
import pl.cuyer.rusthub.ui.designsystem.rememberCollapsingBandState
import pl.cuyer.rusthub.ui.designsystem.navSharedBounds
import pl.cuyer.rusthub.ui.designsystem.riseIn
import pl.cuyer.rusthub.ui.designsystem.chancePercentText
import pl.cuyer.rusthub.ui.designsystem.rangeText
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.feature.mechanics.MechanicsPage
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.appDetailsContentPadding
import pl.cuyer.rusthub.ui.theme.appElevatedCardColors
import pl.cuyer.rusthub.ui.theme.appElevatedCardElevation
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.CraftingIngredient
import pl.cuyer.rusthub.domain.model.DetectingItem
import pl.cuyer.rusthub.domain.model.CraftingRecipe
import pl.cuyer.rusthub.domain.model.LootAmount
import pl.cuyer.rusthub.domain.model.RecyclerOutput
import pl.cuyer.rusthub.domain.model.ResearchTableCost
import pl.cuyer.rusthub.domain.model.RustItem
import pl.cuyer.rusthub.domain.model.TableRecipeIngredient
import pl.cuyer.rusthub.domain.model.TechTreeCost
import pl.cuyer.rusthub.presentation.features.item.DetectedFromRowUi
import pl.cuyer.rusthub.presentation.features.item.DetectingGroupUi
import pl.cuyer.rusthub.presentation.features.item.IoConnectionUi
import pl.cuyer.rusthub.presentation.features.item.ItemDetailsAction
import pl.cuyer.rusthub.presentation.features.item.ItemDetailsPageUi
import pl.cuyer.rusthub.presentation.features.item.ItemDetailsState
import pl.cuyer.rusthub.presentation.features.item.ItemHeaderUi
import pl.cuyer.rusthub.presentation.features.item.RaidCalculatorEntryUi
import pl.cuyer.rusthub.presentation.features.item.RaidCostEntryUi
import pl.cuyer.rusthub.presentation.features.item.RaidCostFilterUi
import pl.cuyer.rusthub.presentation.features.item.RecyclerUi
import pl.cuyer.rusthub.presentation.features.item.RaidResourceUi
import pl.cuyer.rusthub.presentation.model.DetailUi
import pl.cuyer.rusthub.util.getCurrentAppLanguage
import kotlin.math.roundToInt
import pl.cuyer.rusthub.domain.model.Crafting as CraftingModel
import pl.cuyer.rusthub.domain.model.Looting as LootingModel
import pl.cuyer.rusthub.domain.model.Obtaining as ObtainingModel
import pl.cuyer.rusthub.domain.model.UsedInCrafting as UsedInCraftingModel
import pl.cuyer.rusthub.domain.model.TableRecipe as TableRecipeModel
import pl.cuyer.rusthub.ui.util.rememberPlatformActivity
import pl.cuyer.rusthub.ui.util.rememberIsShortWindow
import pl.cuyer.rusthub.ui.util.rememberIsTwoPane

private const val RAID_HP_SLIDER_DEBOUNCE_MS = 150L

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class,
    ExperimentalMaterial3WindowSizeClassApi::class
)
@Composable
fun ItemDetailsScreen(
    state: State<ItemDetailsState>,
    onNavigateUp: () -> Unit,
    onAction: (ItemDetailsAction) -> Unit,
) {
    // Shared elements are disabled in the two-pane list-detail layout where
    // both ends of the transition are visible at the same time.
        val isTwoPane = rememberIsTwoPane()
    // The identity band repeats the bar's title with the image and the
    // categories; in a short window that is 100 dp the content needs more.
    val isShortWindow = rememberIsShortWindow()
    val title by remember(state) { derivedStateOf { state.value.item?.name ?: state.value.name } }
    val isLoading by remember(state) { derivedStateOf { state.value.isLoading } }
    val hasItem by remember(state) { derivedStateOf { state.value.item != null } }
    val pageCount by remember(state) { derivedStateOf { state.value.pages.size } }
    val header by remember(state) { derivedStateOf { state.value.header } }
    val pageTitleResIds by remember(state) {
        derivedStateOf { state.value.pages.map { it.title }.toImmutableList() }
    }
    val pagerState = rememberPagerState { pageCount }
    val scope = rememberCoroutineScope()
    // Hoisted out of the pager's page content lambda. A raw `state.value.pages`
    // read down there subscribes the content scope of the visible page *and* both
    // prefetched neighbours to every ItemDetailsState emission, so each debounced
    // HP tick and each quantity step invalidated three pages instead of one.
    // Read through derivedStateOf, not a bare `state.value`, for the same reason
    // as the slices above: an equal-but-new state instance is not a change.
    val pages = remember(state) { derivedStateOf { state.value.pages } }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onAction(ItemDetailsAction.OnLanguageChange(getCurrentAppLanguage()))
    }

    // The same bar as monument details, and handled the same way: the app's
    // spatial settle rather than Material's, and NOTHING touches the bar when
    // the pager settles on another tab. Both earlier fixes - animating it open
    // and zeroing heightOffset/contentOffset outright - re-expanded the bar on
    // every swipe, which read as a snap. Left alone, the bar stays where the
    // last scroll put it and the next page pulls it back down the moment its
    // list is scrolled up, exactly as the monument tabs do.
    val scrollBehavior = appExitUntilCollapsedScrollBehavior()
    // The identity band under the bar scrolls away 1:1 with the content once
    // the bar has collapsed, and comes back before it - see [CollapsingBandState].
    val bandState = rememberCollapsingBandState()
    val bandConnection = rememberCollapsingBandConnection(bandState)
    Scaffold(
        // Without this the Scaffold paints colorScheme.background over
        // RustHubBackground's surface -> surfaceContainer gradient and the gradient
        // visibly stops at this screen. The three sibling screens all opt out the
        // same way.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .testTag(TestTags.ITEM_DETAILS_ROOT)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppAdaptiveTopAppBar(
                scrollBehavior = scrollBehavior,
                colors = appTopAppBarColors(),
                title = {
                    title?.let { currentTitle ->
                        Text(
                            text = currentTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                subtitle = header?.shortName?.let { shortName ->
                    {
                        Text(
                            text = shortName,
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
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize()
                // Inside the Scaffold's own nestedScroll on purpose: the bar
                // takes the pre-scroll first, the band the post-scroll first.
                .nestedScroll(bandConnection)
        ) {
            val contentState = resolveItemDetailsContentState(
                isLoading = isLoading,
                hasItem = hasItem,
                pageCount = pageCount,
            )
            val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            AnimatedContent(
                targetState = contentState,
                transitionSpec = {
                    fadeIn(animationSpec = fadeSpec) togetherWith
                        fadeOut(animationSpec = fadeSpec)
                },
                label = "ItemDetailsContentTransition"
            ) { detailsState ->
                when (detailsState) {
                    ItemDetailsContentState.Loading -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (!isShortWindow) header?.let {
                                ItemHeader(
                                    header = it,
                                    imageModifier = Modifier.navSharedBounds(
                                        key = "item-image-${it.image}",
                                        enabled = !isTwoPane,
                                    ),
                                    bandState = bandState,
                                )
                            }
                            // The header is seeded from the navigation arguments,
                            // so the identity is already on screen; the pane under
                            // it gets the brief-wait indicator from the loading
                            // language in AppLoading.kt rather than a skeleton.
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                LoadingIndicator()
                            }
                        }
                    }

                    ItemDetailsContentState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(
                                    spacing.small,
                                    Alignment.CenterVertically
                                )
                            ) {
                                Text(
                                    // Decorative kaomoji. Without this a screen reader opens the
                                    // state with "left parenthesis, multiplication sign,
                                    // underscore..." before reaching the message that explains
                                    // what happened.
                                    modifier = Modifier.clearAndSetSemantics {},
                                    text = "(×_×)",
                                    style = MaterialTheme.typography.displayLargeEmphasized,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = stringResource(SharedRes.strings.error_oops),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                AppFilledButton(
                                    onClick = { onAction(ItemDetailsAction.OnRefresh) },
                                ) {
                                    Text(stringResource(SharedRes.strings.refresh))
                                }
                            }
                        }
                    }

                    ItemDetailsContentState.Content -> {
                        Column(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (!isShortWindow) header?.let {
                                ItemHeader(
                                    header = it,
                                    imageModifier = Modifier.navSharedBounds(
                                        key = "item-image-${it.image}",
                                        enabled = !isTwoPane,
                                    ),
                                    bandState = bandState,
                                )
                            }
                            // The header stays put - it is the shared element's
                            // landing pad, already on screen during the loading
                            // state - and the pane under it rises into place
                            // once the item has arrived.
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .riseIn(),
                            ) {
                                PrimaryScrollableTabRow(
                                    selectedTabIndex = pagerState.currentPage,
                                    containerColor = Color.Transparent,
                                ) {
                                    pageTitleResIds.forEachIndexed { index, titleResId ->
                                        key(titleResId) {
                                            Tab(
                                                selected = pagerState.currentPage == index,
                                                onClick = {
                                                    scope.launch {
                                                        pagerState.animateScrollToPage(index)
                                                    }
                                                },
                                                unselectedContentColor =
                                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                                text = { Text(stringResource(titleResId)) }
                                            )
                                        }
                                    }
                                }

                                HorizontalPager(
                                    modifier = Modifier.fillMaxSize(),
                                    state = pagerState,
                                    // A page shorter than the pager is centred by
                                    // default, which is how a one-tile Attributes
                                    // panel once floated mid-screen. Every page fills
                                    // the pager today; this keeps the default from
                                    // bringing that back the moment one stops.
                                    verticalAlignment = Alignment.Top,
                                ) { page ->
                                    // Per page, not per emission: the model rebuilds
                                    // the pages list on every HP tick and quantity
                                    // step but keeps the untouched pages' identity,
                                    // so this stops a Raiding change from invalidating
                                    // Looting and Crafting alongside it.
                                    val pageData = remember(pages, page) {
                                        derivedStateOf { pages.value.getOrNull(page) }
                                    }
                                    CurrentDetailsContent(
                                        data = pageData.value,
                                        onAction = onAction,
                                    )
                                }
                            }
                        }
                    }

                    // The item loaded, it simply has none of the seven optional
                    // data sets. Its name, image and description are still worth
                    // showing — this used to render a sad face over loaded data.
                    ItemDetailsContentState.Empty -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        ) {
                            if (!isShortWindow) header?.let {
                                ItemHeader(
                                    header = it,
                                    imageModifier = Modifier.navSharedBounds(
                                        key = "item-image-${it.image}",
                                        enabled = !isTwoPane,
                                    ),
                                    bandState = bandState,
                                )
                            }
                            Text(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.xmedium),
                                text = stringResource(
                                    SharedRes.strings.no_additional_details
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class ItemDetailsContentState {
    Loading,
    Error,
    Content,
    Empty
}

private fun resolveItemDetailsContentState(
    isLoading: Boolean,
    hasItem: Boolean,
    pageCount: Int,
): ItemDetailsContentState {
    return when {
        isLoading -> ItemDetailsContentState.Loading
        !hasItem -> ItemDetailsContentState.Error
        pageCount > 0 -> ItemDetailsContentState.Content
        else -> ItemDetailsContentState.Empty
    }
}

@Composable
private fun CurrentDetailsContent(
    data: ItemDetailsPageUi?,
    onAction: (ItemDetailsAction) -> Unit,
) {
    data ?: return
    DetailsContent(
        data = data,
        onAction = onAction,
    )
}

@Composable
private fun DetailsContent(
    data: ItemDetailsPageUi,
    onAction: (ItemDetailsAction) -> Unit,
) {
    when (data) {
        is ItemDetailsPageUi.Mechanics -> MechanicsPage(data.content)

        is ItemDetailsPageUi.Looting -> {
            val looting = data.looting
            // One card holding the rows, separated by full-bleed rules — the
            // same treatment the monument spawn and usable-entity pages use.
            // A run of free-standing rows read as a table; the list stays lazy
            // because a loot table can be long. See [ItemTable].
            ItemTable {
                itemsIndexed(
                    looting,
                    key = { index, item ->
                        "looting-${item.from.orEmpty()}-${item.image.orEmpty()}-" +
                            "${item.chance}-${item.amount?.min}-${item.amount?.max}-$index"
                    },
                    contentType = { _, _ -> "looting" }
                ) { index, item ->
                    ItemTableRow(position = tableRowPosition(index, looting.size)) {
                        LootingListItem(
                            modifier = Modifier.fillMaxWidth(),
                            looting = item
                        )
                    }
                }
            }
        }

        is ItemDetailsPageUi.WhereToFind -> {
            val places = data.places
            ItemTable {
                itemsIndexed(
                    places,
                    key = { index, item ->
                        "where-${item.place.orEmpty()}-${item.image.orEmpty()}-" +
                            "${item.amount?.min}-${item.amount?.max}-$index"
                    },
                    contentType = { _, _ -> "where_to_find" }
                ) { index, item ->
                    ItemTableRow(position = tableRowPosition(index, places.size)) {
                        WhereToFindListItem(
                            modifier = Modifier.fillMaxWidth(),
                            item = item
                        )
                    }
                }
            }
        }

        is ItemDetailsPageUi.Contents -> {
            val contents = data.contents
            ItemTable {
                itemsIndexed(
                    contents,
                    key = { index, item ->
                        "contents-${item.spawn.orEmpty()}-${item.image.orEmpty()}-" +
                            "${item.stack?.min}-${item.stack?.max}-${item.chance}-" +
                            "${item.amount?.min}-${item.amount?.max}-$index"
                    },
                    contentType = { _, _ -> "contents" }
                ) { index, item ->
                    ItemTableRow(position = tableRowPosition(index, contents.size)) {
                        LootContentListItem(
                            modifier = Modifier.fillMaxWidth(),
                            content = item
                        )
                    }
                }
            }
        }

        is ItemDetailsPageUi.Crafting -> CraftingContent(data.crafting)

        is ItemDetailsPageUi.Attributes -> AttributesContent(data.details)

        is ItemDetailsPageUi.TableRecipe -> TableRecipeContent(data.tableRecipe)

        is ItemDetailsPageUi.Recycling -> RecyclingContent(
            recyclers = data.recyclers,
            quantity = data.quantity,
            onAction = onAction,
        )

        is ItemDetailsPageUi.Obtaining -> ObtainingContent(data.sources)

        is ItemDetailsPageUi.Detecting -> DetectingContent(data.locations)

        is ItemDetailsPageUi.DetectedFrom -> DetectedFromContent(data.rows)

        is ItemDetailsPageUi.UsedInCrafting -> UsedInCraftingContent(data.recipes)

        is ItemDetailsPageUi.Storage -> StorageContent(data.details)

        is ItemDetailsPageUi.Io -> IoContent(data)

        is ItemDetailsPageUi.Raiding -> {
            RaidingContent(
                data = data,
                onAction = onAction,
            )
        }
    }
}

/**
 * The one shape every container on this screen wears.
 *
 * Eight [ElevatedCard]s were pinned to `shapes.extraSmall` (2 dp), which on a
 * page that stacks four or five of them reads as a single undifferentiated
 * column of panels - the only thing telling one section from the next was its
 * header text. `largeIncreased` (10 dp) is the roundest step Theme.kt allows
 * itself, was declared there and used nowhere, and gives each section a visible
 * edge without turning the app's deliberately square silhouette into pills.
 */
private val itemSectionCardShape: CornerBasedShape
    @Composable
    get() = MaterialTheme.shapes.largeIncreased

/**
 * The band that names a section, shared by every card on this screen.
 *
 * Deliberately one helper, not one per section: what tells the cards apart is
 * the title in this band, so the band itself has to look identical everywhere
 * or the difference stops being legible as a difference. It earns that job by
 * being loud - a filled `secondaryContainer` plate rather than the single tonal
 * step up from the card that `surfaceContainerHighest` gave, which on the
 * elevated card body was very nearly invisible.
 *
 * No shape of its own: the card clips its content, so the band inherits the
 * card's rounded top corners and a shape here would only fight that clip.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DetailsCardHeader(
    title: String,
    modifier: Modifier = Modifier,
    leadingImageUrl: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(color = MaterialTheme.colorScheme.secondaryContainer)
            .semantics { heading() }
            .padding(horizontal = spacing.xmedium, vertical = spacing.xmedium),
        horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(28.dp)
                .background(
                    color = MaterialTheme.colorScheme.primary,
                    shape = MaterialTheme.shapes.small,
                )
        )
        leadingImageUrl?.let { ItemTooltipImage(imageUrl = it) }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Height of every segment in [QuantityStepper].
 *
 * Pinned rather than left to `IconButtonDefaults`, which sizes the container at
 * 40 dp and then lets `minimumInteractiveComponentSize` pad it out to a 48 dp
 * touch target. That padding is invisible, so two "connected" buttons a 2 dp
 * gap apart would still show 10 dp of daylight between their fills. Sizing the
 * buttons at the touch target instead makes the visible edges the real edges,
 * and the group closes up.
 */
private val StepperSegmentHeight = 48.dp

/**
 * Minus / value / plus as one connected button group.
 *
 * These were two loose `FilledTonalIconButton`s with the number floating in the
 * gap, which reads as three unrelated controls. Material's connected-group
 * shapes round only the outer ends and square the joins, so the three segments
 * resolve into a single stepper; the value sits on a plate in the group's own
 * tonal colour rather than on the card behind it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QuantityStepper(
    quantity: Int,
    onQuantityChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val leadingShapes = ButtonGroupDefaults.connectedLeadingButtonShapes()
    val middleShapes = ButtonGroupDefaults.connectedMiddleButtonShapes()
    val trailingShapes = ButtonGroupDefaults.connectedTrailingButtonShapes()
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledTonalIconButton(
            modifier = Modifier.size(StepperSegmentHeight),
            enabled = quantity > 1,
            // The group's shapes describe a toggle button; an icon button only
            // morphs between resting and pressed, so the checked shape drops.
            shapes = IconButtonDefaults.shapes(
                shape = leadingShapes.shape,
                pressedShape = leadingShapes.pressedShape,
            ),
            onClick = { onQuantityChange(quantity - 1) }
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = stringResource(
                    SharedRes.strings.decrease_target_amount
                )
            )
        }
        val animatedQuantity by animateIntAsState(
            targetValue = quantity,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "quantity_stepper"
        )
        Surface(
            modifier = Modifier.height(StepperSegmentHeight),
            shape = middleShapes.shape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = StepperSegmentHeight)
                    .padding(horizontal = spacing.xmedium),
                contentAlignment = Alignment.Center,
            ) {
                AppFigure(
                    // Live region so tapping +/- is announced at all; before
                    // this the buttons named themselves and the value they
                    // changed was silent. The announced text comes from the
                    // settled [quantity], not the animated one, or a single tap
                    // would queue an announcement per interpolated frame.
                    modifier = Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = "x$quantity"
                    },
                    // Tabular: without it the plate jumps width every time the
                    // count crosses a digit boundary mid-animation.
                    text = "x$animatedQuantity",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
            }
        }
        FilledTonalIconButton(
            modifier = Modifier.size(StepperSegmentHeight),
            shapes = IconButtonDefaults.shapes(
                shape = trailingShapes.shape,
                pressedShape = trailingShapes.pressedShape,
            ),
            onClick = { onQuantityChange(quantity + 1) }
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(
                    SharedRes.strings.increase_target_amount
                )
            )
        }
    }
}

@Composable
private fun CraftingContent(
    crafting: CraftingModel,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        crafting.craftingRecipe?.let { recipe ->
            item(key = "recipe", contentType = "recipe") {
                CraftingRecipeItemList(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.xmedium),
                    recipe = recipe
                )
            }
        }

        crafting.researchTableCost?.let { cost ->
            item(key = "research_table_cost", contentType = "research_table_cost") {
                ResearchTableCostItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.xmedium),
                    cost = cost
                )
            }
        }
        crafting.techTreeCost?.let { cost ->
            item(key = "tech_tree_cost", contentType = "tech_tree_cost") {
                TechTreeCostItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.xmedium),
                    cost = cost
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CraftingRecipeItemList(
    modifier: Modifier = Modifier,
    recipe: CraftingRecipe
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = itemSectionCardShape,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)
        ) {
            DetailsCardHeader(
                title = stringResource(SharedRes.strings.crafting_recipe)
            )

            CraftingRecipeRow(
                modifier = Modifier
                    .padding(vertical = spacing.medium)
                    .fillMaxWidth(),
                recipe = recipe
            )
        }
    }
}

/** Box both recipe operators are drawn in, so `+` and the arrow sit on one optical grid. */
private val RecipeOperatorIconSize = 24.dp

/**
 * One of the two operators a recipe row is written in: `+` between the inputs, an arrow before
 * the result.
 *
 * The arrow used to be `Icons.AutoMirrored.Filled.ArrowRight` — the small solid caret this app
 * uses as the "opens a detail" affordance on list rows. That glyph inks about a fifth of the
 * width `Icons.Default.Add` covers inside the same 24.dp box, so beside a `+` it read as a faint
 * speck and the "produces" half of the notation all but vanished. `ArrowForward` has the same
 * stroke weight and extent as `Add`, which is what makes the two operators read as one notation.
 * (The caret rule documented on `ItemListItem` is about tappable rows signalling navigation;
 * nothing in a recipe row is tappable, so it does not apply here.)
 *
 * Both operators go through this one composable so their size and colour cannot drift apart
 * again. The tint is [LocalContentColor] stated explicitly rather than left to `Icon`'s default:
 * these rows sit inside cards that set their own content colour, and pinning it here is what
 * guarantees the two glyphs are always the same colour as each other.
 */
@Composable
private fun RecipeOperatorIcon(
    imageVector: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Icon(
        modifier = modifier.size(RecipeOperatorIconSize),
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = LocalContentColor.current,
    )
}

@Composable
private fun CraftingRecipeRow(
    modifier: Modifier = Modifier,
    recipe: CraftingRecipe
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.medium, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        recipe.ingredients?.let { ingredients ->
            ingredients.forEachIndexed { index, ingredient ->
                ingredient.image?.let {
                    ItemTooltipImage(
                        imageUrl = it,
                        text = "x${ingredient.amount}",
                        tooltipText = ingredient.name
                    )
                }

                if (index != ingredients.lastIndex) {
                    RecipeOperatorIcon(
                        imageVector = Icons.Default.Add,
                        // The operators carry the whole meaning of the row. Left
                        // silent, a recipe reads as an unrelated list of items.
                        contentDescription = stringResource(SharedRes.strings.recipe_plus)
                    )
                }
            }
        }

        RecipeOperatorIcon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = stringResource(SharedRes.strings.recipe_yields)
        )

        recipe.outputImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                text = "x${recipe.outputAmount}",
                tooltipText = recipe.outputName
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ResearchTableCostItem(
    modifier: Modifier = Modifier,
    cost: ResearchTableCost
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = itemSectionCardShape,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)
        ) {
            DetailsCardHeader(
                title = stringResource(SharedRes.strings.research_table_cost)
            )

            ResearchTableCostRow(
                modifier = Modifier
                    .padding(vertical = spacing.medium)
                    .fillMaxWidth(),
                cost = cost
            )
        }
    }
}

@Composable
private fun ResearchTableCostRow(
    modifier: Modifier = Modifier,
    cost: ResearchTableCost
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.medium, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        cost.itemImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                text = "x${cost.itemAmount}",
                tooltipText = cost.itemName
            )
        }

        RecipeOperatorIcon(
            imageVector = Icons.Default.Add,
            contentDescription = stringResource(SharedRes.strings.recipe_plus)
        )

        cost.scrapImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                text = "x${cost.scrapAmount}",
                tooltipText = cost.scrapName
            )
        }

        RecipeOperatorIcon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = stringResource(SharedRes.strings.recipe_yields)
        )

        cost.outputImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                tooltipText = cost.outputName,
                addBlueprint = true
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TechTreeCostItem(
    modifier: Modifier = Modifier,
    cost: TechTreeCost
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = itemSectionCardShape,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)
        ) {
            DetailsCardHeader(
                title = stringResource(SharedRes.strings.tech_tree_cost)
            )

            TechTreeCostRow(
                modifier = Modifier
                    .padding(vertical = spacing.medium)
                    .fillMaxWidth(),
                cost = cost
            )
        }
    }
}

@Composable
private fun TechTreeCostRow(
    modifier: Modifier = Modifier,
    cost: TechTreeCost
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.medium, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        cost.workbenchImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                tooltipText = cost.workbenchName
            )
        }

        RecipeOperatorIcon(
            imageVector = Icons.Default.Add,
            contentDescription = stringResource(SharedRes.strings.recipe_plus)
        )

        cost.scrapImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                text = "x${cost.scrapAmount}",
                tooltipText = cost.scrapName
            )
        }
    }
}

@Composable
private fun TableRecipeContent(
    tableRecipe: TableRecipeModel,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        tableRecipe.ingredients?.let { ingredients ->
            item(key = "recipe", contentType = "recipe") {
                TableRecipeItemList(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.xmedium),
                    title = stringResource(SharedRes.strings.recipe),
                    ingredients = ingredients.toImmutableList(),
                    outputImage = tableRecipe.outputImage,
                    outputName = tableRecipe.outputName,
                    outputAmount = tableRecipe.outputAmount,
                    tableImage = tableRecipe.tableImage,
                    tableName = tableRecipe.tableName
                )
            }
        }
        tableRecipe.totalCost?.let { totalCost ->
            if (totalCost.isNotEmpty()) {
                item(key = "total_cost", contentType = "total_cost") {
                    TableRecipeItemList(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .padding(horizontal = spacing.xmedium),
                        title = stringResource(SharedRes.strings.total_cost),
                        ingredients = totalCost.toImmutableList(),
                        outputImage = tableRecipe.outputImage,
                        outputName = tableRecipe.outputName,
                        outputAmount = tableRecipe.outputAmount,
                        tableImage = null,
                        tableName = null
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
/**
 * Identity block shown above the tab pager on every content state.
 *
 * The screen previously rendered only the pager, so these fields were fetched
 * from the API and never displayed.
 *
 * Two things that used to live here are gone. `shortName` is the top app bar's
 * subtitle, so repeating it in the meta line printed the same token twice on
 * every one of the seven tabs. And the categories are no longer flattened into
 * that meta line: joined with the stack size by a middle dot they read as one
 * run-on sentence of unrelated facts, where a chip row shows at a glance how
 * many categories an item belongs to.
 */
@Composable
private fun ItemHeader(
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
    header: ItemHeaderUi,
    bandState: CollapsingBandState? = null,
) {
    Surface(
        modifier = modifier
            .then(if (bandState != null) Modifier.collapsingBand(bandState) else Modifier)
            .fillMaxWidth()
            .padding(horizontal = spacing.xmedium, vertical = spacing.small),
        shape = itemSectionCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(spacing.xmedium),
            horizontalArrangement = Arrangement.spacedBy(spacing.medium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            header.image?.let { image ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    AppAsyncImage(
                        imageUrl = image,
                        contentDescription = null,
                        modifier = imageModifier
                            .padding(spacing.xsmall)
                            .size(64.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.small)
            ) {
                Text(
                    text = header.name,
                    style = MaterialTheme.typography.titleMediumEmphasized
                )
                header.description?.let { description ->
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (header.categories.isNotEmpty() || header.stackSize != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.small),
                        verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        header.categories.forEach { category ->
                            AppPill(text = category)
                        }
                        header.stackSize?.let { stackSize ->
                            ItemLabelValue(
                                label = stringResource(SharedRes.strings.stack_size),
                                value = stackSize.toString(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Headline attributes promoted above the grid. Three fits one row on a phone. */
private const val ItemHeadlineAttributeCount = 3

/**
 * One promoted attribute: the figure first, its name under it.
 *
 * Value-over-label, unlike [AppMetricCell], because at this size the number is
 * the thing being read and the label only says what it counts.
 */
@Composable
private fun ItemHeadlineAttribute(
    detail: DetailUi,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = itemSectionCardShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.xmedium),
            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
        ) {
            AppFigure(
                text = detail.value,
                style = MaterialTheme.typography.headlineMediumEmphasized,
            )
            Text(
                text = detail.title,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * A lazy list of rows presented as one card.
 *
 * Six pages are this table - looting, where to find, contents, obtaining,
 * detected from and used in crafting - because they all answer "from what,
 * and how many" with an icon, a name and a figure. They used to render as a
 * `LazyColumn` inside a page-tall `Surface`: the card was the viewport and the
 * rows scrolled inside it, so a five-row Obtaining table drew a slab to the
 * bottom of the screen with its rows pinned to the top. Now the page itself is
 * the list and every row paints its own slice of the card through
 * [ItemTableRow], so the card is exactly as tall as its rows, scrolls with the
 * page the way the monument spawn cards do, and stays lazy for the
 * 318-recipe case.
 */
@Composable
private fun ItemTable(content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
        content = content,
    )
}

/** Where a row sits in its [ItemTable]; only the outer edges carry the card radius. */
private enum class TableRowPosition { FIRST, MIDDLE, LAST, ONLY }

/** Maps a row index within a table of [count] rows onto its [TableRowPosition]. */
private fun tableRowPosition(index: Int, count: Int): TableRowPosition = when {
    count <= 1 -> TableRowPosition.ONLY
    index == 0 -> TableRowPosition.FIRST
    index == count - 1 -> TableRowPosition.LAST
    else -> TableRowPosition.MIDDLE
}

/**
 * The slice of the card a row at [position] draws: the section radius on the
 * edges that form the card's silhouette, square wherever it meets another row.
 * Square rather than the 2 dp joins the settings groups use because these rows
 * touch - a rounded join would notch the page background through at every rule.
 */
@Composable
private fun tableRowShape(position: TableRowPosition): Shape {
    val outer = itemSectionCardShape
    val square = CornerSize(0.dp)
    return when (position) {
        TableRowPosition.ONLY -> outer
        TableRowPosition.FIRST -> outer.copy(bottomStart = square, bottomEnd = square)
        TableRowPosition.LAST -> outer.copy(topStart = square, topEnd = square)
        TableRowPosition.MIDDLE -> RectangleShape
    }
}

/**
 * One row of an [ItemTable], painted as its slice of the card, with the rule
 * that separates it from the row below.
 *
 * The rows are the card. They sit on the same `surfaceContainerHigh` every
 * other section card on this screen is built from, so the tables and the
 * recipe cards read as one family of containers - the old slab was a
 * `surfaceContainerLow` that only ever showed below the last row. The rule is
 * full-bleed because the row and the card are one tone and it is the only
 * thing separating them; an inset one reads as a stray mark inside a corner.
 */
@Composable
private fun ItemTableRow(
    position: TableRowPosition,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xmedium)
            .clip(tableRowShape(position))
            .background(color = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        content()
        if (position == TableRowPosition.FIRST || position == TableRowPosition.MIDDLE) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/**
 * Item stats, previously reachable only through the Table Recipe tab.
 *
 * Laid out exactly like `MonumentAttributesPage`: a scrolling column with the
 * headline tiles above the shared [AppMetricGrid], and no panel of its own.
 * It went through a card wrapped around a lazy grid first, which drew a
 * page-sized slab for a single attribute, and then a wrap-height card, which
 * the pager centred mid-screen; the monument page never had either problem,
 * and an item's attribute list is as short as a monument's.
 */
@Composable
private fun AttributesContent(details: ImmutableList<DetailUi>) {
    // Headline attributes first, the rest in the grid — the same split the
    // monument attributes page makes. Items have no fixed attribute set the
    // way a monument does, so the pick is "the ones that quantify": an item
    // is told apart by its Health or its damage, not by "Deployable on
    // Boats: No". Fewer than two and the row is skipped rather than left
    // with a lone tile floating above a full grid.
    val headline = remember(details) {
        details.filter { it.value.trim().firstOrNull()?.isDigit() == true }
            .take(ItemHeadlineAttributeCount)
            .takeIf { it.size >= 2 }
            .orEmpty()
    }
    val rest = remember(details, headline) {
        details.filterNot { it in headline }.toImmutableList()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(appDetailsContentPadding()),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
        if (headline.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.xmedium)
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(AppMetricGridDefaults.Gap),
            ) {
                headline.forEach { detail ->
                    key(detail.title) {
                        ItemHeadlineAttribute(
                            detail = detail,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
        AppMetricGrid(
            details = rest,
            modifier = Modifier.padding(horizontal = spacing.xmedium),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TableRecipeItemList(
    modifier: Modifier = Modifier,
    title: String,
    ingredients: ImmutableList<TableRecipeIngredient>,
    outputImage: String?,
    outputName: String?,
    outputAmount: Int?,
    tableImage: String?,
    tableName: String?
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = itemSectionCardShape,
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)) {
            DetailsCardHeader(title = title)

            TableRecipeRow(
                modifier = Modifier
                    .padding(vertical = spacing.medium)
                    .fillMaxWidth(),
                ingredients = ingredients,
                outputImage = outputImage,
                outputName = outputName,
                outputAmount = outputAmount,
                tableImage = tableImage,
                tableName = tableName
            )
        }
    }
}

@Composable
private fun TableRecipeRow(
    modifier: Modifier = Modifier,
    ingredients: ImmutableList<TableRecipeIngredient>,
    outputImage: String?,
    outputName: String?,
    outputAmount: Int?,
    tableImage: String?,
    tableName: String?
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.medium, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        tableImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                tooltipText = tableName
            )
            if (ingredients.isNotEmpty()) {
                RecipeOperatorIcon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(SharedRes.strings.recipe_plus)
                )
            }
        }
        ingredients.forEachIndexed { index, ingredient ->
            ingredient.image?.let {
                ItemTooltipImage(
                    imageUrl = it,
                    text = "x${ingredient.amount}",
                    tooltipText = ingredient.name
                )
            }
            if (index != ingredients.lastIndex) {
                RecipeOperatorIcon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(SharedRes.strings.recipe_plus)
                )
            }
        }

        RecipeOperatorIcon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = stringResource(SharedRes.strings.recipe_yields)
        )

        outputImage?.let {
            ItemTooltipImage(
                imageUrl = it,
                text = "x${outputAmount}",
                tooltipText = outputName
            )
        }
    }
}

@Composable
private fun RecyclingContent(
    recyclers: ImmutableList<RecyclerUi>,
    quantity: Int,
    onAction: (ItemDetailsAction) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        item(key = "recycling_quantity", contentType = "quantity") {
            RecyclingQuantityCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium),
                quantity = quantity,
                onQuantityChange = {
                    onAction(ItemDetailsAction.OnRecyclingQuantityChange(it))
                },
            )
        }
        recyclers.forEach { recycler ->
            item(key = recycler.id, contentType = "recycler") {
                RecyclerItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.xmedium),
                    recycler = recycler,
                    quantity = quantity,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
/**
 * "How many do you have?" for the recycler output.
 *
 * Only the guaranteed output scales with this. Extra-chance output is a
 * per-item probability rather than a count, so multiplying it would produce
 * nonsense like a 250% chance - the note below the stepper says as much.
 */
@Composable
private fun RecyclingQuantityCard(
    modifier: Modifier = Modifier,
    quantity: Int,
    onQuantityChange: (Int) -> Unit,
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = itemSectionCardShape,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.xmedium),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.small)
        ) {
            Text(
                text = stringResource(SharedRes.strings.recycling_quantity_label),
                style = MaterialTheme.typography.titleMediumEmphasized
            )
            QuantityStepper(
                quantity = quantity,
                onQuantityChange = onQuantityChange
            )
            Text(
                text = stringResource(SharedRes.strings.recycling_chance_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RecyclerItem(
    modifier: Modifier = Modifier,
    recycler: RecyclerUi,
    quantity: Int,
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = itemSectionCardShape,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DetailsCardHeader(
                title = recycler.title,
                leadingImageUrl = recycler.image
            )

            if (recycler.guaranteedOutput.isNotEmpty()) {
                RecyclerOutputRow(
                    modifier = Modifier
                        .padding(vertical = spacing.medium)
                        .fillMaxWidth(),
                    outputs = recycler.guaranteedOutput,
                    quantity = quantity,
                    label = stringResource(SharedRes.strings.guaranteed_output)
                )
            }

            if (recycler.extraChanceOutput.isNotEmpty()) {
                RecyclerOutputRow(
                    modifier = Modifier
                        .padding(vertical = spacing.medium)
                        .fillMaxWidth(),
                    outputs = recycler.extraChanceOutput,
                    label = stringResource(SharedRes.strings.extra_chance_output),
                    extraChance = true
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RecyclerOutputRow(
    modifier: Modifier = Modifier,
    outputs: ImmutableList<RecyclerOutput>,
    label: String,
    quantity: Int = 1,
    extraChance: Boolean = false
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.small)) {
        DetailsRowLabel(label)

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                spacing.medium,
                Alignment.CenterHorizontally
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            outputs.forEach { output ->
                output.image?.let { image ->
                    val outputString = if (extraChance) {
                        stringResource(
                            SharedRes.strings.percentage_format,
                            output.amount?.times(100)?.roundToInt() ?: 0
                        )
                    } else {
                        stringResource(
                            SharedRes.strings.multiplier_format,
                            // roundToInt, not toInt: amounts are Doubles and can be
                            // fractional, where truncation makes the total jump
                            // non-linearly (0.5 -> 0, 1, 1, 2 across quantities).
                            (output.amount ?: 0.0).times(quantity).roundToInt()
                        )
                    }

                    ItemTooltipImage(
                        imageUrl = image,
                        text = outputString,
                        tooltipText = output.name
                    )
                }
            }
        }
    }
}

/**
 * Where a resource is gathered from: animals, nodes, quarries.
 *
 * The same one-card table [ItemDetailsPageUi.Looting] gets, because it answers
 * the same question with the same shape - icon, name, how many. Randomised
 * yields are marked with a leading `~` and explained by the banner rather than
 * by a per-row badge, which is the convention the monument spawn tables already
 * set for the identical situation.
 */
@Composable
private fun ObtainingContent(sources: ImmutableList<ObtainingModel>) {
    val hasRandomized = remember(sources) { sources.any { it.randomized == true } }
    // The notice is the table's first row, so it counts towards the positions.
    val noticeRows = if (hasRandomized) 1 else 0
    val rowCount = sources.size + noticeRows
    ItemTable {
        if (hasRandomized) {
            item(key = "obtaining-randomized-notice", contentType = "notice") {
                ItemTableRow(position = tableRowPosition(0, rowCount)) {
                    SectionNotice(
                        text = stringResource(SharedRes.strings.obtaining_randomized_notice)
                    )
                }
            }
        }
        itemsIndexed(
            sources,
            key = { index, source ->
                "obtaining-${source.name.orEmpty()}-${source.image.orEmpty()}-" +
                    "${source.amount?.min}-${source.amount?.max}-$index"
            },
            contentType = { _, _ -> "obtaining" }
        ) { index, source ->
            ItemTableRow(position = tableRowPosition(index + noticeRows, rowCount)) {
                ItemSectionRow(
                    name = source.name.orEmpty(),
                    image = source.image,
                    supportingContent = source.amount
                        ?.rangeText()
                        ?.let { amount ->
                            {
                                ItemLabelValue(
                                    label = stringResource(SharedRes.strings.amount),
                                    // The tilde is the whole marker; see the
                                    // banner above the table. Spaced off the
                                    // figure the way the monument spawn amounts
                                    // write it ("~ x6"), so the two tables agree.
                                    value = if (source.randomized == true) "~ $amount" else amount,
                                )
                            }
                        },
                )
            }
        }
    }
}

/**
 * What a metal detector turns up, one card per location.
 *
 * Grouped rather than flattened because the location is the fact a player is
 * choosing on - the same reason the monument spawns page keeps its five buckets
 * apart - and the location names arrive as raw upstream identifiers, which is
 * why the header text is resolved in the view model rather than here.
 */
@Composable
private fun DetectingContent(locations: ImmutableList<DetectingGroupUi>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        locations.forEach { location ->
            item(key = location.id, contentType = "detecting") {
                ElevatedCard(
                    elevation = appElevatedCardElevation(),
                    colors = appElevatedCardColors(),
                    shape = itemSectionCardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = spacing.xmedium),
                ) {
                    Column {
                        DetailsCardHeader(title = location.title)
                        location.items.forEachIndexed { index, entry ->
                            key(entry.name, entry.image, index) {
                                DetectingRow(entry = entry)
                            }
                            if (index < location.items.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetectingRow(entry: DetectingItem) {
    ItemSectionRow(
        name = entry.name.orEmpty(),
        image = entry.image,
        supportingContent = entry.amount?.rangeText()?.let { amount ->
            {
                ItemLabelValue(
                    label = stringResource(SharedRes.strings.amount),
                    value = amount,
                )
            }
        },
    )
}

/**
 * The detectors that turn this item up, and where.
 *
 * One flat table rather than the card-per-location shape [DetectingContent]
 * uses, because the payload is already flat here: a row is a (detector,
 * location) pair, not a location holding items.
 *
 * The location takes the headline and the detector sits above it as an
 * overline, which is the opposite of every other section on this screen. Rust
 * ships one metal detector, so the detector name is identical on every row and
 * the location is the only thing a reader is actually choosing between -
 * leading with the name would give six rows that look the same.
 */
@Composable
private fun DetectedFromContent(rows: ImmutableList<DetectedFromRowUi>) {
    ItemTable {
        itemsIndexed(
            rows,
            key = { _, row -> row.id },
            contentType = { _, _ -> "detected_from" }
        ) { index, row ->
            ItemTableRow(position = tableRowPosition(index, rows.size)) {
                ItemSectionRow(
                    name = row.location,
                    image = row.image,
                    overlineContent = row.name
                        .takeIf { it.isNotBlank() }
                        ?.let { detector ->
                            {
                                Text(
                                    text = detector,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        },
                    supportingContent = {
                        // Same pairing and spacing the looting rows use: chance
                        // and amount are two facts, so they sit a pair apart.
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(
                                ItemLabelValueDefaults.PairGap
                            )
                        ) {
                            row.chance?.let { chance ->
                                ItemLabelValue(
                                    label = stringResource(SharedRes.strings.chance),
                                    value = chance.chancePercentText(),
                                )
                            }
                            row.amount?.rangeText()?.let { amount ->
                                ItemLabelValue(
                                    label = stringResource(SharedRes.strings.amount),
                                    value = amount,
                                )
                            }
                        }
                    },
                )
            }
        }
    }
}

/**
 * The recipes this item is an ingredient of.
 *
 * Two figures per row and they are easy to read backwards, so they are labelled
 * rather than left as bare numbers: "Amount" is how many of the item in hand a
 * recipe swallows, "Output" is how many it hands back.
 *
 * Capped until asked, because this list is reciprocal: a base resource is an
 * ingredient of nearly everything, and Metal Fragments alone comes back with
 * 318 recipes. The `LazyColumn` behind [ItemTable] means the rest costs
 * nothing to hold, so the cap is for the reader, not the frame budget - a flat
 * 318-row scroll with no order a player can search is worse than a first
 * screenful they can choose to open.
 */
@Composable
private fun UsedInCraftingContent(recipes: ImmutableList<UsedInCraftingModel>) {
    var showAll by rememberSaveable(recipes.size) { mutableStateOf(false) }
    val visible = remember(recipes, showAll) {
        if (showAll) recipes else recipes.take(UsedInCraftingPreviewCount)
    }
    val hiddenCount = recipes.size - visible.size
    // The reveal button is the table's last row while there is more to show,
    // so it counts towards the positions and the final recipe keeps a square
    // bottom edge above it.
    val rowCount = visible.size + if (hiddenCount > 0) 1 else 0
    ItemTable {
        itemsIndexed(
            visible,
            key = { index, recipe ->
                "used-in-crafting-${recipe.name.orEmpty()}-${recipe.image.orEmpty()}-" +
                    "${recipe.amount}-${recipe.outputAmount}-$index"
            },
            contentType = { _, _ -> "used_in_crafting" }
        ) { index, recipe ->
            ItemTableRow(position = tableRowPosition(index, rowCount)) {
                ItemSectionRow(
                    name = recipe.name.orEmpty(),
                    image = recipe.image,
                    supportingContent = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(
                                ItemLabelValueDefaults.PairGap
                            )
                        ) {
                            recipe.amount?.let { amount ->
                                ItemLabelValue(
                                    label = stringResource(SharedRes.strings.amount),
                                    value = stringResource(
                                        SharedRes.strings.multiplier_format,
                                        amount
                                    ),
                                )
                            }
                            recipe.outputAmount?.let { output ->
                                ItemLabelValue(
                                    label = stringResource(SharedRes.strings.output),
                                    value = stringResource(
                                        SharedRes.strings.multiplier_format,
                                        output
                                    ),
                                )
                            }
                        }
                    },
                )
            }
        }
        if (hiddenCount > 0) {
            item(key = "used-in-crafting-show-all", contentType = "show_all") {
                ItemTableRow(position = tableRowPosition(visible.size, rowCount)) {
                    AppTextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showAll = true },
                    ) {
                        Text(
                            text = stringResource(
                                SharedRes.strings.show_all_recipes,
                                recipes.size
                            ),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

/** How many recipes the Used In Crafting table shows before asking. */
private const val UsedInCraftingPreviewCount = 25

/**
 * Container capacity and access rules.
 *
 * At most seven facts, so it is the plain [AppMetricGrid] in a scrolling column
 * rather than the lazy grid the attributes page needs - the same call
 * [MonumentAttributesPage] makes for the same reason. No panel around it: the
 * Attributes page and the IO rates both lay their tiles straight on the page,
 * and this was the one grid of the three wrapped in a slab, which made the same
 * tiles read as a different component one tab over.
 */
@Composable
private fun StorageContent(details: ImmutableList<DetailUi>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(appDetailsContentPadding()),
    ) {
        AppMetricGrid(
            details = details,
            modifier = Modifier.padding(horizontal = spacing.xmedium),
            equalRowHeights = true,
        )
    }
}

/**
 * Power and fluid in and out.
 *
 * Three unlike blocks, so unlike every other new section this one cannot be a
 * single table: the rates are figures and go in the metric grid, the types are
 * an open-ended set and go in chips, and the ports are a list. Each block is
 * dropped entirely when its data is absent, which is the common case - most
 * items with an `io` block report only one of the three.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun IoContent(data: ItemDetailsPageUi.Io) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(appDetailsContentPadding()),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        if (data.rates.isNotEmpty()) {
            AppMetricGrid(
                details = data.rates,
                modifier = Modifier.padding(horizontal = spacing.xmedium),
                equalRowHeights = true,
            )
        }
        if (data.types.isNotEmpty()) {
            ElevatedCard(
                elevation = appElevatedCardElevation(),
                colors = appElevatedCardColors(),
                shape = itemSectionCardShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.xmedium),
            ) {
                Column {
                    DetailsCardHeader(title = stringResource(SharedRes.strings.io_types))
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.xmedium),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xxmedium),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxmedium),
                    ) {
                        // Rendered as they arrive: the set is open-ended
                        // upstream, so an unrecognised type still gets a chip.
                        // No `key` - the row is static and the payload does not
                        // promise the types are distinct.
                        data.types.forEach { type -> AppPill(text = type) }
                    }
                }
            }
        }
        if (data.connections.isNotEmpty()) {
            ElevatedCard(
                elevation = appElevatedCardElevation(),
                colors = appElevatedCardColors(),
                shape = itemSectionCardShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.xmedium),
            ) {
                Column {
                    DetailsCardHeader(title = stringResource(SharedRes.strings.connections))
                    data.connections.forEachIndexed { index, connection ->
                        key(connection.id) { IoConnectionRow(connection = connection) }
                        if (index < data.connections.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

/**
 * One IO port: its name, with direction and signal type as its caption.
 *
 * No leading icon - ports have none in the payload - so this is [AppListItem]
 * directly rather than [ItemSectionRow], which exists to fix the icon.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun IoConnectionRow(connection: IoConnectionUi) {
    AppListItem(
        modifier = Modifier.fillMaxWidth(),
        supportingContent = listOfNotNull(connection.directionLabel, connection.type)
            .takeIf { it.isNotEmpty() }
            ?.let { parts ->
                {
                    Text(
                        text = parts.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
    ) {
        Text(
            text = connection.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A caveat that applies to the whole table below it.
 *
 * The tinted `secondaryContainer` row the monument spawns page uses for the
 * identical "these numbers are approximate" warning, kept as the table's first
 * row here because the item tables live inside a single card and a banner
 * floating above that card would read as a stray element.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SectionNotice(text: String) {
    AppListItem(
        modifier = Modifier.fillMaxWidth(),
        leadingContent = {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        },
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RaidingContent(
    data: ItemDetailsPageUi.Raiding,
    onAction: (ItemDetailsAction) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
        // Controls at the top
        item(key = "raid-target-controls", contentType = "raid_target_controls") {
            RaidTargetControls(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.xmedium),
                iconUrl = data.iconUrl,
                maxHealth = data.maxHealth,
                hp = data.hp,
                targetQuantity = data.targetQuantity,
                showHpSlider = data.showHpSlider,
                onTargetQuantityChange = {
                    onAction(ItemDetailsAction.OnRaidTargetQuantityChange(it))
                },
                onHpChange = {
                    onAction(ItemDetailsAction.OnRaidHpChange(it))
                }
            )
        }

        // Most efficient section
        if (data.raidCalculator.isNotEmpty()) {
            item(key = "most-efficient-title", contentType = "section_title") {
                SectionTitle(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium),
                    title = stringResource(SharedRes.strings.most_efficient)
                )
            }

            itemsIndexed(
                data.raidCalculator,
                key = { _, entry -> entry.id },
                contentType = { _, _ -> "raid_calculator" }
            ) { _, item ->
                RaidCalculatorCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        // Fade only. These cards animate their OWN height when
                        // they expand, and a placement animation re-targets
                        // every card below on each frame of that height change,
                        // so collapsing one and scrolling made the whole list
                        // flicker. The fade is what the cost filter needs; the
                        // placement spring is what fought the expansion.
                        .animateItem(placementSpec = null)
                        .padding(horizontal = spacing.xmedium),
                    entry = item,
                    onExpandedChange = {
                        onAction(
                            ItemDetailsAction.OnRaidCalculatorExpandedChange(item.id, it)
                        )
                    }
                )
            }
        }

        // Filter chips
        if (data.hasRaidCosts) {
            item(key = "raid-cost-filters", contentType = "raid_cost_filters") {
                RaidCostFilterChips(
                    selected = data.selectedFilter,
                    onSelectedChange = {
                        onAction(ItemDetailsAction.OnRaidCostFilterChange(it))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium)
                )
            }
        }

        // Raid costs list
        itemsIndexed(
            data.raidCosts,
            key = { _, entry -> entry.id },
            contentType = { _, _ -> "raid_cost" }
        ) { _, item ->
            RaidCostCard(
                modifier = Modifier
                    .fillMaxWidth()
                    // Fade only — see RaidCalculatorCard above.
                    .animateItem(placementSpec = null)
                    .padding(horizontal = spacing.xmedium),
                icon = item.icon,
                title = item.title,
                subtitle = item.subtitle,
                subtitleResId = item.subtitleResource,
                amountText = item.amountText,
                timeToRaidText = item.timeToRaidText,
                raidCost = item.raidCost,
                rawMaterialCost = item.rawMaterialCost,
                expanded = item.expanded,
                onExpandedChange = {
                    onAction(ItemDetailsAction.OnRaidCostExpandedChange(item.id, it))
                }
            )
        }
    }
}

@OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class
)
@Composable
private fun RaidTargetControls(
    iconUrl: String?,
    maxHealth: Int,
    hp: Int,
    targetQuantity: Int,
    showHpSlider: Boolean,
    onTargetQuantityChange: (Int) -> Unit,
    onHpChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = itemSectionCardShape,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.xmedium),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.small)
        ) {
            iconUrl?.let { ItemTooltipImage(imageUrl = it, size = 96) }
            Text(
                text = stringResource(SharedRes.strings.target_amount),
                style = MaterialTheme.typography.titleMediumEmphasized
            )
            QuantityStepper(
                quantity = targetQuantity,
                onQuantityChange = onTargetQuantityChange
            )
            AppExpandableContent(expanded = showHpSlider) {
                RaidHpSlider(
                    hp = hp,
                    maxHealth = maxHealth,
                    onHpChange = onHpChange,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
private fun RaidHpSlider(
    hp: Int,
    maxHealth: Int,
    onHpChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sliderMax = maxHealth.coerceAtLeast(1)
    val coercedHp = hp.coerceIn(0, maxHealth)
    val currentOnHpChange by rememberUpdatedState(onHpChange)
    val localHpState = remember(sliderMax) { mutableIntStateOf(coercedHp) }
    val sliderState = rememberSliderState(
        value = coercedHp.toFloat(),
        steps = 0,
        trackRange = 0f..sliderMax.toFloat(),
    )

    // Releasing the thumb used to emit twice for the same value - once from
    // onValueChangeFinished and once more when the debounced flow below caught
    // up - and every emission recalculates the whole raid cost list. Both paths
    // go through this now, which drops the repeat, and it also swallows the echo
    // of a value the model just handed back.
    val reportedHp = remember(sliderMax) { mutableIntStateOf(coercedHp) }
    val emitHp = remember(sliderMax) {
        { value: Int ->
            if (reportedHp.intValue != value) {
                reportedHp.intValue = value
                currentOnHpChange(value)
            }
        }
    }

    // Remembered rather than rebuilt in the composable body, so the Slider below
    // is not handed a freshly capturing lambda on every recomposition.
    val onValueChange = remember(sliderState) {
        { value: Float -> sliderState.value = value }
    }
    val onValueChangeFinished = remember(sliderState, maxHealth) {
        {
            val value = sliderState.value.roundToInt().coerceIn(0, maxHealth)
            localHpState.intValue = value
            emitHp(value)
        }
    }

    LaunchedEffect(coercedHp, sliderMax) {
        val target = coercedHp.toFloat()
        if (sliderState.value != target) {
            sliderState.value = target
        }
        if (localHpState.intValue != coercedHp) {
            localHpState.intValue = coercedHp
        }
        reportedHp.intValue = coercedHp
    }

    LaunchedEffect(sliderState, maxHealth) {
        snapshotFlow { sliderState.value.roundToInt().coerceIn(0, maxHealth) }
            .distinctUntilChanged()
            .onEach { localHpState.intValue = it }
            .debounce(RAID_HP_SLIDER_DEBOUNCE_MS)
            .collect { emitHp(it) }
    }

    val localHp = localHpState.intValue
    val sliderName = stringResource(SharedRes.strings.raid_hp_slider_label)
    val sliderValue = stringResource(
        SharedRes.strings.raid_hp_slider_value,
        localHp,
        maxHealth
    )
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall)
    ) {
        RaidHpSliderLabel(
            text = "$localHp / $maxHealth " + stringResource(SharedRes.strings.hp),
            fraction = { sliderState.value / sliderMax },
        )
        Slider(
            state = sliderState,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            // The "x / y HP" label is a sibling node, so without these the
            // control itself announces only a bare percentage.
            modifier = Modifier.semantics {
                contentDescription = sliderName
                stateDescription = sliderValue
            }
        )
    }
}

/**
 * The slider's own value label: the number rides above the thumb.
 *
 * It used to be a fixed line of `bodyMedium` centred under the track, which
 * meant that while dragging, the value you were setting and the handle you were
 * setting it with were at opposite ends of the control and never lined up. This
 * is what Material's slider label does, hand-rolled because the Slider in this
 * Compose Multiplatform build has no label slot yet.
 *
 * [fraction] is read inside `offset`'s lambda, so the label follows the thumb by
 * re-laying-out one node per frame instead of recomposing on every pixel of the
 * drag - the same reason the drag itself is debounced before it reaches the
 * model. Travel is measured between the label's own edges rather than the
 * thumb's centre so the number can never be pushed off either end of the track.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RaidHpSliderLabel(
    text: String,
    fraction: () -> Float,
    modifier: Modifier = Modifier,
) {
    var trackWidth by remember { mutableIntStateOf(0) }
    var labelWidth by remember { mutableIntStateOf(0) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { trackWidth = it.width },
    ) {
        AppFigure(
            // The slider already carries this value in its stateDescription;
            // left readable, the label would be announced a second time as an
            // unrelated node.
            modifier = Modifier
                .clearAndSetSemantics {}
                .onSizeChanged { labelWidth = it.width }
                .offset {
                    val travel = (trackWidth - labelWidth).coerceAtLeast(0)
                    IntOffset(
                        x = (travel * fraction().coerceIn(0f, 1f)).roundToInt(),
                        y = 0,
                    )
                },
            text = text,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier.semantics { heading() },
        text = title,
        style = MaterialTheme.typography.titleLargeEmphasized
    )
}

/**
 * Raid-cost filters, still chips but speaking the app's segmented-group dialect.
 *
 * The rest of the app expresses a one-of-N choice as a connected [AppSegment]
 * row, and these chips were the odd row out: loose 6 dp gaps and Material's own
 * chip radius. They stay chips because the four labels translate to very
 * different lengths - German "Sprengstoff" next to "Alle" - and a connected row
 * of equal-weight segments would either truncate them or refuse to wrap. What
 * they borrow instead is the group's spacing ([SegmentGap]) and its outer corner
 * radius, so a wrapped block of chips still reads as one control.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RaidCostFilterChips(
    selected: RaidCostFilterUi,
    onSelectedChange: (RaidCostFilterUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The same connected group the server and item lists use for their own
    // single-choice filters. Loose chips read as independent toggles, which is
    // wrong for four mutually exclusive options, and they were the only
    // single-choice filter in the app not speaking the segmented language.
    val filters = RaidCostFilterUi.entries
    Row(
        modifier = modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(SegmentGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        filters.forEachIndexed { index, filter ->
            key(filter) {
                AppSegment(
                    checked = selected == filter,
                    onClick = { onSelectedChange(filter) },
                    position = segmentPosition(index, filters.size),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(filter.title),
                        // Four labels across a phone; the longest translations
                        // would otherwise wrap the group onto two lines.
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RaidCalculatorCard(
    entry: RaidCalculatorEntryUi,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    RaidExpandableCard(
        modifier = modifier,
        expanded = entry.expanded,
        onExpandedChange = onExpandedChange,
        icon = entry.icon,
        title = entry.title,
        subtitle = entry.timeToRaidText?.let {
            stringResource(SharedRes.strings.time_to_raid, it)
        },
        trailing = entry.amountText
    ) {
        entry.amount.takeIf { it.isNotEmpty() }?.let { amount ->
            RaidResourceRow(
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(SharedRes.strings.amount),
                resources = amount
            )
        }
        entry.rawMaterialCost.takeIf { it.isNotEmpty() }?.let { cost ->
            RaidResourceRow(
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(SharedRes.strings.raw_material_cost),
                resources = cost
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RaidCostCard(
    icon: String?,
    title: String,
    subtitle: String?,
    subtitleResId: StringResource?,
    amountText: String?,
    timeToRaidText: String?,
    raidCost: ImmutableList<RaidResourceUi>,
    rawMaterialCost: ImmutableList<RaidResourceUi>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resolvedSubtitle = subtitle ?: subtitleResId?.let { stringResource(it) }

    RaidExpandableCard(
        modifier = modifier,
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        icon = icon,
        title = title,
        subtitle = resolvedSubtitle,
        trailing = amountText
    ) {
        amountText?.let {
            RaidInfoRow(
                label = stringResource(SharedRes.strings.amount),
                value = it
            )
        }
        timeToRaidText?.let {
            RaidInfoRow(
                label = stringResource(SharedRes.strings.time_to_raid_label),
                value = it
            )
        }
        raidCost.takeIf { it.isNotEmpty() }?.let { cost ->
            RaidResourceRow(
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(SharedRes.strings.raid_cost),
                resources = cost
            )
        }
        rawMaterialCost.takeIf { it.isNotEmpty() }?.let { cost ->
            RaidResourceRow(
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(SharedRes.strings.raw_material_cost),
                resources = cost
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RaidExpandableCard(
    icon: String?,
    title: String,
    subtitle: String?,
    trailing: String?,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = itemSectionCardShape,
        modifier = modifier
    ) {
        val expandedState = stringResource(SharedRes.strings.expanded)
        val collapsedState = stringResource(SharedRes.strings.collapsed)
        val expandLabel = stringResource(SharedRes.strings.expand)
        val collapseLabel = stringResource(SharedRes.strings.collapse)
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // background before clickable: with the old order the
                    // indication node drew underneath the opaque fill and the
                    // header showed no press feedback at all. No shape either -
                    // the card clips this row to its own corners, so a shape
                    // here would just be a second, tighter radius fighting it.
                    .background(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable(
                        onClickLabel = if (expanded) collapseLabel else expandLabel,
                        role = Role.Button,
                    ) { onExpandedChange(!expanded) }
                    // State belongs in stateDescription, not in the chevron's
                    // contentDescription: merged into the row's name it read as
                    // "Rocket, x4, collapsed" and announced nothing on a flip.
                    .semantics {
                        stateDescription = if (expanded) expandedState else collapsedState
                    }
                    .padding(spacing.xmedium),
                horizontalArrangement = Arrangement.spacedBy(spacing.small),
                verticalAlignment = Alignment.CenterVertically
            ) {
                icon?.let {
                    ItemTooltipImage(
                        imageUrl = it,
                        tooltipText = title,
                        size = 44
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    subtitle?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                trailing?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                AppExpandCollapseChevron(
                    expanded = expanded,
                    // Decorative: the row above carries the role, the state and
                    // the click label.
                    contentDescription = null,
                )
            }
            AppExpandableContent(expanded = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.xmedium),
                    verticalArrangement = Arrangement.spacedBy(spacing.medium)
                ) {
                    content()
                }
            }
        }
    }
}

/**
 * One "Amount / x4" line inside an expanded raid card.
 *
 * Label and value used to be told apart by a single font-weight step, on two
 * proportional-figure styles, so a stack of these rows produced numbers that
 * neither aligned with each other nor stood out from their labels. Delegating
 * to [ItemLabelValueRow] puts the value on tabular digits at a heavier scale, so
 * the numbers form a straight column down the right of the card.
 */
@Composable
private fun RaidInfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    ItemLabelValueRow(
        modifier = modifier,
        label = label.trim().removeSuffix(":"),
        value = value,
    )
}

@Composable
private fun RaidResourceRow(
    modifier: Modifier = Modifier,
    label: String,
    resources: ImmutableList<RaidResourceUi>,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.small)) {
        DetailsRowLabel(label)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                spacing.medium,
                Alignment.CenterHorizontally
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            resources.forEach { res ->
                res.icon?.let { image ->
                    ItemTooltipImage(
                        imageUrl = image,
                        text = res.amountText,
                        tooltipText = res.tooltipText
                    )
                }
            }
        }
    }
}

/**
 * Caption over a row of resource icons, e.g. "Raw material cost".
 *
 * Kept at the same weight and colour as the label half of [RaidInfoRow]: inside
 * one expanded card these two kinds of row sit directly above one another, and
 * at `titleMediumEmphasized` this caption outshouted both the card's own header
 * and the numbers it was introducing.
 */
@Composable
private fun DetailsRowLabel(label: String, modifier: Modifier = Modifier) {
    Text(
        modifier = modifier.fillMaxWidth(),
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun ItemDetailsScreenPreview() {
    RustHubTheme {
        val state = remember {
            mutableStateOf(
                ItemDetailsState(
                    isLoading = false,
                    item = RustItem(name = "Assault Rifle"),
                    header = ItemHeaderUi(
                        name = "Assault Rifle",
                        description = "High damage automatic rifle.",
                        categories = persistentListOf("Weapon"),
                        stackSize = 1,
                        shortName = "rifle.ak"
                    ),
                    pages = persistentListOf(
                        ItemDetailsPageUi.Looting(
                            looting = persistentListOf(
                                LootingModel(
                                    from = "Elite Tier Crate",
                                    image = "",
                                    chance = 0.04,
                                    amount = LootAmount(1, 1)
                                ),
                                LootingModel(
                                    from = "Locked Crate",
                                    image = "",
                                    chance = 0.02,
                                    amount = LootAmount(1, 1)
                                )
                            )
                        ),
                        ItemDetailsPageUi.Attributes(
                            details = persistentListOf(
                                DetailUi("Damage", "50"),
                                DetailUi("Rate of fire", "450 RPM")
                            )
                        )
                    )
                )
            )
        }
        ItemDetailsScreen(
            state = state,
            onNavigateUp = {},
            onAction = {}
        )
    }
}

@Composable
private fun CraftingContentPreview() {
    RustHubTheme {
        CraftingContent(
            crafting = CraftingModel(
                craftingRecipe = CraftingRecipe(
                    ingredients = listOf(
                        CraftingIngredient(image = "", name = "Metal Fragments", amount = 125),
                        CraftingIngredient(image = "", name = "Wood", amount = 100)
                    ),
                    outputAmount = 1,
                    outputImage = "",
                    outputName = "Sheet Metal Door"
                ),
                researchTableCost = ResearchTableCost(
                    itemImage = "",
                    itemName = "Sheet Metal Door",
                    itemAmount = 1,
                    scrapImage = "",
                    scrapName = "Scrap",
                    scrapAmount = 75,
                    outputImage = "",
                    outputName = "Sheet Metal Door Blueprint"
                ),
                techTreeCost = TechTreeCost(
                    workbenchImage = "",
                    workbenchName = "Workbench Level 1",
                    scrapImage = "",
                    scrapName = "Scrap",
                    scrapAmount = 80
                )
            )
        )
    }
}

@Composable
private fun TableRecipeContentPreview() {
    RustHubTheme {
        TableRecipeContent(
            tableRecipe = TableRecipeModel(
                tableImage = "",
                tableName = "Mixing Table",
                ingredients = listOf(
                    TableRecipeIngredient(image = "", name = "Gun Powder", amount = 30),
                    TableRecipeIngredient(image = "", name = "Metal Pipe", amount = 2)
                ),
                outputImage = "",
                outputName = "Rocket",
                outputAmount = 1,
                totalCost = listOf(
                    TableRecipeIngredient(image = "", name = "Sulfur", amount = 1400),
                    TableRecipeIngredient(image = "", name = "Charcoal", amount = 1950)
                )
            )
        )
    }
}

@Composable
private fun RecyclingContentPreview() {
    RustHubTheme {
        RecyclingContent(
            recyclers = persistentListOf(
                RecyclerUi(
                    id = "safezone_recycler",
                    title = "Safezone Recycler",
                    image = "",
                    guaranteedOutput = persistentListOf(
                        RecyclerOutput(image = "", name = "Metal Fragments", amount = 100.0),
                        RecyclerOutput(image = "", name = "High Quality Metal", amount = 2.0)
                    ),
                    extraChanceOutput = persistentListOf(
                        RecyclerOutput(image = "", name = "Scrap", amount = 0.5)
                    ),
                ),
                RecyclerUi(
                    id = "radtown_recycler",
                    title = "Radtown Recycler",
                    image = "",
                    guaranteedOutput = persistentListOf(
                        RecyclerOutput(image = "", name = "Metal Fragments", amount = 120.0),
                    ),
                    extraChanceOutput = persistentListOf(),
                ),
            ),
            quantity = 3,
            onAction = {}
        )
    }
}

@Composable
private fun AttributesContentPreview() {
    RustHubTheme {
        AttributesContent(
            details = persistentListOf(
                DetailUi("Damage", "50"),
                DetailUi("Rate of fire", "450 RPM"),
                DetailUi("Reload", "3.8s"),
                DetailUi("Draw", "1.0s")
            )
        )
    }
}

@Composable
private fun RaidingContentPreview() {
    RustHubTheme {
        RaidingContent(
            data = ItemDetailsPageUi.Raiding(
                iconUrl = "",
                maxHealth = 250,
                hp = 250,
                targetQuantity = 1,
                showHpSlider = true,
                selectedFilter = RaidCostFilterUi.ALL,
                hasRaidCosts = true,
                raidCalculator = persistentListOf(
                    RaidCalculatorEntryUi(
                        id = "c4",
                        icon = "",
                        title = "Timed Explosive Charge",
                        timeToRaidText = "10s",
                        amountText = "x2",
                        amount = persistentListOf(
                            RaidResourceUi(
                                icon = "",
                                name = "Timed Explosive Charge",
                                amountText = "x2",
                                tooltipText = "Timed Explosive Charge"
                            )
                        ),
                        rawMaterialCost = persistentListOf(
                            RaidResourceUi(
                                icon = "",
                                name = "Sulfur",
                                amountText = "x4400",
                                tooltipText = "Sulfur"
                            )
                        ),
                        expanded = true
                    )
                ),
                raidCosts = persistentListOf(
                    RaidCostEntryUi(
                        id = "rocket",
                        icon = "",
                        title = "Rocket",
                        subtitle = null,
                        subtitleResource = null,
                        amountText = "x4",
                        timeToRaidText = "18s",
                        raidCost = persistentListOf(
                            RaidResourceUi(
                                icon = "",
                                name = "Rocket",
                                amountText = "x4",
                                tooltipText = "Rocket"
                            )
                        ),
                        rawMaterialCost = persistentListOf(
                            RaidResourceUi(
                                icon = "",
                                name = "Sulfur",
                                amountText = "x5600",
                                tooltipText = "Sulfur"
                            )
                        ),
                        expanded = false
                    )
                )
            ),
            onAction = {}
        )
    }
}
