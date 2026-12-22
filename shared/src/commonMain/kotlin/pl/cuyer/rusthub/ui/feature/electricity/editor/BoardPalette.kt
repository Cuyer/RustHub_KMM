package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.graphics.Color
import pl.cuyer.rusthub.domain.model.electricity.WireColor

/**
 * The board's sizes, and the colours that are the game's own and so the same in both themes:
 * the ten wire colours, pipes, ports and what flows in them. From the mockups
 * `editor-style.html` (variant C) and `water.html`; what follows the theme is in [BoardColors].
 * Sizes are in board units (dp at scale 1).
 */
internal object BoardPalette {
    val PowerFlow = Color(0xFFFFF1C7)

    /** Pipes are thicker and a water blue apart from the blue wire (spec §4, water.html). */
    val Pipe = Color(0xFF3FA7D6)
    val PipeFlow = Color(0xFFE6F7FD)

    /** Industrial pipes: copper, with a pale flow while their conveyor moves items. */
    val IndustrialPipe = Color(0xFFB87333)
    val IndustrialFlow = Color(0xFFFFE2C2)

    val PowerPort = Color(0xFFE8C547)
    val WaterPort = Pipe
    /** Triggers and statuses: violet, away from power's yellow and water's blue. */
    val SignalPort = Color(0xFFB89CF0)
    val IndustrialPort = Color(0xFFE8833A)

    val SwitchOff = Color(0xFF6B6353)

    const val GRID_STEP = 24f
    const val GRID_DOT_DP = 2f
    const val GRID_MIN_SCALE = 0.4f
    const val PILL_MIN_SCALE = 0.6f
    const val LABEL_MIN_SCALE = 0.5f

    const val NODE_STROKE = 1.2f
    const val ICON_SIZE = 36f
    const val RING_GAP = 5f
    const val RING_WIDTH = 4f
    const val PROBLEM_RING_GAP = 3f
    const val PROBLEM_RING_WIDTH = 2f
    const val BADGE_RADIUS = 7f
    const val SELECTION_GAP = 10f
    const val SELECTION_WIDTH = 2f
    const val DIMMED_ALPHA = 0.5f

    /** A dimmed part's texts fade less than its picture: at half they were 3.3:1 and 2.4:1. */
    const val DIMMED_TEXT_ALPHA = 0.8f

    const val WIRE_OUTLINE = 6f
    const val WIRE_STROKE = 3.2f
    const val WIRE_OFF_STROKE = 2.4f
    const val PIPE_OUTLINE = 9f
    const val PIPE_STROKE = 5f
    const val FLOW_STROKE = 1.6f
    const val PIPE_FLOW_STROKE = 1.8f
    const val SELECTED_WIRE_STROKE = 12f
    const val FLOW_DASH = 3f
    const val FLOW_GAP = 9f
    const val OFF_DASH = 3f
    const val FLOW_PHASES = 16
    const val FLOW_PERIOD_MS = 600

    const val PILL_HEIGHT = 14f
    const val PILL_MIN_WIDTH = 32f
    const val PILL_PADDING = 4f
    const val PILL_CORNER = 3f
    const val PILL_STROKE = 0.8f

    const val LABEL_SP = 9f
    const val PILL_SP = 8f
    const val LABEL_MAX_WIDTH = 120
    const val LABEL_GAP = 4f

    /** Around a node's label and value: the backdrop that keeps wires out of the text. */
    const val LABEL_BACKDROP_PAD = 3f
    const val LABEL_BACKDROP_CORNER = 3f
    const val LABEL_BACKDROP_ALPHA = 0.85f

    const val PORT_RIM = 1.5f
    const val PORT_LIT_RADIUS = 9f
    const val SWITCH_LIGHT_RADIUS = 4.5f
    const val GLOW_RADIUS = 54f

    /** A sprinkler's spray: drops start this far out from the rim and travel this far. */
    const val SPRAY_GAP = 5f
    const val SPRAY_REACH = 22f
    const val SPRAY_DROP_RADIUS = 2.2f

    fun wire(color: WireColor?): Color = when (color) {
        WireColor.RED -> Color(0xFFE5534B)
        WireColor.YELLOW -> Color(0xFFE8C547)
        WireColor.BLUE -> Color(0xFF4F8FE8)
        WireColor.GREEN -> Color(0xFF57A55A)
        WireColor.PINK -> Color(0xFFE87BB0)
        WireColor.PURPLE -> Color(0xFF9C6ADE)
        WireColor.ORANGE -> Color(0xFFE8893A)
        WireColor.WHITE -> Color(0xFFEDEDED)
        WireColor.LIGHT_BLUE -> Color(0xFF7CC4F0)
        WireColor.GRAY, null -> Color(0xFF9E9E9E)
    }
}
