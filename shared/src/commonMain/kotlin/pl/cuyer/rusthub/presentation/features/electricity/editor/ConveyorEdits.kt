package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.ConveyorFilter
import pl.cuyer.rusthub.domain.model.electricity.ConveyorMode
import pl.cuyer.rusthub.domain.model.electricity.ConveyorSettings
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys

/**
 * The conveyor sheet's edits (doc §10.13), on the plan's [ConveyorSettings]. A filter is an item
 * or a category, each once, and there are at most `CONVEYOR_MAX_FILTER_SIZE` of them (30), as
 * the game keeps. Limits stay within 0..[LIMIT_MAX]: the game takes any number, but a negative
 * Buffer or Keep never passes, so the sheet never stores one.
 */
object ConveyorEdits {

    /** The largest limit the sheet takes. */
    const val LIMIT_MAX = 99_999

    fun maxFilters(rules: ElectricityRules): Int =
        rules.param(RuleKeys.CONVEYOR_MAX_FILTER_SIZE).toInt()

    fun canAdd(settings: ConveyorSettings?, rules: ElectricityRules): Boolean =
        (settings?.filters?.size ?: 0) < maxFilters(rules)

    fun setMode(settings: ConveyorSettings?, mode: ConveyorMode): ConveyorSettings =
        (settings ?: ConveyorSettings()).copy(mode = mode)

    fun addItem(
        settings: ConveyorSettings?,
        item: String,
        rules: ElectricityRules,
    ): ConveyorSettings = add(settings, ConveyorFilter(item = item), rules)

    fun addCategory(
        settings: ConveyorSettings?,
        category: String,
        rules: ElectricityRules,
    ): ConveyorSettings = add(settings, ConveyorFilter(category = category), rules)

    fun remove(settings: ConveyorSettings?, index: Int): ConveyorSettings {
        val current = settings ?: ConveyorSettings()
        if (index !in current.filters.indices) return current
        return current.copy(filters = current.filters.filterIndexed { at, _ -> at != index })
    }

    fun setLimits(
        settings: ConveyorSettings?,
        index: Int,
        maxInDestination: Int,
        buffer: Int,
        keepInSource: Int,
    ): ConveyorSettings {
        val current = settings ?: ConveyorSettings()
        val filter = current.filters.getOrNull(index) ?: return current
        val limits = 0..LIMIT_MAX
        val updated = filter.copy(
            maxInDestination = maxInDestination.coerceIn(limits),
            buffer = buffer.coerceIn(limits),
            keepInSource = keepInSource.coerceIn(limits),
        )
        return current.copy(
            filters = current.filters.mapIndexed { at, old -> if (at == index) updated else old },
        )
    }

    private fun add(
        settings: ConveyorSettings?,
        filter: ConveyorFilter,
        rules: ElectricityRules,
    ): ConveyorSettings {
        val current = settings ?: ConveyorSettings()
        val known = current.filters.any { it.item == filter.item && it.category == filter.category }
        if (known || !canAdd(current, rules)) return current
        return current.copy(filters = current.filters + filter)
    }
}
