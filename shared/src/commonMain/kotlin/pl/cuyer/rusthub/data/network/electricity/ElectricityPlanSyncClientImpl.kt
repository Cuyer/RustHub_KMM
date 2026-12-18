package pl.cuyer.rusthub.data.network.electricity

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import pl.cuyer.rusthub.data.network.electricity.mapper.toDomain
import pl.cuyer.rusthub.data.network.electricity.mapper.toDto
import pl.cuyer.rusthub.data.network.electricity.model.PlanSyncRequestDto
import pl.cuyer.rusthub.data.network.electricity.model.PlanSyncResponseDto
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushEntry
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanSyncOutcome
import pl.cuyer.rusthub.domain.repository.electricity.ElectricityPlanSyncRepository
import pl.cuyer.rusthub.util.rethrowIfCancellation

/**
 * `POST /electricity/plans/sync`. Every failure becomes an outcome the sync work acts on;
 * none reaches Crashlytics here, because being offline or throttled is normal.
 */
class ElectricityPlanSyncClientImpl(
    private val httpClient: HttpClient,
) : ElectricityPlanSyncRepository {

    override suspend fun sync(cursor: Long, push: List<PlanPushEntry>): PlanSyncOutcome {
        return try {
            val response = httpClient.post("electricity/plans/sync") {
                contentType(ContentType.Application.Json)
                setBody(PlanSyncRequestDto(cursor = cursor, push = push.map { it.toDto() }))
            }
            when (val code = response.status.value) {
                in 200..299 -> PlanSyncOutcome.Page(response.body<PlanSyncResponseDto>().toDomain())
                401 -> PlanSyncOutcome.SignedOut
                400, 413 -> PlanSyncOutcome.Rejected
                else -> {
                    Napier.w(tag = TAG, message = "plan sync answered $code")
                    PlanSyncOutcome.RetryLater
                }
            }
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            Napier.w(tag = TAG, message = "plan sync failed", throwable = e)
            PlanSyncOutcome.RetryLater
        }
    }

    private companion object {
        const val TAG = "ElectricityPlanSync"
    }
}
