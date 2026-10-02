package pl.cuyer.rusthub.data.network.item.mapper

import pl.cuyer.rusthub.data.network.mapper.toReferenceMechanics
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.data.network.item.model.CraftingDto
import pl.cuyer.rusthub.data.network.item.model.DetectedFromDto
import pl.cuyer.rusthub.data.network.item.model.DetectingDto
import pl.cuyer.rusthub.data.network.item.model.DetectingItemDto
import pl.cuyer.rusthub.data.network.item.model.IoConnectionDto
import pl.cuyer.rusthub.data.network.item.model.IoRateDto
import pl.cuyer.rusthub.data.network.item.model.ItemIoDto
import pl.cuyer.rusthub.data.network.item.model.ItemStorageDto
import pl.cuyer.rusthub.data.network.item.model.ObtainingDto
import pl.cuyer.rusthub.data.network.item.model.UsedInCraftingDto
import pl.cuyer.rusthub.data.network.item.model.CraftingIngredientDto
import pl.cuyer.rusthub.data.network.item.model.CraftingRecipeDto
import pl.cuyer.rusthub.data.network.item.model.ItemCategoryDto
import pl.cuyer.rusthub.data.network.item.model.ItemLanguageDto
import pl.cuyer.rusthub.data.network.item.model.ItemSummaryDto
import pl.cuyer.rusthub.data.network.item.model.ItemsResponseDto
import pl.cuyer.rusthub.data.network.item.model.LootContentDto
import pl.cuyer.rusthub.data.network.item.model.LootingDto
import pl.cuyer.rusthub.data.network.item.model.RaidBulletDto
import pl.cuyer.rusthub.data.network.item.model.RaidCalculatorEntryDto
import pl.cuyer.rusthub.data.network.item.model.RaidCostResourceDto
import pl.cuyer.rusthub.data.network.item.model.RaidItemDto
import pl.cuyer.rusthub.data.network.item.model.RaidResourceDto
import pl.cuyer.rusthub.data.network.item.model.RaidToolDto
import pl.cuyer.rusthub.data.network.item.model.RaidingCostEntryDto
import pl.cuyer.rusthub.data.network.item.model.RaidingCostsDto
import pl.cuyer.rusthub.data.network.item.model.RaidingDto
import pl.cuyer.rusthub.data.network.item.model.RecyclerDto
import pl.cuyer.rusthub.data.network.item.model.RecyclerOutputDto
import pl.cuyer.rusthub.data.network.item.model.ResearchTableCostDto
import pl.cuyer.rusthub.data.network.item.model.RustItemDto
import pl.cuyer.rusthub.data.network.item.model.StartingItemDto
import pl.cuyer.rusthub.data.network.item.model.TableRecipeDto
import pl.cuyer.rusthub.data.network.item.model.TableRecipeIngredientDto
import pl.cuyer.rusthub.data.network.item.model.TechTreeCostDto
import pl.cuyer.rusthub.data.network.item.model.WhereToFindDto
import pl.cuyer.rusthub.domain.model.Crafting
import pl.cuyer.rusthub.domain.model.DetectedFrom
import pl.cuyer.rusthub.domain.model.Detecting
import pl.cuyer.rusthub.domain.model.DetectingItem
import pl.cuyer.rusthub.domain.model.IoConnection
import pl.cuyer.rusthub.domain.model.IoRate
import pl.cuyer.rusthub.domain.model.ItemIo
import pl.cuyer.rusthub.domain.model.ItemStorage
import pl.cuyer.rusthub.domain.model.Obtaining
import pl.cuyer.rusthub.domain.model.UsedInCrafting
import pl.cuyer.rusthub.domain.model.CraftingIngredient
import pl.cuyer.rusthub.domain.model.CraftingRecipe
import pl.cuyer.rusthub.domain.model.ItemAttribute
import pl.cuyer.rusthub.domain.model.ItemAttributeType
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.ItemsResponse
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.LootAmount
import pl.cuyer.rusthub.domain.model.LootContent
import pl.cuyer.rusthub.domain.model.Looting
import pl.cuyer.rusthub.domain.model.RaidBullet
import pl.cuyer.rusthub.domain.model.RaidCalculatorEntry
import pl.cuyer.rusthub.domain.model.RaidCalculatorItem
import pl.cuyer.rusthub.domain.model.RaidCalculatorResource
import pl.cuyer.rusthub.domain.model.RaidCostResource
import pl.cuyer.rusthub.domain.model.RaidTool
import pl.cuyer.rusthub.domain.model.Raiding
import pl.cuyer.rusthub.domain.model.RaidingCostEntry
import pl.cuyer.rusthub.domain.model.RaidingCosts
import pl.cuyer.rusthub.domain.model.Recycler
import pl.cuyer.rusthub.domain.model.RecyclerOutput
import pl.cuyer.rusthub.domain.model.ResearchTableCost
import pl.cuyer.rusthub.domain.model.RustItem
import pl.cuyer.rusthub.domain.model.StartingItem
import pl.cuyer.rusthub.domain.model.TableRecipe
import pl.cuyer.rusthub.domain.model.TableRecipeIngredient
import pl.cuyer.rusthub.domain.model.TechTreeCost
import pl.cuyer.rusthub.domain.model.WhereToFind

fun RustItemDto.toDomain(): RustItem {
    return RustItem(
        slug = slug,
        url = url,
        name = name,
        description = description,
        image = image,
        stackSize = stackSize,
        health = health,
        attributes = attributes?.mapNotNull { (key, value) ->
            ItemAttributeType.fromKey(key)?.let { ItemAttribute(it, value) }
        },
        categories = categories?.map { it.toDomain() },
        looting = looting?.map { it.toDomain() },
        lootContents = lootContents?.map { it.toDomain() },
        whereToFind = whereToFind?.map { it.toDomain() },
        crafting = crafting?.toDomain(),
        tableRecipe = tableRecipe?.toDomain(),
        recycling = recycling?.toDomain(),
        raiding = raiding?.toDomain(),
        obtaining = obtaining?.map { it.toDomain() },
        usedInCrafting = usedInCrafting?.map { it.toDomain() },
        detecting = detecting?.map { it.toDomain() },
        detectedFrom = detectedFrom?.map { it.toDomain() },
        storage = storage?.toDomain(),
        io = io?.toDomain(),
        shortName = shortName,
        id = id,
        iconUrl = iconUrl,
        mechanics = mechanics.toReferenceMechanics(),
        language = language?.toDomain(),
    )
}

fun ItemCategoryDto.toDomain(): ItemCategory {
    return when (this) {
        ItemCategoryDto.WEAPONS -> ItemCategory.WEAPONS
        ItemCategoryDto.AMMO -> ItemCategory.AMMO
        ItemCategoryDto.CLOTHES -> ItemCategory.CLOTHES
        ItemCategoryDto.FUN -> ItemCategory.FUN
        ItemCategoryDto.ITEMS -> ItemCategory.ITEMS
        ItemCategoryDto.FOOD -> ItemCategory.FOOD
        ItemCategoryDto.COMPONENTS -> ItemCategory.COMPONENTS
        ItemCategoryDto.MEDICAL -> ItemCategory.MEDICAL
        ItemCategoryDto.ELECTRICAL -> ItemCategory.ELECTRICAL
        ItemCategoryDto.TOOLS -> ItemCategory.TOOLS
        ItemCategoryDto.CONSTRUCTION -> ItemCategory.CONSTRUCTION
        ItemCategoryDto.RESOURCES -> ItemCategory.RESOURCES
        ItemCategoryDto.WORLD -> ItemCategory.WORLD
        ItemCategoryDto.MISC -> ItemCategory.MISC
        ItemCategoryDto.TRAPS -> ItemCategory.TRAPS
        ItemCategoryDto.UNCATEGORIZED -> ItemCategory.UNCATEGORIZED
    }
}

fun ItemLanguageDto.toDomain(): Language {
    return when (this) {
        ItemLanguageDto.FR -> Language.FRENCH
        ItemLanguageDto.EN -> Language.ENGLISH
        ItemLanguageDto.DE -> Language.GERMAN
        ItemLanguageDto.RU -> Language.RUSSIAN
        ItemLanguageDto.PT -> Language.PORTUGUESE
        ItemLanguageDto.ES -> Language.SPANISH
        ItemLanguageDto.UK -> Language.UKRAINIAN
    }
}

fun ItemSummaryDto.toDomain(): ItemSummary {
    return ItemSummary(
        id = id,
        name = name,
        shortName = shortName,
        image = image,
        categories = categories?.map { it.toDomain() }?.toImmutableList() ?: persistentListOf(),
        description = description
    )
}

fun LootingDto.toDomain(): Looting {
    return Looting(
        from = from,
        image = image,
        chance = chance,
        amount = amount?.let { LootAmount(it.min, it.max) }
    )
}

fun CraftingDto.toDomain(): Crafting {
    return Crafting(
        craftingRecipe = craftingRecipe?.toDomain(),
        researchTableCost = researchTableCost?.toDomain(),
        techTreeCost = techTreeCost?.toDomain()
    )
}

fun CraftingRecipeDto.toDomain(): CraftingRecipe {
    return CraftingRecipe(
        ingredients = ingredients?.map { it.toDomain() },
        outputAmount = outputAmount,
        outputImage = outputImage,
        outputName = outputName
    )
}

fun CraftingIngredientDto.toDomain(): CraftingIngredient {
    return CraftingIngredient(
        image = image,
        name = name,
        amount = amount
    )
}

fun ResearchTableCostDto.toDomain(): ResearchTableCost {
    return ResearchTableCost(
        tableImage = tableImage,
        tableName = tableName,
        itemImage = itemImage,
        itemName = itemName,
        itemAmount = itemAmount,
        scrapImage = scrapImage,
        scrapName = scrapName,
        scrapAmount = scrapAmount,
        outputImage = outputImage,
        outputName = outputName
    )
}

fun TechTreeCostDto.toDomain(): TechTreeCost {
    return TechTreeCost(
        workbenchImage = workbenchImage,
        workbenchName = workbenchName,
        scrapImage = scrapImage,
        scrapName = scrapName,
        scrapAmount = scrapAmount,
        outputName = outputName
    )
}

fun TableRecipeDto.toDomain(): TableRecipe {
    return TableRecipe(
        tableImage = tableImage,
        tableName = tableName,
        ingredients = ingredients?.map { it.toDomain() },
        outputImage = outputImage,
        outputName = outputName,
        outputAmount = outputAmount,
        totalCost = totalCost?.map { it.toDomain() }
    )
}

fun TableRecipeIngredientDto.toDomain(): TableRecipeIngredient {
    return TableRecipeIngredient(
        image = image,
        name = name,
        amount = amount,
    )
}

/**
 * Preserves the payload order of the recyclers, which is the order the wiki
 * lists them in.
 */
fun Map<String, RecyclerDto>.toDomain(): List<Recycler> {
    return map { (key, recycler) -> recycler.toDomain(key) }
}

fun RecyclerDto.toDomain(key: String): Recycler {
    return Recycler(
        key = key,
        name = name,
        image = image,
        guarantedOutput = guarantedOutput?.map { it.toDomain() },
        extraChanceOutput = extraChanceOutput?.map { it.toDomain() }
    )
}

fun RecyclerOutputDto.toDomain(): RecyclerOutput {
    return RecyclerOutput(
        image = image,
        name = name,
        amount = amount
    )
}

fun RaidingDto.toDomain(): Raiding {
    return Raiding(
        raidCalculator = raidCalculator?.map { it.toDomain() },
        raidingCosts = raidingCosts?.toDomain()
    )
}

fun RaidCalculatorEntryDto.toDomain(): RaidCalculatorEntry {
    return RaidCalculatorEntry(
        startingItem = startingItem?.toDomain(),
        timeToRaid = timeToRaid,
        amount = amount?.map { it.toDomain() },
        rawMaterialCost = rawMaterialCost?.map { it.toDomain() }
    )
}

fun StartingItemDto.toDomain(): StartingItem = StartingItem(icon = icon, name = name)

fun RaidItemDto.toDomain(): RaidCalculatorItem = RaidCalculatorItem(
    icon = icon,
    name = name,
    amount = amount
)

fun RaidResourceDto.toDomain(): RaidCalculatorResource = RaidCalculatorResource(
    icon = icon,
    name = name,
    amount = amount,
    mixingTableAmount = mixingTableAmount
)

fun RaidingCostsDto.toDomain(): RaidingCosts = RaidingCosts(
    explosive = explosive?.map { it.toDomain() },
    bullet = bullet?.map { it.toDomain() },
    melee = melee?.map { it.toDomain() },
)

fun RaidingCostEntryDto.toDomain(): RaidingCostEntry = RaidingCostEntry(
    raidTool = raidTool?.toDomain(),
    bullet = bullet?.toDomain(),
    amount = amount,
    timeToRaid = timeToRaid,
    damageType = damageType,
    extraInfoKey = extraInfoKey,
    raidCost = raidCost?.map { it.toDomain() },
    rawMaterialCost = rawMaterialCost?.map { it.toDomain() },
)

fun RaidToolDto.toDomain(): RaidTool = RaidTool(
    icon = icon,
    name = name,
    slug = slug,
    id = id,
)

fun RaidBulletDto.toDomain(): RaidBullet = RaidBullet(
    id = id,
    name = name,
    slug = slug,
)

fun RaidCostResourceDto.toDomain(): RaidCostResource = RaidCostResource(
    icon = icon,
    name = name,
    slug = slug,
    amount = amount,
    mixingTableAmount = mixingTableAmount
)

fun LootContentDto.toDomain(): LootContent = LootContent(
    spawn = spawn,
    image = image,
    stack = stack?.let { LootAmount(it.min, it.max) },
    chance = chance,
    amount = amount?.let { LootAmount(it.min, it.max) }
)

fun WhereToFindDto.toDomain(): WhereToFind = WhereToFind(
    place = place,
    image = image,
    amount = amount?.let { LootAmount(it.min, it.max) }
)

fun ItemsResponseDto.toDomain(): ItemsResponse = ItemsResponse(
    page = page,
    size = size,
    totalPages = totalPages,
    totalItems = totalItems,
    items = items.map { it.toDomain() }
)

fun ObtainingDto.toDomain(): Obtaining = Obtaining(
    name = name,
    image = image,
    amount = amount?.let { LootAmount(it.min, it.max) },
    randomized = randomized,
)

fun UsedInCraftingDto.toDomain(): UsedInCrafting = UsedInCrafting(
    name = name,
    image = image,
    amount = amount,
    outputAmount = outputAmount,
)

fun DetectingDto.toDomain(): Detecting = Detecting(
    location = location,
    items = items?.map { it.toDomain() },
)

fun DetectedFromDto.toDomain(): DetectedFrom = DetectedFrom(
    name = name,
    image = image,
    location = location,
    amount = amount?.let { LootAmount(it.min, it.max) },
    chance = chance,
)

fun DetectingItemDto.toDomain(): DetectingItem = DetectingItem(
    name = name,
    image = image,
    amount = amount?.let { LootAmount(it.min, it.max) },
)

fun ItemStorageDto.toDomain(): ItemStorage = ItemStorage(
    slots = slots,
    lockable = lockable,
    storageMonitor = storageMonitor,
    storageAdaptor = storageAdaptor,
    adaptorSockets = adaptorSockets,
    buildPrivilege = buildPrivilege,
    lootDroppedPercent = lootDroppedPercent,
)

/**
 * [ItemIo.types] is carried across verbatim. Mapping it onto an enum here is
 * what would make the next upstream type a hard deserialization failure for the
 * whole item rather than one unfamiliar chip.
 */
fun ItemIoDto.toDomain(): ItemIo = ItemIo(
    types = types,
    consumption = consumption?.toDomain(),
    generation = generation?.toDomain(),
    connections = connections?.map { it.toDomain() },
)

fun IoRateDto.toDomain(): IoRate = IoRate(type = type, value = value, unit = unit)

fun IoConnectionDto.toDomain(): IoConnection = IoConnection(
    type = type,
    direction = direction,
    name = name,
)
