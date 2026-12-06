package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.follow_server
import pl.cuyer.rusthub.unfollow_server

/**
 * The one control for following a server.
 *
 * Shared between the list row and the details top bar rather than duplicated, because following
 * is one concept with one visual: the heart means followed, and following is what arms the
 * server's wipe alert. On details it used to be a `DropdownMenu` entry - two taps to reach, and
 * the followed state was visible nowhere on the screen once the menu closed - so the row and the
 * detail page disagreed about how prominent the same action was.
 *
 * A toggle with Expressive's toggleable shapes: the container morphs between its unchecked and
 * checked shape on the spring and squashes under a press, so following reads as a state the
 * control took rather than a colour swap.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ServerFollowToggle(
    isFollowing: Boolean,
    onToggleFollow: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // Names the action, which is what the control does when activated. The
    // badge this replaced cleared its semantics outright and was invisible to
    // a screen reader.
    val label = if (isFollowing) {
        stringResource(SharedRes.strings.unfollow_server)
    } else {
        stringResource(SharedRes.strings.follow_server)
    }
    val haptics = LocalHapticFeedback.current
    IconToggleButton(
        checked = isFollowing,
        enabled = enabled,
        onCheckedChange = { checked ->
            haptics.performHapticFeedback(
                if (checked) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff
            )
            onToggleFollow()
        },
        shapes = IconButtonDefaults.toggleableShapes(),
        modifier = modifier.size(ServerFollowToggleTouchTargetSize),
    ) {
        Icon(
            imageVector = if (isFollowing) {
                Icons.Filled.Favorite
            } else {
                Icons.Outlined.FavoriteBorder
            },
            // Carried by the icon alone: Compose concatenates a parent's
            // contentDescription with its children's, so repeating it on the
            // button would have a screen reader say it twice.
            contentDescription = label,
            modifier = Modifier.size(ServerFollowToggleIconSize),
        )
    }
}

/**
 * Sized to the Android 48dp minimum rather than to the 16dp badge it replaced on a row: it sits
 * inside a row that is itself tappable, so anything smaller both misses the guidance and steals
 * presses meant for the row.
 */
private val ServerFollowToggleTouchTargetSize = 48.dp
private val ServerFollowToggleIconSize = 20.dp
