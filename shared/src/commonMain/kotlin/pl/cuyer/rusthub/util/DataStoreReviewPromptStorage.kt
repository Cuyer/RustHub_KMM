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
            lastReviewRequestEpochMillis = preferences.reviewLastRequestEpochMillis,
            lastReviewRequestVersionName = preferences.reviewLastRequestVersionName,
            lastReviewRequestSuppressed = preferences.reviewLastRequestSuppressed,
        )
    }

    override suspend fun setState(state: ReviewPromptState) {
        userPreferences.updateData {
            it.copy(
                reviewPositiveInteractionCount = state.positiveInteractionCount,
                reviewLastRequestEpochMillis = state.lastReviewRequestEpochMillis,
                reviewLastRequestVersionName = state.lastReviewRequestVersionName,
                reviewLastRequestSuppressed = state.lastReviewRequestSuppressed,
            )
        }
    }
}

