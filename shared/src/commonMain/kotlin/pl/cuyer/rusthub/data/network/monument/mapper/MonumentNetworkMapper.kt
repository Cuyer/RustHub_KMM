package pl.cuyer.rusthub.data.network.monument.mapper

import pl.cuyer.rusthub.data.network.monument.model.*
import pl.cuyer.rusthub.domain.model.*

fun MonumentDto.toDomain(): Monument {
    return Monument(
        name = name,
        slug = slug,
        iconUrl = iconUrl,
        mapUrls = mapUrls,
        attributes = attributes?.toDomain(),
        spawns = spawns?.toDomain(),
        cctvCameras = cctvCameras?.map { it.toDomain() },
        usableEntities = usableEntities?.map { it.toDomain() },
        npcs = npcs?.map { it.toDomain() },
        vendingMachines = vendingMachines?.map { it.toDomain() },
        renting = renting?.map { it.toDomain() },
        mining = mining?.toDomain(),
        puzzles = puzzles?.map { it.toDomain() },
        language = language?.toLanguage() ?: Language.ENGLISH
    )
}

fun MonumentAttributesDto.toDomain(): MonumentAttributes {
    return MonumentAttributes(
        type = type?.toMonumentType(),
        isSafezone = isSafezone,
        hasTunnelEntrance = hasTunnelEntrance,
        hasChinookDropZone = hasChinookDropZone,
        allowsPatrolHeliCrash = allowsPatrolHeliCrash,
        recyclers = recyclers,
        barrels = barrels,
        crates = crates,
        scientists = scientists,
        medianRadiationLevel = medianRadiationLevel,
        maxRadiationLevel = maxRadiationLevel,
        hasRadiation = hasRadiation
    )
}

private fun String.toMonumentType(): MonumentType? = when (this) {
    "Small" -> MonumentType.SMALL
    "Safe Zones" -> MonumentType.SAFE_ZONES
    "Oceanside" -> MonumentType.OCEANSIDE
    "Medium" -> MonumentType.MEDIUM
    "Roadside" -> MonumentType.ROADSIDE
    "Offshore" -> MonumentType.OFFSHORE
    "Deep Sea" -> MonumentType.DEEP_SEA
    "Large" -> MonumentType.LARGE
    else -> null
}

fun MonumentSpawnsDto.toDomain(): MonumentSpawns {
    return MonumentSpawns(
        container = container?.map { it.toDomain() },
        collectable = collectable?.map { it.toDomain() },
        scientist = scientist?.map { it.toDomain() },
        vehicle = vehicle?.map { it.toDomain() },
        other = other?.map { it.toDomain() }
    )
}

fun SpawnGroupDto.toDomain(): SpawnGroup {
    return SpawnGroup(
        options = options?.map { it.toDomain() },
        amount = amount,
        randomized = randomized,
        respawn = respawn
    )
}

fun SpawnOptionDto.toDomain(): SpawnOption {
    return SpawnOption(name = name, chance = chance, image = image, randomized = randomized)
}

fun CctvCameraDto.toDomain(): CctvCamera {
    return CctvCamera(identifier = identifier, image = image)
}

fun UsableEntityDto.toDomain(): UsableEntity {
    return UsableEntity(name = name, amount = amount, image = image)
}

fun MonumentNpcDto.toDomain(): MonumentNpc {
    return MonumentNpc(
        name = name,
        image = image,
        photo = photo,
        missions = missions?.map { it.toDomain() }
    )
}

fun NpcMissionDto.toDomain(): NpcMission {
    return NpcMission(name = name, image = image)
}

fun VendingShopDto.toDomain(): VendingShop {
    return VendingShop(
        name = name,
        photo = photo,
        items = items?.map { it.toDomain() }
    )
}

fun VendingOfferDto.toDomain(): VendingOffer {
    return VendingOffer(
        forSale = forSale?.toDomain(),
        cost = cost?.toDomain(),
        restock = restock
    )
}

fun VendingItemDto.toDomain(): VendingItem {
    return VendingItem(name = name, amount = amount, image = image)
}

fun RentingTypeDto.toDomain(): RentingType {
    return RentingType(
        type = type,
        name = name,
        image = image,
        purchaseCost = purchaseCost?.toDomain(),
        rentCostPerDay = rentCostPerDay?.toDomain(),
        unitsAvailable = unitsAvailable,
        storageSlots = storageSlots,
        entities = entities?.map { it.toDomain() }
    )
}

fun RentingCostDto.toDomain(): RentingCost {
    return RentingCost(name = name, amount = amount, image = image)
}

fun MiningDto.toDomain(): Mining {
    return Mining(
        item = item?.toDomain(),
        productionItems = productionItems?.map { it.toDomain() },
        productionItemsAreChoices = productionItemsAreChoices,
        timePerFuelSeconds = timePerFuelSeconds
    )
}

fun MiningItemDto.toDomain(): MiningItem {
    return MiningItem(name = name, amount = amount, image = image)
}

fun MiningProductionDto.toDomain(): MiningProduction {
    return MiningProduction(name = name, amount = amount, image = image)
}

fun MonumentPuzzleDto.toDomain(): MonumentPuzzle {
    return MonumentPuzzle(
        needToBring = needToBring?.map { it.toDomain() },
        needToActivate = needToActivate?.map { it.toDomain() },
        entities = entities?.map { list -> list.map { it.toDomain() } }
    )
}

fun PuzzleRequirementDto.toDomain(): PuzzleRequirement {
    return PuzzleRequirement(name = name, amount = amount, image = image)
}

private fun String.toLanguage(): Language = when (lowercase()) {
    "pl" -> Language.POLISH
    "de" -> Language.GERMAN
    "fr" -> Language.FRENCH
    "ru" -> Language.RUSSIAN
    "pt", "pt-br" -> Language.PORTUGUESE
    "es", "es-es" -> Language.SPANISH
    "uk", "uk-ua" -> Language.UKRAINIAN
    else -> Language.ENGLISH
}
