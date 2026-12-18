package pl.cuyer.rusthub.data.network.electricity.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/* Wire shapes of `POST /electricity/plans/sync`, mirroring thedome's ElectricityPlanSync.kt. */

@Serializable
data class PlanSyncRequestDto(
    val cursor: Long = 0,
    val push: List<PlanPushDto> = emptyList(),
)

@Serializable
data class PlanPushDto(
    val id: String,
    val baseVersion: Long? = null,
    val deleted: Boolean = false,
    val plan: JsonElement? = null,
)

@Serializable
data class PlanChangeDto(
    val id: String,
    val version: Long,
    val deleted: Boolean,
    val plan: JsonElement? = null,
)

/** [status] stays text so a status a newer server adds is skipped, not a failed response. */
@Serializable
data class PlanPushResultDto(
    val id: String,
    val status: String,
    val version: Long? = null,
    val current: PlanChangeDto? = null,
    val reason: String? = null,
)

@Serializable
data class PlanSyncResponseDto(
    val results: List<PlanPushResultDto>,
    val changes: List<PlanChangeDto>,
    val cursor: Long,
    val hasMore: Boolean,
    val livePlans: Int,
    val limit: Int,
)
