package pl.cuyer.rusthub.domain.usecase

import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import pl.cuyer.rusthub.domain.model.FcmTopic
import pl.cuyer.rusthub.domain.model.UserPreferences
import pl.cuyer.rusthub.domain.repository.user.UserPreferencesRepository
import pl.cuyer.rusthub.util.TopicSubscriber
import kotlin.test.Test
import kotlin.test.assertEquals

class ForceWipeTopicsUseCaseTest {
    private val subscriber = mockk<TopicSubscriber>(relaxed = true)
    private val repository = mockk<UserPreferencesRepository>(relaxed = true)

    private fun syncWith(enabled: Boolean) = runTest {
        every { repository.userPreferences } returns flowOf(UserPreferences(forceWipeReminders = enabled))
        SyncForceWipeTopicsUseCase(repository, subscriber)()
    }

    @Test
    fun topicsAreTheV2NamesAndTheOldOnesAreLegacy() {
        assertEquals(listOf("force_wipe_24h_v2", "force_wipe_1h_v2"), FcmTopic.entries.map { it.topicName })
        assertEquals(setOf("force_wipe_24h", "force_wipe_1h"), FcmTopic.legacyTopicNames)
    }

    @Test
    fun syncEnabledJoinsV2AndAlwaysLeavesLegacy() {
        syncWith(enabled = true)
        verify { subscriber.subscribe("force_wipe_24h_v2") }
        verify { subscriber.subscribe("force_wipe_1h_v2") }
        verify { subscriber.unsubscribe("force_wipe_24h") }
        verify { subscriber.unsubscribe("force_wipe_1h") }
        verify(exactly = 0) { subscriber.subscribe("force_wipe_24h") }
        verify(exactly = 0) { subscriber.subscribe("force_wipe_1h") }
    }

    @Test
    fun syncDisabledLeavesV2AndLegacy() {
        syncWith(enabled = false)
        listOf("force_wipe_24h_v2", "force_wipe_1h_v2", "force_wipe_24h", "force_wipe_1h").forEach { topic ->
            verify { subscriber.unsubscribe(topic) }
        }
        verify(exactly = 0) { subscriber.subscribe(any()) }
    }

    @Test
    fun settingRemindersStoresThePreferenceAndAppliesTheSameMembership() = runTest {
        val useCase = SetForceWipeRemindersUseCase(repository, subscriber)
        useCase(true)
        coVerify { repository.setForceWipeReminders(true) }
        verify { subscriber.subscribe("force_wipe_24h_v2") }
        verify { subscriber.subscribe("force_wipe_1h_v2") }
        verify { subscriber.unsubscribe("force_wipe_24h") }
        verify { subscriber.unsubscribe("force_wipe_1h") }

        useCase(false)
        coVerify { repository.setForceWipeReminders(false) }
        verify { subscriber.unsubscribe("force_wipe_24h_v2") }
        verify { subscriber.unsubscribe("force_wipe_1h_v2") }
        verify(exactly = 0) { subscriber.subscribe("force_wipe_24h") }
        verify(exactly = 0) { subscriber.subscribe("force_wipe_1h") }
    }
}
