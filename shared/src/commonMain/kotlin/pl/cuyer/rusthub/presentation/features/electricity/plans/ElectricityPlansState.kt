package pl.cuyer.rusthub.presentation.features.electricity.plans

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Whether the parts list can be used: cached, still downloading, or out of reach. */
enum class CatalogStatus { LOADING, READY, OFFLINE }

@Immutable
data class PlanRowUi(
    val id: String,
    val name: String,
    val elementCount: Int,
    val updatedAtMs: Long,
    /** The plan came from a share link (Plan 4). */
    val imported: Boolean,
)

@Immutable
data class ElectricityPlansState(
    val catalog: CatalogStatus = CatalogStatus.LOADING,
    val refreshing: Boolean = false,
    /** Newest change first. */
    val plans: ImmutableList<PlanRowUi> = persistentListOf(),
    /** False until the stored plans first arrive, so the empty state never flashes. */
    val plansLoaded: Boolean = false,
    val creating: Boolean = false,
    /** Debug builds: the overflow offers the 100-element test plan (Ruling 13). */
    val stressPlanAvailable: Boolean = false,
)
