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
import pl.cuyer.rusthub.util.StringProvider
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

fun ServerInfo.toServerListItemUi(stringProvider: StringProvider): ServerListItemUi {
    return ServerListItemUi(
        id = id,
        name = name.orEmpty(),
        serverIp = serverIp,
        flag = serverFlag,
        isOnline = serverStatus == ServerStatus.ONLINE,
        labels = createListLabels(stringProvider).toImmutableList(),
        details = createListDetails(stringProvider)
            .sortedBy(DetailUi::title)
            .toImmutableList()
    )
}

private fun ServerInfo.createListLabels(stringProvider: StringProvider): List<String> {
    return buildList {
        wipeSchedule?.let {
            val text = when (it) {
                WipeSchedule.WEEKLY -> stringProvider.get(SharedRes.strings.weekly)
                WipeSchedule.BIWEEKLY -> stringProvider.get(SharedRes.strings.biweekly)
                WipeSchedule.MONTHLY -> stringProvider.get(SharedRes.strings.monthly)
            }
            add(text)
        }

        difficulty?.let { add(it.name) }

        if (isOfficial == true) {
            add(stringProvider.get(SharedRes.strings.official))
        }

        wipeType?.takeIf { it != WipeType.UNKNOWN }?.let {
            add("${it.name} ${stringProvider.get(SharedRes.strings.wipe)}")
        }
    }
}

private fun ServerInfo.createListDetails(stringProvider: StringProvider): List<DetailUi> {
    return buildList {
        wipe?.let { wipeInstant ->
            add(
                DetailUi(
                    title = stringProvider.get(SharedRes.strings.wipe).trim(),
                    value = wipeInstant.toRelativeWipeText(stringProvider)
                )
            )
        }

        ranking?.let {
            add(
                DetailUi(
                    title = stringProvider.get(SharedRes.strings.ranking),
                    value = it.toInt().toString()
                )
            )
        }

        cycle?.let {
            add(
                DetailUi(
                    title = stringProvider.get(SharedRes.strings.cycle),
                    value = "~ ${it.asTwoDecimalString()} ${stringProvider.get(SharedRes.strings.days).trim()}"
                )
            )
        }

        serverCapacity?.let {
            add(
                DetailUi(
                    title = stringProvider.get(SharedRes.strings.players),
                    value = "${playerCount ?: 0}/$it"
                )
            )
        }

        mapName?.let {
            add(
                DetailUi(
                    title = stringProvider.get(SharedRes.strings.map),
                    value = it.name
                )
            )
        }

        modded?.let {
            add(
                DetailUi(
                    title = stringProvider.get(SharedRes.strings.modded),
                    value = if (it) {
                        stringProvider.get(SharedRes.strings.yes)
                    } else {
                        stringProvider.get(SharedRes.strings.no)
                    }
                )
            )
        }
    }
}

private fun Instant.toRelativeWipeText(stringProvider: StringProvider): String {
    val now = Clock.System.now()
    val duration = now - this
    val minutesAgo = duration.inWholeMinutes

    return when (minutesAgo) {
        in 0..60 -> stringProvider.get(SharedRes.strings.minutes_ago, minutesAgo)
        in 61..1440 -> stringProvider.get(SharedRes.strings.hours_ago, minutesAgo / 60)
        in 1441..10080 -> stringProvider.get(SharedRes.strings.days_ago, minutesAgo / 1440)
        else -> stringProvider.get(SharedRes.strings.weeks_ago, minutesAgo / 10080)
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
            stringProvider.get(SharedRes.strings.days_ago, duration.inWholeDays)
        duration.inWholeHours >= 1 ->
            stringProvider.get(SharedRes.strings.hours_ago, duration.inWholeHours)
        else ->
            stringProvider.get(SharedRes.strings.minutes_ago, duration.inWholeMinutes)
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
            stringProvider.get(SharedRes.strings.in_days, duration.inWholeDays)
        duration.inWholeHours >= 1 ->
            stringProvider.get(SharedRes.strings.in_hours, duration.inWholeHours)
        duration.inWholeMinutes >= 0 ->
            stringProvider.get(SharedRes.strings.in_minutes, duration.inWholeMinutes)
        else -> stringProvider.get(SharedRes.strings.soon)
    }

    return "$formattedDate ($inTime)"
}
