package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.domain.model.FcmTopic
import pl.cuyer.rusthub.domain.repository.user.UserPreferencesRepository
import pl.cuyer.rusthub.util.TopicSubscriber

/**
 * Re-asserts topic membership at startup.
 *
 * FCM topic subscriptions are per-installation and can be lost - app data
 * cleared, token rotated, restore onto a new device - while the local opt-in
 * survives. Re-subscribing on launch keeps the two from drifting apart.
 * Firebase de-duplicates, so repeating this is cheap.
 */
class SyncForceWipeTopicsUseCase(
    private val repository: UserPreferencesRepository,
    private val topicSubscriber: TopicSubscriber,
) {
    suspend operator fun invoke() {
        val enabled = repository.userPreferences.first().forceWipeReminders
        FcmTopic.entries.forEach { topic ->
            if (enabled) {
                topicSubscriber.subscribe(topic.topicName)
            } else {
                topicSubscriber.unsubscribe(topic.topicName)
            }
        }
    }
}
