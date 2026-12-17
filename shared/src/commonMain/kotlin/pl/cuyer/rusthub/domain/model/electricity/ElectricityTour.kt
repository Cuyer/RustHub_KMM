package pl.cuyer.rusthub.domain.model.electricity

/**
 * The planner's two guided tours: the editor's controls on the first visit, and the
 * simulation panel on the first run. Each is shown once per install.
 */
enum class ElectricityTour(val analyticsName: String) {
    EDITOR("editor"),
    SIMULATION("simulation"),
}
