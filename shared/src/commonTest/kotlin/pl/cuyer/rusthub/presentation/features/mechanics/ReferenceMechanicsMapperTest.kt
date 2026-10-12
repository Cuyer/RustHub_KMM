package pl.cuyer.rusthub.presentation.features.mechanics

import dev.icerock.moko.resources.StringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.chance
import pl.cuyer.rusthub.health
import pl.cuyer.rusthub.hours_short
import pl.cuyer.rusthub.mechanics_cooldown
import pl.cuyer.rusthub.mechanics_either_sex
import pl.cuyer.rusthub.mechanics_flee_health
import pl.cuyer.rusthub.mechanics_fuel_minute
import pl.cuyer.rusthub.mechanics_fuel_yield
import pl.cuyer.rusthub.mechanics_gene_bad
import pl.cuyer.rusthub.mechanics_gene_good
import pl.cuyer.rusthub.mechanics_gene_ok
import pl.cuyer.rusthub.mechanics_grows_from
import pl.cuyer.rusthub.mechanics_grows_into
import pl.cuyer.rusthub.mechanics_lifespan
import pl.cuyer.rusthub.mechanics_maturity
import pl.cuyer.rusthub.mechanics_max_crates
import pl.cuyer.rusthub.mechanics_per_hour
import pl.cuyer.rusthub.mechanics_place_temperate
import pl.cuyer.rusthub.mechanics_place_tundra
import pl.cuyer.rusthub.mechanics_power
import pl.cuyer.rusthub.mechanics_refrigerated_time
import pl.cuyer.rusthub.mechanics_refrigeration_container
import pl.cuyer.rusthub.mechanics_respawn
import pl.cuyer.rusthub.mechanics_seconds_short
import pl.cuyer.rusthub.mechanics_sex
import pl.cuyer.rusthub.mechanics_stir_interval
import pl.cuyer.rusthub.mechanics_trust_bonded
import pl.cuyer.rusthub.minutes_short
import pl.cuyer.rusthub.no
import pl.cuyer.rusthub.yes
import pl.cuyer.rusthub.domain.model.MechanicValue
import pl.cuyer.rusthub.domain.model.ReferenceMechanics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReferenceMechanicsMapperTest {
    // Library R.jar contains placeholder IDs on a resource-free host. Moko StringResource
    // equality compares those IDs, so distinct labels compare equal here. Generated SharedRes
    // properties are stable val instances on Android and iOS; identity verifies the selected key
    // without requiring merged Android resources or changing production equality semantics.
    private val labels: (StringResource) -> String = { resource ->
        when {
            resource === SharedRes.strings.hours_short -> "h"
            resource === SharedRes.strings.minutes_short -> "m"
            resource === SharedRes.strings.mechanics_seconds_short -> "s"
            resource === SharedRes.strings.mechanics_gene_good -> "Dobry"
            resource === SharedRes.strings.mechanics_gene_ok -> "Przeciętny"
            resource === SharedRes.strings.mechanics_gene_bad -> "Słaby"
            resource === SharedRes.strings.mechanics_trust_bonded -> "Więź"
            resource === SharedRes.strings.mechanics_either_sex -> "Samiec lub samica"
            resource === SharedRes.strings.mechanics_grows_into -> "Dorasta do"
            resource === SharedRes.strings.mechanics_grows_from -> "Dorasta z"
            resource === SharedRes.strings.mechanics_refrigeration_container -> "Pojemnik do chłodzenia"
            resource === SharedRes.strings.yes -> "Tak"
            resource === SharedRes.strings.no -> "Nie"
            else -> "Długa etykieta sprawdzająca zawijanie tekstu"
        }
    }

    @Test
    fun ignoresUnknownFieldsAndAbsentMechanics() {
        assertTrue(ReferenceMechanics().toMechanicsPages(labels).isEmpty())
        assertTrue(ReferenceMechanics(mapOf(
            "newServerField" to fields("hiddenId" to text("internal-prefab")),
            "livestock" to fields("unrecognized" to text("source-secret")),
        )).toMechanicsPages(labels).isEmpty())
    }

    @Test
    fun cowKeepsFractionalHourlyYieldAndProperUnits() {
        val pages = ReferenceMechanics(mapOf(
            "animal" to fields("hp" to number(450)),
            "livestock" to fields(
                "ageStage" to text("Adult"),
                "timeToGrowSeconds" to number(172800),
                "production" to fields("requiresTame" to MechanicValue.Flag(true)),
                "productionByYield" to entries(fields(
                    "allele" to text("Good"),
                    "cooldownSeconds" to number(187.5),
                    "items" to entries(item("milk", "Mleko", 2)),
                    "itemsPerHour" to entries(item("milk", "Mleko", 38.4)),
                )),
                "needs" to fields("troughFullnessCeiling" to number(0.8)),
            ),
        )).toMechanicsPages(labels)
        val livestock = pages.single()
        assertEquals("livestock", livestock.id)
        assertEquals("450", livestock.metrics.single {
            it.label === SharedRes.strings.health
        }.value)
        val growth = livestock.groups.single { it.id == "growth" }
        assertEquals("48 h", growth.metrics.single {
            it.label === SharedRes.strings.mechanics_lifespan
        }.value)
        val production = livestock.groups.single { it.id == "production" }.rows.single()
        assertEquals("Mleko", production.title)
        assertEquals("Dobry", production.subtitle)
        assertEquals("×2", production.value)
        assertEquals("38.4", production.metrics.single {
            it.label === SharedRes.strings.mechanics_per_hour
        }.value)
        assertEquals("3 m 7.5 s", production.metrics.single {
            it.label === SharedRes.strings.mechanics_cooldown
        }.value)
        assertEquals("80%", livestock.groups.single { it.id == "care" }.metrics.single().value)
    }

    @Test
    fun infantDoesNotAdvertisePrefabFemaleAsActualSex() {
        val page = ReferenceMechanics(mapOf("livestock" to fields(
            "ageStage" to text("Infant"), "sexForm" to text("Female"),
            "timeToGrowSeconds" to number(3600),
        ))).toMechanicsPages(labels).single()
        assertFalse(page.metrics.any { it.label === SharedRes.strings.mechanics_sex })
        assertEquals("1 h", page.groups.single().metrics.single().value)
        assertSame(SharedRes.strings.mechanics_maturity, page.groups.single().metrics.single().label)
    }

    @Test
    fun milkOutputChancesAreAlreadyPercentAndCoolingRemainsVisible() {
        val page = ReferenceMechanics(mapOf("itemActions" to entries(fields(
            "name" to text("Oddziel śmietankę"),
            "inputAmount" to number(1),
            "requiresRefrigeration" to MechanicValue.Flag(true),
            "requiredRefrigeratedHours" to number(4),
            "outputs" to entries(fields(
                "itemLink" to link("cream", "Śmietanka"),
                "amount" to number(1), "chance" to number(100),
            )),
            "refrigeratedContainers" to entries(link("fridge", "Lodówka")),
        )))).toMechanicsPages(labels).single()
        val action = page.groups.single()
        assertEquals("processing", page.id)
        val output = action.rows.single { it.title == "Śmietanka" }
        assertEquals("100%", output.metrics.single().value)
        assertNull(output.subtitle)
        val container = action.rows.single { it.title == "Lodówka" }
        assertEquals("Pojemnik do chłodzenia", container.subtitle)
        assertNull(container.value)
        assertTrue(container.metrics.isEmpty())
        assertEquals("4 h", action.metrics.single {
            it.label === SharedRes.strings.mechanics_refrigerated_time
        }.value)
    }

    @Test
    fun sheepShowsEitherSexAndGrowthLinksKeepTheirDirection() {
        val page = ReferenceMechanics(mapOf("livestock" to fields(
            "ageStage" to text("Adult"), "sexForm" to text("Either"),
            "growsFrom" to entries(link("lamb", "Jagnię")),
            "growsInto" to entries(link("next-stage", "Następny etap")),
        ))).toMechanicsPages(labels).single()
        assertEquals("Samiec lub samica", page.metrics.single {
            it.label === SharedRes.strings.mechanics_sex
        }.value)
        val growth = page.groups.single().rows
        assertEquals("Dorasta z", growth.single { it.title == "Jagnię" }.subtitle)
        assertEquals("Dorasta do", growth.single { it.title == "Następny etap" }.subtitle)
    }

    @Test
    fun powerGridDistinguishesAlternativeCratesAndHidesRespawnSentinel() {
        val page = ReferenceMechanics(mapOf("powergridLootRooms" to entries(fields(
            "requiredPowergridStage" to number(2), "requiredHeavyFuses" to number(4),
            "maxContainers" to number(3),
            "containerSpawns" to entries(fields(
                "amount" to number(3), "minRespawnDelayMinutes" to number(-1),
                "maxRespawnDelayMinutes" to number(-1),
                "spawnOptions" to entries(
                    fields("entity" to link("crate-normal", "Normal crate"),
                        "chance" to number(0.65)),
                    fields("entity" to link("crate-military", "Military crate"),
                        "chance" to number(0.35)),
                ),
            )),
        )))).toMechanicsPages(labels).single()
        val room = page.groups.single()
        assertEquals(listOf("65%", "35%"), room.rows.map { row ->
            row.metrics.single { it.label === SharedRes.strings.chance }.value
        })
        assertTrue(room.rows.all { row ->
            row.metrics.none { it.label === SharedRes.strings.mechanics_respawn }
        })
        assertEquals("3", room.metrics.single {
            it.label === SharedRes.strings.mechanics_max_crates
        }.value)
        assertEquals(2, room.rows.map { it.id }.distinct().size)
    }

    @Test
    fun biofuelPreservesFractionalYieldAndRate() {
        val page = ReferenceMechanics(mapOf("biofuelGenerator" to fields(
            "powerConsumptionRustWatt" to number(5),
            "minutesPerStirAtFullLoad" to number(30),
            "conversions" to entries(fields(
                "itemLink" to link("fish-raw", "Raw Fish"),
                "fuelYield" to number(0.25), "processSeconds" to number(36),
                "fuelPerMinuteFullLoad" to number(1.25),
                "minutesPerStirFullLoad" to number(120),
            )),
        ))).toMechanicsPages(labels).single()
        assertEquals("5 rW", page.metrics.single {
            it.label === SharedRes.strings.mechanics_power
        }.value)
        assertEquals("30 m", page.metrics.single {
            it.label === SharedRes.strings.mechanics_stir_interval
        }.value)
        val conversion = page.groups.single().rows.single()
        assertEquals("0.25", conversion.metrics.single {
            it.label === SharedRes.strings.mechanics_fuel_yield
        }.value)
        assertEquals("1.25", conversion.metrics.single {
            it.label === SharedRes.strings.mechanics_fuel_minute
        }.value)
        assertEquals("120 m", conversion.metrics.single {
            it.label === SharedRes.strings.mechanics_stir_interval
        }.value)
    }

    @Test
    fun duplicateDisplayNamesStillHaveDistinctStableKeys() {
        val mechanics = ReferenceMechanics(mapOf("livestockVendor" to fields(
            "animalsForSale" to entries(
                fields("animal" to link("calf", "Calf"),
                    "isMale" to MechanicValue.Flag(true), "scrapPrice" to number(300)),
                fields("animal" to link("calf", "Calf"),
                    "isMale" to MechanicValue.Flag(false), "scrapPrice" to number(300)),
            ),
        )))
        val first = mechanics.toMechanicsPages(labels)
        val rows = first.single().groups.single().rows
        assertEquals(2, rows.map { it.id }.distinct().size)
        assertEquals(first, mechanics.toMechanicsPages(labels))
    }

    @Test
    fun durationKeepsSubsecondPrecisionAndRejectsNegativeSentinels() {
        assertEquals("2 h 40 m", formatMechanicDuration(9600.0, labels))
        assertEquals("0 s", formatMechanicDuration(0.0, labels))
        assertEquals("1 m", formatMechanicDuration(59.99, labels))
        assertNull(formatMechanicDuration(-1.0, labels))
        assertNull(formatMechanicDuration(Double.NaN, labels))
        assertEquals("0.25%", formatMechanicFraction(0.0025))
    }

    @Test
    fun wildAnimalShowsBehaviourLocationsAndAttackFacts() {
        val animal = fields(
            "hp" to number(325), "kind" to text("Predator"),
            "playerStance" to text("Attack"), "attackerStance" to text("Fear"),
            "fleesBelowHealthFraction" to number(0.2),
            "foundInBiomes" to entries(text("temperate"), text("tundra"), text("unknown-biome")),
            "foundInTopologies" to entries(text("forest")),
            "hunts" to entries(fields("entityLink" to link("boar", "Boar"))),
            "attacks" to entries(fields("damageType" to text("Bite"), "damage" to number(35),
                "range" to number(2.5), "intervalSeconds" to number(3))),
        )
        val page = ReferenceMechanics(mapOf("animal" to animal)).toMechanicsPages {
            when {
                it === SharedRes.strings.mechanics_place_temperate -> "Temperate"
                it === SharedRes.strings.mechanics_place_tundra -> "Tundra"
                else -> labels(it)
            }
        }.single()
        assertEquals("animal", page.id)
        assertEquals("20%", page.groups.single { it.id == "animal-behaviour" }.metrics.single {
            it.label === SharedRes.strings.mechanics_flee_health
        }.value)
        assertEquals("Temperate, Tundra", page.groups.single {
            it.id == "animal-location"
        }.rows.first().subtitle)
        val hunt = page.groups.single { it.id == "animal-hunts" }
        assertFalse(hunt.initiallyExpanded)
        assertEquals("Boar", hunt.rows.single().title)
        assertEquals(listOf("35", "2.5 m", "3 s"), page.groups.single {
            it.id == "animal-attacks"
        }.rows.single().metrics.map { it.value })
    }

    @Test
    fun missingAnimalLocationIsExplicitWithoutInventingBehaviour() {
        val page = ReferenceMechanics(mapOf("animal" to fields("hp" to number(148))))
            .toMechanicsPages(labels).single()
        assertEquals(listOf("animal-location"), page.groups.map { it.id })
        assertEquals("location-unavailable", page.groups.single().rows.single().id)
    }

    @Test
    fun harvestingPreservesTheToolImage() {
        val page = ReferenceMechanics(mapOf("farming" to entries(fields(
            "tool" to link("knife-skinning", "Skinning Knife"),
            "itemsToReceive" to entries(item("leather", "Leather", 100)),
        )))).toMechanicsPages(labels).single()
        assertEquals("https://cdn.rusthelp.com/images/128/knife-skinning.webp", page.groups.single().image)
    }

    @Test
    fun consumableKeepsAuthoredPercentagesAndSpoilage() {
        val food = fields("amountToConsume" to number(1), "spoilTimeHours" to number(48),
            "spoilsInto" to fields("itemLink" to link("spoiled-produce", "Spoiled Produce")),
            "effects" to entries(fields("name" to text("horsegallopspeed"), "value" to number(250),
                "isPercentage" to MechanicValue.Flag(true), "duration" to number(60))))
        val page = ReferenceMechanics(mapOf("consumableEffect" to food)).toMechanicsPages(labels)
            .single { it.id == "food" }
        assertEquals("250%", page.groups.single { it.id == "food-effects" }.rows.single().value)
        assertEquals("48 h", page.groups.single { it.id == "food-spoilage" }.metrics.single().value)
        assertEquals("Spoiled Produce", page.groups.single { it.id == "food-spoilage" }.rows.single().title)
    }

    @Test
    fun randomOutputOnlyActionIsVisibleWithPercentageChance() {
        val action = fields("name" to text("Extract"), "randomOutputs" to entries(fields(
            "itemLink" to link("honey", "Honey"), "amount" to number(1), "chance" to number(90))))
        val page = ReferenceMechanics(mapOf("itemActions" to entries(action))).toMechanicsPages(labels).single()
        assertEquals("Honey", page.groups.single().rows.single().title)
        assertEquals("90%", page.groups.single().rows.single().metrics.single().value)
    }

    @Test
    fun livestockDetailsAreFoldedAndKeepFreshWaterConstraint() {
        val page = ReferenceMechanics(mapOf("livestock" to fields(
            "drinkSources" to fields("freshWaterOnly" to MechanicValue.Flag(true)),
            "needs" to fields("packingRadius" to number(2.5)),
        ))).toMechanicsPages(labels).single()
        assertFalse(page.groups.single { it.id == "space-rules" }.initiallyExpanded)
        assertEquals("2.5 m", page.groups.single { it.id == "space-rules" }.metrics.single().value)
        assertEquals("Tak", page.groups.single { it.id == "drinking-rules" }.metrics.single().value)
    }

    private fun fields(vararg pairs: Pair<String, MechanicValue>) =
        MechanicValue.Fields(mapOf(*pairs))
    private fun entries(vararg values: MechanicValue) = MechanicValue.Entries(values.toList())
    private fun text(value: String) = MechanicValue.Text(value)
    private fun number(value: Number) = MechanicValue.Number(value.toString())
    private fun link(id: String, name: String) = fields(
        "id" to text(id), "displayName" to text(name),
        "image" to text("https://cdn.rusthelp.com/images/128/$id.webp"),
    )
    private fun item(id: String, name: String, amount: Number) = fields(
        "itemLink" to link(id, name), "amount" to number(amount),
    )
}
