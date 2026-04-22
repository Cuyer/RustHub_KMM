package pl.cuyer.rusthub.data.network.steam

internal object SteamCommunitySearchParser {
    private const val STEAM_ID64_BASE = 76561197960265728L
    private val miniProfileRegex = Regex("""data-miniprofile="(\d+)"""")
    private val sessionIdRegex = Regex("""g_sessionID\s*=\s*"([^"]+)"""")

    fun parseSteamIds(html: String, limit: Int = DEFAULT_LIMIT): List<String> {
        return miniProfileRegex
            .findAll(html)
            .mapNotNull { match ->
                match.groupValues.getOrNull(1)
                    ?.toLongOrNull()
                    ?.let { accountId -> STEAM_ID64_BASE + accountId }
                    ?.toString()
            }
            .distinct()
            .take(limit)
            .toList()
    }

    fun parseSessionId(html: String): String? {
        return sessionIdRegex.find(html)?.groupValues?.getOrNull(1)
    }

    private const val DEFAULT_LIMIT = 20
}
