package pl.cuyer.rusthub.domain.model

/** What the item list is asked for. Polish has no catalog, so callers pass English for it. */
data class ItemQuery(
    val language: Language,
    val category: ItemCategory? = null,
    val search: String? = null,
) {
    /**
     * The words an item has to contain, all of them. Split the way the API splits them
     * (`buildNameFilter` in the backend's ItemsService), so the cache finds what the server does.
     */
    val tokens: List<String> = search.orEmpty()
        .trim()
        .take(MAX_SEARCH_LENGTH)
        .lowercase()
        .map { if (it.isLetterOrDigit() || it == '.') it else ' ' }
        .joinToString("")
        .split(' ')
        .filter { it.isNotEmpty() }
        .distinct()
        .take(MAX_TOKENS)

    /** Identifies this query's pagination and search hits in the cache. */
    val cacheKey: String = "${language.name}|${category?.name ?: "*"}|${tokens.joinToString(" ")}"

    private companion object {
        const val MAX_SEARCH_LENGTH = 80
        const val MAX_TOKENS = 6
    }
}
