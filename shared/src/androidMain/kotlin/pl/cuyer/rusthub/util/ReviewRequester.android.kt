package pl.cuyer.rusthub.util

import android.app.Activity
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewManagerFactory
import com.google.android.play.core.review.testing.FakeReviewManager
import io.github.aakira.napier.Napier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual class ReviewRequester(private val activityProvider: ActivityProvider) {
    actual suspend fun requestReview(): Boolean = requestReviewInternal { activity ->
        val manager = ReviewManagerFactory.create(activity)
        val request = manager.requestReview()
        manager.launchReview(activity, request)
    }

    actual suspend fun requestTestReview(): Boolean = requestReviewInternal { activity ->
        val manager = FakeReviewManager(activity)
        val request = manager.requestReview()
        manager.launchReview(activity, request)
        Napier.i(
            tag = TAG,
            message = "FakeReviewManager flow completed; debug builds never display the dialog",
        )
    }

    private suspend fun requestReviewInternal(
        requestReview: suspend (Activity) -> Unit,
    ): Boolean = withContext(Dispatchers.Main.immediate) {
        val activity = activityProvider.currentActivity()
            ?.takeUnless { it.isFinishing || it.isDestroyed }
            ?: return@withContext false

        runCatching {
            requestReview(activity)
            true
        }.getOrElse { throwable ->
            throwable.rethrowIfCancellation()
            Napier.w(tag = TAG, message = "Failed to launch in-app review: ${throwable.message}")
            false
        }
    }

    private companion object {
        const val TAG = "ReviewRequester"
    }
}
