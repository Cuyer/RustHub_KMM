package pl.cuyer.rusthub.ui.feature.console

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.asia
import pl.cuyer.rusthub.biweekly
import pl.cuyer.rusthub.crossplay
import pl.cuyer.rusthub.daily
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleRegion
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.WipeSchedule
import pl.cuyer.rusthub.europe
import pl.cuyer.rusthub.group_duo
import pl.cuyer.rusthub.group_quad
import pl.cuyer.rusthub.group_solo
import pl.cuyer.rusthub.group_trio
import pl.cuyer.rusthub.monthly
import pl.cuyer.rusthub.north_america
import pl.cuyer.rusthub.oceania
import pl.cuyer.rusthub.official
import pl.cuyer.rusthub.playstation
import pl.cuyer.rusthub.pve
import pl.cuyer.rusthub.south_america
import pl.cuyer.rusthub.twice_weekly
import pl.cuyer.rusthub.weekly
import pl.cuyer.rusthub.xbox

@Composable
internal fun ConsolePlatform.label(): String = stringResource(
    when (this) {
        ConsolePlatform.PSN -> SharedRes.strings.playstation
        ConsolePlatform.XBL -> SharedRes.strings.xbox
        ConsolePlatform.CROSSPLAY -> SharedRes.strings.crossplay
    }
)

@Composable
internal fun ConsoleRegion.label(): String = stringResource(
    when (this) {
        ConsoleRegion.NORTH_AMERICA -> SharedRes.strings.north_america
        ConsoleRegion.EUROPE -> SharedRes.strings.europe
        ConsoleRegion.OCEANIA -> SharedRes.strings.oceania
        ConsoleRegion.ASIA -> SharedRes.strings.asia
        ConsoleRegion.SOUTH_AMERICA -> SharedRes.strings.south_america
    }
)

/** Solo to quad by name, the way the in-game browser shows them; anything larger as a number. */
@Composable
internal fun teamLimitLabel(limit: Int): String = when (limit) {
    1 -> stringResource(SharedRes.strings.group_solo)
    2 -> stringResource(SharedRes.strings.group_duo)
    3 -> stringResource(SharedRes.strings.group_trio)
    4 -> stringResource(SharedRes.strings.group_quad)
    else -> limit.toString()
}

@Composable
internal fun WipeSchedule.label(): String = stringResource(
    when (this) {
        WipeSchedule.DAILY -> SharedRes.strings.daily
        WipeSchedule.TWICE_WEEKLY -> SharedRes.strings.twice_weekly
        WipeSchedule.WEEKLY -> SharedRes.strings.weekly
        WipeSchedule.BIWEEKLY -> SharedRes.strings.biweekly
        WipeSchedule.MONTHLY -> SharedRes.strings.monthly
    }
)

/** "2x", "1.5x": a multiplier as the server names it. */
internal fun Double.rateLabel(): String {
    val rounded = kotlin.math.round(this * 10) / 10
    val text = if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
    return "${text}x"
}

/** Platform first, then what kind of server it is: the chips a row and its details share. */
@Composable
internal fun ConsoleServer.chips(): ImmutableList<String> {
    val official = stringResource(SharedRes.strings.official)
    val pveLabel = stringResource(SharedRes.strings.pve)
    val platformLabel = platform.label()
    return buildList {
        add(platformLabel)
        if (this@chips.official) add(official)
        if (pve) add(pveLabel)
        difficulty?.let { add(it.name) }
    }.toImmutableList()
}
