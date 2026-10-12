package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import pl.cuyer.rusthub.ui.util.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.ic_fallback

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ItemListItem(
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
    item: ItemSummary,
    onClick: (Long, String, String?) -> Unit
) {
    AppListItem(
        onClick = {
            onClick(item.id, item.name.orEmpty(), item.image)
        },
        modifier = modifier.fillMaxWidth(),
        leadingContent = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = MaterialTheme.shapes.extraSmall,
            ) {
                // AsyncImage, not SubcomposeAsyncImage: the subcompose variant
                // composes its loading/error slot during the measure phase, and
                // this is a row of the app's busiest list.
                var isLoading by remember(item.image) { mutableStateOf(true) }
                AsyncImage(
                    modifier = imageModifier
                        .size(56.dp)
                        .padding(4.dp)
                        .then(if (isLoading) Modifier.shimmer() else Modifier),
                    model = rememberImageRequest(item.image),
                    contentDescription = null,
                    error = painterResource(SharedRes.images.ic_fallback),
                    onLoading = { isLoading = true },
                    onSuccess = { isLoading = false },
                    onError = { isLoading = false },
                )
            }
        },
        trailingContent = {
            Icon(
                // ArrowRight, not ArrowForward: every other "opens a detail" row in
                // the app (Settings, About, the raid form) uses the caret, and a
                // line arrow beside them on an adjacent screen reads as a
                // different affordance.
                imageVector = Icons.AutoMirrored.Filled.ArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        },
        overlineContent = item.shortName
            ?.takeIf { it.isNotBlank() }
            ?.let { shortName ->
                { Text(text = shortName, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
        supportingContent = item.description
            ?.takeIf { it.isNotBlank() }
            ?.let { description ->
                {
                    Text(
                        text = description,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
    ) {
                Text(
                    text = item.name.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
    }
}

@Composable
private fun ItemListItemPreview() {
    RustHubTheme {
        ItemListItem(
            onClick = { _, _, _ -> },
            item = ItemSummary(
                id = 1L,
                name = "Assault Rifle",
                image = ""
            )
        )
    }
}
