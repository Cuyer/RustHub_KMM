package pl.cuyer.rusthub.data

import database.MonumentEntity
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.data.local.mapper.toMonument
import pl.cuyer.rusthub.data.local.model.LanguageEntity
import pl.cuyer.rusthub.data.network.item.mapper.toDomain
import pl.cuyer.rusthub.data.network.item.model.RustItemDto
import pl.cuyer.rusthub.data.network.mapper.toReferenceMechanics
import pl.cuyer.rusthub.data.network.monument.mapper.toDomain
import pl.cuyer.rusthub.data.network.monument.model.MonumentDto
import pl.cuyer.rusthub.domain.model.ItemAttributeType
import pl.cuyer.rusthub.domain.model.MechanicValue
import pl.cuyer.rusthub.domain.model.ReferenceMechanics
import pl.cuyer.rusthub.domain.model.RustItem
import pl.cuyer.rusthub.domain.model.entries
import pl.cuyer.rusthub.domain.model.flag
import pl.cuyer.rusthub.domain.model.get
import pl.cuyer.rusthub.domain.model.link
import pl.cuyer.rusthub.domain.model.number
import pl.cuyer.rusthub.domain.model.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReferenceMechanicsMappingTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun oldItemAndMonumentPayloadsKeepWorking() {
        val item = json.decodeFromString<RustItemDto>("""{"name":"Milk"}""").toDomain()
        val monument = json.decodeFromString<MonumentDto>(
            """{"name":"Airfield","slug":"airfield"}"""
        ).toDomain()

        assertEquals("Milk", item.name)
        assertNull(item.mechanics)
        assertEquals("Airfield", monument.name)
        assertNull(monument.mechanics)
        assertNull(json.decodeFromString<RustItem>("""{"name":"Milk"}""").mechanics)
    }

    @Test
    fun malformedOptionalRootDoesNotDiscardCoreDetails() {
        for (mechanics in listOf("null", "[]", "false", "42", "\"unavailable\"", "{}")) {
            val payload = """{"name":"Milk","mechanics":$mechanics}"""
            assertEquals("Milk", json.decodeFromString<RustItemDto>(payload).toDomain().name)
            assertNull(json.decodeFromString<RustItemDto>(payload).toDomain().mechanics)
            assertNull(json.decodeFromString<MonumentDto>(payload).toDomain().mechanics)
        }
    }

    @Test
    fun livestockFactsPreserveUnitsFalseFlagsZeroAndUnknownFutureFields() {
        val item = json.decodeFromString<RustItemDto>(
            """
            {
              "name":"Cow", "health":450,
              "attributes":{"hungerCapacity":"+25%","livestockHandling":"+20%",
                "horseDungProductionBoost":"+312.5%"},
              "mechanics":{
                "animal":{"hp":450},
                "livestock":{
                  "needs":{"hydrationDecayRate":1e-05,"comfortableHerdSize":8},
                  "genetics":{"mutationChance":0,"genesEnabled":false},
                  "productionByYield":[{"allele":"Good","cooldownSeconds":187.5}],
                  "futureBalance":{"value":12345678901234567890.12345},
                  "growsInto":null
                }
              }
            }
            """.trimIndent()
        ).toDomain()
        val mechanics = assertNotNull(item.mechanics)
        val livestock = mechanics["livestock"]

        assertEquals(450, item.health)
        assertEquals(450.0, mechanics["animal"]["hp"].number)
        assertEquals(0.00001, livestock["needs"]["hydrationDecayRate"].number)
        assertEquals(8.0, livestock["needs"]["comfortableHerdSize"].number)
        assertEquals(0.0, livestock["genetics"]["mutationChance"].number)
        assertFalse(assertNotNull(livestock["genetics"]["genesEnabled"].flag))
        assertEquals("Good", livestock["productionByYield"].entries.single()["allele"].text)
        assertEquals(
            "12345678901234567890.12345",
            assertIs<MechanicValue.Number>(livestock["futureBalance"]["value"]).value,
        )
        assertIs<MechanicValue.Absent>(livestock["growsInto"])
        assertEquals(
            listOf(
                ItemAttributeType.HUNGER_CAPACITY,
                ItemAttributeType.LIVESTOCK_HANDLING,
                ItemAttributeType.HORSE_DUNG_PRODUCTION_BOOST,
            ),
            item.attributes?.map { it.type },
        )
    }

    @Test
    fun milkActionsAndWrappedLinksSurviveDomainSerialization() {
        val source = json.parseToJsonElement(
            """
            {
              "itemActions":[{
                "command":"skim", "inputAmount":1,
                "requiresRefrigeration":true, "requiredRefrigeratedHours":4,
                "outputs":[{
                  "itemLink":{"id":"cream","displayName":"Cream",
                    "url":"/items/cream","image":"https://cdn.rusthub.me/cream.webp"},
                  "amount":1, "chance":100
                }]
              }],
              "biofuelYield":[{"output":{"amount":1.5},"processSeconds":54}]
            }
            """.trimIndent()
        ).toReferenceMechanics()
        val encoded = json.encodeToString(assertNotNull(source))
        val restored = json.decodeFromString<ReferenceMechanics>(encoded)

        assertEquals(source, restored)
        val action = restored["itemActions"].entries.single()
        assertTrue(assertNotNull(action["requiresRefrigeration"].flag))
        assertEquals(4.0, action["requiredRefrigeratedHours"].number)
        val output = action["outputs"].entries.single()
        assertEquals("Cream", output.link?.name)
        assertEquals("/items/cream", output.link?.url)
        assertEquals("https://cdn.rusthub.me/cream.webp", output.link?.image)
        assertEquals(1.5, restored["biofuelYield"].entries.single()["output"]["amount"].number)
    }

    @Test
    fun linksResolveEntityWrappersWithoutConfusingIdentifiersWithNumericQuantities() {
        val mechanics = assertNotNull(json.parseToJsonElement(
            """
            {
              "vendor":{"entityId":"livestock-vendor",
                "entityLink":{"id":"livestock-vendor","displayName":"Livestock Vendor",
                "url":"/world/livestock-vendor"}},
              "heavyFuseLink":{"id":"fuse-highgrade","displayName":"Heavy Fuse",
                "url":"/items/heavy-fuse"},
              "unavailable":null, "numericLabel":"12"
            }
            """.trimIndent()
        ).toReferenceMechanics())

        assertEquals("Livestock Vendor", mechanics["vendor"].link?.name)
        assertEquals("/items/heavy-fuse", mechanics["heavyFuseLink"].link?.url)
        assertNull(mechanics["unavailable"].link)
        assertNull(mechanics["numericLabel"].number)
        assertTrue(mechanics["unavailable"]["nested"].entries.isEmpty())
    }

    @Test
    fun monumentMechanicsReachRoomCacheAndKeepFractionalLootChances() {
        val monument = json.decodeFromString<MonumentDto>(
            """
            {
              "slug":"airfield", "name":"Airfield",
              "mechanics":{
                "powergridLootRooms":[{
                  "requiredPowergridStage":2, "requiredHeavyFuses":4,
                  "containerSpawns":[{"spawnOptions":[{"chance":0.35}]}]
                }],
                "powergridFeatures":[{"keys":["airfield-airdrop-terminal"],
                  "requiredPowergridStage":3,"requiredHeavyFuses":10}]
              }
            }
            """.trimIndent()
        ).toDomain()
        val mechanics = assertNotNull(monument.mechanics)
        val restored = cachedMonument(json.encodeToString(mechanics)).toMonument(json)

        assertEquals(mechanics, restored.mechanics)
        val room = assertNotNull(restored.mechanics)["powergridLootRooms"].entries.single()
        assertEquals(4.0, room["requiredHeavyFuses"].number)
        val option = room["containerSpawns"].entries.single()["spawnOptions"].entries.single()
        assertEquals(0.35, option["chance"].number)
        assertEquals("Airfield", restored.name)
    }

    @Test
    fun oldOrDamagedOptionalCacheSectionLeavesMonumentReadable() {
        for (mechanics in listOf(null, "{invalid", """{"sections":{"future":{"type":"new"}}}""")) {
            val monument = cachedMonument(mechanics).toMonument(json)
            assertEquals("Airfield", monument.name)
            assertNull(monument.mechanics)
        }
    }

    private fun cachedMonument(mechanics: String?): MonumentEntity = MonumentEntity(
        slug = "airfield",
        name = "Airfield",
        type = "Large",
        iconUrl = null,
        mapUrls = null,
        attributes = null,
        spawns = null,
        cctv_cameras = null,
        usable_entities = null,
        blockers = null,
        npcs = null,
        vending_machines = null,
        renting = null,
        mining = null,
        puzzles = null,
        mechanics = mechanics,
        language = LanguageEntity.ENGLISH,
    )
}
