package pl.cuyer.rusthub.domain.usecase

import pl.cuyer.rusthub.domain.model.FcmTopic
import pl.cuyer.rusthub.domain.repository.user.UserPreferencesRepository
import pl.cuyer.rusthub.util.TopicSubscriber

/**
 * Opts in or out of the monthly force-wipe broadcasts.
 *
 * Topic membership is client-managed here rather than server-side (as per-server
 * wipe alerts are), because the broadcast is identical for everyone and the only
 * thing that varies is whether this device wants it.
 */
class SetForceWipeRemindersUseCase(
    private val repository: UserPreferencesRepository,
    private val topicSubscriber: TopicSubscriber,
) {
    suspend operator fun invoke(enabled: Boolean) {
        repository.setForceWipeReminders(enabled)
        FcmTopic.entries.forEach { topic ->
            if (enabled) {
                topicSubscriber.subscribe(topic.topicName)
            } else {
                topicSubscriber.unsubscribe(topic.topicName)
            }
        }
    }
}
