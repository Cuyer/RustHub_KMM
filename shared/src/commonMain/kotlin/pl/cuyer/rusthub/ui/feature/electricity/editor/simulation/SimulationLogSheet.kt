package pl.cuyer.rusthub.ui.feature.electricity.editor.simulation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.electricity_simulation_log_empty
import pl.cuyer.rusthub.electricity_simulation_log_title
import pl.cuyer.rusthub.presentation.features.electricity.editor.SimulationLogEntry
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog

/** The run's newest events, newest first, with each part's label or catalog name. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SimulationLogSheet(
    log: ImmutableList<SimulationLogEntry>,
    plan: ElectricityPlan,
    catalog: ImmutableMap<String, ElectricityComponent>,
    onDismiss: () -> Unit,
    storage: StorageCatalog = StorageCatalog.Empty,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = spacing.medium, end = spacing.medium, bottom = spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
        ) {
            Text(
                text = stringResource(SharedRes.strings.electricity_simulation_log_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            if (log.isEmpty()) {
                Text(
                    text = stringResource(SharedRes.strings.electricity_simulation_log_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
                    items(log, key = { it.id }) { entry ->
                        Text(
                            text = logLine(entry, plan, catalog, storage),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}
