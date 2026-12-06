package pl.cuyer.rusthub.domain.model

/**
 * FCM topics the client can subscribe to.
 *
 * Topics are used for broadcasts that are identical for everyone, so the
 * backend sends one message instead of fanning out per device token. Per-server
 * wipe alerts already work this way, but their topic membership is managed
 * server-side (the topic name is the server id); these are client-managed
 * because they follow a local opt-in.
 */
enum class FcmTopic(val topicName: String) {
    /** Sent a day before the monthly force wipe. */
    FORCE_WIPE_24H("force_wipe_24h_v2"),

    /** Sent an hour before, for people who want a final nudge. */
    FORCE_WIPE_1H("force_wipe_1h_v2"),
    ;

    companion object {
        /**
         * The pre-v2 topics. Their broadcasts carry an English duration ("24h") that
         * older apps drop into a translated sentence; v2 adds `minutes` so the app can
         * pick a whole localized plural. Every membership change leaves these, so an
         * upgraded install never receives both.
         */
        val legacyTopicNames: Set<String> = setOf("force_wipe_24h", "force_wipe_1h")

        /** Topic name to whether this install belongs to it: legacy always off. */
        fun membershipFor(enabled: Boolean): List<Pair<String, Boolean>> =
            legacyTopicNames.map { it to false } + entries.map { it.topicName to enabled }
    }
}
