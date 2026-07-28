package pl.cuyer.rusthub.android.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.ItemSummary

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
                SubcomposeAsyncImage(
                    modifier = imageModifier
                        .size(56.dp)
                        .padding(4.dp),
                    model = rememberImageRequest(item.image),
                    contentDescription = null,
                    loading = {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .shimmer()
                        )
                    },
                    error = {
                        Image(
                            painter = painterResource(
                                getImageByFileName("ic_fallback").drawableResId
                            ),
                            contentDescription = null,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                )
            }
        },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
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
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
    }
}

@Preview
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
