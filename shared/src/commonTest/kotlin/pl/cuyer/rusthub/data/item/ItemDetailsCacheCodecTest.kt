package pl.cuyer.rusthub.data.item

import database.ItemDetailsEntity
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.data.local.item.ItemDetailsCacheDataSourceImpl
import pl.cuyer.rusthub.data.local.item.decodeItemDetails
import pl.cuyer.rusthub.data.local.item.encodeItemDetailsCache
import pl.cuyer.rusthub.data.local.model.LanguageEntity
import pl.cuyer.rusthub.domain.model.Crafting
import pl.cuyer.rusthub.domain.model.CraftingIngredient
import pl.cuyer.rusthub.domain.model.CraftingRecipe
import pl.cuyer.rusthub.domain.model.ItemIo
import pl.cuyer.rusthub.domain.model.ItemStorage
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.MechanicValue
import pl.cuyer.rusthub.domain.model.RaidCalculatorEntry
import pl.cuyer.rusthub.domain.model.Raiding
import pl.cuyer.rusthub.domain.model.Recycler
import pl.cuyer.rusthub.domain.model.RecyclerOutput
import pl.cuyer.rusthub.domain.model.ReferenceMechanics
import pl.cuyer.rusthub.domain.model.RustItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ItemDetailsCacheCodecTest {
    @Test
    fun completeExistingDetailsAndNewMechanicsRoundTripTogether() {
        val item = RustItem(
            id = 7,
            name = "Generator",
            language = Language.ENGLISH,
            health = 450,
            description = "A complete reference page",
            image = "https://cdn.rusthub.me/generator.webp",
            crafting = Crafting(CraftingRecipe(
                ingredients = listOf(CraftingIngredient(name = "Wood", amount = 100)),
                outputAmount = 1,
            )),
            recycling = listOf(Recycler(
                key = "safezone_recycler",
                guarantedOutput = listOf(RecyclerOutput(name = "Metal Fragments", amount = 25.5)),
            )),
            raiding = Raiding(raidCalculator = listOf(RaidCalculatorEntry(timeToRaid = 120))),
            storage = ItemStorage(slots = 3, lockable = false),
            io = ItemIo(types = listOf("Electric")),
            mechanics = ReferenceMechanics(mapOf(
                "biofuelGenerator" to MechanicValue.Fields(mapOf(
                    "maxFuelPerMinute" to MechanicValue.Number("5"),
                ))
            )),
        )
        val payload = assertNotNull(item.encodeItemDetailsCache(7, Language.ENGLISH, Json))

        assertEquals(item, entity(payload).decodeItemDetails(Json))
    }

    @Test
    fun wrongIdentityOrLanguageCannotPolluteTheRequestedPageCache() {
        assertNull(RustItem(id = 8).encodeItemDetailsCache(7, Language.ENGLISH, Json))
        assertNull(RustItem(language = Language.GERMAN)
            .encodeItemDetailsCache(7, Language.ENGLISH, Json))
        assertNull(entity("""{"id":8}""").decodeItemDetails(Json))
        assertNull(entity("""{"language":"GERMAN"}""").decodeItemDetails(Json))
    }

    @Test
    fun oldSparsePayloadsAndCorruptCacheAreHandledSafely() {
        assertEquals("Milk", entity("""{"name":"Milk"}""").decodeItemDetails(Json)?.name)
        assertNull(entity("{broken").decodeItemDetails(Json))
    }

    @Test
    fun storageLimitCountsUtf8BytesInsteadOfOnlyCharacters() {
        val item = RustItem(
            id = 7,
            description = "ą".repeat(ItemDetailsCacheDataSourceImpl.MAX_PAYLOAD_BYTES / 2),
        )
        assertNull(item.encodeItemDetailsCache(7, Language.ENGLISH, Json))
        assertNotNull(item.copy(description = "ą".repeat(100))
            .encodeItemDetailsCache(7, Language.ENGLISH, Json))
    }

    private fun entity(payload: String): ItemDetailsEntity = ItemDetailsEntity(
        item_id = 7,
        language = LanguageEntity.ENGLISH,
        payload = payload,
        fetched_at = 1,
        last_accessed_at = 1,
    )
}
