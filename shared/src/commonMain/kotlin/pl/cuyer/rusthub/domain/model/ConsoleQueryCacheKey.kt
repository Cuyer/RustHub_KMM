package pl.cuyer.rusthub.domain.model

/**
 * The offline cache key for one console list query. Every filter is spelled out, an unset one
 * as an empty value, so two queries share cached rows only when they ask for the same servers.
 */
fun ConsoleQuery.toCacheKey(): String = buildString {
    append("console|tab=").append(tab.name)
    append("|region=").append(region?.name.orEmpty())
    append("|platform=").append(platform?.name.orEmpty())
    append("|official=").append(official?.toString().orEmpty())
    append("|teamLimit=").append(teamLimit?.toString().orEmpty())
    append("|pve=").append(pve?.toString().orEmpty())
    append("|search=").append(name?.trim()?.lowercase().orEmpty())
    append("|order=").append(order.name)
}

/** SQL LIKE pattern matching every cached key of [tab], whatever its filters. */
fun ConsoleListTab.cacheKeyPattern(): String = "console|tab=$name|%"
