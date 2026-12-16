package pl.cuyer.rusthub.presentation.features.electricity.editor.simulation

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ForecastResult
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.StorageForecast
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElementSettingsSpec
import pl.cuyer.rusthub.presentation.features.electricity.editor.SettingKind

/** What a store holds: batteries "run flat", water stores "run dry". */
enum class StoreKind { BATTERY, WATER }

/** The forecast's word on the plan's most urgent store (doc §3, verdicts). */
@Immutable
sealed interface ForecastVerdict {
    /** The store the verdict is about. */
    val elementId: String
    val kind: StoreKind

    /** When the verdict's moment comes, in game seconds since the run's start. */
    val atSeconds: Double

    /** [elementId] runs empty at [atSeconds]. */
    @Immutable
    data class RunsOut(
        override val elementId: String,
        override val kind: StoreKind,
        override val atSeconds: Double,
    ) : ForecastVerdict

    /** Nothing runs empty; [elementId] gets lowest, [minPercent] at [atSeconds]. */
    @Immutable
    data class Lasts(
        override val elementId: String,
        override val kind: StoreKind,
        val minPercent: Int,
        override val atSeconds: Double,
    ) : ForecastVerdict
}

/**
 * The first store in [kinds] to run empty within [forecast], else the one with the lowest
 * minimum, the earliest on a tie; null without a store.
 *
 * A store at 0 % has run empty, whether or not an `EMPTY` event fired: a level is 0 only when
 * the store is empty (a battery too low to discharge, a container with nothing in it). So a
 * battery empty at the forecast's start that only charges runs out then, rather than lasting
 * the day with a lowest of 0 %.
 */
fun forecastVerdict(forecast: ForecastResult, kinds: Map<String, StoreKind>): ForecastVerdict? {
    val stores = forecast.storages.filter { it.elementId in kinds }
    val empty = stores
        .mapNotNull { store -> emptySeconds(store)?.let { store to it } }
        .minByOrNull { it.second }
    if (empty != null) {
        val (store, at) = empty
        return ForecastVerdict.RunsOut(store.elementId, kinds.getValue(store.elementId), at)
    }
    val lowest = stores.minWithOrNull(compareBy({ it.minPercent }, { it.minAtSeconds }))
        ?: return null
    return ForecastVerdict.Lasts(
        elementId = lowest.elementId,
        kind = kinds.getValue(lowest.elementId),
        minPercent = lowest.minPercent,
        atSeconds = lowest.minAtSeconds,
    )
}

/** When [store] is first empty: at its first 0 % level or its first `EMPTY`, the earlier. */
private fun emptySeconds(store: StorageForecast): Double? {
    val atZero = store.minAtSeconds.takeIf { store.minPercent == 0 }
    return listOfNotNull(atZero, store.emptyAtSeconds).minOrNull()
}

/**
 * The plan's stores, the parts that start with a level: a container with fluid ports holds
 * water, anything else a charge.
 */
fun storeKinds(
    plan: ElectricityPlan,
    catalog: Map<String, ElectricityComponent>,
): Map<String, StoreKind> = plan.elements.mapNotNull { element ->
    if (SettingKind.START_LEVEL !in ElementSettingsSpec.kinds(element.shortName)) {
        return@mapNotNull null
    }
    val fluid = catalog[element.shortName]?.ports.orEmpty().any { it.kind == IoKind.FLUID }
    element.id to if (fluid) StoreKind.WATER else StoreKind.BATTERY
}.toMap()
