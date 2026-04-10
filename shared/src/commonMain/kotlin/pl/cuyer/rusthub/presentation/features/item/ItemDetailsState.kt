package pl.cuyer.rusthub.presentation.features.item

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.Crafting as ItemCrafting
import pl.cuyer.rusthub.domain.model.LootContent
import pl.cuyer.rusthub.domain.model.Looting as ItemLooting
import pl.cuyer.rusthub.domain.model.Raiding as ItemRaiding
import pl.cuyer.rusthub.domain.model.Recycling as ItemRecycling
import pl.cuyer.rusthub.domain.model.RustItem
import pl.cuyer.rusthub.domain.model.TableRecipe as ItemTableRecipe
import pl.cuyer.rusthub.domain.model.WhereToFind as ItemWhereToFind
import pl.cuyer.rusthub.domain.model.hasContent
import pl.cuyer.rusthub.presentation.model.DetailUi

@Immutable
data class ItemDetailsState(
    val item: RustItem? = null,
    val isLoading: Boolean = true,
    val id: Long? = null,
    val name: String? = null,
    val tableRecipeDetails: ImmutableList<DetailUi> = persistentListOf(),
    val pages: ImmutableList<ItemDetailsPageUi> = persistentListOf(),
)

@Immutable
sealed class ItemDetailsPageUi(val title: StringResource) {
    data class Looting(val looting: List<ItemLooting>) :
        ItemDetailsPageUi(SharedRes.strings.looting)

    data class WhereToFind(val places: List<ItemWhereToFind>) :
        ItemDetailsPageUi(SharedRes.strings.where_to_find)

    data class Contents(val contents: List<LootContent>) :
        ItemDetailsPageUi(SharedRes.strings.contents)

    data class Crafting(val crafting: ItemCrafting) :
        ItemDetailsPageUi(SharedRes.strings.crafting)

    data class TableRecipe(
        val tableRecipe: ItemTableRecipe,
        val details: ImmutableList<DetailUi>
    ) : ItemDetailsPageUi(SharedRes.strings.table_recipe)

    data class Recycling(val recycling: ItemRecycling) :
        ItemDetailsPageUi(SharedRes.strings.recycling)

    data class Raiding(
        val raiding: ImmutableList<ItemRaiding>,
        val iconUrl: String?,
        val health: Int?
    ) : ItemDetailsPageUi(SharedRes.strings.raiding)
}

@Suppress("unused")
internal fun RustItem.toItemDetailsPages(
    tableRecipeDetails: ImmutableList<DetailUi>
): ImmutableList<ItemDetailsPageUi> {
    return buildList {
        looting?.takeIf { it.isNotEmpty() }?.let { add(ItemDetailsPageUi.Looting(it)) }
        whereToFind?.takeIf { it.isNotEmpty() }?.let { add(ItemDetailsPageUi.WhereToFind(it)) }
        lootContents?.takeIf { it.isNotEmpty() }?.let { add(ItemDetailsPageUi.Contents(it)) }
        crafting?.takeIf { it.hasContent() }?.let { add(ItemDetailsPageUi.Crafting(it)) }
        tableRecipe?.takeIf { it.hasContent() }?.let {
            add(ItemDetailsPageUi.TableRecipe(it, tableRecipeDetails))
        }
        recycling?.takeIf { it.hasContent() }?.let { add(ItemDetailsPageUi.Recycling(it)) }
        raiding?.takeIf { it.isNotEmpty() }?.let {
            add(
                ItemDetailsPageUi.Raiding(
                    raiding = it.toImmutableList(),
                    iconUrl = iconUrl ?: image,
                    health = health
                )
            )
        }
    }.toImmutableList()
}
