package pl.cuyer.rusthub.presentation.features.electricity.plans

import pl.cuyer.rusthub.domain.repository.electricity.local.PlanSyncCheckpoint
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Whether the parts list can be used: cached, still downloading, or out of reach. */
enum class CatalogStatus { LOADING, READY, OFFLINE }

/**
 * A plan row's cloud mark. Shown only when something is wrong: a plan that will upload on its
 * own in a few seconds carries no mark.
 */
enum class PlanCloudBadge {
    NONE,

    /** Offline, the last sync failed, or the server refused the plan. */
    NOT_SYNCED,

    /** The account holds its limit of plans already; this one stays on the phone. */
    OVER_LIMIT,
}

@Immutable
data class PlanRowUi(
    val id: String,
    val name: String,
    val elementCount: Int,
    val updatedAtMs: Long,
    /** The plan came from a share link (Plan 4). */
    val imported: Boolean,
    val cloud: PlanCloudBadge = PlanCloudBadge.NONE,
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
    /** How many plans the account keeps in the cloud, for the over-limit line. */
    val planLimit: Int = PlanSyncCheckpoint.DEFAULT_PLAN_LIMIT,
)
