package pl.cuyer.rusthub.presentation.features.console

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.ConsoleMonument

/** One row of a console server's monument list. */
@Immutable
data class ConsoleMonumentRowUi(val slug: String, val name: String, val count: Int)

/**
 * The monuments as the details screen lists them: under their display names, A to Z.
 *
 * D11 sends slugs in its own order, which reads as random. [names] holds the app's
 * translated names; a slug without one still reads as a name rather than an id.
 */
fun consoleMonumentRows(
    monuments: List<ConsoleMonument>,
    names: Map<String, String>,
): List<ConsoleMonumentRowUi> =
    monuments
        .map { monument ->
            ConsoleMonumentRowUi(
                slug = monument.slug,
                name = names[monument.slug] ?: slugToName(monument.slug),
                count = monument.count,
            )
        }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
