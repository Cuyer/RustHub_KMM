package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour
import pl.cuyer.rusthub.domain.usecase.FakeUserPreferencesRepository
import kotlin.test.Test
import kotlin.test.assertEquals

class ElectricityTourUseCasesTest {

    private val repository = FakeUserPreferencesRepository()
    private val observe = ObserveElectricityToursSeenUseCase(repository)
    private val set = SetElectricityTourSeenUseCase(repository)

    @Test
    fun `observing tours seen reflects what was set`() = runTest {
        assertEquals(emptySet(), observe().first())
        set(ElectricityTour.EDITOR)
        assertEquals(setOf(ElectricityTour.EDITOR), observe().first())
        set(ElectricityTour.SIMULATION)
        assertEquals(
            setOf(ElectricityTour.EDITOR, ElectricityTour.SIMULATION),
            observe().first(),
        )
    }

    @Test
    fun `other preference changes do not repeat the tours seen`() = runTest {
        val seen = mutableListOf<Set<ElectricityTour>>()
        val job = launch { observe().take(2).toList(seen) }
        testScheduler.runCurrent()

        repository.setConsoleRecommended(true)
        testScheduler.runCurrent()
        set(ElectricityTour.EDITOR)
        testScheduler.runCurrent()
        job.join()

        assertEquals(listOf(emptySet(), setOf(ElectricityTour.EDITOR)), seen)
    }
}
