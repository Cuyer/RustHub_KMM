package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.StoreKit.SKStoreReviewController

actual class ReviewRequester {
    actual suspend fun requestReview(): Boolean = requestReviewInternal()

    actual suspend fun requestTestReview(): Boolean = requestReviewInternal()

    private suspend fun requestReviewInternal(): Boolean = withContext(Dispatchers.Main) {
        runCatching {
            SKStoreReviewController.requestReview()
            true
        }.getOrElse { throwable ->
            Napier.w(tag = TAG, message = "Failed to launch in-app review: ${throwable.message}")
            false
        }
    }

    private companion object {
        const val TAG = "ReviewRequester"
    }
}
