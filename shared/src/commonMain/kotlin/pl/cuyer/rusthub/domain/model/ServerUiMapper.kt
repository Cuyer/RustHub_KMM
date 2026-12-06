@file:OptIn(ExperimentalTime::class)

package pl.cuyer.rusthub.domain.model

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.presentation.model.DetailUi
import pl.cuyer.rusthub.presentation.model.ServerInfoUi
import pl.cuyer.rusthub.presentation.model.ServerListItemUi
import pl.cuyer.rusthub.util.formatLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.biweekly
import pl.cuyer.rusthub.cycle
import pl.cuyer.rusthub.daily
import pl.cuyer.rusthub.days
import pl.cuyer.rusthub.days_ago
import pl.cuyer.rusthub.hours_ago
import pl.cuyer.rusthub.in_days
import pl.cuyer.rusthub.in_hours
import pl.cuyer.rusthub.in_minutes
import pl.cuyer.rusthub.map
import pl.cuyer.rusthub.minutes_ago
import pl.cuyer.rusthub.modded
import pl.cuyer.rusthub.monthly
import pl.cuyer.rusthub.no
import pl.cuyer.rusthub.official
import pl.cuyer.rusthub.players
import pl.cuyer.rusthub.ranking
import pl.cuyer.rusthub.soon
import pl.cuyer.rusthub.twice_weekly
import pl.cuyer.rusthub.weekly
import pl.cuyer.rusthub.weeks_ago
import pl.cuyer.rusthub.wipe
import pl.cuyer.rusthub.yes
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.plural
import kotlin.time.ExperimentalTime

fun ServerInfo.toUiModel(stringProvider: StringProvider): ServerInfoUi {
    return ServerInfoUi(
        id = id,
        name = name,
        wipe = wipe,
        ranking = ranking,
        modded = modded,
        playerCount = playerCount,
        serverCapacity = serverCapacity,
        mapName = mapName,
        cycle = cycle,
        serverFlag = serverFlag,
        region = region,
        maxGroup = maxGroup,
        difficulty = difficulty,
        wipeSchedule = wipeSchedule,
        isOfficial = isOfficial,
        serverIp = serverIp,
        mapImage = mapImage,
        description = description,
        serverStatus = serverStatus,
        wipeType = wipeType,
        blueprints = blueprints,
        kits = kits,
        decay = decay,
        upkeep = upkeep,
        rates = rates,
        seed = seed,
        mapSize = mapSize,
        monuments = monuments,
        averageFps = averageFps,
        lastWipe = wipe?.let { formatLastWipe(it, stringProvider) },
        nextWipe = nextWipe?.let { formatNextWipe(it, stringProvider) },
        nextMapWipe = nextMapWipe?.let { formatNextWipe(it, stringProvider) },
        pve = pve,
        website = website,
        isPremium = isPremium,
        mapUrl = mapUrl,
        headerImage = headerImage,
        isFavorite = isFavorite,
        isSubscribed = isSubscribed
    )
}

/**
 * Pre-resolved localized strings used by [toServerListItemUi]. Constructing a single
 * instance per ViewModel and reusing it for every server row removes ~14 resource
 * lookups per row — those lookups go through the moko-resources pipeline (which on
 * Android dispatches into the system Resources lookup) and are not free.
 *
 * It also pre-computes the sort order for the detail list, replacing the per-row
 * `sortedBy(DetailUi::title)` (string comparison sort) with a fixed ordering computed
 * once per locale.
 */
class ServerListLocalizedStrings(stringProvider: StringProvider) {
    val stringProvider: StringProvider = stringProvider
    val daily: String = stringProvider.get(SharedRes.strings.daily)
    val twiceWeekly: String = stringProvider.get(SharedRes.strings.twice_weekly)
    val weekly: String = stringProvider.get(SharedRes.strings.weekly)
    val biweekly: String = stringProvider.get(SharedRes.strings.biweekly)
    val monthly: String = stringProvider.get(SharedRes.strings.monthly)
    val official: String = stringProvider.get(SharedRes.strings.official)
    /** Suffix used in labels like "FORCED wipe". */
    val wipeLabelSuffix: String = stringProvider.get(SharedRes.strings.wipe)

    /** Detail titles indexed by [DetailKey.ordinal]. */
    val detailTitles: Array<String> = arrayOf(
        stringProvider.get(SharedRes.strings.wipe).trim(),
        stringProvider.get(SharedRes.strings.ranking),
        stringProvider.get(SharedRes.strings.cycle),
        stringProvider.get(SharedRes.strings.players),
        stringProvider.get(SharedRes.strings.map),
        stringProvider.get(SharedRes.strings.modded)
    )

    val daysSuffix: String = stringProvider.get(SharedRes.strings.days).trim()
    val yes: String = stringProvider.get(SharedRes.strings.yes)
    val no: String = stringProvider.get(SharedRes.strings.no)

    /**
     * Order in which detail slots should be emitted, computed once by sorting
     * [detailTitles] alphabetically. Used to preserve the previous "sorted by
     * localized title" UX without paying the sort cost per row.
     */
    val detailKeyOrder: IntArray = detailTitles
        .withIndex()
        .sortedBy { it.value }
        .map { it.index }
        .toIntArray()
}

private enum class DetailKey { WIPE, RANKING, CYCLE, PLAYERS, MAP, MODDED }

fun ServerInfo.toServerListItemUi(strings: ServerListLocalizedStrings): ServerListItemUi {
    val slots: Array<DetailUi?> = arrayOfNulls(strings.detailTitles.size)

    wipe?.let { wipeInstant ->
        slots[DetailKey.WIPE.ordinal] = DetailUi(
            title = strings.detailTitles[DetailKey.WIPE.ordinal],
            value = wipeInstant.toRelativeWipeText(strings.stringProvider)
        )
    }
    ranking?.let {
        slots[DetailKey.RANKING.ordinal] = DetailUi(
            title = strings.detailTitles[DetailKey.RANKING.ordinal],
            value = it.toInt().toString()
        )
    }
    cycle?.let {
        slots[DetailKey.CYCLE.ordinal] = DetailUi(
            title = strings.detailTitles[DetailKey.CYCLE.ordinal],
            value = "~ ${it.asTwoDecimalString()} ${strings.daysSuffix}"
        )
    }
    serverCapacity?.let {
        slots[DetailKey.PLAYERS.ordinal] = DetailUi(
            title = strings.detailTitles[DetailKey.PLAYERS.ordinal],
            value = "${playerCount ?: 0}/$it"
        )
    }
    mapName?.let {
        slots[DetailKey.MAP.ordinal] = DetailUi(
            title = strings.detailTitles[DetailKey.MAP.ordinal],
            value = it.name
        )
    }
    modded?.let {
        slots[DetailKey.MODDED.ordinal] = DetailUi(
            title = strings.detailTitles[DetailKey.MODDED.ordinal],
            value = if (it) strings.yes else strings.no
        )
    }

    val orderedDetails = buildList(slots.size) {
        for (idx in strings.detailKeyOrder) {
            slots[idx]?.let { add(it) }
        }
    }.toImmutableList()

    val labels = buildList {
        wipeSchedule?.let {
            add(when (it) {
                WipeSchedule.DAILY -> strings.daily
                WipeSchedule.TWICE_WEEKLY -> strings.twiceWeekly
                WipeSchedule.WEEKLY -> strings.weekly
                WipeSchedule.BIWEEKLY -> strings.biweekly
                WipeSchedule.MONTHLY -> strings.monthly
            })
        }
        difficulty?.let { add(it.name) }
        if (isOfficial == true) add(strings.official)
        wipeType?.takeIf { it != WipeType.UNKNOWN }?.let {
            add("${it.name} ${strings.wipeLabelSuffix}")
        }
    }.toImmutableList()

    return ServerListItemUi(
        id = id,
        name = name.orEmpty(),
        serverIp = serverIp,
        flag = serverFlag,
        isOnline = serverStatus == ServerStatus.ONLINE,
        isVerified = isPremium == true,
        labels = labels,
        details = orderedDetails,
        isFavourite = isFavorite == true,
        isSubscribed = isSubscribed == true
    )
}

/**
 * Backwards-compatible overload — creates a fresh [ServerListLocalizedStrings] per
 * call. Hot paths (paging) should use the cached overload directly.
 */
fun ServerInfo.toServerListItemUi(stringProvider: StringProvider): ServerListItemUi =
    toServerListItemUi(ServerListLocalizedStrings(stringProvider))

private fun Instant.toRelativeWipeText(stringProvider: StringProvider): String {
    val now = Clock.System.now()
    val duration = now - this
    val minutesAgo = duration.inWholeMinutes

    return when (minutesAgo) {
        in 0..60 -> stringProvider.plural(SharedRes.plurals.minutes_ago, minutesAgo)
        in 61..1440 -> stringProvider.plural(SharedRes.plurals.hours_ago, minutesAgo / 60)
        in 1441..10080 -> stringProvider.plural(SharedRes.plurals.days_ago, minutesAgo / 1440)
        else -> stringProvider.plural(SharedRes.plurals.weeks_ago, minutesAgo / 10080)
    }
}

private fun Double.asTwoDecimalString(): String {
    return (kotlin.math.round(this * 100) / 100).toString()
        .let {
            if (!it.contains(".")) "$it.00"
            else it.padEnd(it.indexOf('.') + 3, '0')
        }
}

fun formatLastWipe(
    wipeInstant: Instant,
    stringProvider: StringProvider,
): String {
    val now = Clock.System.now()
    val duration = now - wipeInstant
    val localDateTime = wipeInstant.toLocalDateTime(TimeZone.currentSystemDefault())
    val formattedDate = formatLocalDateTime(localDateTime)

    val timeAgo = when {
        duration.inWholeDays >= 1 ->
            stringProvider.plural(SharedRes.plurals.days_ago, duration.inWholeDays)
        duration.inWholeHours >= 1 ->
            stringProvider.plural(SharedRes.plurals.hours_ago, duration.inWholeHours)
        else ->
            stringProvider.plural(SharedRes.plurals.minutes_ago, duration.inWholeMinutes)
    }

    return "$formattedDate ($timeAgo)"
}

fun formatNextWipe(
    wipeInstant: Instant,
    stringProvider: StringProvider,
): String {
    val now = Clock.System.now()
    val duration = wipeInstant - now
    val localDateTime = wipeInstant.toLocalDateTime(TimeZone.currentSystemDefault())
    val formattedDate = formatLocalDateTime(localDateTime)

    val inTime = when {
        duration.inWholeDays >= 1 ->
            stringProvider.plural(SharedRes.plurals.in_days, duration.inWholeDays)
        duration.inWholeHours >= 1 ->
            stringProvider.plural(SharedRes.plurals.in_hours, duration.inWholeHours)
        duration.inWholeMinutes >= 0 ->
            stringProvider.plural(SharedRes.plurals.in_minutes, duration.inWholeMinutes)
        else -> stringProvider.get(SharedRes.strings.soon)
    }

    return "$formattedDate ($inTime)"
}
