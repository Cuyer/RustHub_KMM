package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanTotals
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.electricity_cant_open
import pl.cuyer.rusthub.electricity_plan_removed
import pl.cuyer.rusthub.electricity_port_status
import pl.cuyer.rusthub.electricity_port_trigger
import pl.cuyer.rusthub.electricity_unknown_element
import pl.cuyer.rusthub.electricity_update_app_body
import pl.cuyer.rusthub.electricity_update_app_title
import pl.cuyer.rusthub.electricity_wire_mode_end
import pl.cuyer.rusthub.electricity_wire_mode_start
import pl.cuyer.rusthub.navigate_up
import pl.cuyer.rusthub.presentation.features.electricity.editor.EditorSelection
import pl.cuyer.rusthub.presentation.features.electricity.editor.EditorStatus
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorState
import pl.cuyer.rusthub.presentation.features.electricity.editor.PaletteEntry
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef
import pl.cuyer.rusthub.presentation.features.electricity.editor.SimulationUiState
import pl.cuyer.rusthub.ui.feature.electricity.editor.simulation.SimulationCapsule
import pl.cuyer.rusthub.ui.feature.electricity.editor.simulation.SimulationClockDriver
import pl.cuyer.rusthub.ui.feature.electricity.editor.simulation.SimulationLogSheet
import pl.cuyer.rusthub.ui.feature.electricity.editor.simulation.SimulationPanel
import pl.cuyer.rusthub.ui.feature.electricity.editor.tour.EditorTourHost
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.isAutomatedRun
import pl.cuyer.rusthub.ui.util.rememberWindowSizeClass
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.presentation.features.electricity.editor.pipeConveyor
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import androidx.compose.material3.ModalBottomSheet
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog

/** The sheet over the board; an element or wire sheet follows the selection. UI only. */
enum class EditorSheet { NONE, PALETTE, ELEMENT, WIRE, PROBLEMS }

private enum class EditorDialog { NONE, RENAME, DELETE, START_TIME }

/**
 * What the sheet last showed, kept outside composition so it slides away intact. Stable by
 * identity: one instance per screen, and composition writes its fields just before it reads
 * them, so a change to them is never a reason to recompose.
 */
@Stable
private class RetainedSheet {
    var sheet = EditorSheet.NONE
    var selection: EditorSelection = EditorSelection.None
    var element: PlacedElement? = null
    var wire: Wire? = null
}

/** Waits for the sheet to settle, then gives the height of the board it leaves in view, in dp. */
@Stable
internal fun interface VisibleHeight {
    suspend fun await(): Float
}

/**
 * The element an element sheet shows for [id]: the plan's, else the one it showed [last], so a
 * deleted element's sheet still shows it while it slides away, rather than going blank.
 */
internal fun sheetElement(
    plan: ElectricityPlan,
    id: String?,
    last: PlacedElement?,
): PlacedElement? = plan.elements.firstOrNull { it.id == id } ?: last?.takeIf { it.id == id }

/** The wire a wire sheet shows for [id], kept the way [sheetElement] keeps an element. */
internal fun sheetWire(plan: ElectricityPlan, id: String?, last: Wire?): Wire? =
    plan.wires.firstOrNull { it.id == id } ?: last?.takeIf { it.id == id }

/**
 * The board editor. A ready plan shows the board with its bars and sheets; every other status
 * explains why the plan is not on screen.
 */
@Composable
fun ElectricityEditorScreen(
    state: State<ElectricityEditorState>,
    onAction: (ElectricityEditorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = state.value
    val plan = current.plan
    if (current.status == EditorStatus.READY && plan != null) {
        EditorReady(state = current, plan = plan, onAction = onAction, modifier = modifier)
    } else {
        EditorUnavailable(state = current, onAction = onAction, modifier = modifier)
    }
}

/**
 * The editor (spec §4): top bar, the board under a standard bottom sheet, then the message
 * line, the summary strip and the buttons. The sheet is standard, not modal, so the board
 * stays usable above it and a palette drag survives the sheet hiding.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorReady(
    state: ElectricityEditorState,
    plan: ElectricityPlan,
    onAction: (ElectricityEditorAction) -> Unit,
    modifier: Modifier,
) {
    val density = LocalDensity.current
    // From Medium width, at any height, the sheet's content sits beside the board instead.
    val wide = rememberWindowSizeClass().widthSizeClass >= WindowWidthSizeClass.Medium
    val transform = rememberSaveable(stateSaver = BoardTransformSaver) {
        mutableStateOf(BoardTransform())
    }
    val viewport = remember { mutableStateOf(Size.Zero) }
    val boardBounds = remember { mutableStateOf(Rect.Zero) }
    val screenOrigin = remember { mutableStateOf(Offset.Zero) }
    val paletteDrag = remember { PaletteDrag() }
    var uiSheet by rememberSaveable { mutableStateOf(EditorSheet.NONE) }
    var dialog by rememberSaveable { mutableStateOf(EditorDialog.NONE) }
    var logOpen by rememberSaveable { mutableStateOf(false) }
    // A container or conveyor tapped in simulation mode: its sheet, read-only, live.
    var inspected by rememberSaveable { mutableStateOf<String?>(null) }

    val selection = state.selection
    // Simulation mode offers no edits: no sheet, palette, wire mode or buttons.
    val simulating = state.simulation != null
    val shown = when {
        simulating -> EditorSheet.NONE
        selection is EditorSelection.Element -> EditorSheet.ELEMENT
        selection is EditorSelection.Wire -> EditorSheet.WIRE
        else -> uiSheet
    }
    LaunchedEffect(simulating) {
        if (simulating) uiSheet = EditorSheet.NONE else logOpen = false
    }
    val retained = remember { RetainedSheet() }
    if (shown != EditorSheet.NONE) retained.sheet = shown
    // A part whose label a hold menu asked for: its sheet opens the label field, then clears it.
    // Any other selection drops it, so it never opens the field later, unasked.
    var labelRequest by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(selection) {
        val request = labelRequest
        if (request != null && selection != EditorSelection.Element(request)) labelRequest = null
    }
    if (selection != EditorSelection.None) retained.selection = selection

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    val latestOnAction = rememberUpdatedState(onAction)
    val latestSelection = rememberUpdatedState(selection)
    val latestShown = rememberUpdatedState(shown)
    val latestWide = rememberUpdatedState(wide)
    val latestSimulating = rememberUpdatedState(simulating)
    val latestSimulation = rememberUpdatedState(state.simulation)
    val closeSheet: () -> Unit = {
        uiSheet = EditorSheet.NONE
        if (latestSelection.value != EditorSelection.None) {
            latestOnAction.value(ElectricityEditorAction.Select(EditorSelection.None))
        }
    }
    val latestCloseSheet = rememberUpdatedState(closeSheet)
    val openSheet: (EditorSheet) -> Unit = { sheet ->
        if (selection != EditorSelection.None) {
            onAction(ElectricityEditorAction.Select(EditorSelection.None))
        }
        uiSheet = if (shown == sheet) EditorSheet.NONE else sheet
    }

    LaunchedEffect(shown, wide) {
        if (shown == EditorSheet.NONE || wide) sheetState.hide() else sheetState.expand()
    }
    // The phone sheet stays composed while hidden, so its fields would keep focus: closing it
    // any way takes focus away, which saves a typed label or number and puts the keyboard away.
    val focusManager = LocalFocusManager.current
    val closed = shown == EditorSheet.NONE
    LaunchedEffect(closed) {
        if (closed) focusManager.clearFocus()
    }
    // Back closes the sheet, then ends the simulation or leaves wire mode, before it leaves
    // the editor.
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = shown != EditorSheet.NONE || state.wireMode || simulating,
        onBackCompleted = {
            when {
                latestShown.value != EditorSheet.NONE -> latestCloseSheet.value()
                latestSimulating.value -> {
                    latestOnAction.value(ElectricityEditorAction.EndSimulation)
                }
                else -> latestOnAction.value(ElectricityEditorAction.ToggleWireMode)
            }
        },
    )
    // A swipe down closes the sheet the way the screen would; a move to the side panel doesn't.
    LaunchedEffect(sheetState) {
        var expanded = false
        snapshotFlow { sheetState.currentValue }.collect { value ->
            if (value == SheetValue.Expanded) {
                expanded = true
            } else if (expanded) {
                expanded = false
                if (latestShown.value != EditorSheet.NONE && !latestWide.value) {
                    latestCloseSheet.value()
                }
            }
        }
    }

    val readings = state.readings
    val problems = remember(readings) { readings?.problems.orEmpty().toImmutableList() }
    LaunchedEffect(problems.isEmpty()) {
        if (problems.isEmpty() && uiSheet == EditorSheet.PROBLEMS) uiSheet = EditorSheet.NONE
    }
    LaunchedEffect(state.rejection) {
        if (state.rejection != null) {
            delay(REJECTION_SHOWN_MS)
            latestOnAction.value(ElectricityEditorAction.RejectionShown)
        }
    }

    // The board above the sheet, in dp: where "the middle of the view" is.
    val visibleHeightNow: () -> Float = {
        val height = viewport.value.height
        val sheetTop = if (sheetState.isVisible) {
            runCatching { sheetState.requireOffset() / density.density }.getOrNull()
        } else {
            null
        }
        if (sheetTop == null) height else min(height, sheetTop)
    }
    val latestVisibleHeightNow = rememberUpdatedState(visibleHeightNow)
    val visibleHeight = remember(sheetState) {
        VisibleHeight {
            withFrameNanos { }
            snapshotFlow { sheetState.isAnimationRunning }.first { !it }
            latestVisibleHeightNow.value()
        }
    }
    val placeInView: (PaletteEntry) -> Unit = { entry ->
        val size = viewport.value
        val at = transform.value.toBoard(Offset(size.width / 2f, visibleHeightNow() / 2f))
        onAction(ElectricityEditorAction.AddElement(entry.shortName, at.x, at.y))
    }
    val drop: () -> Unit = {
        val entry = paletteDrag.entry
        val bounds = boardBounds.value
        if (entry != null && bounds.contains(paletteDrag.position)) {
            val local = (paletteDrag.position - bounds.topLeft) / density.density
            val at = transform.value.toBoard(local)
            latestOnAction.value(ElectricityEditorAction.AddElement(entry.shortName, at.x, at.y))
        }
    }

    val sheetBody: @Composable (Boolean) -> Unit = { panel ->
        EditorSheetContent(
            sheet = retained.sheet,
            selection = retained.selection,
            retained = retained,
            state = state,
            plan = plan,
            problems = problems,
            panel = panel,
            paletteDrag = paletteDrag,
            labelRequest = labelRequest,
            onLabelOpened = { labelRequest = null },
            onPlace = placeInView,
            // Beside the board the panel can stay: the drop target is in view.
            onLift = { if (!panel) uiSheet = EditorSheet.NONE },
            onDrop = drop,
            onFocusProblem = { problem ->
                uiSheet = EditorSheet.NONE
                onAction(ElectricityEditorAction.FocusProblem(problem))
            },
            // The sheet steps aside so the fitted view shows the new parts.
            onInsertCircuit = { id ->
                uiSheet = EditorSheet.NONE
                onAction(ElectricityEditorAction.InsertCircuit(id))
            },
            onAction = onAction,
        )
    }

    val automatedRun = isAutomatedRun()

    val rejection = state.rejection
    val message = when {
        rejection != null -> stringResource(rejection.message())
        state.wireMode && state.pendingPort == null ->
            stringResource(SharedRes.strings.electricity_wire_mode_start)
        state.wireMode -> stringResource(SharedRes.strings.electricity_wire_mode_end)
        else -> null
    }

    // The tour's Reveal is the screen's box: it lays its content out as a Box would.
    EditorTourHost(
        tour = state.tour,
        // A sheet, a dialog or the log would sit under the dimming; automated runs (store
        // screenshots, benchmarks) never see the tour.
        enabled = shown == EditorSheet.NONE && dialog == EditorDialog.NONE && !logOpen &&
            !automatedRun,
        wide = wide,
        onShown = { latestOnAction.value(ElectricityEditorAction.TourShown) },
        onFinished = { skipped ->
            latestOnAction.value(ElectricityEditorAction.TourFinished(skipped))
        },
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { screenOrigin.value = it.positionInRoot() },
    ) {
        Scaffold(
            modifier = Modifier.testTag(TestTags.ELECTRICITY_EDITOR_ROOT),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                EditorTopBar(
                    name = plan.name,
                    elementCount = plan.elements.size,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    simulating = simulating,
                    paused = state.simulation?.paused == true,
                    onAction = onAction,
                    onRename = { dialog = EditorDialog.RENAME },
                    onDelete = { dialog = EditorDialog.DELETE },
                    // The tour waits for a closed sheet; asked for, it closes the sheet itself.
                    onShowGuide = {
                        closeSheet()
                        onAction(ElectricityEditorAction.ShowTour)
                    },
                )
            },
            bottomBar = {
                val simulation = state.simulation
                when {
                    // On a wide screen the simulation panel sits beside the board.
                    simulation != null && !wide -> SimulationBottomBar(
                        simulation = simulation,
                        plan = plan,
                        catalog = state.catalog,
                        totals = state.readings?.snapshot?.totals,
                        onAction = onAction,
                        onOpenLog = { logOpen = true },
                        storage = state.storage,
                    )
                    simulation != null -> Unit
                    else -> EditorBottomBar(
                        message = message,
                        strip = {
                            SummaryStrip(
                                startHour = plan.startHour,
                                totals = state.readings?.snapshot?.totals,
                                problemCount = problems.size,
                                onClockClick = { dialog = EditorDialog.START_TIME },
                                onProblemsClick = { openSheet(EditorSheet.PROBLEMS) },
                            )
                        },
                    )
                }
            },
        ) { innerPadding ->
            BottomSheetScaffold(
                // A hidden sheet waits just below the board, over the bottom bar, which has no
                // background of its own: clipping keeps it out of sight until it slides up.
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .clipToBounds(),
                scaffoldState = scaffoldState,
                sheetPeekHeight = 0.dp,
                // A part lifted off the palette keeps its finger on the grid inside the sheet:
                // the grid's scroll and fling would reach the sheet, which takes a fling as a
                // swipe and slides back up while the screen thinks it closed. While a part is
                // lifted the sheet takes no swipes, so only the screen moves it.
                sheetSwipeEnabled = paletteDrag.entry == null,
                containerColor = Color.Transparent,
                sheetContent = {
                    if (wide) {
                        Spacer(modifier = Modifier.height(1.dp))
                    } else {
                        // The window doesn't shrink for the keyboard (edge-to-edge), so the
                        // sheet lifts its fields above it; the bars' insets are consumed.
                        // The sheet's height follows its content smoothly, as a search narrows
                        // the palette; the keyboard's lift is outside the animation.
                        Column(
                            modifier = Modifier
                                .testTag(TestTags.ELECTRICITY_SHEET)
                                .imePadding()
                                .animateContentSize(),
                        ) {
                            sheetBody(false)
                        }
                    }
                },
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        EditorBoard(
                    state = state,
                    plan = plan,
                    transform = transform,
                    viewport = viewport,
                    boardBounds = boardBounds,
                    visibleHeight = visibleHeight,
                    onOutcome = { outcome ->
                        val simulation = latestSimulation.value
                        val tapped = ((outcome as? BoardOutcome.Select)?.selection
                            as? EditorSelection.Element)?.id
                        if (simulation != null && tapped != null &&
                            tapped !in simulation.actionKinds &&
                            plan.elements.any { it.id == tapped && it.isIndustrialPart() }
                        ) {
                            inspected = tapped
                        } else if (simulation != null) {
                            // On a wide screen the panel sits beside the board and stays.
                            simulationAction(outcome, simulation, foldable = !latestWide.value)
                                ?.let { latestOnAction.value(it) }
                        } else {
                            when (outcome) {
                                BoardOutcome.None -> Unit
                                is BoardOutcome.Select -> {
                                    uiSheet = EditorSheet.NONE
                                    latestOnAction.value(
                                        ElectricityEditorAction.Select(outcome.selection),
                                    )
                                }
                                is BoardOutcome.Act -> latestOnAction.value(outcome.action)
                                is BoardOutcome.Refused -> latestOnAction.value(
                                    ElectricityEditorAction.Refused(outcome.reason),
                                )
                            }
                        }
                    },
                    onLabel = { id ->
                        labelRequest = id
                        uiSheet = EditorSheet.NONE
                        latestOnAction.value(
                            ElectricityEditorAction.Select(EditorSelection.Element(id)),
                        )
                    },
                    onAction = onAction,
                        )
                        if (!simulating) {
                            EditorFabsLayer(
                                // Hidden, the sheet's top is the board's bottom, so the buttons
                                // follow it the whole way up and down, never popping at halfway.
                                sheetTop = {
                                    if (!wide) {
                                        runCatching { sheetState.requireOffset() }.getOrNull()
                                    } else {
                                        null
                                    }
                                },
                                margin = spacing.medium,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                EditorFabs(
                                    paletteOpen = shown == EditorSheet.PALETTE,
                                    wireMode = state.wireMode,
                                    onPalette = { openSheet(EditorSheet.PALETTE) },
                                    onWire = {
                                        latestOnAction.value(ElectricityEditorAction.ToggleWireMode)
                                    },
                                )
                            }
                        }
                    }
                    if (wide) {
                        val simulation = state.simulation
                        // Each panel slides on its own: at ✕ the simulation panel leaves
                        // showing the run it showed, not the edit sheet behind it.
                        val keptRun = remember { KeptRun() }
                        if (simulation != null) keptRun.value = simulation
                        AnimatedVisibility(visible = simulation != null) {
                            val run = simulation ?: keptRun.value ?: return@AnimatedVisibility
                            EditorSidePanel(onClose = null) {
                                SimulationPanel(
                                    simulation = run,
                                    plan = plan,
                                    catalog = state.catalog,
                                    collapsible = false,
                                    onAction = onAction,
                                    onOpenLog = { logOpen = true },
                                    storage = state.storage,
                                )
                            }
                        }
                        AnimatedVisibility(visible = !simulating && shown != EditorSheet.NONE) {
                            EditorSidePanel(onClose = closeSheet) { sheetBody(true) }
                        }
                    }
                }
            }
        }
        PaletteGhost(drag = paletteDrag, origin = screenOrigin)
        val simulation = state.simulation
        SimulationClockDriver(running = simulation != null && !simulation.paused) { seconds ->
            latestOnAction.value(ElectricityEditorAction.SimulationTick(seconds))
        }
        if (logOpen && simulation != null) {
            SimulationLogSheet(
                log = simulation.log,
                plan = plan,
                catalog = state.catalog,
                onDismiss = { logOpen = false },
                storage = state.storage,
            )
        }
        val inspect = inspected?.let { id -> plan.elements.firstOrNull { it.id == id } }
        if (inspect != null && simulation != null) {
            ModalBottomSheet(onDismissRequest = { inspected = null }) {
                ElementSheet(
                    element = inspect,
                    component = state.catalog[inspect.shortName],
                    reading = state.readings?.snapshot?.elements?.get(inspect.id),
                    problems = persistentListOf(),
                    rules = state.rules,
                    onAction = {},
                    storage = state.storage,
                    editable = false,
                )
            }
        } else if (simulation == null && inspected != null) {
            inspected = null
        }
    }

    when (dialog) {
        EditorDialog.NONE -> Unit
        EditorDialog.RENAME -> RenamePlanDialog(
            name = plan.name,
            onRename = { onAction(ElectricityEditorAction.Rename(it)) },
            onDismiss = { dialog = EditorDialog.NONE },
        )
        EditorDialog.DELETE -> DeletePlanDialog(
            name = plan.name,
            onDelete = { onAction(ElectricityEditorAction.Delete) },
            onDismiss = { dialog = EditorDialog.NONE },
        )
        EditorDialog.START_TIME -> StartTimeDialog(
            startHour = plan.startHour,
            onPick = { onAction(ElectricityEditorAction.SetStartHour(it)) },
            onDismiss = { dialog = EditorDialog.NONE },
        )
    }
}

@Composable
private fun EditorSheetContent(
    sheet: EditorSheet,
    selection: EditorSelection,
    // Only a cache of what the sheet showed: passed as values, sheet and selection recompose.
    retained: RetainedSheet,
    state: ElectricityEditorState,
    plan: ElectricityPlan,
    problems: ImmutableList<PlanProblem>,
    panel: Boolean,
    paletteDrag: PaletteDrag,
    labelRequest: String?,
    onLabelOpened: () -> Unit,
    onPlace: (PaletteEntry) -> Unit,
    onLift: () -> Unit,
    onDrop: () -> Unit,
    onFocusProblem: (PlanProblem) -> Unit,
    onInsertCircuit: (String) -> Unit,
    onAction: (ElectricityEditorAction) -> Unit,
) {
    val unknown = stringResource(SharedRes.strings.electricity_unknown_element)
    when (sheet) {
        EditorSheet.NONE -> Spacer(modifier = Modifier.height(1.dp))
        EditorSheet.PALETTE -> PaletteSheet(
            palette = state.palette,
            catalog = state.catalog,
            rules = state.rules,
            drag = paletteDrag,
            onPlace = onPlace,
            onLift = onLift,
            onDrop = onDrop,
            onInsertCircuit = onInsertCircuit,
            fillHeight = panel,
            listsMissing = state.storage.containers.isEmpty(),
            onRetryLists = { onAction(ElectricityEditorAction.RetryStorageLists) },
        )
        EditorSheet.ELEMENT -> {
            val id = (selection as? EditorSelection.Element)?.id
            val element = sheetElement(plan, id, retained.element) ?: return
            retained.element = element
            key(element.id) {
                ElementSheet(
                    element = element,
                    component = state.catalog[element.shortName],
                    reading = state.readings?.snapshot?.elements?.get(element.id),
                    problems = remember(problems, element.id) {
                        problems.filter { it.elementId == element.id }.toImmutableList()
                    },
                    rules = state.rules,
                    storage = state.storage,
                    editable = state.simulation == null,
                    editLabel = labelRequest == element.id,
                    onLabelOpened = onLabelOpened,
                    onAction = onAction,
                )
            }
        }
        EditorSheet.WIRE -> {
            val id = (selection as? EditorSelection.Wire)?.id
            val wire = sheetWire(plan, id, retained.wire) ?: return
            retained.wire = wire
            val pipe = wire.kind == IoKind.INDUSTRIAL
            val conveyorId = remember(plan, wire.id) {
                if (pipe) pipeConveyor(plan, wire.id) else null
            }
            val conveyor = conveyorId?.let { id -> plan.elements.firstOrNull { it.id == id } }
            WireSheet(
                wire = wire,
                title = wireTitle(wire, plan, state.catalog, unknown),
                pill = state.readings?.takeIf { !pipe }?.let {
                    wirePill(wire, it.snapshot.wires[wire.id], it.problems)
                },
                onAction = onAction,
                carries = conveyor?.let { pipeCarries(it.settings.conveyor, state.storage) },
                conveyorId = conveyor?.id,
            )
        }
        EditorSheet.PROBLEMS -> {
            val rows = remember(problems, plan, state.catalog, unknown) {
                problems.map { ProblemRow(it, subjectOf(it, plan, state.catalog, unknown)) }
                    .toImmutableList()
            }
            ProblemsSheet(rows = rows, onFocus = onFocusProblem, fillHeight = panel)
        }
    }
}

/** A part as the board names it: its label, else its catalog name. */
private fun nameOf(
    element: PlacedElement?,
    catalog: Map<String, ElectricityComponent>,
    unknown: String,
): String = element?.settings?.label?.takeIf { it.isNotBlank() }
    ?: element?.let { catalog[it.shortName]?.name }
    ?: unknown

private fun wireTitle(
    wire: Wire,
    plan: ElectricityPlan,
    catalog: Map<String, ElectricityComponent>,
    unknown: String,
): String {
    val from = plan.elements.firstOrNull { it.id == wire.fromElementId }
    val to = plan.elements.firstOrNull { it.id == wire.toElementId }
    return "${nameOf(from, catalog, unknown)} → ${nameOf(to, catalog, unknown)}"
}

private fun subjectOf(
    problem: PlanProblem,
    plan: ElectricityPlan,
    catalog: Map<String, ElectricityComponent>,
    unknown: String,
): String {
    problem.elementId?.let { id ->
        return nameOf(plan.elements.firstOrNull { it.id == id }, catalog, unknown)
    }
    val wire = plan.wires.firstOrNull { it.id == problem.wireId } ?: return unknown
    return wireTitle(wire, plan, catalog, unknown)
}

/** The lifted palette tile under the finger, drawn over everything until the drop. */
@Composable
private fun PaletteGhost(drag: PaletteDrag, origin: State<Offset>) {
    val entry = drag.entry ?: return
    val half = with(LocalDensity.current) { TileIconBox.toPx() / 2f }
    PaletteIcon(
        entry = entry,
        modifier = Modifier
            // Read while placing, so the move redraws it without recomposing.
            .offset { (drag.position - origin.value - Offset(half, half * 2f)).round() }
            .graphicsLayer {
                rotationZ = GHOST_TILT
                shadowElevation = GHOST_ELEVATION.toPx()
            },
    )
}

/**
 * The board with its gestures. The transform survives rotation and process death; the plan
 * is fitted to the view once when it first opens and again on each fit request, a focus
 * request centres its element in the part of the board the sheet leaves free, and a selected
 * element the sheet would cover moves up into that part.
 */
@Composable
private fun EditorBoard(
    state: ElectricityEditorState,
    plan: ElectricityPlan,
    transform: MutableState<BoardTransform>,
    viewport: MutableState<Size>,
    boardBounds: MutableState<Rect>,
    visibleHeight: VisibleHeight,
    onOutcome: (BoardOutcome) -> Unit,
    onLabel: (String) -> Unit,
    onAction: (ElectricityEditorAction) -> Unit,
) {
    val fitted = rememberSaveable { mutableStateOf(false) }
    // The menu a long press opened. The popup takes every touch while it is open, so the board
    // cannot move under it; not saved, as a menu does not outlive its screen.
    var menu by remember { mutableStateOf<BoardMenu?>(null) }
    // Not saved: a VM that survives keeps its count, and a new one starts again at zero.
    val handledFit = remember { mutableIntStateOf(state.fitRequest) }
    val overlay = remember { mutableStateOf(BoardOverlay.None) }
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val size = viewport.value
    // The overlay changes every frame of a drag; the named port only now and then.
    val pendingPort = rememberUpdatedState(state.pendingPort)
    val named = remember { derivedStateOf { overlay.value.named ?: pendingPort.value } }

    val simulating = state.simulation != null
    val interaction = rememberUpdatedState(
        remember(plan, state.catalog, simulating) {
            BoardInteraction(plan, state.catalog, connectable = !simulating)
        },
    )
    // A menu open when the run starts would offer edits the run refuses.
    LaunchedEffect(simulating) {
        if (simulating) menu = null
    }
    val wireMode = rememberUpdatedState(state.wireMode)
    val latestOnAction = rememberUpdatedState(onAction)
    val latestOnOutcome = rememberUpdatedState(onOutcome)

    // The plan has caught up with a drop (or anything else): the overlay is done.
    LaunchedEffect(plan) { overlay.value = BoardOverlay.None }

    LaunchedEffect(size) {
        if (!fitted.value && size.width > 0f) {
            transform.value = fitTransform(plan, size)
            fitted.value = true
        }
    }

    LaunchedEffect(state.fitRequest, size) {
        if (state.fitRequest == handledFit.intValue || size.width <= 0f) return@LaunchedEffect
        handledFit.intValue = state.fitRequest
        val visible = Size(size.width, visibleHeight.await())
        // An inserted circuit is fitted alone; every other request fits the whole plan.
        val shown = plan.elements.filter { it.id in state.fitElementIds }
            .ifEmpty { plan.elements }
        animateTransform(transform, fitTransform(shown, visible))
    }

    LaunchedEffect(state.focusElementId, size) {
        val id = state.focusElementId ?: return@LaunchedEffect
        if (size.width <= 0f) return@LaunchedEffect
        val inView = visibleHeight.await()
        plan.elements.firstOrNull { it.id == id }?.let { element ->
            val current = transform.value
            val middle = Offset(size.width / 2f, inView / 2f)
            val centred = middle - Offset(element.x, element.y) * current.scale
            animateTransform(transform, current.copy(offset = centred))
        }
        latestOnAction.value(ElectricityEditorAction.FocusConsumed)
    }

    // A tapped element the sheet would cover rises above it once the sheet is up. A focus
    // request centres its element instead, so it is left to that.
    val selectedId = (state.selection as? EditorSelection.Element)?.id
    val latestPlan = rememberUpdatedState(plan)
    // The gestures keep the lambdas they started with: they read the catalog through this.
    val latestCatalog = rememberUpdatedState(state.catalog)
    val focusing = rememberUpdatedState(state.focusElementId)
    val reveals = remember { RevealMemory() }
    LaunchedEffect(selectedId, size) {
        val id = selectedId
        if (id == null) {
            reveals.close(transform.value)?.let { animateTransform(transform, it) }
            return@LaunchedEffect
        }
        if (size.width <= 0f || focusing.value != null) return@LaunchedEffect
        val inView = visibleHeight.await()
        val element = latestPlan.value.elements.firstOrNull { it.id == id }
            ?: return@LaunchedEffect
        val node = Offset(element.x, element.y)
        revealTransform(transform.value, node, viewTop = 0f, viewBottom = inView)?.let {
            reveals.reveal(from = transform.value, to = it)
            animateTransform(transform, it)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoardCanvas(
            state = state,
            transform = { transform.value },
            overlay = { overlay.value },
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { boardBounds.value = it.boundsInRoot() }
                .onSizeChanged {
                    viewport.value = with(density) {
                        Size(it.width.toDp().value, it.height.toDp().value)
                    }
                }
                .boardGestures(
                    transform = transform,
                    interaction = { interaction.value },
                    wireMode = { wireMode.value },
                    overlay = overlay,
                    onHold = { hold, at ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        // While simulating a hold only names a port: no menu.
                        if (hold !is BoardHold.Port) menu = boardMenu(
                            hold = hold,
                            press = at,
                            plan = latestPlan.value,
                            catalog = latestCatalog.value,
                            transform = transform.value,
                        )
                    },
                    onHoldMoved = { menu = null },
                    onOutcome = { latestOnOutcome.value(it) },
                ),
        )
        named.value?.let { port ->
            val role = remember(port, plan, state.catalog) { roleOf(port, plan, state.catalog) }
            PortBubble(
                name = port.port,
                role = when (role) {
                    PortRole.TRIGGER -> stringResource(SharedRes.strings.electricity_port_trigger)
                    PortRole.STATUS -> stringResource(SharedRes.strings.electricity_port_status)
                    else -> null
                },
                anchor = {
                    val at = interaction.value.position(port) ?: Offset.Zero
                    transform.value.toScreen(at)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        BoardSemanticsLayer(
            state = state,
            transform = transform,
            viewport = viewport,
            onOutcome = { latestOnOutcome.value(it) },
            modifier = Modifier.fillMaxSize(),
        )
        HoldMenu(
            menu = menu,
            anchor = { menuAnchor(it, latestPlan.value, transform.value) },
            onPick = { hold, item ->
                // The closing menu still takes taps: a second one must not act again.
                if (menu == null) return@HoldMenu
                menu = null
                val action = holdMenuAction(hold, item)
                if (action != null) {
                    latestOnAction.value(action)
                } else if (hold is BoardHold.Element) {
                    onLabel(hold.id)
                }
            },
            onDismiss = { menu = null },
        )
    }
}

/** What [port] does for its part, or null for a port the plan or catalog lacks. */
private fun roleOf(
    port: PortRef,
    plan: ElectricityPlan,
    catalog: Map<String, ElectricityComponent>,
): PortRole? {
    val element = plan.elements.firstOrNull { it.id == port.elementId } ?: return null
    return catalog[element.shortName]?.ports?.firstOrNull { it.name == port.port }?.let(::portRole)
}

/**
 * The simulation panel under the board on a phone, folding into the capsule (sim-mode.html
 * variants 1 and 2). On a short screen the panel's body scrolls; its header stays.
 */
@Composable
private fun SimulationBottomBar(
    simulation: SimulationUiState,
    plan: ElectricityPlan,
    catalog: ImmutableMap<String, ElectricityComponent>,
    totals: PlanTotals?,
    onAction: (ElectricityEditorAction) -> Unit,
    onOpenLog: () -> Unit,
    storage: StorageCatalog,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        AnimatedContent(
            targetState = simulation.panelExpanded,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.navigationBars.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                    ),
                ),
            label = "simulationPanel",
        ) { expanded ->
            if (expanded) {
                SimulationPanel(
                    simulation = simulation,
                    plan = plan,
                    catalog = catalog,
                    collapsible = true,
                    onAction = onAction,
                    onOpenLog = onOpenLog,
                    modifier = Modifier.heightIn(max = SimulationPanelMaxHeight),
                    storage = storage,
                )
            } else {
                SimulationCapsule(simulation = simulation, totals = totals, onAction = onAction)
            }
        }
    }
}

/**
 * What a board outcome does while simulating: a tap on a part that takes a player action acts
 * on it, and a move is still a move. Any other tap folds an open panel that is [foldable] (the
 * phone's, under the board) into its capsule, as a tap on bare board closes a sheet when
 * editing; nothing else does anything.
 */
internal fun simulationAction(
    outcome: BoardOutcome,
    simulation: SimulationUiState,
    foldable: Boolean,
): ElectricityEditorAction? = when (outcome) {
    is BoardOutcome.Select -> (outcome.selection as? EditorSelection.Element)
        ?.id
        ?.takeIf { it in simulation.actionKinds }
        ?.let { ElectricityEditorAction.PlayerTap(it) }
        ?: ElectricityEditorAction.ToggleSimulationPanel.takeIf {
            foldable && simulation.panelExpanded
        }
    is BoardOutcome.Act -> outcome.action.takeIf {
        it is ElectricityEditorAction.MoveElement || it is ElectricityEditorAction.PlayerTap
    }
    BoardOutcome.None, is BoardOutcome.Refused -> null
}

private val BoardTransformSaver = Saver<BoardTransform, List<Float>>(
    save = { listOf(it.offset.x, it.offset.y, it.scale) },
    restore = { BoardTransform(offset = Offset(it[0], it[1]), scale = it[2]) },
)

private suspend fun animateTransform(state: MutableState<BoardTransform>, target: BoardTransform) {
    val from = state.value
    animate(0f, 1f, animationSpec = tween(TRANSFORM_ANIMATION_MS, easing = FastOutSlowInEasing)) {
        fraction, _ ->
        state.value = BoardTransform(
            offset = lerp(from.offset, target.offset, fraction),
            scale = from.scale + (target.scale - from.scale) * fraction,
        )
    }
    // Exactly the target, not a float away: a sheet's way back compares them.
    state.value = target
}

private const val TRANSFORM_ANIMATION_MS = 300

/** The expanded panel leaves the board at least this much less than a phone's height. */
private val SimulationPanelMaxHeight = 420.dp
private const val REJECTION_SHOWN_MS = 3_000L
private const val GHOST_TILT = -6f
private val GHOST_ELEVATION = 12.dp

/** Loading, or why the plan cannot be shown: a newer schema, unreadable, or deleted. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorUnavailable(
    state: ElectricityEditorState,
    onAction: (ElectricityEditorAction) -> Unit,
    modifier: Modifier,
) {
    Scaffold(
        modifier = modifier.testTag(TestTags.ELECTRICITY_EDITOR_ROOT),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = appTopAppBarColors(),
                title = {
                    Text(
                        text = state.plan?.name.orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { onAction(ElectricityEditorAction.NavigateUp) },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(SharedRes.strings.navigate_up),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            when (state.status) {
                EditorStatus.LOADING, EditorStatus.READY -> EditorLoading()
                EditorStatus.NEWER_SCHEMA -> EditorStatusMessage(
                    title = stringResource(SharedRes.strings.electricity_update_app_title),
                    body = stringResource(SharedRes.strings.electricity_update_app_body),
                )
                EditorStatus.UNREADABLE -> EditorStatusMessage(
                    title = stringResource(SharedRes.strings.electricity_cant_open),
                )
                EditorStatus.MISSING -> EditorStatusMessage(
                    title = stringResource(SharedRes.strings.electricity_plan_removed),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EditorLoading() {
    LoadingIndicator()
}

@Composable
private fun EditorStatusMessage(title: String, body: String? = null) {
    Column(
        modifier = Modifier.padding(horizontal = spacing.large),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        if (body != null) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The last run the wide simulation panel showed, so it can slide out showing it. */
private class KeptRun {
    var value: SimulationUiState? = null
}

/** A container or a conveyor: simulation mode opens their sheet, read-only (doc §10.13). */
private fun PlacedElement.isIndustrialPart(): Boolean =
    shortName in IndustrialParts.containers || shortName == IndustrialParts.CONVEYOR
