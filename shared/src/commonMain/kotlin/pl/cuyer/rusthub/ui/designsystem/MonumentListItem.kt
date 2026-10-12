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
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.crates
import pl.cuyer.rusthub.ic_fallback
import pl.cuyer.rusthub.recyclers
import pl.cuyer.rusthub.safe_zone
import pl.cuyer.rusthub.scientists
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.model.MonumentType

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentListItem(
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
    monument: Monument,
    typeLabel: String? = null,
    onClick: (String) -> Unit,
) {
    // Hoisted and remembered: this is a list row, so building two lists, three
    // string concatenations and two joins in the composable body was per-row,
    // per-recomposition garbage on the scroll hot path.
    val recyclersLabel = stringResource(SharedRes.strings.recyclers)
    val cratesLabel = stringResource(SharedRes.strings.crates)
    val scientistsLabel = stringResource(SharedRes.strings.scientists)
    val safeZoneLabel = stringResource(SharedRes.strings.safe_zone)
    val attributes = monument.attributes
    val metadata = remember(attributes, recyclersLabel, cratesLabel, scientistsLabel) {
        buildList {
            attributes?.recyclers?.takeIf { it > 0 }?.let { add("$recyclersLabel: $it") }
            attributes?.crates?.takeIf { it > 0 }?.let { add("$cratesLabel: $it") }
            attributes?.scientists?.takeIf { it > 0 }?.let { add("$scientistsLabel: $it") }
        }.joinToString(" · ")
    }
    val overline = remember(attributes, typeLabel, safeZoneLabel) {
        listOfNotNull(
            typeLabel?.takeIf { it.isNotBlank() },
            safeZoneLabel.takeIf {
                attributes?.isSafezone == true && attributes.type != MonumentType.SAFE_ZONES
            },
        ).joinToString(" · ")
    }

    AppListItem(
        onClick = { monument.slug?.let(onClick) },
        enabled = monument.slug != null,
        modifier = modifier.fillMaxWidth(),
        leadingContent = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = MaterialTheme.shapes.extraSmall,
            ) {
                // AsyncImage, not SubcomposeAsyncImage: no measure-phase
                // subcomposition per row. See ItemListItem.
                var isLoading by remember(monument.iconUrl) { mutableStateOf(true) }
                AsyncImage(
                    // [imageModifier] first, so a shared-element modifier passed by the list
                    // measures the whole 56.dp slot rather than the padded icon inside it -
                    // same order, and same reason, as ItemListItem.
                    modifier = imageModifier
                        .size(56.dp)
                        .padding(6.dp)
                        .then(if (isLoading) Modifier.shimmer() else Modifier),
                    model = rememberImageRequest(monument.iconUrl),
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
        overlineContent = overline.takeIf { it.isNotEmpty() }?.let { label ->
            { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        supportingContent = metadata.takeIf { it.isNotEmpty() }?.let { summary ->
            { Text(text = summary, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        },
    ) {
            Text(
                text = monument.name.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
    }
}

@Composable
private fun MonumentListItemPreview() {
    RustHubTheme {
        MonumentListItem(
            monument = Monument(name = "Airfield", slug = "airfield"),
            onClick = {},
        )
    }
}
