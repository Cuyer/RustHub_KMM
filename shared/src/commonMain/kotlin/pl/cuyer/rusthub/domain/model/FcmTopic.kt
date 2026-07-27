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
    FORCE_WIPE_24H("force_wipe_24h"),

    /** Sent an hour before, for people who want a final nudge. */
    FORCE_WIPE_1H("force_wipe_1h"),
}
