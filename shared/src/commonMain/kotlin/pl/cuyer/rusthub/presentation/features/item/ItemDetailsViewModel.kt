package pl.cuyer.rusthub.presentation.features.item

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.RaidCalculatorEntry
import pl.cuyer.rusthub.domain.model.RaidCalculatorItem
import pl.cuyer.rusthub.domain.model.RaidCalculatorResource
import pl.cuyer.rusthub.domain.model.RaidCostResource
import pl.cuyer.rusthub.domain.model.RaidingCostEntry
import pl.cuyer.rusthub.domain.model.RaidingCosts
import pl.cuyer.rusthub.domain.model.RustItem
import pl.cuyer.rusthub.domain.model.hasContent
import pl.cuyer.rusthub.domain.usecase.GetItemDetailsUseCase
import pl.cuyer.rusthub.presentation.model.toDetailUi
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.getCurrentAppLanguage
import kotlin.math.roundToInt

class ItemDetailsViewModel(
    private val getItemDetailsUseCase: GetItemDetailsUseCase,
    private val stringProvider: StringProvider,
    private val id: Long?,
    private val name: String?,
) : BaseViewModel() {

    private val initialState = ItemDetailsState(id = id, name = name)
    private val _state = MutableStateFlow(initialState)
    private var detailsJob: Job? = null
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    init {
        id?.let { observeItem(it) }
    }

    fun onAction(action: ItemDetailsAction) {
        when (action) {
            ItemDetailsAction.OnRefresh -> refresh()
            is ItemDetailsAction.OnRaidTargetQuantityChange -> updateRaidingState {
                it.copy(raidTargetQuantity = action.quantity.coerceAtLeast(1))
            }
            is ItemDetailsAction.OnRaidHpChange -> updateRaidingState {
                val maxHealth = it.item?.health ?: 0
                it.copy(raidHp = action.hp.coerceIn(0, maxHealth))
            }
            is ItemDetailsAction.OnRaidCostFilterChange -> updateRaidingState {
                it.copy(selectedRaidCostFilter = action.filter)
            }
            is ItemDetailsAction.OnRaidCalculatorExpandedChange -> updateRaidingState {
                it.copy(
                    expandedRaidCalculatorIds = it.expandedRaidCalculatorIds.withExpanded(
                        action.id,
                        action.expanded
                    )
                )
            }
            is ItemDetailsAction.OnRaidCostExpandedChange -> updateRaidingState {
                it.copy(
                    expandedRaidCostIds = it.expandedRaidCostIds.withExpanded(
                        action.id,
                        action.expanded
                    )
                )
            }
        }
    }

    private fun observeItem(id: Long) {
        detailsJob?.cancel()
        updateLoading(true)
        detailsJob = getItemDetailsUseCase(id, getCurrentAppLanguage())
            .catch { e ->
                if (e is CancellationException) throw e
                updateLoading(false)
            }
            .onEach { result ->
                when (result) {
                    is Result.Success -> _state.update {
                        val tableRecipeDetails = result.data.attributes
                            ?.toDetailUi(stringProvider)
                            ?: persistentListOf()
                        val raidHp = it.raidHp
                            .takeIf { currentHp -> currentHp > 0 }
                            ?: (result.data.health ?: 0)
                        it.copy(
                            item = result.data,
                            isLoading = false,
                            id = id,
                            name = result.data.name ?: it.name,
                            tableRecipeDetails = tableRecipeDetails,
                            raidHp = raidHp.coerceIn(0, result.data.health ?: 0),
                        ).withBuiltPages()
                    }
                    is Result.Error -> updateLoading(false)
                }
            }
            .launchIn(coroutineScope)
    }

    fun refresh() {
        (_state.value.id ?: id)?.let { observeItem(it) }
    }

    private fun updateLoading(loading: Boolean) {
        _state.update { it.copy(isLoading = loading) }
    }

    private fun updateRaidingState(transform: (ItemDetailsState) -> ItemDetailsState) {
        _state.update { current ->
            val updated = transform(current)
            if (updated == current) {
                current
            } else {
                updated.withBuiltPages()
            }
        }
    }

    private fun ItemDetailsState.withBuiltPages(): ItemDetailsState {
        val item = item ?: return copy(pages = persistentListOf())
        return copy(pages = item.toItemDetailsPages(this))
    }

    private fun RustItem.toItemDetailsPages(
        state: ItemDetailsState
    ) = buildList {
        looting?.takeIf { it.isNotEmpty() }?.let {
            add(ItemDetailsPageUi.Looting(it.toImmutableList()))
        }
        whereToFind?.takeIf { it.isNotEmpty() }?.let {
            add(ItemDetailsPageUi.WhereToFind(it.toImmutableList()))
        }
        lootContents?.takeIf { it.isNotEmpty() }?.let {
            add(ItemDetailsPageUi.Contents(it.toImmutableList()))
        }
        crafting?.takeIf { it.hasContent() }?.let { add(ItemDetailsPageUi.Crafting(it)) }
        tableRecipe?.takeIf { it.hasContent() }?.let {
            add(ItemDetailsPageUi.TableRecipe(it, state.tableRecipeDetails))
        }
        recycling?.takeIf { it.hasContent() }?.let { add(ItemDetailsPageUi.Recycling(it)) }
        raiding?.takeIf { it.hasContent() }?.let {
            add(buildRaidingPage(this@toItemDetailsPages, state))
        }
    }.toImmutableList()

    private fun buildRaidingPage(
        item: RustItem,
        state: ItemDetailsState
    ): ItemDetailsPageUi.Raiding {
        val maxHealth = item.health ?: 0
        val hp = state.raidHp.coerceIn(0, maxHealth)
        val targetQuantity = state.raidTargetQuantity.coerceAtLeast(1)
        val multiplier = if (targetQuantity == 1) {
            if (maxHealth > 0) hp.toFloat() / maxHealth.toFloat() else 1f
        } else {
            targetQuantity.toFloat()
        }
        val raiding = item.raiding
        val detailedRows = when (state.selectedRaidCostFilter) {
            RaidCostFilterUi.ALL -> raiding?.raidingCosts?.allEntries().orEmpty()
            RaidCostFilterUi.EXPLOSIVE -> raiding?.raidingCosts?.explosive.orEmpty()
            RaidCostFilterUi.BULLET -> raiding?.raidingCosts?.bullet.orEmpty()
            RaidCostFilterUi.MELEE -> raiding?.raidingCosts?.melee.orEmpty()
        }

        return ItemDetailsPageUi.Raiding(
            iconUrl = item.iconUrl ?: item.image,
            maxHealth = maxHealth,
            hp = hp,
            targetQuantity = targetQuantity,
            showHpSlider = targetQuantity == 1,
            selectedFilter = state.selectedRaidCostFilter,
            hasRaidCosts = raiding?.raidingCosts?.hasContent() == true,
            raidCalculator = raiding?.raidCalculator.orEmpty()
                .mapIndexed { index, entry ->
                    entry.toUi(
                        id = "calculator-$index-${entry.startingItem?.name.orEmpty()}",
                        multiplier = multiplier,
                        expanded = state.expandedRaidCalculatorIds.contains(
                            "calculator-$index-${entry.startingItem?.name.orEmpty()}"
                        )
                    )
                }
                .toImmutableList(),
            raidCosts = detailedRows
                .mapIndexed { index, entry ->
                    entry.toUi(
                        id = "cost-$index-${entry.raidTool?.id.orEmpty()}-" +
                            entry.extraInfoKey.orEmpty(),
                        multiplier = multiplier,
                        expanded = state.expandedRaidCostIds.contains(
                            "cost-$index-${entry.raidTool?.id.orEmpty()}-" +
                                entry.extraInfoKey.orEmpty()
                        )
                    )
                }
                .toImmutableList()
        )
    }

    private fun RaidCalculatorEntry.toUi(
        id: String,
        multiplier: Float,
        expanded: Boolean
    ): RaidCalculatorEntryUi {
        return RaidCalculatorEntryUi(
            id = id,
            icon = startingItem?.icon,
            title = startingItem?.name.orEmpty(),
            timeToRaidText = timeToRaid?.let {
                formatRaidDuration((it * multiplier).roundToInt())
            },
            amountText = amount
                ?.firstOrNull { it.name == startingItem?.name }
                ?.amount
                ?.takeIf { it > 0 }
                ?.let { formatRaidAmount(it.toDouble(), multiplier) },
            amount = amount.orEmpty()
                .filter { it.amount.hasVisibleAmount() }
                .map { it.toUi(multiplier) }
                .toImmutableList(),
            rawMaterialCost = rawMaterialCost.orEmpty()
                .filter { it.amount.hasVisibleAmount() }
                .map { it.toResourceUi(multiplier) }
                .toImmutableList(),
            expanded = expanded
        )
    }

    private fun RaidingCostEntry.toUi(
        id: String,
        multiplier: Float,
        expanded: Boolean
    ): RaidCostEntryUi {
        return RaidCostEntryUi(
            id = id,
            icon = raidTool?.icon,
            title = raidTool?.name.orEmpty(),
            subtitle = bullet?.name ?: extraInfoKey?.toExtraInfoSubtitle(),
            amountText = amount?.takeIf { it > 0.0 }?.let { formatRaidAmount(it, multiplier) },
            timeToRaidText = timeToRaid?.let {
                formatRaidDuration((it * multiplier).roundToInt())
            },
            raidCost = raidCost.orEmpty()
                .filter { it.amount.hasVisibleAmount() }
                .map { it.toResourceUi(multiplier) }
                .toImmutableList(),
            rawMaterialCost = rawMaterialCost.orEmpty()
                .filter { it.amount.hasVisibleAmount() }
                .map { it.toResourceUi(multiplier) }
                .toImmutableList(),
            expanded = expanded
        )
    }

    private fun String.toExtraInfoSubtitle(): String? {
        return when (this) {
            "TorchLit" -> stringProvider.get(SharedRes.strings.torch_lit)
            "JackhammerRefill" -> stringProvider.get(
                SharedRes.strings.jackhammer_workbench_refill
            )
            "GrenadeThrownLeftClick" -> stringProvider.get(
                SharedRes.strings.grenade_thrown_left_click
            )
            "Deployed" -> stringProvider.get(SharedRes.strings.deployed)
            "LaunchedFromCatapult" -> stringProvider.get(
                SharedRes.strings.launched_from_catapult
            )
            "CostToRepairHead" -> stringProvider.get(SharedRes.strings.cost_to_repair_head)
            "GunUsedSemiRifle" -> stringProvider.get(
                SharedRes.strings.using_semi_automatic_rifle
            )
            "GrenadeStuckRightClick" -> stringProvider.get(
                SharedRes.strings.grenade_stuck_right_click
            )
            else -> null
        }
    }

    private fun RaidCalculatorItem.toUi(multiplier: Float): RaidResourceUi {
        return RaidResourceUi(
            icon = icon,
            name = name,
            amountText = amount
                ?.takeIf { it > 0 }
                ?.let { formatRaidAmount(it.toDouble(), multiplier) },
            tooltipText = name
        )
    }

    private fun RaidCalculatorResource.toResourceUi(multiplier: Float): RaidResourceUi {
        return RaidResourceUi(
            icon = icon,
            name = name,
            amountText = amount
                ?.takeIf { it > 0 }
                ?.let { formatRaidAmount(it.toDouble(), multiplier) },
            tooltipText = buildResourceTooltip(
                name = name,
                icon = icon,
                slug = null,
                amount = amount?.toDouble(),
                mixingTableAmount = mixingTableAmount?.toDouble(),
                multiplier = multiplier
            )
        )
    }

    private fun RaidCostResource.toResourceUi(multiplier: Float): RaidResourceUi {
        return RaidResourceUi(
            icon = icon,
            name = name,
            amountText = amount?.takeIf { it > 0.0 }?.let { formatRaidAmount(it, multiplier) },
            tooltipText = buildResourceTooltip(
                name = name,
                icon = icon,
                slug = slug,
                amount = amount,
                mixingTableAmount = mixingTableAmount,
                multiplier = multiplier
            )
        )
    }

    private fun buildResourceTooltip(
        name: String?,
        icon: String?,
        slug: String?,
        amount: Double?,
        mixingTableAmount: Double?,
        multiplier: Float
    ): String? {
        name ?: return null
        val mixing = mixingTableAmount ?: amount
            ?.takeIf {
                slug?.contains("charcoal", ignoreCase = true) == true ||
                    icon?.contains("charcoal", ignoreCase = true) == true ||
                    name.equals("Charcoal", ignoreCase = true)
            }
            ?.times(2.0 / 3.0)
        val scaledMixing = mixing?.let { (it * multiplier).roundToInt() } ?: return name
        return "$name\n" + stringProvider.get(SharedRes.strings.using_mixing_table, scaledMixing)
    }

    private fun RaidingCosts.allEntries(): List<RaidingCostEntry> {
        return explosive.orEmpty() + bullet.orEmpty() + melee.orEmpty()
    }

    private fun Set<String>.withExpanded(id: String, expanded: Boolean): Set<String> {
        return if (expanded) this + id else this - id
    }

    private fun formatRaidAmount(amount: Double, multiplier: Float): String {
        return "x${(amount * multiplier).roundToInt()}"
    }

    private fun formatRaidDuration(seconds: Int): String {
        val totalMinutes = seconds / 60
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        val remainingSeconds = seconds % 60

        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            totalMinutes > 0 -> "${minutes}m ${remainingSeconds}s"
            else -> "${seconds}s"
        }
    }

    private fun Int?.hasVisibleAmount(): Boolean {
        return this == null || this > 0
    }

    private fun Double?.hasVisibleAmount(): Boolean {
        return this == null || this > 0.0
    }
}
