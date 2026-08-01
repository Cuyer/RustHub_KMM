package pl.cuyer.rusthub.domain.model.farming

import androidx.compose.runtime.Immutable

/**
 * The five gene types a Rust plant slot can hold.
 *
 * The three beneficial ("green") genes are ordered first so that the solver can
 * treat `ordinal < GREEN_COUNT` as "this is a good gene" without a lookup, and
 * so [bit] masks stay stable across the whole feature.
 *
 * [symbol] is the in-game letter. It is a **game identifier, not copy** — it
 * must never be localized.
 */
@Immutable
enum class Gene(val symbol: Char, val isBeneficial: Boolean) {
    GROWTH('G', true),
    YIELD('Y', true),
    HARDINESS('H', true),
    WATER('W', false),
    EMPTY('X', false);

    /** Single-bit mask used to express ambiguous crossbreed outcomes. */
    val bit: Int get() = 1 shl ordinal

    companion object {
        /** Number of beneficial genes; they occupy ordinals `0 until GREEN_COUNT`. */
        const val GREEN_COUNT = 3

        /** Slots per plant. Fixed by the game. */
        const val SLOTS = 6

        private val bySymbol: Map<Char, Gene> = entries.associateBy { it.symbol }

        fun fromSymbol(symbol: Char): Gene? = bySymbol[symbol.uppercaseChar()]

        /** All beneficial genes, in ordinal order. */
        val beneficial: List<Gene> = entries.filter { it.isBeneficial }
    }
}
