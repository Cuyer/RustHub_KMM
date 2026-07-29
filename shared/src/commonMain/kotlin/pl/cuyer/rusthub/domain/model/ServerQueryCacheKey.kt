package pl.cuyer.rusthub.domain.model

@OptIn(kotlin.time.ExperimentalTime::class)
fun ServerQuery.toCacheKey(searchQuery: String?): String {
    val normalizedSearch = searchQuery?.trim()?.lowercase().orEmpty()
    return buildString {
        append("search=")
        append(normalizedSearch)
        append("|ranking=")
        append(ranking?.toString().orEmpty())
        append("|modded=")
        append(modded?.toString().orEmpty())
        append("|playerCount=")
        append(playerCount?.toString().orEmpty())
        append("|map=")
        append(map?.name.orEmpty())
        append("|flag=")
        append(flag?.name.orEmpty())
        append("|region=")
        append(region?.name.orEmpty())
        append("|groupLimit=")
        append(groupLimit?.toString().orEmpty())
        append("|difficulty=")
        append(difficulty?.name.orEmpty())
        append("|wipeSchedule=")
        append(wipeSchedule?.name.orEmpty())
        append("|official=")
        append(official?.toString().orEmpty())
        append("|order=")
        append(orders.joinToString(",") { it.name })
        append("|filter=")
        append(filter.name)
    }
}
