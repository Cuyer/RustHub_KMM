package pl.cuyer.rusthub.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ItemQueryTest {
    @Test
    fun wordsAreFoldedAndSplitTheWayTheServerSplitsThem() {
        assertEquals(listOf("semi", "auto"), tokens(" Semi-AUTO  semi "))
        assertEquals(listOf("штурмовая", "lr", "300"), tokens("Штурмовая LR-300"))
        assertEquals(listOf("5.56", "épée"), tokens("5.56 % Épée_"))
        assertEquals(emptyList(), tokens(" - "))
        assertEquals(emptyList(), tokens(null))
    }

    @Test
    fun spellingsOfOneSearchShareACacheKey() {
        assertEquals(ItemQuery(Language.ENGLISH, search = "rifle").cacheKey, ItemQuery(Language.ENGLISH, search = "Rifle ").cacheKey)
        assertNotEquals(ItemQuery(Language.ENGLISH, search = "rifle").cacheKey, ItemQuery(Language.GERMAN, search = "rifle").cacheKey)
        assertNotEquals(ItemQuery(Language.ENGLISH).cacheKey, ItemQuery(Language.ENGLISH, ItemCategory.FOOD).cacheKey)
    }

    private fun tokens(search: String?) = ItemQuery(Language.ENGLISH, search = search).tokens
}
