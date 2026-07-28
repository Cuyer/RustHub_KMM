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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.model.MonumentType

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentListItem(
    modifier: Modifier = Modifier,
    monument: Monument,
    typeLabel: String? = null,
    onClick: (String) -> Unit,
) {
    val metadata = buildList {
        monument.attributes?.recyclers?.takeIf { it > 0 }?.let {
            add("${stringResource(SharedRes.strings.recyclers.resourceId)}: $it")
        }
        monument.attributes?.crates?.takeIf { it > 0 }?.let {
            add("${stringResource(SharedRes.strings.crates.resourceId)}: $it")
        }
        monument.attributes?.scientists?.takeIf { it > 0 }?.let {
            add("${stringResource(SharedRes.strings.scientists.resourceId)}: $it")
        }
    }.joinToString(" · ")
    val overline = listOfNotNull(
        typeLabel?.takeIf { it.isNotBlank() },
        stringResource(SharedRes.strings.safe_zone.resourceId)
            .takeIf {
                monument.attributes?.isSafezone == true &&
                    monument.attributes?.type != MonumentType.SAFE_ZONES
            },
    ).joinToString(" · ")

    AppListItem(
        onClick = { monument.slug?.let(onClick) },
        enabled = monument.slug != null,
        modifier = modifier.fillMaxWidth(),
        leadingContent = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = MaterialTheme.shapes.extraSmall,
            ) {
                SubcomposeAsyncImage(
                    modifier = Modifier
                        .size(56.dp)
                        .padding(6.dp),
                    model = rememberImageRequest(monument.iconUrl),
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
        overlineContent = overline.takeIf { it.isNotEmpty() }?.let { label ->
            { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        supportingContent = metadata.takeIf { it.isNotEmpty() }?.let { summary ->
            { Text(text = summary, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        },
    ) {
            Text(
                text = monument.name.orEmpty(),
                style = MaterialTheme.typography.titleMediumEmphasized,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
    }
}

@Preview
@Composable
private fun MonumentListItemPreview() {
    RustHubTheme {
        MonumentListItem(
            monument = Monument(name = "Airfield", slug = "airfield"),
            onClick = {},
        )
    }
}
