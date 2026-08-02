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
    val offlineColor = personaStateColor(OFFLINE_STATE, unknownColor)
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
    val slots = remember(entries, startHourEpoch, slotCount) {
        val byHour = entries.associateBy { it.hourEpochSeconds }
        List(slotCount) { index ->
            val entry = byHour[startHourEpoch + index * 3600L]
            PresenceSlot(
                personaState = entry?.personaState ?: UNKNOWN_STATE,
                // Only trust occupancy once the server actually aggregated the hour. Rows written
                // before the aggregate existed report 0 and fall back to the flat rendering
                // instead of reading as "never online".
                onlineQuarters = if ((entry?.sampleCount ?: 0) > 0) {
                    entry?.onlineQuarters.orEmpty()
                } else {
                    null
                },
            )
        }
    }
    val states = remember(slots) { IntArray(slots.size) { slots[it].personaState } }
    val stateColors = remember(slots, unknownColor) {
        slots.map { slot -> personaStateColor(slot.personaState, unknownColor) }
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
    // Labelled from the range actually drawn, not the raw bounds, so the right-hand tick matches
    // the last cell instead of naming an hour that is not rendered. Kept out of the layout lambda:
    // one bar per participant row, so an unremembered rebuild here costs a list plus three
    // formatter passes for every row on every frame.
    val ticks = remember(startHourEpoch, endHourEpoch) {
        buildTickLabels(startHourEpoch, endHourEpoch + 3600L)
    }
    val hoursShort = stringResource(SharedRes.strings.hours_short.resourceId)
    val minutesShort = stringResource(SharedRes.strings.minutes_short.resourceId)
    val onlineLabel = stringResource(SharedRes.strings.online.resourceId)
    val offlineLabel = stringResource(SharedRes.strings.offline.resourceId)
    // Once any hour is aggregated, "online" is measured in observed quarter-hours rather than
    // claimed in whole hours the data never evidenced.
    val aggregatedMinutes = remember(slots) {
        slots.sumOf { slot -> slot.onlineQuarters?.size ?: 0 } * MinutesPerQuarter
    }
    val hasAggregate = remember(slots) { slots.any { it.onlineQuarters != null } }
    val stateSummary = if (hasAggregate) {
        val onlinePart = if (aggregatedMinutes >= MinutesPerHour) {
            val hours = aggregatedMinutes / MinutesPerHour
            val minutes = aggregatedMinutes % MinutesPerHour
            if (minutes == 0) {
                "$onlineLabel $hours$hoursShort"
            } else {
                "$onlineLabel $hours$hoursShort $minutes$minutesShort"
            }
        } else {
            "$onlineLabel $aggregatedMinutes$minutesShort"
        }
        // Offline and unknown are still reported per hour: dropping them would lose the breakdown
        // the pre-aggregate summary gave for every slot the server has not aggregated yet.
        val offlineSlots = slots.count { slot ->
            slot.onlineQuarters.isNullOrEmpty() && slot.personaState != UNKNOWN_STATE
        }
        val unknownSlots = slots.count { slot ->
            slot.onlineQuarters == null && slot.personaState == UNKNOWN_STATE
        }
        buildList {
            add(onlinePart)
            if (offlineSlots > 0) add("$offlineLabel $offlineSlots$hoursShort")
            if (unknownSlots > 0) add("$unknownLabel $unknownSlots$hoursShort")
        }.joinToString(separator = " · ")
    } else {
        states
            .distinct()
            .joinToString(separator = " · ") { state ->
                "${stateLabels[state] ?: unknownLabel} ${states.count { it == state }}$hoursShort"
            }
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(MaterialTheme.shapes.small),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            slots.forEachIndexed { index, slot ->
                val color = stateColors[index]
                val quarters = slot.onlineQuarters
                if (quarters == null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .height(12.dp)
                            .background(color),
                    )
                } else {
                    // Four sub-cells, so an hour that was online :00-:45 and offline at :45 no
                    // longer reads as a solid offline band.
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(12.dp),
                    ) {
                        repeat(QuartersPerHour) { quarter ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .height(12.dp)
                                    .background(
                                        // The slot's own persona colour, not a flat "online"
                                        // hue: Busy/Away/Snooze are all ONLINE for occupancy
                                        // purposes but the legend lists them separately.
                                        if (quarter in quarters) color else offlineColor
                                    ),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(spacing.xsmall))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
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

/**
 * One hour of the bar. [onlineQuarters] is null when the server has not aggregated this hour, in
 * which case the cell falls back to a single flat [personaState] colour.
 */
private data class PresenceSlot(
    val personaState: Int,
    val onlineQuarters: List<Int>?,
)

private const val OFFLINE_STATE = 0
private const val QuartersPerHour = 4
private const val MinutesPerQuarter = 15
private const val MinutesPerHour = 60
