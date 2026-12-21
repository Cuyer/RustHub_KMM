package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.clear
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.electricity_category_circuits
import pl.cuyer.rusthub.electricity_category_consumers
import pl.cuyer.rusthub.electricity_category_industrial
import pl.cuyer.rusthub.electricity_category_logic
import pl.cuyer.rusthub.electricity_category_power
import pl.cuyer.rusthub.electricity_category_test
import pl.cuyer.rusthub.electricity_category_test_note
import pl.cuyer.rusthub.electricity_category_water
import pl.cuyer.rusthub.electricity_circuits_note
import pl.cuyer.rusthub.electricity_no_circuits_found
import pl.cuyer.rusthub.electricity_no_parts_found
import pl.cuyer.rusthub.electricity_palette_power_draw
import pl.cuyer.rusthub.electricity_search_circuits
import pl.cuyer.rusthub.electricity_search_parts
import pl.cuyer.rusthub.presentation.features.electricity.circuits.ElectricityCircuits
import pl.cuyer.rusthub.presentation.features.electricity.circuits.circuitCards
import pl.cuyer.rusthub.presentation.features.electricity.editor.PaletteCategory
import pl.cuyer.rusthub.presentation.features.electricity.editor.PaletteEntry
import pl.cuyer.rusthub.presentation.features.electricity.editor.search
import pl.cuyer.rusthub.presentation.features.electricity.circuits.search
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import pl.cuyer.rusthub.ui.designsystem.SegmentGap
import pl.cuyer.rusthub.ui.designsystem.segmentPosition
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.electricity_industrial_lists_missing
import pl.cuyer.rusthub.retry_action
import androidx.compose.material3.TextButton

/**
 * A palette tile being dragged onto the board, in root pixels. The screen draws the ghost
 * and decides at the drop whether it landed on the board.
 */
@Stable
internal class PaletteDrag {
    var entry: PaletteEntry? by mutableStateOf(null)
    var position: Offset by mutableStateOf(Offset.Zero)
}

/**
 * The palette (water.html): search, the categories, a grid of tiles. A tap places the part in
 * the middle of the view; a long press lifts it, the sheet hides, and the drop puts it on the
 * board. While a search is typed, it spans every category. In the side panel ([fillHeight])
 * the search and categories scroll away with the grid, because a phone on its side leaves the
 * panel too little height to keep them fixed. The Circuits tab (doc §10.12) lists ready-made
 * circuits instead, and its search matches their names; a tap on one opens its preview in
 * place of the palette, and Insert hands its id to [onInsertCircuit].
 */
@Composable
internal fun PaletteSheet(
    palette: ImmutableList<PaletteEntry>,
    catalog: ImmutableMap<String, ElectricityComponent>,
    rules: ElectricityRules,
    drag: PaletteDrag,
    onPlace: (PaletteEntry) -> Unit,
    onLift: () -> Unit,
    onDrop: () -> Unit,
    onInsertCircuit: (String) -> Unit,
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false,
    /** No storage lists yet: the Industrial tab says so and offers to try again. */
    listsMissing: Boolean = false,
    onRetryLists: () -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(PaletteCategory.POWER) }
    var previewId by rememberSaveable { mutableStateOf<String?>(null) }
    val circuitsTab = category == PaletteCategory.CIRCUITS
    val strings = koinInject<StringProvider>()
    val cards = remember(catalog, strings) {
        circuitCards(ElectricityCircuits.all, catalog) { strings.get(it) }
    }
    val shownCards = remember(cards, query) { cards.search(query) }
    val entries = remember(palette, query, category) {
        if (query.isBlank()) palette.filter { it.category == category } else palette.search(query)
    }
    val preview = previewId?.takeIf { circuitsTab }?.let(ElectricityCircuits::byId)
    if (preview != null) {
        Column(modifier = modifier.fillMaxWidth()) {
            CircuitPreview(
                circuit = preview,
                catalog = catalog,
                rules = rules,
                palette = palette,
                onBack = { previewId = null },
                onInsert = { onInsertCircuit(preview.id) },
                listModifier = if (fillHeight) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = PreviewMaxHeight)
                },
            )
        }
        return
    }
    val header: @Composable (inset: Dp) -> Unit = { inset ->
        PaletteHeader(
            query = query,
            onQuery = { query = it },
            category = category,
            onCategory = { category = it },
            nothingFound = query.isNotBlank() &&
                if (circuitsTab) shownCards.isEmpty() else entries.isEmpty(),
            inset = inset,
            listsMissing = listsMissing,
            onRetryLists = onRetryLists,
        )
    }
    Column(modifier = modifier.fillMaxWidth()) {
        // In the side panel a list takes the panel's height; in the sheet it is capped.
        val listModifier = if (fillHeight) {
            Modifier
                .fillMaxWidth()
                .weight(1f)
        } else {
            Modifier
                .fillMaxWidth()
                .heightIn(max = GridMaxHeight)
        }
        if (!fillHeight) header(spacing.medium)
        if (circuitsTab) {
            LazyColumn(
                modifier = listModifier,
                contentPadding = PaddingValues(
                    horizontal = spacing.medium,
                    vertical = spacing.xmedium,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.small),
            ) {
                if (fillHeight) item(key = HEADER_KEY) { header(0.dp) }
                items(shownCards, key = { it.id }) { card ->
                    CircuitCardItem(
                        card = card,
                        onOpen = { previewId = card.id },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            return@Column
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = TileMinWidth),
            modifier = listModifier,
            contentPadding = PaddingValues(
                horizontal = spacing.medium,
                vertical = spacing.xmedium,
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
            horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
        ) {
            if (fillHeight) {
                // The grid's own padding already insets the header.
                item(key = HEADER_KEY, span = { GridItemSpan(maxLineSpan) }) { header(0.dp) }
            }
            items(entries, key = { it.shortName }) { entry ->
                PaletteTile(
                    entry = entry,
                    drag = drag,
                    onPlace = { onPlace(entry) },
                    onLift = onLift,
                    onDrop = onDrop,
                    // Searching and switching tabs fade tiles in and out and slide the rest.
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

/**
 * The search field, the category tabs (hidden while searching), the Test tab's line and an
 * empty search's line. The tabs take their natural width and scroll sideways when they do not
 * fit: five equal segments do not fit a phone in every language. The row keeps its scroll while
 * a search hides it and brings the selected tab into view, so a selected Test tab past the
 * screen's edge never leaves its note showing without its tab.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PaletteHeader(
    query: String,
    onQuery: (String) -> Unit,
    category: PaletteCategory,
    onCategory: (PaletteCategory) -> Unit,
    nothingFound: Boolean,
    inset: Dp,
    listsMissing: Boolean,
    onRetryLists: () -> Unit,
) {
    val searching = query.isNotBlank()
    // Outside the AnimatedVisibility, so a search that hides the row does not reset it.
    val tabScroll = rememberScrollState()
    val tabRequesters = remember { PaletteCategory.entries.map { BringIntoViewRequester() } }
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            placeholder = {
                Text(
                    text = stringResource(
                        if (category == PaletteCategory.CIRCUITS) {
                            SharedRes.strings.electricity_search_circuits
                        } else {
                            SharedRes.strings.electricity_search_parts
                        },
                    ),
                )
            },
            leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searching) {
                    IconButton(onClick = { onQuery("") }) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = stringResource(SharedRes.strings.clear),
                        )
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = inset)
                .testTag(TestTags.ELECTRICITY_PALETTE_SEARCH),
        )
        AnimatedVisibility(visible = !searching) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(tabScroll)
                    .padding(horizontal = inset)
                    .padding(top = spacing.xmedium),
                horizontalArrangement = Arrangement.spacedBy(SegmentGap),
            ) {
                // On a tap and each time the row comes back.
                LaunchedEffect(category) { tabRequesters[category.ordinal].bringIntoView() }
                PaletteCategory.entries.forEachIndexed { index, each ->
                    AppSegment(
                        checked = each == category,
                        onClick = { onCategory(each) },
                        position = segmentPosition(index, PaletteCategory.entries.size),
                        modifier = Modifier.bringIntoViewRequester(tabRequesters[index]),
                    ) {
                        Text(
                            text = stringResource(each.label()),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        AnimatedVisibility(visible = !searching && category == PaletteCategory.CIRCUITS) {
            Text(
                text = stringResource(SharedRes.strings.electricity_circuits_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = inset)
                    .padding(top = spacing.small),
            )
        }
        AnimatedVisibility(
            visible = !searching && listsMissing && category == PaletteCategory.INDUSTRIAL,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = inset)
                    .padding(top = spacing.small),
            ) {
                Text(
                    text = stringResource(SharedRes.strings.electricity_industrial_lists_missing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onRetryLists) {
                    Text(text = stringResource(SharedRes.strings.retry_action))
                }
            }
        }
        AnimatedVisibility(visible = !searching && category == PaletteCategory.TEST) {
            Text(
                text = stringResource(SharedRes.strings.electricity_category_test_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = inset)
                    .padding(top = spacing.small),
            )
        }
        AnimatedVisibility(visible = nothingFound) {
            Text(
                text = stringResource(
                    if (category == PaletteCategory.CIRCUITS) {
                        SharedRes.strings.electricity_no_circuits_found
                    } else {
                        SharedRes.strings.electricity_no_parts_found
                    },
                    query.trim(),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = inset, vertical = spacing.medium),
            )
        }
    }
}

/** Notes, outside composition, what a tile's gesture needs between its events. */
private class TileGesture {
    var coordinates: LayoutCoordinates? = null

    /** The tap that ends a long press is no tap: the press lifted the tile instead. */
    var lifted = false
}

@Composable
private fun PaletteTile(
    entry: PaletteEntry,
    drag: PaletteDrag,
    onPlace: () -> Unit,
    onLift: () -> Unit,
    onDrop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gesture = remember { TileGesture() }
    Column(
        modifier = modifier
            .onGloballyPositioned { gesture.coordinates = it }
            .pointerInput(entry.shortName) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    gesture.lifted = false
                    val held = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                    val origin = gesture.coordinates ?: return@awaitEachGesture
                    gesture.lifted = true
                    drag.entry = entry
                    drag.position = origin.localToRoot(held.position)
                    try {
                        onLift()
                        // The tile keeps getting this finger while the sheet slides away.
                        val dropped = drag(held.id) { change ->
                            gesture.coordinates?.let {
                                drag.position = it.localToRoot(change.position)
                            }
                            change.consume()
                        }
                        if (dropped) onDrop()
                    } finally {
                        drag.entry = null
                    }
                }
            }
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button) {
                if (gesture.lifted) gesture.lifted = false else onPlace()
            }
            .padding(spacing.xsmall)
            .testTag(TestTags.ELECTRICITY_PALETTE_TILE),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        PaletteIcon(entry)
        Text(
            text = entry.name,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The icon in its tile, with a bolt and the power draw in rW for parts that need power. Screen
 * readers hear "uses 5 rW" with the tile's name.
 */
@Composable
internal fun PaletteIcon(entry: PaletteEntry, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(TileIconBox),
        contentAlignment = Alignment.Center,
    ) {
        // The frame is a layer of its own: Modifier.border draws over a Box's children, and
        // its line would cut through the power pill that sits on the corner.
        Box(
            Modifier
                .matchParentSize()
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHighest,
                    MaterialTheme.shapes.medium,
                )
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    MaterialTheme.shapes.medium,
                ),
        )
        AppAsyncImage(
            imageUrl = entry.iconUrl,
            contentDescription = null,
            modifier = Modifier.size(TileIcon),
        )
        val powerDraw = entry.powerDraw
        if (powerDraw != null) {
            val description = stringResource(
                SharedRes.strings.electricity_palette_power_draw,
                powerDraw,
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = BadgeOutset, y = -BadgeOutset)
                    .heightIn(min = BadgeHeight)
                    .background(
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.shapes.extraSmall,
                    )
                    .padding(horizontal = BadgePadding)
                    // Only "uses 5 rW": the bare number would be read out again.
                    .clearAndSetSemantics { contentDescription = description },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(BadgeIcon),
                )
                Text(
                    text = powerDraw.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun PaletteCategory.label(): StringResource = when (this) {
    PaletteCategory.CIRCUITS -> SharedRes.strings.electricity_category_circuits
    PaletteCategory.POWER -> SharedRes.strings.electricity_category_power
    PaletteCategory.LOGIC -> SharedRes.strings.electricity_category_logic
    PaletteCategory.CONSUMERS -> SharedRes.strings.electricity_category_consumers
    PaletteCategory.WATER -> SharedRes.strings.electricity_category_water
    PaletteCategory.INDUSTRIAL -> SharedRes.strings.electricity_category_industrial
    PaletteCategory.TEST -> SharedRes.strings.electricity_category_test
}

private const val HEADER_KEY = "palette_header"
private val TileMinWidth = 84.dp
private val GridMaxHeight = 320.dp

/** The preview holds a 280 dp drawing, its text, parts and button: it scrolls past this. */
private val PreviewMaxHeight = 520.dp
internal val TileIconBox = 56.dp
internal val TileIcon = 40.dp
private val BadgeHeight = 18.dp
private val BadgeIcon = 12.dp
private val BadgePadding = 3.dp
private val BadgeOutset = 4.dp
