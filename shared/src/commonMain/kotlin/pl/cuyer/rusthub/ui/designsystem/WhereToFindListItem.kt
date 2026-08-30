@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.domain.model.LootAmount
import pl.cuyer.rusthub.domain.model.WhereToFind

@Composable
fun WhereToFindListItem(
    modifier: Modifier = Modifier,
    item: WhereToFind
) {
    AppListItem(
        modifier = modifier.fillMaxWidth(),
        leadingContent = {
            AppAsyncImage(
                imageUrl = item.image,
                contentDescription = null,
                modifier = Modifier.size(48.dp)
            )
        },
        supportingContent = item.amount?.let { amount ->
            {
                val amountText = when {
                    amount.min != null && amount.max != null && amount.min != amount.max -> "x${amount.min}-${amount.max}"
                    amount.min != null -> "x${amount.min}"
                    amount.max != null -> "x${amount.max}"
                    else -> null
                }
                amountText?.let { value ->
                    val label = stringResource(SharedRes.strings.amount)
                    Text(
                        text = "$label $value",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
    ) {
        Text(
            text = item.place.orEmpty(),
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WhereToFindListItemPreview() {
    RustHubTheme {
        WhereToFindListItem(
            item = WhereToFind(
                place = "Military Crate",
                image = "",
                amount = LootAmount(6, 6)
            )
        )
    }
}
