package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.android.designsystem.rememberImageRequest
import pl.cuyer.rusthub.android.designsystem.shimmer

import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.UsableEntity

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentUsableEntitiesPage(
    entities: ImmutableList<UsableEntity>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        items(
            items = entities,
            key = { "${it.name.orEmpty()}-${it.image.orEmpty()}-${it.amount}" },
            contentType = { "usable_entity" }
        ) { entity ->
            UsableEntityCard(
                entity = entity,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UsableEntityCard(
    entity: UsableEntity,
    modifier: Modifier = Modifier
) {
    val imageRequest = rememberImageRequest(entity.image)
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(
                    horizontal = spacing.xmedium,
                    vertical = spacing.xxmedium
                ),
            horizontalArrangement = Arrangement.spacedBy(spacing.medium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(48.dp)) {
                if (entity.image != null) {
                    SubcomposeAsyncImage(
                        modifier = Modifier.matchParentSize(),
                        model = imageRequest,
                        contentDescription = entity.name,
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
                                contentDescription = entity.name,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    )
                } else {
                    Image(
                        painter = painterResource(
                            getImageByFileName("ic_fallback").drawableResId
                        ),
                        contentDescription = entity.name,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }

            Text(
                modifier = Modifier.weight(1f),
                text = entity.name.orEmpty(),
                style = MaterialTheme.typography.titleLargeEmphasized
            )
            entity.amount?.let { amount ->
                Text(
                    text = "x$amount",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}
