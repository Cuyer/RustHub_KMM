package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog

/**
 * What an entity is built from: the placed element, its catalog item, the rules and the
 * storage lists that industrial parts read item facts from (doc §11).
 */
class EntitySpec(
    val element: PlacedElement,
    val component: ElectricityComponent,
    val rules: ElectricityRules,
    val storage: StorageCatalog = StorageCatalog.Empty,
)
