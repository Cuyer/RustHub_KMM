package pl.cuyer.rusthub.ui.feature.console

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.all
import pl.cuyer.rusthub.community
import pl.cuyer.rusthub.console_recommended
import pl.cuyer.rusthub.console_sort_by
import pl.cuyer.rusthub.domain.model.ConsoleListTab
import pl.cuyer.rusthub.domain.model.ConsoleOrder
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleRegion
import pl.cuyer.rusthub.filter_options
import pl.cuyer.rusthub.official
import pl.cuyer.rusthub.platform
import pl.cuyer.rusthub.pve
import pl.cuyer.rusthub.region
import pl.cuyer.rusthub.server_type
import pl.cuyer.rusthub.team_limit
import pl.cuyer.rusthub.ui.designsystem.FilterApplyBar
import pl.cuyer.rusthub.ui.designsystem.FilterChipRow
import pl.cuyer.rusthub.ui.designsystem.FilterSection
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * The console filters in PC's sheet frame: the header, a divider, the sections, and
 * [FilterApplyBar]. Each tap applies at once and reloads the list behind the sheet, as on
 * PC, so the bar's count is the applied query's total and its button only closes the sheet.
 * "All" is the unset choice in every row.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConsoleFilterSheet(
    query: ConsoleQuery,
    recommendedAvailable: Boolean,
    resultCount: Int?,
    onChange: (ConsoleQuery) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val all = stringResource(SharedRes.strings.all)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        val header = stringResource(SharedRes.strings.filter_options)
        Text(
            text = header,
            style = MaterialTheme.typography.titleLargeEmphasized,
            modifier = Modifier
                .padding(horizontal = spacing.medium)
                .semantics {
                    heading()
                    contentDescription = header
                },
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = spacing.medium))
        // Five short sections fit on most phones; when they do not (landscape, large
        // text) they scroll and the bar stays pinned under them.
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.medium),
        ) {
            if (recommendedAvailable && query.tab != ConsoleListTab.WIPING_SOON) {
                val recommended = stringResource(SharedRes.strings.console_recommended)
                FilterSection(title = stringResource(SharedRes.strings.console_sort_by)) {
                    FilterChipRow(
                        count = 1,
                        labelAt = { recommended },
                        selectedAt = { query.order == ConsoleOrder.RECOMMENDED },
                        onToggle = {
                            onChange(
                                query.copy(
                                    order = if (query.order == ConsoleOrder.RECOMMENDED) {
                                        ConsoleOrder.DEFAULT
                                    } else {
                                        ConsoleOrder.RECOMMENDED
                                    },
                                ),
                            )
                        },
                    )
                }
            }
            FilterSection(title = stringResource(SharedRes.strings.platform)) {
                ChoiceRow(listOf(null) + ConsolePlatform.entries, query.platform, { it?.label() ?: all }) {
                    onChange(query.copy(platform = it))
                }
            }
            FilterSection(title = stringResource(SharedRes.strings.region)) {
                ChoiceRow(listOf(null) + ConsoleRegion.entries, query.region, { it?.label() ?: all }) {
                    onChange(query.copy(region = it))
                }
            }
            val official = stringResource(SharedRes.strings.official)
            val community = stringResource(SharedRes.strings.community)
            FilterSection(title = stringResource(SharedRes.strings.server_type)) {
                ChoiceRow(listOf(null, true, false), query.official, {
                    when (it) {
                        null -> all
                        true -> official
                        false -> community
                    }
                }) { onChange(query.copy(official = it)) }
            }
            FilterSection(title = stringResource(SharedRes.strings.team_limit)) {
                ChoiceRow(listOf(null, 1, 2, 3, 4), query.teamLimit, { it?.let { limit -> teamLimitLabel(limit) } ?: all }) {
                    onChange(query.copy(teamLimit = it))
                }
            }
            val pve = stringResource(SharedRes.strings.pve)
            FilterSection(title = pve) {
                ChoiceRow(listOf(null, true), query.pve, { if (it == true) pve else all }) {
                    onChange(query.copy(pve = it))
                }
            }
            Spacer(Modifier.height(spacing.medium))
        }
        FilterApplyBar(
            resultCount = resultCount,
            // Clears the filter dimensions only. The search and the tab are not filters,
            // and PC's Reset leaves both alone too.
            onReset = { onChange(ConsoleQuery(name = query.name, tab = query.tab)) },
            onApply = onDismiss,
        )
    }
}

/** One single-choice chip row; a tap on the chosen chip keeps it. */
@Composable
private fun <T> ChoiceRow(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    val labels = options.map { label(it) }
    FilterChipRow(
        count = options.size,
        labelAt = { labels[it] },
        selectedAt = { options[it] == selected },
        onToggle = { onSelect(options[it]) },
    )
}
