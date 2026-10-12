package pl.cuyer.rusthub.util

import android.app.Activity
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.ktx.requestAppUpdateInfo
import com.google.android.play.core.ktx.requestCompleteUpdate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.restart
import pl.cuyer.rusthub.update_ready
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import com.google.android.play.core.install.model.ActivityResult as PlayUpdateResult

/**
 * Drives Play's in-app update flow.
 *
 * Flexible is the default: Play downloads in the background and the user keeps
 * using the app. It escalates to immediate — which blocks the app until the
 * update is applied — when the release is flagged high priority in the Play
 * Console, or when the user has ignored it for long enough. See [shouldBlock].
 *
 * Android only: iOS has no equivalent, so there is no `expect` counterpart.
 *
 * This is a process-wide singleton, so it deliberately holds no Activity — the
 * launcher handed to [attach] is dropped when its host activity is destroyed.
 */
class InAppUpdateManager(
    context: Context,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val manager = AppUpdateManagerFactory.create(context.applicationContext)

    private var launcher: ActivityResultLauncher<IntentSenderRequest>? = null
    private var listenerRegistered = false
    private var immediateInProgress = false
    private var immediateRetried = false

    private val listener = InstallStateUpdatedListener { state ->
        when (state.installStatus()) {
            InstallStatus.DOWNLOADED -> promptRestart()

            InstallStatus.FAILED -> {
                // A flexible download runs in the background, so there is
                // nothing to tell the user — the next check() offers it again.
                unregisterListener()
                CrashReporter.log(
                    "In-app update download failed, code=${state.installErrorCode()}"
                )
            }

            else -> Unit
        }
    }

    /**
     * Binds the update flow to [activity]'s result launcher and unbinds on its
     * destroy. Without the unbind the launcher — and through it the activity's
     * result registry — would outlive the activity inside this singleton.
     */
    fun attach(
        activity: ComponentActivity,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
    ) {
        this.launcher = launcher
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                owner.lifecycle.removeObserver(this)
                // A recreated activity may already have attached its own
                // launcher; only the current owner may tear the flow down.
                if (this@InAppUpdateManager.launcher !== launcher) return
                this@InAppUpdateManager.launcher = null
                unregisterListener()
            }
        })
    }

    /** Offers an available update. Call once per activity launch. */
    fun check() = withUpdateInfo { info ->
        if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
            info.preferredType()?.let { type -> start(info, type) }
        }
    }

    /**
     * Picks the flow back up on foreground: an interrupted immediate update has
     * to resume, a finished flexible download needs its restart prompt, and one
     * still downloading needs the listener registered again.
     */
    fun onResume() = withUpdateInfo { info ->
        when {
            info.updateAvailability() ==
                UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS ->
                start(info, AppUpdateType.IMMEDIATE)

            info.installStatus() == InstallStatus.DOWNLOADED -> promptRestart()

            info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> registerListener()
        }
    }

    fun onUpdateResult(result: ActivityResult, activity: ComponentActivity) {
        if (result.resultCode == Activity.RESULT_OK) {
            immediateRetried = false
            return
        }
        if (!immediateInProgress) return

        val playFailed = result.resultCode == PlayUpdateResult.RESULT_IN_APP_UPDATE_FAILED
        if (playFailed && !immediateRetried) {
            // Play itself failed rather than the user declining. Finishing on a
            // transient failure would leave the app unlaunchable, so retry once.
            immediateRetried = true
            CrashReporter.log("Immediate in-app update failed, retrying once")
            check()
            return
        }
        // The point of an immediate update is that this build is not usable, so
        // a decline — or a second failure — ends the session.
        activity.finishAffinity()
    }

    /**
     * True when the update should block instead of downloading quietly: either
     * the release is flagged high priority in the Play Console, or the user has
     * been sitting on the stale version past the threshold for its priority.
     */
    private fun AppUpdateInfo.shouldBlock(): Boolean {
        val priority = updatePriority()
        if (priority >= BLOCKING_PRIORITY) return true
        val staleDays = clientVersionStalenessDays() ?: return false
        val limit = if (priority == HIGH_PRIORITY) HIGH_PRIORITY_STALE_DAYS else DEFAULT_STALE_DAYS
        return staleDays >= limit
    }

    /** Which flow to run, or null when Play allows neither type. */
    private fun AppUpdateInfo.preferredType(): Int? = when {
        shouldBlock() && isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
        isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
        isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
        else -> null
    }

    private fun start(info: AppUpdateInfo, type: Int) {
        val launcher = launcher ?: return
        immediateInProgress = type == AppUpdateType.IMMEDIATE
        if (type == AppUpdateType.FLEXIBLE) registerListener()
        manager.startUpdateFlowForResult(
            info,
            launcher,
            AppUpdateOptions.newBuilder(type).build()
        )
    }

    private fun promptRestart() {
        unregisterListener()
        scope.launch {
            snackbarController.sendEvent(
                SnackbarEvent(
                    message = stringProvider.get(SharedRes.strings.update_ready),
                    action = SnackbarAction(stringProvider.get(SharedRes.strings.restart)) {
                        scope.launch {
                            runCatching { manager.requestCompleteUpdate() }
                                .onFailure { CrashReporter.recordException(it) }
                        }
                    },
                    duration = Duration.INDEFINITE
                )
            )
        }
    }

    /**
     * Runs [block] with fresh update info. Play fails this call for perfectly
     * ordinary reasons — sideloaded build, no Play Store, offline — so failures
     * are logged, not crashed. Without the log, "updates never prompt for user
     * X" is undiagnosable in the field.
     */
    private fun withUpdateInfo(block: (AppUpdateInfo) -> Unit) {
        scope.launch {
            runCatching { manager.requestAppUpdateInfo() }
                .onSuccess(block)
                .onFailure { CrashReporter.log("appUpdateInfo failed: ${it.message}") }
        }
    }

    private fun registerListener() {
        if (!listenerRegistered) {
            manager.registerListener(listener)
            listenerRegistered = true
        }
    }

    private fun unregisterListener() {
        if (listenerRegistered) {
            manager.unregisterListener(listener)
            listenerRegistered = false
        }
    }

    private companion object {
        /** Play Console update priority (0..5) that blocks unconditionally. */
        const val BLOCKING_PRIORITY = 4
        const val HIGH_PRIORITY = 3

        /** Days a priority-3 update may be ignored before it starts blocking. */
        const val HIGH_PRIORITY_STALE_DAYS = 7

        /** Days any lower-priority update may be ignored before it blocks. */
        const val DEFAULT_STALE_DAYS = 30
    }
}
