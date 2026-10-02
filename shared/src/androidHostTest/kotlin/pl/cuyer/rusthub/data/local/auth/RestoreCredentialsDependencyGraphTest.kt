package pl.cuyer.rusthub.data.local.auth

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.coVerify
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialStore
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialsRepository
import pl.cuyer.rusthub.domain.usecase.RestoreCredentialsUseCase
import pl.cuyer.rusthub.presentation.di.appModule
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.domain.repository.raid.RaidRepository
import pl.cuyer.rusthub.data.sync.background.RaidReminderWork
import pl.cuyer.rusthub.util.AlarmScheduler
import kotlinx.coroutines.flow.flowOf
import pl.cuyer.rusthub.data.sync.background.BackgroundWorkResult
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class RestoreCredentialsDependencyGraphTest {
    @Test
    fun foregroundGraphResolvesTheSharedSessionPortFromItsExistingAuthDataSource() =
        runBlocking<Unit> {
            val auth = mockk<AuthDataSource>()
            val store = mockk<RestoreCredentialStore>()
            val repository = mockk<RestoreCredentialsRepository>()
            every { store.isSupported } returns true
            coEvery { auth.getUserOnce() } returns null
            coEvery { store.shouldRestore() } returns false
            val application = koinApplication {
                modules(appModule, module {
                    single<AuthDataSource> { auth }
                    single<RestoreCredentialStore> { store }
                    single<RestoreCredentialsRepository> { repository }
                })
            }
            try {
                assertFalse(application.koin.get<RestoreCredentialsUseCase>().restoreSession())
                coVerify(exactly = 1) { auth.getUserOnce() }
                coVerify(exactly = 0) { repository.beginAuthentication(any()) }
            } finally { application.close() }
        }
    @Test
    fun reminderRecoveryResolvesThroughTheExistingSessionBinding() = runBlocking<Unit> {
        val auth = mockk<AuthDataSource>()
        coEvery { auth.getUserOnce() } returns null
        val raids = mockk<RaidDataSource>()
        every { raids.observeRaids() } returns flowOf(emptyList())
        val application = koinApplication {
            modules(appModule, module {
                single<AuthDataSource> { auth }
                single<RaidDataSource> { raids }
                single<RaidRepository> { mockk() }
                single<AlarmScheduler> { mockk() }
            })
        }
        try {
            assertEquals(BackgroundWorkResult.SUCCESS,
                application.koin.get<RaidReminderWork>().restoreLocal())
        } finally { application.close() }
    }

}
