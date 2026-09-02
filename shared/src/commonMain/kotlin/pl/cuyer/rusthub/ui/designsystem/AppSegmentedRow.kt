package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/**
 * One segment of a connected toggle row: Material 3 Expressive's connected
 * button group, the successor of both the segmented button and the filter
 * chip row. The outer ends carry the rounding, the joins stay tight, and the
 * selected segment morphs its corners on the spatial spring, which is the
 * expressive signal. Radio semantics: one segment is always on.
 *
 * Place the segments in a Row or LazyRow with
 * [ButtonGroupDefaults.ConnectedSpaceBetween] between them ([SegmentGap]).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppSegment(
    checked: Boolean,
    onClick: () -> Unit,
    position: SegmentPosition,
    modifier: Modifier = Modifier,
    colors: ToggleButtonColors = ToggleButtonDefaults.toggleButtonColors(),
    content: @Composable RowScope.() -> Unit,
) {
    // Expressive is felt as well as seen: a segment tick under the finger.
    val haptics = LocalHapticFeedback.current
    ToggleButton(
        checked = checked,
        // A radio row: tapping the selected segment keeps it selected.
        onCheckedChange = {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onClick()
        },
        modifier = modifier.semantics { role = Role.RadioButton },
        colors = colors,
        shapes = segmentShapes(position),
        content = content,
    )
}

enum class SegmentPosition { LEADING, MIDDLE, TRAILING, ONLY }

fun segmentPosition(index: Int, count: Int): SegmentPosition = when {
    count <= 1 -> SegmentPosition.ONLY
    index == 0 -> SegmentPosition.LEADING
    index == count - 1 -> SegmentPosition.TRAILING
    else -> SegmentPosition.MIDDLE
}

/**
 * Material's connected-group defaults round the outer ends fully and morph the
 * checked segment to a pill, which is the one thing Theme.kt asks the app not
 * to do. Same idea in the app's own vocabulary: the ends carry the large radius
 * (8 dp), the joins the extra-small one (2 dp), a press goes to the extra-large
 * radius the way [appButtonShapes] presses, and the checked segment settles a
 * step rounder than its neighbours (6 dp). The morph between them is the
 * expressive signal; the silhouette stays square.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun segmentShapes(position: SegmentPosition): ToggleButtonShapes {
    val outer = 8.dp
    val join = 2.dp
    val resting = when (position) {
        SegmentPosition.LEADING -> RoundedCornerShape(topStart = outer, bottomStart = outer, topEnd = join, bottomEnd = join)
        SegmentPosition.TRAILING -> RoundedCornerShape(topStart = join, bottomStart = join, topEnd = outer, bottomEnd = outer)
        SegmentPosition.MIDDLE -> RoundedCornerShape(join)
        SegmentPosition.ONLY -> RoundedCornerShape(outer)
    }
    return ToggleButtonDefaults.shapes(
        shape = resting,
        pressedShape = MaterialTheme.shapes.extraLarge,
        checkedShape = MaterialTheme.shapes.medium,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val SegmentGap: Dp
    get() = ButtonGroupDefaults.ConnectedSpaceBetween
