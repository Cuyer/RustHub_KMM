package pl.cuyer.rusthub.android.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.RustHubTheme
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
                    val label = stringResource(SharedRes.strings.amount.resourceId)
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

@Preview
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
