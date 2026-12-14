package pl.cuyer.rusthub.presentation.di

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
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.database.RustHubDatabaseConstructor
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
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
import pl.cuyer.rusthub.util.RemoteConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

// Robolectric because any error the data sources swallow reaches CrashReporter, which cannot
// start Firebase here and throws: a broken binding or query fails the test.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ElectricityDependencyGraphTest {

    @Test
    fun appModuleResolvesTheElectricityUseCasesAgainstOneDatabase() = runBlocking<Unit> {
        val db = Room.inMemoryDatabaseBuilder(factory = { RustHubDatabaseConstructor.initialize() })
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        // The three platform bindings the electricity graph needs, faked.
        val application = koinApplication {
            modules(
                appModule,
                module {
                    single<RustHubDatabase> { db }
                    single {
                        HttpClient(MockEngine { respondError(HttpStatusCode.ServiceUnavailable) })
                    }
                    single<RemoteConfig> { mockk { every { getString(any()) } returns "" } }
                },
            )
        }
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
        } finally {
            application.close()
            db.close()
        }
    }
}
