package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import kotlinx.serialization.Serializable
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.base_type
import pl.cuyer.rusthub.better_gene_chance
import pl.cuyer.rusthub.calories
import pl.cuyer.rusthub.clotting
import pl.cuyer.rusthub.comfort
import pl.cuyer.rusthub.crafting_quality
import pl.cuyer.rusthub.decay_time
import pl.cuyer.rusthub.deployable_on_boats
import pl.cuyer.rusthub.digestion_boost
import pl.cuyer.rusthub.duration
import pl.cuyer.rusthub.explodes_on_death
import pl.cuyer.rusthub.grade
import pl.cuyer.rusthub.harvesting_yield
import pl.cuyer.rusthub.headlights
import pl.cuyer.rusthub.health
import pl.cuyer.rusthub.health_over_time
import pl.cuyer.rusthub.horse_dung_production_boost
import pl.cuyer.rusthub.horse_gallop_speed
import pl.cuyer.rusthub.hunger_capacity
import pl.cuyer.rusthub.hunter_vision
import pl.cuyer.rusthub.hydration
import pl.cuyer.rusthub.livestock_handling
import pl.cuyer.rusthub.max_core_temperature
import pl.cuyer.rusthub.max_hp
import pl.cuyer.rusthub.metabolism_boost
import pl.cuyer.rusthub.min_core_temperature
import pl.cuyer.rusthub.mounted_seats
import pl.cuyer.rusthub.ore_yield
import pl.cuyer.rusthub.poison
import pl.cuyer.rusthub.rad_resistance
import pl.cuyer.rusthub.scrap_yield
import pl.cuyer.rusthub.spoil_time
import pl.cuyer.rusthub.storage_slots
import pl.cuyer.rusthub.temperature
import pl.cuyer.rusthub.vision_care
import pl.cuyer.rusthub.wood_yield
import pl.cuyer.rusthub.workbench_tier
import pl.cuyer.rusthub.util.StringProvider

@Serializable
@Immutable
data class ItemAttribute(
    val type: ItemAttributeType,
    val value: String? = null,
)

@Serializable
@Immutable
enum class ItemAttributeType(val key: String) {
    HYDRATION("hydration"),
    CRAFTING_QUALITY("craftingQuality"),
    DURATION("duration"),
    HARVESTING_YIELD("harvestingYield"),
    TEMPERATURE("temperature"),
    MIN_CORE_TEMPERATURE("minCoreTemperature"),
    MAX_CORE_TEMPERATURE("maxCoreTemperature"),
    CALORIES("calories"),
    HUNGER_CAPACITY("hungerCapacity"),
    LIVESTOCK_HANDLING("livestockHandling"),
    HORSE_DUNG_PRODUCTION_BOOST("horseDungProductionBoost"),
    HEALTH("health"),
    HEALTH_OVER_TIME("healthOverTime"),
    HUNTER_VISION("hunterVision"),
    VISION_CARE("visionCare"),
    MAX_HP("maxHp"),
    METABOLISM_BOOST("metabolismBoost"),
    CLOTTING("clotting"),
    COMFORT("comfort"),
    BETTER_GENE_CHANCE("betterGeneChance"),
    DIGESTION_BOOST("digestionBoost"),
    WOOD_YIELD("woodYield"),
    ORE_YIELD("oreYield"),
    SCRAP_YIELD("scrapYield"),
    RAD_RESISTANCE("radResistance"),

    // Attributes the backend scraper started emitting once it stopped identifying them
    // by their translated on-page label. Mostly building and world-entity stats, which
    // previously never reached the API at all. Unknown keys are dropped by
    // `RustItemNetworkMapper`, so these were silently invisible rather than broken.
    BASE_TYPE("baseType"),
    GRADE("grade"),
    DECAY_TIME("decayTime"),
    WORKBENCH_TIER("workbenchTier"),
    SPOIL_TIME("spoilTime"),
    POISON("poison"),
    STORAGE_SLOTS("storageSlots"),
    MOUNTED_SEATS("mountedSeats"),
    HEADLIGHTS("headlights"),
    HORSE_GALLOP_SPEED("horseGallopSpeed"),
    EXPLODES_ON_DEATH("explodesOnDeath"),
    DEPLOYABLE_ON_BOATS("deployableOnBoats");

    companion object {
        fun fromKey(key: String): ItemAttributeType? = values().find { it.key == key }
    }
}


fun ItemAttributeType.toNameRes(stringProvider: StringProvider): String {
    return when (this) {
        ItemAttributeType.HYDRATION -> stringProvider.get(SharedRes.strings.hydration)
        ItemAttributeType.CRAFTING_QUALITY -> stringProvider.get(SharedRes.strings.crafting_quality)
        ItemAttributeType.DURATION -> stringProvider.get(SharedRes.strings.duration)
        ItemAttributeType.HARVESTING_YIELD -> stringProvider.get(SharedRes.strings.harvesting_yield)
        ItemAttributeType.TEMPERATURE -> stringProvider.get(SharedRes.strings.temperature)
        ItemAttributeType.MIN_CORE_TEMPERATURE -> stringProvider.get(SharedRes.strings.min_core_temperature)
        ItemAttributeType.MAX_CORE_TEMPERATURE -> stringProvider.get(SharedRes.strings.max_core_temperature)
        ItemAttributeType.HUNGER_CAPACITY -> stringProvider.get(SharedRes.strings.hunger_capacity)
        ItemAttributeType.LIVESTOCK_HANDLING -> stringProvider.get(SharedRes.strings.livestock_handling)
        ItemAttributeType.HORSE_DUNG_PRODUCTION_BOOST ->
            stringProvider.get(SharedRes.strings.horse_dung_production_boost)
        ItemAttributeType.CALORIES -> stringProvider.get(SharedRes.strings.calories)
        ItemAttributeType.HEALTH -> stringProvider.get(SharedRes.strings.health)
        ItemAttributeType.HEALTH_OVER_TIME -> stringProvider.get(SharedRes.strings.health_over_time)
        ItemAttributeType.HUNTER_VISION -> stringProvider.get(SharedRes.strings.hunter_vision)
        ItemAttributeType.VISION_CARE -> stringProvider.get(SharedRes.strings.vision_care)
        ItemAttributeType.MAX_HP -> stringProvider.get(SharedRes.strings.max_hp)
        ItemAttributeType.METABOLISM_BOOST -> stringProvider.get(SharedRes.strings.metabolism_boost)
        ItemAttributeType.CLOTTING -> stringProvider.get(SharedRes.strings.clotting)
        ItemAttributeType.COMFORT -> stringProvider.get(SharedRes.strings.comfort)
        ItemAttributeType.BETTER_GENE_CHANCE -> stringProvider.get(SharedRes.strings.better_gene_chance)
        ItemAttributeType.DIGESTION_BOOST -> stringProvider.get(SharedRes.strings.digestion_boost)
        ItemAttributeType.WOOD_YIELD -> stringProvider.get(SharedRes.strings.wood_yield)
        ItemAttributeType.ORE_YIELD -> stringProvider.get(SharedRes.strings.ore_yield)
        ItemAttributeType.SCRAP_YIELD -> stringProvider.get(SharedRes.strings.scrap_yield)
        ItemAttributeType.RAD_RESISTANCE -> stringProvider.get(SharedRes.strings.rad_resistance)
        ItemAttributeType.BASE_TYPE -> stringProvider.get(SharedRes.strings.base_type)
        ItemAttributeType.GRADE -> stringProvider.get(SharedRes.strings.grade)
        ItemAttributeType.DECAY_TIME -> stringProvider.get(SharedRes.strings.decay_time)
        ItemAttributeType.WORKBENCH_TIER -> stringProvider.get(SharedRes.strings.workbench_tier)
        ItemAttributeType.SPOIL_TIME -> stringProvider.get(SharedRes.strings.spoil_time)
        ItemAttributeType.POISON -> stringProvider.get(SharedRes.strings.poison)
        ItemAttributeType.STORAGE_SLOTS -> stringProvider.get(SharedRes.strings.storage_slots)
        ItemAttributeType.MOUNTED_SEATS -> stringProvider.get(SharedRes.strings.mounted_seats)
        ItemAttributeType.HEADLIGHTS -> stringProvider.get(SharedRes.strings.headlights)
        ItemAttributeType.HORSE_GALLOP_SPEED -> stringProvider.get(SharedRes.strings.horse_gallop_speed)
        ItemAttributeType.EXPLODES_ON_DEATH -> stringProvider.get(SharedRes.strings.explodes_on_death)
        ItemAttributeType.DEPLOYABLE_ON_BOATS -> stringProvider.get(SharedRes.strings.deployable_on_boats)
    }
}
