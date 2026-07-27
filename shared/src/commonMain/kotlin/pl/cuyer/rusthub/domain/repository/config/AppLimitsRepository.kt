package pl.cuyer.rusthub.domain.repository.config

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.AppLimits

interface AppLimitsRepository {
    fun getLimits(): Flow<Result<AppLimits>>
}
