package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElementReading
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import pl.cuyer.rusthub.electricity_a11y_element
import pl.cuyer.rusthub.electricity_a11y_input
import pl.cuyer.rusthub.electricity_a11y_output
import pl.cuyer.rusthub.electricity_a11y_port
import pl.cuyer.rusthub.electricity_a11y_port_free
import pl.cuyer.rusthub.electricity_a11y_port_taken
import pl.cuyer.rusthub.electricity_action_press
import pl.cuyer.rusthub.electricity_action_toggle
import pl.cuyer.rusthub.electricity_charging
import pl.cuyer.rusthub.electricity_draining
import pl.cuyer.rusthub.electricity_unknown_element
import pl.cuyer.rusthub.presentation.features.electricity.editor.EditorSelection
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorState
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef
import kotlin.math.max
import kotlin.math.roundToInt
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog

/**
 * Something on the board a screen reader can focus, in board units: an element, or in wire
 * mode one of its ports. While simulating, [action] is what a tap on the element does.
 */
@Immutable
data class SemanticTarget(
    val key: String,
    val center: Offset,
    val radius: Float,
    val elementId: String,
    val port: PortRef?,
    val problems: ImmutableList<PlanProblemType>,
    val action: PlayerActionKind? = null,
)

/**
 * The elements whose node meets [visible], in plan order, each followed in wire mode by its
 * ports. An element the catalog no longer has keeps its target, so it can be selected and
 * deleted, but has no ports.
 */
fun semanticTargets(state: ElectricityEditorState, visible: Rect): List<SemanticTarget> {
    val plan = state.plan ?: return emptyList()
    val problems = state.readings?.problems.orEmpty().groupBy({ it.elementId }, { it.type })
    val actions = state.simulation?.actionKinds.orEmpty()
    return buildList {
        plan.elements.forEach { element ->
            val center = Offset(element.x, element.y)
            if (!Rect(center, NODE_RADIUS).overlaps(visible)) return@forEach
            add(
                SemanticTarget(
                    key = "e:${element.id}",
                    center = center,
                    radius = NODE_RADIUS,
                    elementId = element.id,
                    port = null,
                    problems = problems[element.id].orEmpty().toImmutableList(),
                    action = actions[element.id],
                ),
            )
            if (!state.wireMode) return@forEach
            val component = state.catalog[element.shortName] ?: return@forEach
            component.ports.forEach { port ->
                add(
                    SemanticTarget(
                        key = "p:${element.id}:${port.name}",
                        center = portPosition(element, component, port),
                        radius = PORT_SIZE / 2f,
                        elementId = element.id,
                        port = PortRef(element.id, port.name),
                        problems = persistentListOf(),
                    ),
                )
            }
        }
    }
}

/**
 * One invisible node per [SemanticTarget] over the board, for screen readers. The nodes take
 * no pointer input, so touches reach the board below. The visible set is derived, so a pan
 * recomposes the layer only when a target enters or leaves; the transform is read while
 * placing, so pan and zoom move the nodes without recomposing or measuring them.
 */
@Composable
internal fun BoardSemanticsLayer(
    state: ElectricityEditorState,
    transform: State<BoardTransform>,
    viewport: State<Size>,
    onOutcome: (BoardOutcome) -> Unit,
    modifier: Modifier = Modifier,
) {
    val plan = state.plan ?: return
    val latestState = rememberUpdatedState(state)
    val targets by remember(transform, viewport) {
        derivedStateOf {
            semanticTargets(latestState.value, visibleRect(transform.value, viewport.value))
        }
    }
    // Only a zoom changes a node's size, so only a zoom measures the layer again.
    val scale = remember(transform) { derivedStateOf { transform.value.scale } }
    val elements = remember(plan) { plan.elements.associateBy { it.id } }
    Layout(
        modifier = modifier,
        content = {
            targets.forEach { target ->
                val element = elements[target.elementId] ?: return@forEach
                key(target.key) {
                    val component = state.catalog[element.shortName]
                    val port = target.port
                    if (port == null) {
                        val action = target.action
                        ElementNode(
                            target = target,
                            element = element,
                            component = component,
                            reading = state.readings?.snapshot?.elements?.get(element.id),
                            storage = state.storage,
                            selected = state.selection == EditorSelection.Element(element.id),
                            // While simulating a tap acts on a part that takes one, and does
                            // nothing on any other, so those offer no click at all.
                            onClick = when {
                                action != null -> {
                                    {
                                        onOutcome(
                                            BoardOutcome.Act(
                                                ElectricityEditorAction.PlayerTap(element.id),
                                            ),
                                        )
                                    }
                                }
                                state.simulation != null -> null
                                else -> {
                                    {
                                        onOutcome(
                                            BoardOutcome.Select(
                                                EditorSelection.Element(element.id),
                                            ),
                                        )
                                    }
                                }
                            },
                        )
                    } else {
                        PortNode(
                            target = target,
                            element = element,
                            component = component,
                            wired = isWired(plan, port),
                            selected = state.pendingPort == port,
                            onClick = {
                                onOutcome(BoardOutcome.Act(ElectricityEditorAction.TapPort(port)))
                            },
                        )
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val zoom = scale.value
        val minimum = MinTarget.roundToPx()
        val placeables = measurables.map { measurable ->
            val target = measurable.layoutId as SemanticTarget
            val side = max(minimum, (2f * target.radius * zoom * density).roundToInt())
            measurable.measure(Constraints.fixed(side, side)) to target
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            val current = transform.value
            placeables.forEach { (placeable, target) ->
                val center = current.toScreen(target.center) * density
                placeable.place(
                    x = (center.x - placeable.width / 2f).roundToInt(),
                    y = (center.y - placeable.height / 2f).roundToInt(),
                )
            }
        }
    }
}

/** The element's name and value, then its problems: what the board shows, read aloud. */
@Composable
private fun ElementNode(
    target: SemanticTarget,
    element: PlacedElement,
    component: ElectricityComponent?,
    reading: ElementReading?,
    storage: StorageCatalog,
    selected: Boolean,
    onClick: (() -> Unit)?,
) {
    val name = element.settings.label ?: component?.name
        ?: stringResource(SharedRes.strings.electricity_unknown_element)
    val value = nodeValue(component, reading, storage).localized(storage, spoken = true)
    val head = if (value.isEmpty()) {
        name
    } else {
        stringResource(SharedRes.strings.electricity_a11y_element, name, value)
    }
    val problems = target.problems.map { stringResource(it.message()) }
    val description = if (problems.isEmpty()) head else "$head. ${problems.joinToString(" ")}"
    val clickLabel = when (target.action) {
        PlayerActionKind.TOGGLE -> stringResource(SharedRes.strings.electricity_action_toggle)
        PlayerActionKind.PRESS -> stringResource(SharedRes.strings.electricity_action_press)
        null -> null
    }
    TargetNode(target, description, selected, onClick, clickLabel)
}

/** The element, the socket and its direction, and whether a wire already takes it. */
@Composable
private fun PortNode(
    target: SemanticTarget,
    element: PlacedElement,
    component: ElectricityComponent?,
    wired: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val port = target.port ?: return
    val name = element.settings.label ?: component?.name
        ?: stringResource(SharedRes.strings.electricity_unknown_element)
    val direction = component?.ports?.firstOrNull { it.name == port.port }?.direction
    val description = stringResource(
        SharedRes.strings.electricity_a11y_port,
        name,
        port.port,
        stringResource(
            if (direction == PortDirection.OUTPUT) {
                SharedRes.strings.electricity_a11y_output
            } else {
                SharedRes.strings.electricity_a11y_input
            },
        ),
        stringResource(
            if (wired) {
                SharedRes.strings.electricity_a11y_port_taken
            } else {
                SharedRes.strings.electricity_a11y_port_free
            },
        ),
    )
    TargetNode(target, description, selected, onClick)
}

/** A focusable node; [clickLabel] names what a click does ("Toggle"), else the default. */
@Composable
private fun TargetNode(
    target: SemanticTarget,
    description: String,
    selected: Boolean,
    onClick: (() -> Unit)?,
    clickLabel: String? = null,
) {
    Box(
        modifier = Modifier
            .layoutId(target)
            .semantics {
                contentDescription = description
                this.selected = selected
                if (onClick != null) {
                    role = Role.Button
                    onClick(label = clickLabel) {
                        onClick()
                        true
                    }
                }
            },
    )
}

private fun isWired(plan: ElectricityPlan, port: PortRef): Boolean = plan.wires.any { wire ->
    (wire.fromElementId == port.elementId && wire.fromPort == port.port) ||
        (wire.toElementId == port.elementId && wire.toPort == port.port)
}

/** The smallest node a finger or a switch-access scan can land on. */
private val MinTarget = 48.dp
