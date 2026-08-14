package pl.cuyer.rusthub.presentation.features.item

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.LootContent
import pl.cuyer.rusthub.domain.model.RecyclerOutput
import pl.cuyer.rusthub.domain.model.RustItem
import pl.cuyer.rusthub.presentation.model.DetailUi
import pl.cuyer.rusthub.domain.model.Crafting as ItemCrafting
import pl.cuyer.rusthub.domain.model.Looting as ItemLooting
import pl.cuyer.rusthub.domain.model.TableRecipe as ItemTableRecipe
import pl.cuyer.rusthub.domain.model.WhereToFind as ItemWhereToFind

@Immutable
data class ItemDetailsState(
    val item: RustItem? = null,
    val isLoading: Boolean = true,
    val id: Long? = null,
    val name: String? = null,
    val language: Language? = null,
    val attributeDetails: ImmutableList<DetailUi> = persistentListOf(),
    val header: ItemHeaderUi? = null,
    val pages: ImmutableList<ItemDetailsPageUi> = persistentListOf(),
    val raidTargetQuantity: Int = 1,
    /** How many of this item the player has, for the recycling output. */
    val recyclingQuantity: Int = 1,
    val raidHp: Int = 0,
    val selectedRaidCostFilter: RaidCostFilterUi = RaidCostFilterUi.ALL,
    val expandedRaidCalculatorIds: ImmutableSet<String> = persistentSetOf(),
    val expandedRaidCostIds: ImmutableSet<String> = persistentSetOf(),
)

/**
 * Always-present identity block for the details screen.
 *
 * Previously the screen rendered only the tab pager, so `image`, `description`,
 * `categories`, `stackSize` and `shortName` were fetched and never shown, and an
 * item with no optional data sets rendered as "unavailable" despite being loaded.
 */
@Immutable
data class ItemHeaderUi(
    val name: String,
    val image: String? = null,
    val description: String? = null,
    val categories: ImmutableList<String> = persistentListOf(),
    val stackSize: Int? = null,
    val shortName: String? = null,
)

@Immutable
sealed interface ItemDetailsAction {
    @Immutable
    data object OnRefresh : ItemDetailsAction

    @Immutable
    data class OnLanguageChange(val language: Language) : ItemDetailsAction

    @Immutable
    data class OnRaidTargetQuantityChange(val quantity: Int) : ItemDetailsAction

    @Immutable
    data class OnRecyclingQuantityChange(val quantity: Int) : ItemDetailsAction

    @Immutable
    data class OnRaidHpChange(val hp: Int) : ItemDetailsAction

    @Immutable
    data class OnRaidCostFilterChange(val filter: RaidCostFilterUi) : ItemDetailsAction

    @Immutable
    data class OnRaidCalculatorExpandedChange(
        val id: String,
        val expanded: Boolean
    ) : ItemDetailsAction

    @Immutable
    data class OnRaidCostExpandedChange(
        val id: String,
        val expanded: Boolean
    ) : ItemDetailsAction
}

@Immutable
enum class RaidCostFilterUi(val title: StringResource) {
    ALL(SharedRes.strings.all),
    EXPLOSIVE(SharedRes.strings.explosive),
    BULLET(SharedRes.strings.bullet),
    MELEE(SharedRes.strings.melee)
}

@Immutable
data class RaidResourceUi(
    val icon: String?,
    val name: String?,
    val amountText: String?,
    val tooltipText: String?,
)

@Immutable
data class RaidCalculatorEntryUi(
    val id: String,
    val icon: String?,
    val title: String,
    val timeToRaidText: String?,
    val amountText: String?,
    val amount: ImmutableList<RaidResourceUi>,
    val rawMaterialCost: ImmutableList<RaidResourceUi>,
    val expanded: Boolean,
)

@Immutable
data class RaidCostEntryUi(
    val id: String,
    val icon: String?,
    val title: String,
    val subtitle: String?,
    val subtitleResource: StringResource?,
    val amountText: String?,
    val timeToRaidText: String?,
    val raidCost: ImmutableList<RaidResourceUi>,
    val rawMaterialCost: ImmutableList<RaidResourceUi>,
    val expanded: Boolean,
)

/**
 * One recycling machine, ready to render.
 *
 * The payload no longer ships a fixed safezone/radtown pair, so the title is
 * resolved once in the view model: a translated string when the app knows the
 * machine, otherwise the name that came with the payload.
 */
@Immutable
data class RecyclerUi(
    val id: String,
    val title: String,
    val image: String?,
    val guaranteedOutput: ImmutableList<RecyclerOutput>,
    val extraChanceOutput: ImmutableList<RecyclerOutput>,
)

@Immutable
sealed class ItemDetailsPageUi(val title: StringResource) {
    @Immutable
    data class Looting(val looting: ImmutableList<ItemLooting>) :
        ItemDetailsPageUi(SharedRes.strings.looting)

    @Immutable
    data class WhereToFind(val places: ImmutableList<ItemWhereToFind>) :
        ItemDetailsPageUi(SharedRes.strings.where_to_find)

    @Immutable
    data class Contents(val contents: ImmutableList<LootContent>) :
        ItemDetailsPageUi(SharedRes.strings.contents)

    @Immutable
    data class Crafting(val crafting: ItemCrafting) :
        ItemDetailsPageUi(SharedRes.strings.crafting)

    /**
     * Item stats (hydration, calories, temperature, yields, ...). Used to be
     * rendered inside [TableRecipe], which hid them for every food or clothing
     * item without a mixing-table recipe.
     */
    @Immutable
    data class Attributes(val details: ImmutableList<DetailUi>) :
        ItemDetailsPageUi(SharedRes.strings.attributes)

    @Immutable
    data class TableRecipe(val tableRecipe: ItemTableRecipe) :
        ItemDetailsPageUi(SharedRes.strings.table_recipe)

    /**
     * [quantity] scales the guaranteed output only. Extra-chance output is a
     * per-item probability, not a count, so multiplying it would be meaningless.
     */
    @Immutable
    data class Recycling(
        val recyclers: ImmutableList<RecyclerUi>,
        val quantity: Int,
    ) : ItemDetailsPageUi(SharedRes.strings.recycling)

    @Immutable
    data class Raiding(
        val iconUrl: String?,
        val maxHealth: Int,
        val hp: Int,
        val targetQuantity: Int,
        val showHpSlider: Boolean,
        val selectedFilter: RaidCostFilterUi,
        val hasRaidCosts: Boolean,
        val raidCalculator: ImmutableList<RaidCalculatorEntryUi>,
        val raidCosts: ImmutableList<RaidCostEntryUi>,
    ) : ItemDetailsPageUi(SharedRes.strings.raiding)
}
