package pl.cuyer.rusthub.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import pl.cuyer.rusthub.presentation.features.server.ServerDetailCellUi
import pl.cuyer.rusthub.presentation.features.server.ServerDetailValueTone
import pl.cuyer.rusthub.presentation.features.server.ServerDetailsAction
import pl.cuyer.rusthub.presentation.features.server.ServerDetailsState

/**
 * Interim iOS ServerDetails. Dies when the Android screen moves to commonMain.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ServerDetailsScreen(
    state: ServerDetailsState,
    onAction: (ServerDetailsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LoadingIndicator()
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        state.sections.generalInfo?.let { section ->
            SectionCard(title = section.title) {
                section.headerImage?.let { image ->
                    AsyncImage(
                        model = image,
                        contentDescription = null,
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        contentScale = ContentScale.Crop,
                    )
                }
                section.cells.forEach { DetailRow(it) }
                section.ipAddress?.let { ip ->
                    Text(
                        text = ip,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { onAction(ServerDetailsAction.OnSaveToClipboard(ip)) }
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }

        state.sections.settings?.let { section ->
            SectionCard(title = section.title) {
                section.cells.forEach { DetailRow(it) }
            }
        }

        state.sections.mapInfo?.let { section ->
            SectionCard(title = section.title) {
                section.cells.forEach { DetailRow(it) }
                section.mapImage?.let { image ->
                    AsyncImage(
                        model = image,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clickable { onAction(ServerDetailsAction.OnShowMap) },
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }

        state.sections.description?.let { section ->
            SectionCard(title = section.title) {
                Text(text = section.html, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun DetailRow(cell: ServerDetailCellUi) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = cell.label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = cell.value,
            style = MaterialTheme.typography.bodyMedium,
            color = when (cell.tone) {
                ServerDetailValueTone.SUCCESS -> MaterialTheme.colorScheme.primary
                ServerDetailValueTone.ERROR -> MaterialTheme.colorScheme.error
                ServerDetailValueTone.DEFAULT -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}
