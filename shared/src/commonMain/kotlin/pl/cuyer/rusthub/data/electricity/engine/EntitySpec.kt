package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement

/** What an entity is built from: the placed element, its catalog item and the rules. */
class EntitySpec(
    val element: PlacedElement,
    val component: ElectricityComponent,
    val rules: ElectricityRules,
)
