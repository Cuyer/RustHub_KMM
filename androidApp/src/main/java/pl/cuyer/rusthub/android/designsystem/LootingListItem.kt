package pl.cuyer.rusthub.android.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.appElevatedCardColors
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.LootAmount
import pl.cuyer.rusthub.domain.model.Looting

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LootingListItem(
    modifier: Modifier = Modifier,
    looting: Looting
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.xmedium, vertical = spacing.xxmedium),
            horizontalArrangement = Arrangement.spacedBy(spacing.medium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SubcomposeAsyncImage(
                modifier = Modifier.size(48.dp),
                model = rememberImageRequest(looting.image),
                contentDescription = looting.from,
                loading = {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .shimmer()
                    )
                },
                error = {
                    Image(
                        painter = painterResource(getImageByFileName("ic_fallback").drawableResId),
                        contentDescription = looting.from,
                        modifier = Modifier.matchParentSize()
                    )
                }
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)) {
                Text(
                    text = looting.from.orEmpty(),
                    style = MaterialTheme.typography.titleLargeEmphasized
                )
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.small)) {
                    looting.chance?.let {
                        val percent = if (it <= 1) it * 100 else it
                        val label = stringResource(SharedRes.strings.chance.resourceId)
                        Text(
                            text = "$label ${"%.1f".format(percent)}%",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    looting.amount?.let { amount ->
                        val amountText = when {
                            amount.min != null && amount.max != null && amount.min != amount.max -> "${amount.min}-${amount.max}"
                            amount.min != null -> amount.min.toString()
                            amount.max != null -> amount.max.toString()
                            else -> null
                        }
                        amountText?.let { value ->
                            val label = stringResource(SharedRes.strings.amount.resourceId)
                            Text(
                                text = "$label $value",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun LootingListItemPreview() {
    RustHubTheme {
        LootingListItem(
            looting = Looting(
                from = "Barrel",
                image = "",
                chance = 0.25,
                amount = LootAmount(1, 2)
            )
        )
    }
}
