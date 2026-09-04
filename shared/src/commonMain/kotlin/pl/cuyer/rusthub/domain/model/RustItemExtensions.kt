package pl.cuyer.rusthub.domain.model

fun Crafting.hasContent(): Boolean {
    return craftingRecipe?.hasContent() == true ||
        researchTableCost?.hasContent() == true ||
        techTreeCost?.hasContent() == true
}

fun CraftingRecipe.hasContent(): Boolean {
    return !ingredients.isNullOrEmpty() ||
        outputAmount != null ||
        outputImage != null ||
        outputName != null
}

fun ResearchTableCost.hasContent(): Boolean {
    return tableImage != null ||
        tableName != null ||
        itemImage != null ||
        itemName != null ||
        itemAmount != null ||
        scrapImage != null ||
        scrapName != null ||
        scrapAmount != null ||
        outputImage != null ||
        outputName != null
}

fun TechTreeCost.hasContent(): Boolean {
    return workbenchImage != null ||
        workbenchName != null ||
        scrapImage != null ||
        scrapName != null ||
        scrapAmount != null ||
        outputName != null
}

fun TableRecipe.hasContent(): Boolean {
    return tableImage != null ||
        tableName != null ||
        !ingredients.isNullOrEmpty() ||
        outputImage != null ||
        outputName != null ||
        outputAmount != null ||
        !totalCost.isNullOrEmpty()
}

fun Recycler.hasContent(): Boolean {
    return image != null ||
        !guarantedOutput.isNullOrEmpty() ||
        !extraChanceOutput.isNullOrEmpty()
}

fun StartingItem.hasContent(): Boolean {
    return icon != null || name != null
}

fun RaidCalculatorEntry.hasContent(): Boolean {
    return startingItem?.hasContent() == true ||
        timeToRaid != null ||
        !amount.isNullOrEmpty() ||
        !rawMaterialCost.isNullOrEmpty()
}

fun RaidTool.hasContent(): Boolean {
    return icon != null || name != null || slug != null || id != null
}

fun RaidCostResource.hasContent(): Boolean {
    return icon != null ||
        name != null ||
        slug != null ||
        amount != null ||
        mixingTableAmount != null
}

fun RaidingCostEntry.hasContent(): Boolean {
    return raidTool?.hasContent() == true ||
        bullet != null ||
        amount != null ||
        timeToRaid != null ||
        damageType != null ||
        !raidCost.isNullOrEmpty() ||
        !rawMaterialCost.isNullOrEmpty()
}

fun RaidingCosts.hasContent(): Boolean {
    return !explosive.isNullOrEmpty() ||
        !bullet.isNullOrEmpty() ||
        !melee.isNullOrEmpty()
}

fun Raiding.hasContent(): Boolean {
    return !raidCalculator.isNullOrEmpty() ||
        raidingCosts?.hasContent() == true
}

fun Detecting.hasContent(): Boolean {
    return !items.isNullOrEmpty()
}

/**
 * Every field is optional, so an item can carry a `storage` object that says
 * nothing. The tab has to be hidden in that case rather than showing an empty
 * fact sheet, which is why presence of the object is not enough.
 */
fun ItemStorage.hasContent(): Boolean {
    return slots != null ||
        lockable != null ||
        storageMonitor != null ||
        storageAdaptor != null ||
        adaptorSockets != null ||
        buildPrivilege != null ||
        lootDroppedPercent != null
}

fun ItemIo.hasContent(): Boolean {
    return !types.isNullOrEmpty() ||
        consumption?.hasContent() == true ||
        generation?.hasContent() == true ||
        !connections.isNullOrEmpty()
}

fun IoRate.hasContent(): Boolean {
    return value != null || type != null || unit != null
}
