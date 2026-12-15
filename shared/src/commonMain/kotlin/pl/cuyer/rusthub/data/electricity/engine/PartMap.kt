package pl.cuyer.rusthub.data.electricity.engine

/**
 * While a simulation is copied ([Simulation.copy]): the copy of each part of the source run, so
 * a part's state that refers to another part refers to that part's copy.
 */
class PartMap internal constructor(private val copies: Map<IoEntity, IoEntity>) {

    /** The copy of [source], a part of the simulation being copied. */
    @Suppress("UNCHECKED_CAST")
    operator fun <T : IoEntity> get(source: T): T = copies.getValue(source) as T
}
