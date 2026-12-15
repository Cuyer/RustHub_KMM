package pl.cuyer.rusthub.domain.model.electricity

/**
 * How fast simulation mode runs (doc §3, time and speeds): game seconds per real second, or
 * one in-game hour per real second, whose game seconds differ by day and by night.
 */
enum class SimulationSpeed(val analyticsName: String) {
    X1("1x"),
    X10("10x"),
    X60("60x"),
    HOUR_PER_SECOND("1h_per_s"),
}
