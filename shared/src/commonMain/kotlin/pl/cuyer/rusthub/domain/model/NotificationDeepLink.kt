package pl.cuyer.rusthub.domain.model

/**
 * Where a notification should take the user when tapped.
 *
 * Deliberately a domain type rather than an `AppDestination`: the presenters
 * live in `util/` and resolving the destination is the host's job, so this
 * keeps the notification layer independent of the navigation contract.
 *
 * The backend sends stable ids (`serverId`, `raidId`) rather than a serialized
 * destination, so the client owns the mapping and old payloads keep working.
 */
sealed interface NotificationDeepLink {

    /** Path segment used in the `rusthub://open/...` URI. */
    val path: String

    data class Server(val id: Long, val name: String?) : NotificationDeepLink {
        override val path = "$SEGMENT_SERVER/$id"
    }

    data class Raid(val id: String) : NotificationDeepLink {
        override val path = "$SEGMENT_RAID/$id"
    }

    companion object {
        const val SCHEME = "rusthub"
        const val HOST = "open"
        const val SEGMENT_SERVER = "server"
        const val SEGMENT_RAID = "raid"
        const val QUERY_NAME = "name"

        /**
         * Parses a `rusthub://open/server/{id}?name=...` or
         * `rusthub://open/raid/{id}` URI.
         *
         * @param segments path segments after the host, already decoded.
         * @param name value of the optional `name` query parameter.
         */
        fun fromPathSegments(segments: List<String>, name: String? = null): NotificationDeepLink? {
            val type = segments.getOrNull(0) ?: return null
            val id = segments.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
            return when (type) {
                SEGMENT_SERVER -> id.toLongOrNull()?.let { Server(it, name) }
                SEGMENT_RAID -> Raid(id)
                else -> null
            }
        }
    }
}
