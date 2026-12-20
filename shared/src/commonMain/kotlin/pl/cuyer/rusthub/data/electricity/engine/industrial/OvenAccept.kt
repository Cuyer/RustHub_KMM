package pl.cuyer.rusthub.data.electricity.engine.industrial

/**
 * What a furnace takes in which slots (doc §11.1): the spec's stage 1 list in place of the
 * game's temperature test, at low confidence. Stage 2 replaces it with catalog data.
 */
object OvenAccept {
    /** `IsBurnableItem`: the furnace's `fuelType`. */
    val fuel: Set<String> = setOf("wood")

    /** `IsMaterialInput`: cookable at the furnace's temperature. */
    val input: Set<String> = setOf("metal.ore", "sulfur.ore", "hq.metal.ore")

    /** `IsOutputItem`: what the furnace makes, and the fuel's byproduct. */
    val output: Set<String> = setOf("metal.fragments", "sulfur", "metal.refined", "charcoal")
}
