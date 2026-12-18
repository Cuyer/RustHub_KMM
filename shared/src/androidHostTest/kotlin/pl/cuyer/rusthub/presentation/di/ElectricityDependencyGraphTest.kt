package pl.cuyer.rusthub.presentation.di

import kotlinx.coroutines.flow.flowOf
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.util.ElectricityPlanSyncScheduler
import pl.cuyer.rusthub.domain.usecase.electricity.FakePlanSyncScheduler
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanSyncStore
import pl.cuyer.rusthub.data.sync.background.ElectricityPlanSyncWork
import pl.cuyer.rusthub.domain.usecase.electricity.RequestElectricityPlanSyncUseCase
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.database.RustHubDatabaseConstructor
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.repository.user.UserPreferencesRepository
import pl.cuyer.rusthub.domain.usecase.FakeUserPreferencesRepository
import pl.cuyer.rusthub.domain.usecase.electricity.CreateElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.DeleteElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.DuplicateElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.GetElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.GetElectricityRulesUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityPlansUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.RefreshElectricityCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.RenameElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.SaveElectricityPlanUseCase
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorViewModel
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityPlanAutosaver
import pl.cuyer.rusthub.presentation.features.electricity.plans.ElectricityPlansViewModel
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.StringProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame

// Robolectric because any error the data sources swallow reaches CrashReporter, which cannot
// start Firebase here and throws: a broken binding or query fails the test.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ElectricityDependencyGraphTest {

    private val db = Room.inMemoryDatabaseBuilder(
        factory = { RustHubDatabaseConstructor.initialize() },
    )
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

    // The platform bindings the electricity graph needs, faked.
    private val platformFakes = module {
        single<RustHubDatabase> { db }
        single { HttpClient(MockEngine { respondError(HttpStatusCode.ServiceUnavailable) }) }
        single<RemoteConfig> { mockk { every { getString(any()) } returns "" } }
        single<AppAnalytics> { mockk(relaxed = true) }
        single<StringProvider> { mockk(relaxed = true) }
        // userPreferencesModule's binding; the editor asks it which tours were seen.
        single<UserPreferencesRepository> { FakeUserPreferencesRepository() }
        single<ElectricityPlanSyncScheduler> { syncScheduler }
        // The real one needs the platform's secure storage; plan sync only reads the account.
        single<AuthDataSource> { mockk(relaxed = true) }
        single<ConnectivityObserver> { mockk { every { isConnected } returns flowOf(true) } }
    }

    private val syncScheduler = FakePlanSyncScheduler()

    @Test
    fun appModuleResolvesTheElectricityUseCasesAgainstOneDatabase() = runBlocking<Unit> {
        val application = koinApplication { modules(appModule, platformFakes) }
        try {
            val koin = application.koin

            assertNotNull(koin.get<CreateElectricityPlanUseCase>()("Base"))
            assertEquals(
                listOf("Base"),
                koin.get<ObserveElectricityPlansUseCase>()().first().map { it.name },
            )
            assertIs<Result.Error>(koin.get<RefreshElectricityCatalogUseCase>()(Language.ENGLISH))
            assertEquals(ElectricityRules.Default, koin.get<GetElectricityRulesUseCase>()())
            koin.get<ObserveElectricityCatalogUseCase>()
            koin.get<GetElectricityPlanUseCase>()
            koin.get<SaveElectricityPlanUseCase>()
            koin.get<RenameElectricityPlanUseCase>()
            koin.get<DuplicateElectricityPlanUseCase>()
            koin.get<DeleteElectricityPlanUseCase>()
            // Creating the plan above asked for a sync once edits go quiet.
            assertEquals(1, syncScheduler.scheduled)
            koin.get<ElectricityPlanSyncStore>()
            koin.get<ElectricityPlanSyncWork>()
            koin.get<RequestElectricityPlanSyncUseCase>()
        } finally {
            application.close()
            db.close()
        }
    }

    @Test
    fun plannerViewModelsResolve() {
        val application = koinApplication {
            modules(appModule, electricityViewModelModule, platformFakes)
        }
        try {
            val koin = application.koin
            assertNotNull(koin.get<ElectricityPlansViewModel>())
            assertNotNull(koin.get<ElectricityEditorViewModel> { parametersOf("p") })
            // One autosaver for the app, so a write outlives the editor that scheduled it.
            assertSame(
                koin.get<ElectricityPlanAutosaver>(),
                koin.get<ElectricityPlanAutosaver>(),
            )
        } finally {
            application.close()
            db.close()
        }
    }
}
