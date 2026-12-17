package pl.cuyer.rusthub.data.local.user

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import pl.cuyer.rusthub.UserPreferencesProto
import pl.cuyer.rusthub.domain.model.BaseSegment
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour
import kotlin.test.Test
import kotlin.test.assertEquals

class RustHubPreferencesDataSourceTest {

    private class MemoryDataStore : DataStore<UserPreferencesProto> {
        val state = MutableStateFlow(UserPreferencesProto())
        override val data: Flow<UserPreferencesProto> = state
        override suspend fun updateData(
            transform: suspend (t: UserPreferencesProto) -> UserPreferencesProto,
        ): UserPreferencesProto = transform(state.value).also { state.value = it }
    }

    @Test
    fun `the Base segment is stored as Farming or not`() = runTest {
        val store = MemoryDataStore()
        val source = RustHubPreferencesDataSource(store)

        assertEquals(BaseSegment.ELECTRICITY, source.preferences.first().baseSegment)
        source.setBaseSegment(BaseSegment.FARMING)
        assertEquals(true, store.state.value.baseSegmentFarming)
        assertEquals(BaseSegment.FARMING, source.preferences.first().baseSegment)
        source.setBaseSegment(BaseSegment.ELECTRICITY)
        assertEquals(false, store.state.value.baseSegmentFarming)
    }

    @Test
    fun `electricity tours are unseen until set, each on its own`() = runTest {
        val store = MemoryDataStore()
        val source = RustHubPreferencesDataSource(store)

        assertEquals(emptySet(), source.preferences.first().electricityToursSeen)
        source.setElectricityTourSeen(ElectricityTour.EDITOR)
        assertEquals(true, store.state.value.electricityEditorTourSeen)
        assertEquals(false, store.state.value.electricitySimulationTourSeen)
        assertEquals(setOf(ElectricityTour.EDITOR), source.preferences.first().electricityToursSeen)
        source.setElectricityTourSeen(ElectricityTour.SIMULATION)
        assertEquals(
            setOf(ElectricityTour.EDITOR, ElectricityTour.SIMULATION),
            source.preferences.first().electricityToursSeen,
        )
    }
}
