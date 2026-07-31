package pl.cuyer.rusthub.domain.repository.farming.local

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.farming.CloneEntry

interface CloneDataSource {
    fun observeClones(): Flow<List<CloneEntry>>
    suspend fun upsert(clone: CloneEntry)
    suspend fun delete(id: String)
    suspend fun clear()
}
