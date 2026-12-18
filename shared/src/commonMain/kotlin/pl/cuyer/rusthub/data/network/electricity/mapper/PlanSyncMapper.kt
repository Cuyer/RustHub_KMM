package pl.cuyer.rusthub.data.network.electricity.mapper

import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.data.network.electricity.model.PlanChangeDto
import pl.cuyer.rusthub.data.network.electricity.model.PlanPushDto
import pl.cuyer.rusthub.data.network.electricity.model.PlanPushResultDto
import pl.cuyer.rusthub.data.network.electricity.model.PlanSyncResponseDto
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushEntry
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushOutcome
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushStatus
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanSyncPage
import pl.cuyer.rusthub.domain.model.electricity.sync.RemotePlan

/** The plan travels as a JSON object, never as a string holding JSON. */
fun PlanPushEntry.toDto(): PlanPushDto = PlanPushDto(
    id = id,
    baseVersion = baseVersion,
    deleted = deleted,
    plan = payload?.let(Json::parseToJsonElement),
)

fun PlanSyncResponseDto.toDomain(): PlanSyncPage = PlanSyncPage(
    results = results.mapNotNull { it.toDomain() },
    changes = changes.map { it.toDomain() },
    cursor = cursor,
    hasMore = hasMore,
    livePlans = livePlans,
    limit = limit,
)

/** Null for a status this app does not know: the plan stays pending and is pushed again. */
private fun PlanPushResultDto.toDomain(): PlanPushOutcome? {
    val known = PlanPushStatus.entries.firstOrNull { it.name == status } ?: return null
    return PlanPushOutcome(
        id = id,
        status = known,
        version = version,
        current = current?.toDomain(),
        reason = reason,
    )
}

/** Compact text: the server returns the stored plan byte for byte. */
private fun PlanChangeDto.toDomain(): RemotePlan = RemotePlan(
    id = id,
    version = version,
    deleted = deleted,
    payload = plan?.toString(),
)
