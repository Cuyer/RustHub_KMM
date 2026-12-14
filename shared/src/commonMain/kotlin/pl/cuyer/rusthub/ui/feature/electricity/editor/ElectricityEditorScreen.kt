package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.electricity_cant_open
import pl.cuyer.rusthub.electricity_plan_removed
import pl.cuyer.rusthub.electricity_update_app_body
import pl.cuyer.rusthub.electricity_update_app_title
import pl.cuyer.rusthub.navigate_up
import pl.cuyer.rusthub.presentation.features.electricity.editor.EditorStatus
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorState
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * The board editor. A ready plan shows the board; every other status explains why the plan is
 * not on screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElectricityEditorScreen(
    state: State<ElectricityEditorState>,
    onAction: (ElectricityEditorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = state.value
    Scaffold(
        modifier = modifier.testTag(TestTags.ELECTRICITY_EDITOR_ROOT),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = appTopAppBarColors(),
                title = {
                    Text(
                        text = current.plan?.name.orEmpty(),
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
            when (current.status) {
                EditorStatus.LOADING -> EditorLoading()
                EditorStatus.READY -> current.plan?.let { plan ->
                    EditorBoard(state = current, plan = plan, onAction = onAction)
                }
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

/**
 * The board with its gestures. The transform survives rotation and process death; the plan
 * is fitted to the screen once when it first opens and again on each fit request, and a
 * focus request centres its element.
 */
@Composable
private fun EditorBoard(
    state: ElectricityEditorState,
    plan: ElectricityPlan,
    onAction: (ElectricityEditorAction) -> Unit,
) {
    val transform = rememberSaveable(stateSaver = BoardTransformSaver) {
        mutableStateOf(BoardTransform())
    }
    val fitted = rememberSaveable { mutableStateOf(false) }
    // Not saved: a VM that survives keeps its count, and a new one starts again at zero.
    val handledFit = remember { mutableIntStateOf(state.fitRequest) }
    val overlay = remember { mutableStateOf(BoardOverlay.None) }
    var viewport by remember { mutableStateOf(Size.Zero) }
    val density = LocalDensity.current

    val interaction = rememberUpdatedState(
        remember(plan, state.catalog) { BoardInteraction(plan, state.catalog) },
    )
    val wireMode = rememberUpdatedState(state.wireMode)
    val latestOnAction = rememberUpdatedState(onAction)

    // The plan has caught up with a drop (or anything else): the overlay is done.
    LaunchedEffect(plan) { overlay.value = BoardOverlay.None }

    LaunchedEffect(viewport) {
        if (!fitted.value && viewport.width > 0f) {
            transform.value = fitTransform(plan, viewport)
            fitted.value = true
        }
    }

    LaunchedEffect(state.fitRequest, viewport) {
        if (state.fitRequest == handledFit.intValue || viewport.width <= 0f) return@LaunchedEffect
        handledFit.intValue = state.fitRequest
        animateTransform(transform, fitTransform(plan, viewport))
    }

    LaunchedEffect(state.focusElementId, viewport) {
        val id = state.focusElementId ?: return@LaunchedEffect
        if (viewport.width <= 0f) return@LaunchedEffect
        plan.elements.firstOrNull { it.id == id }?.let { element ->
            val current = transform.value
            val middle = Offset(viewport.width / 2f, viewport.height / 2f)
            val centred = middle - Offset(element.x, element.y) * current.scale
            val target = current.copy(offset = centred)
            animateTransform(transform, target)
        }
        latestOnAction.value(ElectricityEditorAction.FocusConsumed)
    }

    BoardCanvas(
        state = state,
        transform = { transform.value },
        overlay = { overlay.value },
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                viewport = with(density) { Size(size.width.toDp().value, size.height.toDp().value) }
            }
            .boardGestures(
                transform = transform,
                interaction = { interaction.value },
                wireMode = { wireMode.value },
                overlay = overlay,
                onOutcome = { outcome ->
                    val action = when (outcome) {
                        BoardOutcome.None -> null
                        is BoardOutcome.Select -> ElectricityEditorAction.Select(outcome.selection)
                        is BoardOutcome.Act -> outcome.action
                        is BoardOutcome.Refused -> ElectricityEditorAction.Refused(outcome.reason)
                    }
                    action?.let { latestOnAction.value(it) }
                },
            ),
    )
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
}

private const val TRANSFORM_ANIMATION_MS = 300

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
