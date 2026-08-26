package pl.cuyer.rusthub.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import pl.cuyer.rusthub.presentation.features.server.ServerAction
import pl.cuyer.rusthub.presentation.model.ServerListItemUi

/**
 * Server list, ported to Compose Multiplatform.
 *
 * Exercises the two remaining unknowns in one screen: androidx Paging through
 * `LazyPagingItems`, and the per-row detail labels the shared ViewModel
 * pre-formats.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ServerListScreen(
    servers: LazyPagingItems<ServerListItemUi>,
    onAction: (ServerAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
    ) {
        items(
            count = servers.itemCount,
            key = { index -> servers.peek(index)?.id ?: index.toLong() },
        ) { index ->
            val server = servers[index]
            if (server != null) {
                ServerRow(
                    server = server,
                    onClick = {
                        server.id?.let { id ->
                            onAction(ServerAction.OnServerClick(id, server.name))
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ServerRow(
    server: ServerListItemUi,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = server.name,
                style = MaterialTheme.typography.titleMedium,
            )
            server.details.take(3).forEach { detail ->
                Text(
                    text = detail.title + ": " + detail.value,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
