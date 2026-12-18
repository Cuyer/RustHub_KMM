package pl.cuyer.rusthub.work

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import platform.BackgroundTasks.BGTask
import platform.Foundation.NSDate
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSThread
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIBackgroundTaskIdentifier
import platform.UIKit.UIBackgroundTaskInvalid
import pl.cuyer.rusthub.data.sync.background.BackgroundWorkResult
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.CrashReporter
import kotlin.time.Duration.Companion.seconds

/**
 * iOS's stand-in for WorkManager: runs every [IosBackgroundWorkKind] the shared
 * schedulers queue, on the terms the Android requests declare.
 *
 * iOS had none of it. Its schedulers submitted one BGTask request per job, but
 * no handler was registered, Info.plist permitted no identifier, and iOS keeps
 * only one pending refresh request per app anyway - so a follow change queued
 * offline, a failed user refresh or a push registration retry never ran, and
 * the subscription sync and the monument repeat were no-ops outright.
 *
 * - The queue ([IosBackgroundWorkStore]) outlives the process.
 * - While the app runs, an enqueue starts at once when online, a retry waits
 *   out its backoff on a timer, and regaining the network or the foreground
 *   drains whatever is due.
 * - Work in flight when the app leaves the foreground gets
 *   `beginBackgroundTask` time to finish.
 * - Whatever is still owed is handed to BGTaskScheduler
 *   ([IosSystemTaskScheduler]), which launches the app into [runSystemTask].
 *
 * All state is confined to the main thread.
 */
class IosBackgroundWorkRunner(
    private val store: IosBackgroundWorkStore,
    private val provider: IosBackgroundWorkProvider,
    private val connectivityObserver: ConnectivityObserver,
    private val systemTasks: IosSystemTaskScheduler,
) {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main + CoroutineExceptionHandler { _, throwable ->
            CrashReporter.recordException(throwable)
        }
    )
    private val running = mutableMapOf<IosBackgroundWorkKind, Job>()
    private val runningCount = MutableStateFlow(0)
    private val recovery: Deferred<Unit> =
        scope.async(start = CoroutineStart.LAZY) { recoverPendingWork() }
    private var started = false
    private var isOnline = true
    private var wakeJob: Job? = null
    private var appBackgroundTask: UIBackgroundTaskIdentifier = UIBackgroundTaskInvalid
    private var hasRequestedSystemTime = false
    private var requestedNextDueAt: Long? = null

    /** Once per process, at launch, from [IosBackgroundTasks.register]. */
    fun start() = onMain {
        if (started) return@onMain
        started = true
        observe(UIApplicationDidBecomeActiveNotification) {
            scope.launch {
                recovery.await()
                drain()
            }
        }
        observe(UIApplicationDidEnterBackgroundNotification) { onEnteredBackground() }
        scope.launch {
            connectivityObserver.isConnected.collect { online ->
                isOnline = online
                if (online) drain()
            }
        }
    }

    /**
     * A one-time run of [kind], replacing or keeping a queued one per the kind. A replacing run
     * may wait [delaySeconds] (`setInitialDelay`); a keeping one is due now.
     */
    fun enqueue(kind: IosBackgroundWorkKind, delaySeconds: Long = 0) = onMain {
        val now = nowSeconds()
        val entry = store.read(kind)
        store.write(
            kind,
            if (kind.replacesQueuedRun) {
                entry.enqueueReplacing(now, delaySeconds)
            } else {
                entry.enqueueKeeping(now)
            },
        )
        // REPLACE restarts a run in flight too, like WorkManager: a favourite drain
        // that has already read its operations would otherwise miss the new one.
        if (kind.replacesQueuedRun) running.remove(kind)?.cancel()
        drain()
    }

    /** Arms the repeating schedule of [kind]; kept as is when already armed. */
    fun armPeriodic(kind: IosBackgroundWorkKind) = onMain {
        val period = kind.periodSeconds ?: return@onMain
        store.write(kind, store.read(kind).armPeriodic(nowSeconds(), period))
        settle()
    }

    /**
     * `WorkManager.cancelUniqueWork` for the one-time run of [kind]: queued or
     * in flight, it is dropped along with its backoff. A periodic schedule
     * under the same kind stays.
     */
    fun cancel(kind: IosBackgroundWorkKind) = onMain {
        store.write(kind, store.read(kind).cancelOneTime())
        running.remove(kind)?.cancel()
        settle()
        updateRunningCount()
    }

    /** A background launch iOS granted for one of [IosBackgroundTasks]' identifiers. */
    fun runSystemTask(task: BGTask) {
        Napier.i { "BGTask ${task.identifier} launched" }
        val completion = SystemTaskCompletion(task)
        // First, on the launch handler's own queue: a task that has no expiration
        // handler is failed by the system rather than warned.
        task.expirationHandler = {
            scope.launch {
                // Cancelled runs keep their queue entries for the next window.
                running.values.toList().forEach { it.cancel() }
                requestSystemTime(force = true)
                completion.complete(success = false)
            }
        }
        scope.launch {
            recovery.await()
            // The request that launched this window is spent; stand the next one
            // up before any work, in case the window closes mid-run.
            requestSystemTime(force = true)
            drain()
            runningCount.first { it == 0 }
            val now = nowSeconds()
            requestSystemTime(force = true)
            completion.complete(
                success = IosBackgroundWorkKind.entries.none { store.read(it).isDue(now) },
            )
        }
    }

    private fun onEnteredBackground() {
        beginAppBackgroundTime()
        scope.launch {
            requestSystemTime()
            runningCount.first { it == 0 }
            endAppBackgroundTime()
        }
    }

    /** Starts every due kind that is not already running, if the network is up. */
    private fun drain() {
        if (isOnline) {
            val now = nowSeconds()
            IosBackgroundWorkKind.entries
                .filter { it !in running && store.read(it).isDue(now) }
                .forEach(::launchWork)
        }
        settle()
        updateRunningCount()
    }

    private fun launchWork(kind: IosBackgroundWorkKind) {
        val job = scope.launch(start = CoroutineStart.LAZY) {
            val startedAt = nowSeconds()
            val result = try {
                provider.work(kind).run()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                CrashReporter.recordException(e)
                BackgroundWorkResult.RETRY
            }
            // A run that was replaced or expired while finishing settles nothing.
            ensureActive()
            val now = nowSeconds()
            val entry = store.read(kind)
            val settled = when (result) {
                BackgroundWorkResult.SUCCESS ->
                    entry.afterSuccess(startedAt, now, kind.periodSeconds)
                BackgroundWorkResult.RETRY -> entry.afterRetry(startedAt, now)
            }
            store.write(kind, settled)
            Napier.i { "Background work $kind: $result, next due ${settled.nextDueAt}" }
        }
        running[kind] = job
        job.invokeOnCompletion { cause ->
            scope.launch {
                if (running[kind] === job) running.remove(kind)
                // A finished run may leave more due (a KEEP enqueue that landed
                // mid-run); a cancelled one was stopped on purpose, so wait.
                if (cause == null) drain() else settle()
                updateRunningCount()
            }
        }
        job.start()
    }

    /** Re-arms the in-process timer and the BGTask requests to the queue as it now stands. */
    private fun settle() {
        scheduleWake()
        scope.launch { requestSystemTime() }
    }

    private fun scheduleWake() {
        wakeJob?.cancel()
        wakeJob = null
        val now = nowSeconds()
        // Work due already is either running or waiting for the network, which
        // wakes the queue itself.
        val next = IosBackgroundWorkKind.entries
            .filter { it !in running }
            .mapNotNull { store.read(it).nextDueAt }
            .filter { it > now }
            .minOrNull() ?: return
        wakeJob = scope.launch {
            delay((next - now).seconds)
            drain()
        }
    }

    /**
     * Keeps one refresh and one processing request standing for the earliest
     * due work, or none when nothing is owed. Suspends until the scheduler has
     * the request, so a caller about to be suspended can wait for it.
     */
    private suspend fun requestSystemTime(force: Boolean = false) {
        val nextDueAt = IosBackgroundWorkKind.entries
            .mapNotNull { store.read(it).nextDueAt }
            .minOrNull()
        if (!force && hasRequestedSystemTime && nextDueAt == requestedNextDueAt) return
        hasRequestedSystemTime = true
        requestedNextDueAt = nextDueAt
        systemTasks.request(nextDueAt, nowSeconds())
    }

    /**
     * Queues work stored state says is owed but the queue does not know about:
     * follow changes older builds saved and never synced, or a monument sync the
     * process died in.
     */
    private suspend fun recoverPendingWork() {
        IosBackgroundWorkKind.entries.forEach { kind ->
            if (store.read(kind).oneTimeDueAt != null) return@forEach
            val owed = try {
                provider.work(kind).hasPendingWork()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                CrashReporter.recordException(e)
                false
            }
            if (owed) {
                Napier.i { "Background work $kind was owed from an earlier run" }
                store.write(kind, store.read(kind).enqueueKeeping(nowSeconds()))
            }
        }
    }

    private fun beginAppBackgroundTime() {
        if (appBackgroundTask != UIBackgroundTaskInvalid) return
        appBackgroundTask = UIApplication.sharedApplication.beginBackgroundTaskWithName(
            "RustHub background work"
        ) {
            // Main thread, moments before suspension. The cancelled runs stay
            // queued, and the BGTask request covers them.
            running.values.toList().forEach { it.cancel() }
            endAppBackgroundTime()
        }
    }

    private fun endAppBackgroundTime() {
        val task = appBackgroundTask
        if (task == UIBackgroundTaskInvalid) return
        appBackgroundTask = UIBackgroundTaskInvalid
        UIApplication.sharedApplication.endBackgroundTask(task)
    }

    private fun updateRunningCount() {
        runningCount.value = running.size
    }

    private fun observe(name: String?, action: () -> Unit) {
        NSNotificationCenter.defaultCenter.addObserverForName(
            name = name,
            `object` = null,
            queue = NSOperationQueue.mainQueue,
        ) { action() }
    }

    private inline fun onMain(crossinline block: () -> Unit) {
        if (NSThread.isMainThread) block() else scope.launch { block() }
    }

    private fun nowSeconds(): Long = NSDate().timeIntervalSince1970.toLong()

    /** Main thread only; the expiration handler and the normal finish can both reach it. */
    private class SystemTaskCompletion(private val task: BGTask) {
        private var completed = false

        fun complete(success: Boolean) {
            if (completed) return
            completed = true
            Napier.i { "BGTask ${task.identifier} finished, success=$success" }
            task.setTaskCompletedWithSuccess(success)
        }
    }
}
