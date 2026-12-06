package pl.cuyer.rusthub.ui.feature.console

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.blueprint_wipe
import pl.cuyer.rusthub.console_join_hint
import pl.cuyer.rusthub.copy_name
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.gather_rate
import pl.cuyer.rusthub.loot_rate
import pl.cuyer.rusthub.map_size
import pl.cuyer.rusthub.monuments
import pl.cuyer.rusthub.region
import pl.cuyer.rusthub.seed
import pl.cuyer.rusthub.slots
import pl.cuyer.rusthub.stack_rate
import pl.cuyer.rusthub.team_limit
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.LabelRow
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.wipe_schedule

/**
 * What the listing knows about one console server, and how to get onto it: the
 * game has no join link, so the name is the address.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConsoleServerDetailsSheet(
    server: ConsoleServer,
    onCopyName: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.medium)
                .padding(bottom = spacing.large),
            verticalArrangement = Arrangement.spacedBy(spacing.medium),
        ) {
            Text(
                text = server.name,
                style = MaterialTheme.typography.titleLargeEmphasized,
                modifier = Modifier.semantics { heading() },
            )
            LabelRow(labels = server.chips())
            server.facts().forEach { (label, value) -> Fact(label, value) }
            // The listing's own tags are codes it already turned into the rows
            // above; whatever is left was set by the server's owner.
            val ownerTags = server.tags.filterNot { it.startsWith("d11_") || it.startsWith("server.tag.") || it == "Official" }
            if (ownerTags.isNotEmpty()) LabelRow(labels = ownerTags.toImmutableList())
            AppFilledButton(modifier = Modifier.fillMaxWidth(), onClick = onCopyName) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(SharedRes.strings.copy_name))
            }
            Text(
                text = stringResource(SharedRes.strings.console_join_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ConsoleServer.facts(): List<Pair<String, String>> = buildList {
    region?.let { add(stringResource(SharedRes.strings.region) to it.label()) }
    maxPlayers?.let { add(stringResource(SharedRes.strings.slots) to it.toString()) }
    teamLimit?.let { add(stringResource(SharedRes.strings.team_limit) to teamLimitLabel(it)) }
    seed?.let { add(stringResource(SharedRes.strings.seed) to it.toString()) }
    worldSize?.let { add(stringResource(SharedRes.strings.map_size) to it.toString()) }
    gatherRate?.let { add(stringResource(SharedRes.strings.gather_rate) to it.rateLabel()) }
    lootRate?.let { add(stringResource(SharedRes.strings.loot_rate) to it.rateLabel()) }
    stackRate?.let { add(stringResource(SharedRes.strings.stack_rate) to it.rateLabel()) }
    wipeSchedule?.let { add(stringResource(SharedRes.strings.wipe_schedule) to it.label()) }
    blueprintWipeSchedule?.let { add(stringResource(SharedRes.strings.blueprint_wipe) to it.label()) }
    if (monumentCount > 0) add(stringResource(SharedRes.strings.monuments) to monumentCount.toString())
}

@Composable
private fun Fact(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
