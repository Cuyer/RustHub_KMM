package pl.cuyer.rusthub.domain.model.electricity

/** One row of the plans list, read without decoding the plan itself. */
data class ElectricityPlanSummary(
    val id: String,
    val name: String,
    val updatedAtMs: Long,
    val elementCount: Int,
    /** The plan came from a share link (Plan 4). */
    val imported: Boolean,
)
