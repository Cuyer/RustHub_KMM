package pl.cuyer.rusthub.ui.feature.console

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.all
import pl.cuyer.rusthub.community
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleRegion
import pl.cuyer.rusthub.filter_options
import pl.cuyer.rusthub.official
import pl.cuyer.rusthub.platform
import pl.cuyer.rusthub.pve
import pl.cuyer.rusthub.region
import pl.cuyer.rusthub.reset_filters
import pl.cuyer.rusthub.server_type
import pl.cuyer.rusthub.team_limit
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.FilterChipRow
import pl.cuyer.rusthub.ui.designsystem.FilterSection
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * The console filters. Each tap applies at once and reloads the list behind the
 * sheet, as the PC sheet does; "All" is the unset choice in every row.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConsoleFilterSheet(
    query: ConsoleQuery,
    onChange: (ConsoleQuery) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val all = stringResource(SharedRes.strings.all)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.medium)
                .padding(bottom = spacing.large),
        ) {
            Text(
                text = stringResource(SharedRes.strings.filter_options),
                style = MaterialTheme.typography.titleLargeEmphasized,
                modifier = Modifier.semantics { heading() },
            )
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
            AppTextButton(
                modifier = Modifier.align(Alignment.End).padding(top = spacing.medium),
                onClick = { onChange(ConsoleQuery(name = query.name)) },
            ) {
                Text(stringResource(SharedRes.strings.reset_filters))
            }
        }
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
