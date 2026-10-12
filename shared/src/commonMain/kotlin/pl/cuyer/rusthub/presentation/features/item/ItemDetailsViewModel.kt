package pl.cuyer.rusthub.presentation.features.item

import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.adaptor_sockets
import pl.cuyer.rusthub.build_privilege
import pl.cuyer.rusthub.consumption
import pl.cuyer.rusthub.cost_to_repair_head
import pl.cuyer.rusthub.deployed
import pl.cuyer.rusthub.generation
import pl.cuyer.rusthub.grenade_stuck_right_click
import pl.cuyer.rusthub.grenade_thrown_left_click
import pl.cuyer.rusthub.io_input
import pl.cuyer.rusthub.io_output
import pl.cuyer.rusthub.jackhammer_workbench_refill
import pl.cuyer.rusthub.launched_from_catapult
import pl.cuyer.rusthub.lockable
import pl.cuyer.rusthub.loot_dropped
import pl.cuyer.rusthub.no
import pl.cuyer.rusthub.percentage_format
import pl.cuyer.rusthub.radtown_recycler
import pl.cuyer.rusthub.safezone_recycler
import pl.cuyer.rusthub.storage_adaptor
import pl.cuyer.rusthub.storage_monitor
import pl.cuyer.rusthub.storage_slots
import pl.cuyer.rusthub.torch_lit
import pl.cuyer.rusthub.using_mixing_table
import pl.cuyer.rusthub.using_semi_automatic_rifle
import pl.cuyer.rusthub.yes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.DetectedFrom
import pl.cuyer.rusthub.domain.model.Detecting
import pl.cuyer.rusthub.domain.model.IoRate
import pl.cuyer.rusthub.domain.model.ItemIo
import pl.cuyer.rusthub.domain.model.ItemStorage
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.RaidCalculatorEntry
import pl.cuyer.rusthub.domain.model.RaidCalculatorItem
import pl.cuyer.rusthub.domain.model.RaidCalculatorResource
import pl.cuyer.rusthub.domain.model.RaidCostResource
import pl.cuyer.rusthub.domain.model.RaidingCostEntry
import pl.cuyer.rusthub.domain.model.RaidingCosts
import pl.cuyer.rusthub.domain.model.Recycler
import pl.cuyer.rusthub.domain.model.RustItem
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.domain.model.hasContent
import pl.cuyer.rusthub.domain.usecase.GetItemDetailsUseCase
import pl.cuyer.rusthub.presentation.features.mechanics.toMechanicsPages
import pl.cuyer.rusthub.presentation.model.DetailUi
import pl.cuyer.rusthub.presentation.model.toDetailUi
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.ReviewPromptCoordinator
import pl.cuyer.rusthub.util.ReviewTrigger
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.getCurrentAppLanguage
import kotlin.math.roundToInt

/** Rough allowance for the spaces [String.humanizeUpstreamKey] inserts. */
private const val WORD_BREAK_HEADROOM = 8

class ItemDetailsViewModel(
    private val getItemDetailsUseCase: GetItemDetailsUseCase,
    private val stringProvider: StringProvider,
    private val id: Long?,
    private val name: String?,
    private val image: String?,
    private val reviewPromptCoordinator: ReviewPromptCoordinator,
    private val analytics: AppAnalytics,
) : BaseViewModel() {

    private var browseReported = false

    private val initialState = ItemDetailsState(
        id = id,
        name = name,
        language = getCurrentAppLanguage(),
        // Seed the identity header from the navigation arguments so the
        // details screen shows the item (and its shared-element image) while
        // the full data set is still loading.
        header = if (name != null || image != null) {
            ItemHeaderUi(name = name.orEmpty(), image = image)
        } else {
            null
        },
    )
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
            is ItemDetailsAction.OnLanguageChange -> refreshIfLanguageChanged(action.language)
            is ItemDetailsAction.OnRaidTargetQuantityChange -> updateRaidingState {
                it.copy(raidTargetQuantity = action.quantity.coerceAtLeast(1))
            }
            is ItemDetailsAction.OnRecyclingQuantityChange -> updateRecyclingState {
                it.copy(recyclingQuantity = action.quantity.coerceAtLeast(1))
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
        observeItem(id, getCurrentAppLanguage())
    }

    /**
     * The rating goodwill for a browse is credited when the screen is LEFT,
     * not when the item landed — see ServerDetailsViewModel.onCleared for the
     * reasoning; same rule, same gate on content having actually showed.
     */
    override fun onCleared() {
        if (browseReported) {
            reviewPromptCoordinator.noteInteraction(ReviewTrigger.CONTENT_BROWSED)
        }
        super.onCleared()
    }

    private fun observeItem(id: Long, language: Language) {
        detailsJob?.cancel()
        updateLoading(true)
        detailsJob = getItemDetailsUseCase(id, language)
            .catch { e ->
                if (e is CancellationException) throw e
                updateLoading(false)
            }
            .onEach { result ->
                when (result) {
                    is Result.Success -> {
                        if (!browseReported) {
                            browseReported = true
                            result.data.slug?.let {
                                analytics.log(AnalyticsEvent.ItemViewed(it))
                            }
                        }
                        _state.update {
                            val attributeDetails = result.data.attributes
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
                                language = language,
                                attributeDetails = attributeDetails,
                                header = result.data.toHeaderUi(),
                                raidHp = raidHp.coerceIn(0, result.data.health ?: 0),
                            ).withBuiltPages()
                        }
                    }
                    is Result.Error -> updateLoading(false)
                }
            }
            .launchIn(coroutineScope)
    }

    fun refresh() {
        (_state.value.id ?: id)?.let { observeItem(it) }
    }

    private fun refreshIfLanguageChanged(language: Language) {
        val current = _state.value
        if (current.language == language) return
        (current.id ?: id)?.let { observeItem(it, language) }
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
                updated.withRebuiltRaidingPage()
            }
        }
    }

    private fun updateRecyclingState(transform: (ItemDetailsState) -> ItemDetailsState) {
        _state.update { current ->
            val updated = transform(current)
            if (updated == current) {
                current
            } else {
                updated.withRebuiltRecyclingPage()
            }
        }
    }

    private fun ItemDetailsState.withBuiltPages(): ItemDetailsState {
        val item = item ?: return copy(pages = persistentListOf())
        return copy(pages = item.toItemDetailsPages(this))
    }

    /**
     * Swaps only the Raiding entry in [ItemDetailsState.pages]. The untouched pages keep their
     * object identity, so their composables' equality checks short-circuit — rebuilding every
     * page here (the old behavior) re-walked all page sources on each HP-slider tick and
     * expand/collapse click. Page membership never changes from raid actions, so a missing
     * Raiding page simply means there is nothing to rebuild.
     */
    private fun ItemDetailsState.withRebuiltRaidingPage(): ItemDetailsState {
        val item = item ?: return this
        if (pages.none { it is ItemDetailsPageUi.Raiding }) return this
        return copy(
            pages = pages.map { page ->
                if (page is ItemDetailsPageUi.Raiding) buildRaidingPage(item, this) else page
            }.toImmutableList()
        )
    }

    /**
     * Same scoping as [withRebuiltRaidingPage], for the recycling quantity stepper. Only the
     * quantity changes on that action, so the page's recycler list keeps its identity.
     */
    private fun ItemDetailsState.withRebuiltRecyclingPage(): ItemDetailsState {
        if (pages.none { it is ItemDetailsPageUi.Recycling }) return this
        return copy(
            pages = pages.map { page ->
                if (page is ItemDetailsPageUi.Recycling) {
                    page.copy(quantity = recyclingQuantity)
                } else {
                    page
                }
            }.toImmutableList()
        )
    }

    private fun RustItem.toItemDetailsPages(
        state: ItemDetailsState
    ) = buildList {
        looting?.takeIf { it.isNotEmpty() }?.let {
            add(ItemDetailsPageUi.Looting(it.toImmutableList()))
        }
        obtaining?.takeIf { it.isNotEmpty() }?.let {
            add(ItemDetailsPageUi.Obtaining(it.toImmutableList()))
        }
        whereToFind?.takeIf { it.isNotEmpty() }?.let {
            add(ItemDetailsPageUi.WhereToFind(it.toImmutableList()))
        }
        lootContents?.takeIf { it.isNotEmpty() }?.let {
            add(ItemDetailsPageUi.Contents(it.toImmutableList()))
        }
        detecting
            ?.filter { it.hasContent() }
            ?.takeIf { it.isNotEmpty() }
            ?.let { locations ->
                add(
                    ItemDetailsPageUi.Detecting(
                        locations.mapIndexed { index, location -> location.toUi(index) }
                            .toImmutableList()
                    )
                )
            }
        detectedFrom?.takeIf { it.isNotEmpty() }?.let { rows ->
            add(
                ItemDetailsPageUi.DetectedFrom(
                    rows.mapIndexed { index, row -> row.toUi(index) }.toImmutableList()
                )
            )
        }
        val mechanicsPages = mechanics?.toMechanicsPages(stringProvider).orEmpty()
        // Animal guidance is the useful overview; HP-only attributes should not hide it.
        val isAnimal = mechanics?.sections?.containsKey("animal") == true
        if (isAnimal) mechanicsPages.forEach { add(ItemDetailsPageUi.Mechanics(it)) }
        state.attributeDetails.takeIf { it.isNotEmpty() }?.let {
            add(ItemDetailsPageUi.Attributes(it))
        }
        if (!isAnimal) mechanicsPages.forEach { add(ItemDetailsPageUi.Mechanics(it)) }
        crafting?.takeIf { it.hasContent() }?.let { add(ItemDetailsPageUi.Crafting(it)) }
        tableRecipe?.takeIf { it.hasContent() }?.let {
            add(ItemDetailsPageUi.TableRecipe(it))
        }
        usedInCrafting?.takeIf { it.isNotEmpty() }?.let {
            add(ItemDetailsPageUi.UsedInCrafting(it.toImmutableList()))
        }
        recycling
            ?.filter { it.hasContent() }
            ?.takeIf { it.isNotEmpty() }
            ?.let { recyclers ->
                add(
                    ItemDetailsPageUi.Recycling(
                        recyclers = recyclers.map { it.toUi() }.toImmutableList(),
                        quantity = state.recyclingQuantity,
                    )
                )
            }
        storage?.takeIf { it.hasContent() }?.let {
            add(ItemDetailsPageUi.Storage(it.toDetailUi()))
        }
        io?.takeIf { it.hasContent() }?.let { add(it.toPage()) }
        raiding?.takeIf { it.hasContent() }?.let {
            add(buildRaidingPage(this@toItemDetailsPages, state))
        }
    }.toImmutableList()

    /**
     * Indexed keys, not the location name: the payload does not promise the
     * locations are distinct, and a duplicate would make the pager key crash.
     */
    private fun Detecting.toUi(index: Int): DetectingGroupUi = DetectingGroupUi(
        id = "detecting-$index-${location.orEmpty()}",
        title = location?.takeIf { it.isNotBlank() }?.humanizeUpstreamKey().orEmpty(),
        items = items.orEmpty().toImmutableList(),
    )

    /**
     * Bounded by detectors x locations rather than by the catalogue, so unlike
     * the reciprocal crafting list this one needs no cap: the largest today is
     * six rows.
     */
    private fun DetectedFrom.toUi(index: Int): DetectedFromRowUi = DetectedFromRowUi(
        id = "detected-from-$index-${name.orEmpty()}-${location.orEmpty()}",
        name = name.orEmpty(),
        image = image,
        location = location?.takeIf { it.isNotBlank() }?.humanizeUpstreamKey().orEmpty(),
        amount = amount,
        chance = chance,
    )

    /**
     * Storage reads as a fact sheet, so it is flattened to the same [DetailUi]
     * pairs the attributes grid renders rather than getting a shape of its own.
     */
    private fun ItemStorage.toDetailUi(): ImmutableList<DetailUi> = buildList {
        slots?.let { add(detail(SharedRes.strings.storage_slots, it.toString())) }
        lockable?.let { add(detail(SharedRes.strings.lockable, it.toYesNo())) }
        storageMonitor?.let { add(detail(SharedRes.strings.storage_monitor, it.toYesNo())) }
        storageAdaptor?.let { add(detail(SharedRes.strings.storage_adaptor, it.toYesNo())) }
        adaptorSockets?.let { add(detail(SharedRes.strings.adaptor_sockets, it.toString())) }
        buildPrivilege?.let { add(detail(SharedRes.strings.build_privilege, it.toYesNo())) }
        lootDroppedPercent?.let {
            add(
                detail(
                    SharedRes.strings.loot_dropped,
                    stringProvider.get(SharedRes.strings.percentage_format, it.toPercent())
                )
            )
        }
    }.toImmutableList()

    private fun ItemIo.toPage(): ItemDetailsPageUi.Io = ItemDetailsPageUi.Io(
        // Carried across as they arrive. The set is open-ended upstream, so an
        // unfamiliar type renders as its own chip instead of being dropped.
        types = types.orEmpty().filter { it.isNotBlank() }.toImmutableList(),
        rates = buildList {
            consumption?.takeIf { it.hasContent() }?.let {
                add(detail(SharedRes.strings.consumption, it.format()))
            }
            generation?.takeIf { it.hasContent() }?.let {
                add(detail(SharedRes.strings.generation, it.format()))
            }
        }.toImmutableList(),
        connections = connections.orEmpty()
            .mapIndexed { index, connection ->
                IoConnectionUi(
                    id = "io-connection-$index-${connection.name.orEmpty()}",
                    name = connection.name.orEmpty(),
                    directionLabel = connection.direction
                        ?.takeIf { it.isNotBlank() }
                        ?.let { direction ->
                            direction.toDirectionResource()
                                ?.let { stringProvider.get(it) }
                                ?: direction.humanizeUpstreamKey()
                        },
                    type = connection.type?.takeIf { it.isNotBlank() },
                )
            }
            .toImmutableList(),
    )

    private fun IoRate.format(): String {
        val figure = value?.formatRate() ?: return unit.orEmpty()
        return unit?.takeIf { it.isNotBlank() }?.let { "$figure $it" } ?: figure
    }

    /** Whole rates print without a decimal tail; fractional ones keep theirs. */
    private fun Double.formatRate(): String {
        return if (this == toLong().toDouble()) toLong().toString() else toString()
    }

    private fun Double.toPercent(): Int {
        // Same normalization Looting.chance gets: the payload reports this as a
        // 0..1 fraction for some items and as a 0..100 figure for others.
        return (if (this <= 1.0) this * 100 else this).roundToInt()
    }

    private fun Boolean.toYesNo(): String {
        return stringProvider.get(if (this) SharedRes.strings.yes else SharedRes.strings.no)
    }

    private fun detail(title: StringResource, value: String): DetailUi {
        return DetailUi(title = stringProvider.get(title), value = value)
    }

    private fun String.toDirectionResource(): StringResource? {
        return when (lowercase()) {
            "input" -> SharedRes.strings.io_input
            "output" -> SharedRes.strings.io_output
            else -> null
        }
    }

    /**
     * Upstream ships these as raw PascalCase identifiers
     * ("BeachsideBeachExceptSnow"), which are neither translated nor readable.
     * Splitting on the case boundaries is the most that can be done without a
     * per-value string, and anything already spaced comes back unchanged.
     *
     * A character walk rather than a lookbehind `Regex`: this runs per row per
     * item and would otherwise compile two patterns each time, for a rule that
     * is two comparisons.
     */
    private fun String.humanizeUpstreamKey(): String {
        val source = replace('_', ' ')
        return buildString(source.length + WORD_BREAK_HEADROOM) {
            source.forEachIndexed { index, char ->
                val previous = source.getOrNull(index - 1)
                val next = source.getOrNull(index + 1)
                val startsWord = char.isUpperCase() &&
                    previous != null &&
                    !previous.isWhitespace() &&
                    // "HMLMG Body" keeps its acronym together; only the last
                    // capital of a run starts a word, and only before a
                    // lowercase tail.
                    (!previous.isUpperCase() || next?.isLowerCase() == true)
                if (startsWord && isNotEmpty()) append(' ')
                append(char)
            }
        }.trim()
    }

    private fun Recycler.toUi(): RecyclerUi = RecyclerUi(
        id = key,
        title = title(),
        image = image,
        guaranteedOutput = guarantedOutput.orEmpty().toImmutableList(),
        extraChanceOutput = extraChanceOutput.orEmpty().toImmutableList(),
    )

    /**
     * The payload ships an open-ended set of recyclers, so only the two the app
     * has translations for are resolved from resources. Anything else falls
     * back to the payload name, and finally to the slug itself so a new machine
     * still renders with a readable header.
     */
    private fun Recycler.title(): String {
        recyclerTitleResource(key)?.let { return stringProvider.get(it) }
        name?.takeIf { it.isNotBlank() }?.let { return it }
        return key.replace('_', ' ')
            .replaceFirstChar { it.uppercase() }
    }

    private fun recyclerTitleResource(key: String): StringResource? {
        // Tolerates both the current slugs ("safezone_recycler") and the
        // camelCase keys the payload used before ("safezoneRecycler").
        return when (key.lowercase().filter { it.isLetterOrDigit() }) {
            "safezonerecycler" -> SharedRes.strings.safezone_recycler
            "radtownrecycler" -> SharedRes.strings.radtown_recycler
            else -> null
        }
    }

    private fun RustItem.toHeaderUi(): ItemHeaderUi = ItemHeaderUi(
        name = name.orEmpty(),
        image = image ?: iconUrl,
        description = description?.takeIf { it.isNotBlank() },
        categories = categories
            ?.map { it.displayName(stringProvider) }
            ?.toImmutableList()
            ?: persistentListOf(),
        stackSize = stackSize?.takeIf { it > 1 },
        shortName = shortName?.takeIf { it.isNotBlank() },
    )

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
        }.distinctBy { it.identityKey() }
        val calculatorRows = raiding?.raidCalculator.orEmpty()
            .distinctBy { it.identityKey() }

        return ItemDetailsPageUi.Raiding(
            iconUrl = item.iconUrl ?: item.image,
            maxHealth = maxHealth,
            hp = hp,
            targetQuantity = targetQuantity,
            showHpSlider = targetQuantity == 1,
            selectedFilter = state.selectedRaidCostFilter,
            hasRaidCosts = raiding?.raidingCosts?.hasContent() == true,
            raidCalculator = calculatorRows
                .map { entry ->
                    val id = "calculator-${entry.identityKey()}"
                    entry.toUi(
                        id = id,
                        multiplier = multiplier,
                        expanded = state.expandedRaidCalculatorIds.contains(id)
                    )
                }
                .toImmutableList(),
            raidCosts = detailedRows
                .map { entry ->
                    val id = "cost-${entry.identityKey()}"
                    entry.toUi(
                        id = id,
                        multiplier = multiplier,
                        expanded = state.expandedRaidCostIds.contains(id)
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
            subtitle = bullet?.name,
            subtitleResource = extraInfoKey
                ?.takeIf { bullet == null }
                ?.toExtraInfoSubtitleResource(),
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

    private fun String.toExtraInfoSubtitleResource(): StringResource? {
        return when (this) {
            "TorchLit" -> SharedRes.strings.torch_lit
            "JackhammerRefill" -> SharedRes.strings.jackhammer_workbench_refill
            "GrenadeThrownLeftClick" -> SharedRes.strings.grenade_thrown_left_click
            "Deployed" -> SharedRes.strings.deployed
            "LaunchedFromCatapult" -> SharedRes.strings.launched_from_catapult
            "CostToRepairHead" -> SharedRes.strings.cost_to_repair_head
            "GunUsedSemiRifle" -> SharedRes.strings.using_semi_automatic_rifle
            "GrenadeStuckRightClick" -> SharedRes.strings.grenade_stuck_right_click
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

    private fun RaidCalculatorEntry.identityKey(): String {
        return listOf(
            startingItem?.icon.orEmpty(),
            timeToRaid?.toString().orEmpty(),
            amount.orEmpty().joinToString(";") {
                listOf(it.icon.orEmpty(), it.amount?.toString().orEmpty()).joinToString(":")
            },
            rawMaterialCost.orEmpty().joinToString(";") {
                listOf(
                    it.icon.orEmpty(),
                    it.amount?.toString().orEmpty(),
                    it.mixingTableAmount?.toString().orEmpty()
                ).joinToString(":")
            }
        ).joinToString("|")
    }

    private fun RaidingCostEntry.identityKey(): String {
        return listOf(
            raidTool?.id ?: raidTool?.slug ?: raidTool?.icon ?: raidTool?.name.orEmpty(),
            bullet?.id ?: bullet?.slug ?: bullet?.name.orEmpty(),
            amount?.toString().orEmpty(),
            timeToRaid?.toString().orEmpty(),
            damageType.orEmpty(),
            extraInfoKey.orEmpty(),
            raidCost.orEmpty().joinToString(";") { it.identityKey() },
            rawMaterialCost.orEmpty().joinToString(";") { it.identityKey() }
        ).joinToString("|")
    }

    private fun RaidCostResource.identityKey(): String {
        return listOf(
            slug ?: icon ?: name.orEmpty(),
            amount?.toString().orEmpty(),
            mixingTableAmount?.toString().orEmpty()
        ).joinToString(":")
    }

    private fun ImmutableSet<String>.withExpanded(id: String, expanded: Boolean): ImmutableSet<String> {
        return if (expanded) (this + id).toImmutableSet() else (this - id).toImmutableSet()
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
