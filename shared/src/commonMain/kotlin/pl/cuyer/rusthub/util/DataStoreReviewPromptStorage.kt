package pl.cuyer.rusthub.util

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.UserPreferencesProto

class DataStoreReviewPromptStorage(
    private val userPreferences: DataStore<UserPreferencesProto>,
) : ReviewPromptStorage {
    override suspend fun getState(): ReviewPromptState {
        val preferences = userPreferences.data.first()
        return ReviewPromptState(
            positiveInteractionCount = preferences.reviewPositiveInteractionCount,
            lastPromptEpochMillis = preferences.reviewLastPromptEpochMillis,
            optedOut = preferences.reviewOptedOut,
        )
    }

    override suspend fun setState(state: ReviewPromptState) {
        userPreferences.updateData {
            it.copy(
                reviewPositiveInteractionCount = state.positiveInteractionCount,
                reviewLastPromptEpochMillis = state.lastPromptEpochMillis,
                reviewOptedOut = state.optedOut,
            )
        }
    }
}
