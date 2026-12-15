package pl.cuyer.rusthub.data.electricity.engine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class CopyableRandomTest {

    @Test
    fun `draws match kotlin's Random with the same seed`() {
        for (seed in listOf(0, 1, -7, Int.MAX_VALUE)) {
            val ours = CopyableRandom(seed)
            val theirs = Random(seed)
            repeat(10_000) { i ->
                when (i % 4) {
                    0 -> assertEquals(theirs.nextInt(), ours.nextInt(), "seed $seed draw $i")
                    1 -> assertEquals(theirs.nextInt(0, 2000), ours.nextInt(0, 2000))
                    2 -> assertEquals(theirs.nextDouble(), ours.nextDouble())
                    else -> assertEquals(theirs.nextFloat(), ours.nextFloat())
                }
            }
        }
    }

    @Test
    fun `a copy draws what the original draws next`() {
        val original = CopyableRandom(0).apply { repeat(37) { nextInt() } }
        val copy = original.copy()

        assertEquals(List(100) { original.nextDouble() }, List(100) { copy.nextDouble() })
    }

    @Test
    fun `drawing from a copy leaves the original alone`() {
        val original = CopyableRandom(0).apply { repeat(11) { nextInt() } }
        val twin = CopyableRandom(0).apply { repeat(11) { nextInt() } }
        val copy = original.copy()

        repeat(50) { copy.nextInt() }

        assertEquals(List(50) { twin.nextInt() }, List(50) { original.nextInt() })
    }
}
