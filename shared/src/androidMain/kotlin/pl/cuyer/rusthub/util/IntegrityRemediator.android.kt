package pl.cuyer.rusthub.util

import android.content.Context
import com.google.android.play.core.integrity.IntegrityDialogRequest
import com.google.android.play.core.integrity.IntegrityManager
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.IntegrityServiceException
import com.google.android.play.core.integrity.model.IntegrityDialogResponseCode
import com.google.android.play.core.integrity.model.IntegrityDialogTypeCode
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException

/**
 * Play Integrity's `GET_INTEGRITY` dialog for an error Play says it can fix.
 *
 * Firebase App Check calls the classic `IntegrityManager`, so the error is an
 * `IntegrityServiceException`; the provider keeps it on the failure only when
 * `isRemediable()` (`AppCheckTokenProvider.fromIntegrityException`). The
 * dialog has to be built from that very exception.
 *
 * Verdict-based dialogs (`GET_LICENSED`, `CLOSE_*_ACCESS_RISK`) are out of
 * reach: Google leaves the choice of those to a server that reads the
 * decrypted verdict, and Firebase App Check never shows the verdict to us.
 */
actual class IntegrityRemediator(
    private val context: Context,
    private val activityProvider: ActivityProvider,
) {
    private val integrityManager: IntegrityManager by lazy {
        IntegrityManagerFactory.create(context.applicationContext)
    }

    actual suspend fun remediate(error: AppCheckUnavailableException): IntegrityRemediationResult {
        val integrityError = error.integrityServiceException()
            ?: return unavailable("no_integrity_error reason=${error.reason.code}")
        // The dialog must be seen, so only an Activity in front will do: a
        // backgrounded app or a foreign Activity on top gets the usual error.
        val activity = activityProvider.resumedActivity()
            ?: return unavailable("no_resumed_activity")
        return try {
            val request = IntegrityDialogRequest.builder()
                .setActivity(activity)
                .setTypeCode(IntegrityDialogTypeCode.GET_INTEGRITY)
                .setIntegrityResponse(
                    IntegrityDialogRequest.IntegrityResponse.ExceptionDetails(integrityError)
                )
                .build()
            when (val code = integrityManager.showDialog(request).await()) {
                IntegrityDialogResponseCode.DIALOG_SUCCESSFUL -> {
                    // The caller retries sign-in right away, and Google's sheet
                    // needs our Activity in front. Play's own Activity is still
                    // closing when this result arrives, so wait for ours. A
                    // timeout is still a fix: the retry then fails as it would
                    // have, with the usual error.
                    val back = activityProvider.awaitResumedActivity(RESUME_WAIT_MILLIS)
                    outcome(
                        IntegrityRemediationResult.FIXED,
                        "fixed",
                        "code=$code resumed=${back != null}",
                    )
                }
                IntegrityDialogResponseCode.DIALOG_CANCELLED ->
                    outcome(IntegrityRemediationResult.CANCELLED, "cancelled", "code=$code")
                else -> unavailable("code=$code")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A dialog that cannot be shown must never turn a failed sign-in
            // into a crash; the screen falls back to its usual error.
            unavailable("show_failed:${e::class.simpleName}", e)
        }
    }

    private fun AppCheckUnavailableException.integrityServiceException():
        IntegrityServiceException? {
        var next: Throwable? = cause
        var depth = 0
        while (next != null && depth < MAX_CAUSE_DEPTH) {
            val current = next
            if (current is IntegrityServiceException) return current
            // A self-referencing cause is legal and would spin forever.
            next = current.cause?.takeIf { it !== current }
            depth++
        }
        return null
    }

    private fun unavailable(detail: String, throwable: Throwable? = null) =
        outcome(IntegrityRemediationResult.UNAVAILABLE, "unavailable", detail, throwable)

    /**
     * Logs and returns [result]. [label] is spelled out rather than read from
     * the enum's name, which R8 may rename in release builds.
     */
    private fun outcome(
        result: IntegrityRemediationResult,
        label: String,
        detail: String,
        throwable: Throwable? = null,
    ): IntegrityRemediationResult {
        val message = "[app_check_diag] remediation outcome=$label detail=$detail"
        Napier.w(tag = TAG, message = message, throwable = throwable)
        CrashReporter.log(message)
        return result
    }

    private companion object {
        const val TAG = "app_check_diag"

        /** Depth cap so a pathological cause chain cannot spin the loop. */
        const val MAX_CAUSE_DEPTH = 8

        /**
         * How long a fix waits for our Activity to be back in front. Play's
         * Activity finishes in well under a second; this only bounds a case
         * where the user left the app instead.
         */
        const val RESUME_WAIT_MILLIS = 3_000L
    }
}
