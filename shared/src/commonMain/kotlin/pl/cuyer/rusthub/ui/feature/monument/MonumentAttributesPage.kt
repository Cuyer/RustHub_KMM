package pl.cuyer.rusthub.ui.feature.monument

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.max_radiation_level
import pl.cuyer.rusthub.median_radiation_level
import pl.cuyer.rusthub.radiation
import pl.cuyer.rusthub.recyclers
import pl.cuyer.rusthub.scientists
import pl.cuyer.rusthub.ui.designsystem.AppFigure
import pl.cuyer.rusthub.ui.designsystem.AppMetricGrid
import pl.cuyer.rusthub.ui.designsystem.MonumentSectionCard
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.appDetailsContentPadding
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.presentation.model.DetailUi

/** How many attributes may be promoted out of the grid, so the row still fits a phone. */
private const val MAX_HEADLINE_ATTRIBUTES = 3

@Composable
fun MonumentAttributesPage(
    details: ImmutableList<DetailUi>,
    modifier: Modifier = Modifier,
) {
    val headline = rememberHeadlineAttributes(details)
    val remaining = remember(details, headline) {
        details.filterNot { detail -> detail in headline }.toImmutableList()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(appDetailsContentPadding()),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
        if (headline.isNotEmpty()) {
            MonumentHeadlineAttributes(
                details = headline,
                modifier = Modifier.padding(horizontal = spacing.xmedium),
            )
        }
        AppMetricGrid(
            details = remaining,
            modifier = Modifier.padding(horizontal = spacing.xmedium),
        )
    }
}

/**
 * The two or three attributes a player actually opens this page for.
 *
 * Radiation decides whether they need a hazmat suit, scientists whether they need a gun, and
 * recyclers whether the trip is worth making at all. In the flat grid those three sat in
 * alphabetical order among "Chinook drop zone" and "Tunnel entrance", every tile identical, so
 * the answer to "can I go here right now" had to be hunted for.
 *
 * Radiation is reported under three different keys depending on what the API knows about a
 * monument, so the slot falls through max level -> median level -> the plain yes/no flag and
 * takes whichever is present. Everything degrades gracefully: a monument that reports none of
 * the three simply gets no headline row and the untouched grid below.
 *
 * Matching is on the *localised* title rather than an English literal - [DetailUi] is built by
 * `StringProvider` before it reaches the UI, so a hard-coded "radiation" would only ever promote
 * anything in English. Comparison stays case-insensitive because the eight translations do not
 * agree on capitalising a title.
 */
@Composable
private fun rememberHeadlineAttributes(
    details: ImmutableList<DetailUi>,
): ImmutableList<DetailUi> {
    val radiationTitles = listOf(
        stringResource(SharedRes.strings.max_radiation_level),
        stringResource(SharedRes.strings.median_radiation_level),
        stringResource(SharedRes.strings.radiation),
    )
    val scientistsTitle = stringResource(SharedRes.strings.scientists)
    val recyclersTitle = stringResource(SharedRes.strings.recyclers)
    return remember(details, radiationTitles, scientistsTitle, recyclersTitle) {
        buildList {
            radiationTitles
                .firstNotNullOfOrNull { title -> details.firstTitled(title) }
                ?.let(::add)
            details.firstTitled(scientistsTitle)?.let(::add)
            details.firstTitled(recyclersTitle)?.let(::add)
        }
            .take(MAX_HEADLINE_ATTRIBUTES)
            .toImmutableList()
    }
}

private fun List<DetailUi>.firstTitled(title: String): DetailUi? {
    return firstOrNull { detail -> detail.title.equals(title, ignoreCase = true) }
}

/**
 * The promoted attributes, as figure-first tiles above the grid.
 *
 * Inverted against `AppMetricCell`, which puts the label above the value: here the number is the
 * headline and the label is its caption, which is the whole point of the promotion. The stronger
 * `secondaryContainer` tone and the emphasised headline scale carry the rest of the contrast,
 * since the grid tiles keep their `surfaceContainerHigh`.
 *
 * `IntrinsicSize.Min` plus `fillMaxHeight` is what keeps the tiles the same height when one
 * caption wraps to two lines and its neighbour does not - three static tiles measured twice is
 * far cheaper than the ragged row a plain `Row` would produce, and unlike a fixed height it
 * cannot clip a long translation.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MonumentHeadlineAttributes(
    details: ImmutableList<DetailUi>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(spacing.xxmedium),
    ) {
        details.forEach { detail ->
            MonumentSectionCard(
                // Caption and figure are two Text nodes; unmerged they are two TalkBack stops
                // with nothing tying the number to the attribute it belongs to.
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .semantics(mergeDescendants = true) {},
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = spacing.xmedium,
                        vertical = spacing.medium,
                    ),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
                ) {
                    AppFigure(
                        text = detail.value,
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                    )
                    Text(
                        text = detail.title,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MonumentAttributesPagePreview() {
    RustHubTheme {
        MonumentAttributesPage(
            details = persistentListOf(
                DetailUi("Type", "Large"),
                DetailUi("Safe zone", "No"),
                DetailUi("Recyclers", "2"),
                DetailUi("Barrels", "18"),
                DetailUi("Crates", "9"),
                DetailUi("Scientists", "12"),
                DetailUi("Max Radiation Level", "25"),
                DetailUi("Tunnel entrance", "Yes")
            )
        )
    }
}
