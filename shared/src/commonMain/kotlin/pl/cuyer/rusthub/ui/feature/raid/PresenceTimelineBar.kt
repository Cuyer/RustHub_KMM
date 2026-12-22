package pl.cuyer.rusthub.ui.feature.raid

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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.away
import pl.cuyer.rusthub.busy
import pl.cuyer.rusthub.hours_short
import pl.cuyer.rusthub.looking_to_play
import pl.cuyer.rusthub.looking_to_trade
import pl.cuyer.rusthub.minutes_short
import pl.cuyer.rusthub.no_presence_data
import pl.cuyer.rusthub.offline
import pl.cuyer.rusthub.online
import pl.cuyer.rusthub.snooze
import pl.cuyer.rusthub.unknown
import pl.cuyer.rusthub.ui.theme.PersonaColors
import pl.cuyer.rusthub.ui.theme.noPresenceData
import pl.cuyer.rusthub.ui.theme.personaColors
import pl.cuyer.rusthub.ui.theme.spacing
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
    val unknownColor = MaterialTheme.colorScheme.noPresenceData
    val palette = personaColors()
    val offlineColor = personaStateColor(OFFLINE_STATE, palette, unknownColor)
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
    val stateColors = remember(slots, palette, unknownColor) {
        slots.map { slot -> personaStateColor(slot.personaState, palette, unknownColor) }
    }
    val hasVisibleData = remember(states) { states.any { it != UNKNOWN_STATE } }
    // Persona state is an unvalidated Int off the wire, so the lookup must be total: an
    // undocumented Steam value used to throw out of composition and take the screen with it.
    val unknownLabel = stringResource(SharedRes.strings.unknown)
    val offlineLabel = stringResource(SharedRes.strings.offline)
    val onlineLabel = stringResource(SharedRes.strings.online)
    val busyLabel = stringResource(SharedRes.strings.busy)
    val awayLabel = stringResource(SharedRes.strings.away)
    val snoozeLabel = stringResource(SharedRes.strings.snooze)
    val tradeLabel = stringResource(SharedRes.strings.looking_to_trade)
    val playLabel = stringResource(SharedRes.strings.looking_to_play)
    // One bar per participant row, so an unremembered 8-entry map is per-row,
    // per-frame garbage - and it was allocated even in the aggregate branch
    // below, which never reads it.
    val stateLabels = remember(
        offlineLabel, onlineLabel, busyLabel, awayLabel,
        snoozeLabel, tradeLabel, playLabel, unknownLabel,
    ) {
        mapOf(
            0 to offlineLabel,
            1 to onlineLabel,
            2 to busyLabel,
            3 to awayLabel,
            4 to snoozeLabel,
            5 to tradeLabel,
            6 to playLabel,
            UNKNOWN_STATE to unknownLabel,
        )
    }
    // Labelled from the range actually drawn, not the raw bounds, so the right-hand tick matches
    // the last cell instead of naming an hour that is not rendered. Kept out of the layout lambda:
    // one bar per participant row, so an unremembered rebuild here costs a list plus three
    // formatter passes for every row on every frame.
    val ticks = remember(startHourEpoch, endHourEpoch) {
        buildTickLabels(startHourEpoch, endHourEpoch + 3600L)
    }
    val hoursShort = stringResource(SharedRes.strings.hours_short)
    val minutesShort = stringResource(SharedRes.strings.minutes_short)
    // Once any hour is aggregated, "online" is measured in observed quarter-hours rather than
    // claimed in whole hours the data never evidenced.
    val aggregatedMinutes = remember(slots) {
        slots.sumOf { slot -> slot.onlineQuarters?.size ?: 0 } * MinutesPerQuarter
    }
    val hasAggregate = remember(slots) { slots.any { it.onlineQuarters != null } }
    // Remembered for the same reason `ticks` is, three lines up: this runs once
    // per participant row, and the non-aggregate branch below used to nest a
    // `states.count {}` inside a `joinToString` over `distinct()` - O(states x
    // distinct) on every recomposition of every row.
    val stateSummary = remember(
        slots, states, hasAggregate, aggregatedMinutes, stateLabels,
        hoursShort, minutesShort, onlineLabel, offlineLabel, unknownLabel,
    ) {
    if (hasAggregate) {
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
        // Single pass, first-appearance order preserved exactly as distinct() gave.
        val counts = LinkedHashMap<Int, Int>()
        states.forEach { state -> counts[state] = (counts[state] ?: 0) + 1 }
        counts.entries.joinToString(separator = " · ") { (state, count) ->
            "${stateLabels[state] ?: unknownLabel} $count$hoursShort"
        }
    }
    }

    // *When* someone was online is the whole point of this widget, and it was
    // carried by colour alone - a Row of bare Boxes with no semantics, which a
    // screen reader walked straight past. Only the totals line below was
    // reachable, and that says how long, never when. Collapsed into runs so a
    // 72-hour window reads as a handful of phrases rather than 72.
    val timelineDescription = remember(slots, stateLabels, unknownLabel, startHourEpoch) {
        buildString {
            var runStart = 0
            while (runStart < slots.size) {
                var runEnd = runStart
                while (runEnd + 1 < slots.size &&
                    slots[runEnd + 1].personaState == slots[runStart].personaState
                ) {
                    runEnd++
                }
                if (isNotEmpty()) append(", ")
                append(formatHourLabel(startHourEpoch + runStart * 3600L))
                append('–')
                append(formatHourLabel(startHourEpoch + (runEnd + 1) * 3600L))
                append(' ')
                append(stateLabels[slots[runStart].personaState] ?: unknownLabel)
                runStart = runEnd + 1
            }
        }
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(MaterialTheme.shapes.small)
                .semantics(mergeDescendants = true) {
                    contentDescription = timelineDescription
                },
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
                text = stringResource(SharedRes.strings.no_presence_data),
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
private fun formatHourLabel(epochSeconds: Long): String {
    val time = Instant.fromEpochSeconds(epochSeconds)
        .toLocalDateTime(TimeZone.currentSystemDefault())
        .time
    return "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
}

private fun buildTickLabels(fromEpochSeconds: Long, toEpochSeconds: Long): List<String> {
    val mid = (fromEpochSeconds + toEpochSeconds) / 2
    return listOf(
        formatHourLabel(fromEpochSeconds),
        formatHourLabel(mid),
        formatHourLabel(toEpochSeconds),
    )
}

private const val UNKNOWN_STATE = -1

private fun Long.floorToHourEpoch(): Long = (this / 3600L) * 3600L

private fun Long.ceilToHourEpoch(): Long {
    val floored = floorToHourEpoch()
    return if (this == floored) this else floored + 3600L
}

/**
 * Takes the palette explicitly rather than reading it from the theme, because
 * the callers resolve whole runs of states inside `remember` blocks where a
 * @Composable read is not available. Get it from [personaColors] at the top of
 * the composable and pass it down.
 */
internal fun personaStateColor(
    state: Int,
    palette: PersonaColors,
    unknownColor: Color,
): Color = when (state) {
    1 -> palette.online
    2 -> palette.busy
    3 -> palette.away
    4 -> palette.snooze
    5 -> palette.lookingToTrade
    6 -> palette.lookingToPlay
    0 -> palette.offline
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
