package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppAsyncImage
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.presentation.features.monument.SpawnOptionUi

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SpawnOptionRow(
    option: SpawnOptionUi,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppAsyncImage(
            imageUrl = option.image,
            contentDescription = option.name,
            modifier = Modifier.size(48.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)) {
            Text(
                text = option.name.orEmpty(),
                style = MaterialTheme.typography.titleMediumEmphasized
            )
            option.chance?.let { chance ->
                val percent = if (chance <= 1) chance * 100 else chance
                val label = stringResource(SharedRes.strings.chance.resourceId)
                Text(
                    text = "$label ${"%.1f".format(percent)}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview
@Composable
private fun SpawnOptionRowPreview() {
    RustHubTheme {
        SpawnOptionRow(
            option = SpawnOptionUi(
                key = "scientist",
                name = "Scientist",
                chance = 0.45
            )
        )
    }
}
