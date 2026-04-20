package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.common.Result as DomainResult
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.domain.usecase.PruneSteamPresenceUseCase
import pl.cuyer.rusthub.domain.usecase.RecordSteamPresenceUseCase
import pl.cuyer.rusthub.domain.usecase.SearchSteamUserUseCase
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class SteamPresenceWorker(
    appContext: Context,
    params: WorkerParameters,
    private val raidDataSource: RaidDataSource,
    private val searchSteamUserUseCase: SearchSteamUserUseCase,
    private val recordSteamPresenceUseCase: RecordSteamPresenceUseCase,
    private val pruneSteamPresenceUseCase: PruneSteamPresenceUseCase,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val raids = runCatching { raidDataSource.observeRaids().first() }
            .getOrElse { return Result.retry() }
        val steamIds = raids.flatMap { it.steamIds }.distinct()
        if (steamIds.isEmpty()) return Result.success()

        val nowSeconds = Clock.System.now().epochSeconds
        return when (val result = searchSteamUserUseCase(steamIds).first()) {
            is DomainResult.Success -> {
                recordSteamPresenceUseCase(
                    users = result.data,
                    recordedAtEpochSeconds = nowSeconds,
                )
                // keep ~7 days of history
                pruneSteamPresenceUseCase(nowSeconds - PRUNE_WINDOW_SECONDS)
                Result.success()
            }
            is DomainResult.Error -> Result.retry()
        }
    }

    companion object {
        private const val PRUNE_WINDOW_SECONDS: Long = 7L * 24L * 3600L
    }
}

