package pl.cuyer.rusthub.ui.navigation

import pl.cuyer.rusthub.presentation.navigation.ElectricityEditor
import pl.cuyer.rusthub.presentation.navigation.NavKey

/**
 * Whether going from [previous] to [current] leaves the electricity editor: an editor replaced
 * by anything that is not an editor (plan 3b ruling 17). Editor over editor, as a duplicate
 * opens, is not leaving; the first key seen, with no [previous], never is.
 */
fun leftElectricityEditor(previous: NavKey?, current: NavKey?): Boolean =
    previous is ElectricityEditor && current !is ElectricityEditor
