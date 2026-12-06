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

    /** A console server, by D11 hashId; sent by the console wipe alert. */
    data class ConsoleServer(val hashId: String, val name: String?) : NotificationDeepLink {
        override val path = "$SEGMENT_CONSOLE_SERVER/$hashId"
    }

    data class Raid(val id: String) : NotificationDeepLink {
        override val path = "$SEGMENT_RAID/$id"
    }

    /**
     * The server list, with no server picked.
     *
     * The one broadcast notification - the monthly force wipe - has no server
     * to target, and the list is where a player who has just been wiped goes to
     * choose the next one.
     */
    data object Servers : NotificationDeepLink {
        override val path = SEGMENT_SERVERS
    }

    companion object {
        const val SCHEME = "rusthub"
        const val HOST = "open"
        const val SEGMENT_SERVER = "server"
        const val SEGMENT_SERVERS = "servers"
        const val SEGMENT_RAID = "raid"
        const val SEGMENT_CONSOLE_SERVER = "console-server"
        const val QUERY_NAME = "name"

        /**
         * Parses a `rusthub://open/server/{id}?name=...`,
         * `rusthub://open/console-server/{hashId}?name=...`, `rusthub://open/raid/{id}`
         * or `rusthub://open/servers` URI.
         *
         * @param segments path segments after the host, already decoded.
         * @param name value of the optional `name` query parameter.
         */
        fun fromPathSegments(segments: List<String>, name: String? = null): NotificationDeepLink? {
            val type = segments.getOrNull(0) ?: return null
            // Checked before the id is demanded: this is the one target that
            // names no entity, so requiring a second segment would drop it.
            if (type == SEGMENT_SERVERS) return Servers
            val id = segments.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
            return when (type) {
                SEGMENT_SERVER -> id.toLongOrNull()?.let { Server(it, name) }
                SEGMENT_RAID -> Raid(id)
                SEGMENT_CONSOLE_SERVER -> ConsoleServer(id, name)
                else -> null
            }
        }
    }
}
