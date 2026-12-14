package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import pl.cuyer.rusthub.domain.model.BaseSegment
import pl.cuyer.rusthub.domain.usecase.FakeUserPreferencesRepository
import kotlin.test.Test
import kotlin.test.assertEquals

class BaseSegmentUseCasesTest {

    private val repository = FakeUserPreferencesRepository()
    private val observe = ObserveBaseSegmentUseCase(repository)
    private val set = SetBaseSegmentUseCase(repository)

    @Test
    fun `the Base tab opens Electricity until Farming is chosen`() = runTest {
        assertEquals(BaseSegment.ELECTRICITY, observe().first())
        set(BaseSegment.FARMING)
        assertEquals(BaseSegment.FARMING, observe().first())
    }

    @Test
    fun `other preference changes do not repeat the segment`() = runTest {
        val seen = mutableListOf<BaseSegment>()
        val job = launch { observe().take(2).toList(seen) }
        testScheduler.runCurrent()

        repository.setConsoleRecommended(true)
        testScheduler.runCurrent()
        set(BaseSegment.FARMING)
        testScheduler.runCurrent()
        job.join()

        assertEquals(listOf(BaseSegment.ELECTRICITY, BaseSegment.FARMING), seen)
    }
}
