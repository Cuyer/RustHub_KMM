package pl.cuyer.rusthub.android.feature.raid

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.PersonaAway
import pl.cuyer.rusthub.android.theme.PersonaBusy
import pl.cuyer.rusthub.android.theme.PersonaLookingToPlay
import pl.cuyer.rusthub.android.theme.PersonaLookingToTrade
import pl.cuyer.rusthub.android.theme.PersonaOffline
import pl.cuyer.rusthub.android.theme.PersonaOnline
import pl.cuyer.rusthub.android.theme.PersonaSnooze
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.SteamPresenceEntry
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Horizontal timeline bar displaying Steam persona state across a time window.
 * Time window runs from [fromEpochSeconds] to [toEpochSeconds], divided into
 * one-hour slots. Slots without data are rendered in [unknownColor].
 */
@OptIn(ExperimentalTime::class)
@Composable
fun PresenceTimelineBar(
    entries: ImmutableList<SteamPresenceEntry>,
    fromEpochSeconds: Long,
    toEpochSeconds: Long,
    modifier: Modifier = Modifier,
) {
    val unknownColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val startHourEpoch = remember(fromEpochSeconds) { fromEpochSeconds.ceilToHourEpoch() }
    // Last bucket that starts strictly before the upper bound, making the range half-open. With an
    // inclusive end a "24 h" window drew 25 cells, the extra one being the hour that begins at the
    // raid; off-the-hour bounds still land on the bucket containing that moment.
    val endHourEpoch = remember(toEpochSeconds) { (toEpochSeconds - 1).floorToHourEpoch() }
    val slotCount = remember(startHourEpoch, endHourEpoch) {
        if (endHourEpoch >= startHourEpoch) {
            (((endHourEpoch - startHourEpoch) / 3600L) + 1L).toInt()
        } else {
            1
        }
    }
    val states = remember(entries, startHourEpoch, slotCount) {
        val byHour = entries.associateBy { it.hourEpochSeconds }
        IntArray(slotCount) { index ->
            val slotEpoch = startHourEpoch + index * 3600L
            byHour[slotEpoch]?.personaState ?: UNKNOWN_STATE
        }
    }
    val stateColors = remember(states, unknownColor) {
        states.map { state -> personaStateColor(state, unknownColor) }
    }
    val hasVisibleData = remember(states) { states.any { it != UNKNOWN_STATE } }
    // Persona state is an unvalidated Int off the wire, so the lookup must be total: an
    // undocumented Steam value used to throw out of composition and take the screen with it.
    val unknownLabel = stringResource(SharedRes.strings.unknown.resourceId)
    val stateLabels = mapOf(
        0 to stringResource(SharedRes.strings.offline.resourceId),
        1 to stringResource(SharedRes.strings.online.resourceId),
        2 to stringResource(SharedRes.strings.busy.resourceId),
        3 to stringResource(SharedRes.strings.away.resourceId),
        4 to stringResource(SharedRes.strings.snooze.resourceId),
        5 to stringResource(SharedRes.strings.looking_to_trade.resourceId),
        6 to stringResource(SharedRes.strings.looking_to_play.resourceId),
        UNKNOWN_STATE to unknownLabel,
    )
    val hoursShort = stringResource(SharedRes.strings.hours_short.resourceId)
    val stateSummary = states
        .distinct()
        .joinToString(separator = " · ") { state ->
            "${stateLabels[state] ?: unknownLabel} ${states.count { it == state }}$hoursShort"
        }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(MaterialTheme.shapes.small),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            stateColors.forEach { color ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .height(12.dp)
                        .background(color),
                )
            }
        }
        Spacer(Modifier.height(spacing.xsmall))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Labelled from the range actually drawn, not the raw bounds, so the right-hand tick
            // matches the last cell instead of naming an hour that is not rendered.
            val ticks = buildTickLabels(startHourEpoch, endHourEpoch + 3600L)
            ticks.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!hasVisibleData) {
            Spacer(Modifier.height(spacing.xsmall))
            Text(
                text = stringResource(SharedRes.strings.no_presence_data.resourceId),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Spacer(Modifier.height(spacing.xsmall))
            Text(
                text = stateSummary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalTime::class)
private fun buildTickLabels(fromEpochSeconds: Long, toEpochSeconds: Long): List<String> {
    val tz = TimeZone.currentSystemDefault()
    fun format(epoch: Long): String {
        val time = Instant.fromEpochSeconds(epoch).toLocalDateTime(tz).time
        return "%02d:%02d".format(time.hour, time.minute)
    }
    val mid = (fromEpochSeconds + toEpochSeconds) / 2
    return listOf(format(fromEpochSeconds), format(mid), format(toEpochSeconds))
}

private const val UNKNOWN_STATE = -1

private fun Long.floorToHourEpoch(): Long = (this / 3600L) * 3600L

private fun Long.ceilToHourEpoch(): Long {
    val floored = floorToHourEpoch()
    return if (this == floored) this else floored + 3600L
}

internal fun personaStateColor(state: Int, unknownColor: Color): Color = when (state) {
    1 -> PersonaOnline
    2 -> PersonaBusy
    3 -> PersonaAway
    4 -> PersonaSnooze
    5 -> PersonaLookingToTrade
    6 -> PersonaLookingToPlay
    0 -> PersonaOffline
    else -> unknownColor
}
