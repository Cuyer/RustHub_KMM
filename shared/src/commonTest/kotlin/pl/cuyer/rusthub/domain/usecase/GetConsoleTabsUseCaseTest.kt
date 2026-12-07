package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ConsoleTabs
import pl.cuyer.rusthub.domain.model.UserPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GetConsoleTabsUseCaseTest {
    private val repository = FakeConsoleServerRepository()

    @Test
    fun storedAnswerComesFirst() = runTest {
        val preferences = FakeUserPreferencesRepository(UserPreferences(consoleWipingSoon = true))
        repository.tabs = Result.Success(ConsoleTabs(wipingSoon = false))

        val emissions = GetConsoleTabsUseCase(repository, preferences)().toList()

        assertEquals(listOf(ConsoleTabs(wipingSoon = true), ConsoleTabs(wipingSoon = false)), emissions)
    }

    @Test
    fun freshAnswerIsStored() = runTest {
        val preferences = FakeUserPreferencesRepository()
        repository.tabs = Result.Success(ConsoleTabs(wipingSoon = true))

        GetConsoleTabsUseCase(repository, preferences)().toList()

        assertTrue(preferences.state.value.consoleWipingSoon)
    }

    @Test
    fun recommendedStoredAnswerComesFirstAndFreshAnswerIsPersisted() = runTest {
        val preferences = FakeUserPreferencesRepository(
            UserPreferences(consoleWipingSoon = true, consoleRecommended = true),
        )
        repository.tabs = Result.Success(ConsoleTabs(wipingSoon = false, recommended = false))

        val emissions = GetConsoleTabsUseCase(repository, preferences)().toList()

        assertEquals(
            listOf(
                ConsoleTabs(wipingSoon = true, recommended = true),
                ConsoleTabs(wipingSoon = false, recommended = false),
            ),
            emissions,
        )
        assertTrue(!preferences.state.value.consoleRecommended)
    }

    @Test
    fun freshRecommendedAnswerIsStored() = runTest {
        val preferences = FakeUserPreferencesRepository()
        repository.tabs = Result.Success(ConsoleTabs(recommended = true))

        GetConsoleTabsUseCase(repository, preferences)().toList()

        assertTrue(preferences.state.value.consoleRecommended)
    }

    @Test
    fun failureKeepsTheStoredAnswerOnly() = runTest {
        val preferences = FakeUserPreferencesRepository(UserPreferences(consoleWipingSoon = true))
        repository.tabs = Result.Error(IllegalStateException("offline"))

        val emissions = GetConsoleTabsUseCase(repository, preferences)().toList()

        assertEquals(listOf(ConsoleTabs(wipingSoon = true)), emissions)
        assertTrue(preferences.state.value.consoleWipingSoon)
    }
}
