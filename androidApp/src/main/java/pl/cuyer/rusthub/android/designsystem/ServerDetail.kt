package pl.cuyer.rusthub.android.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing

@Composable
fun ServerDetail(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.primary
) {
    Row(
        modifier = modifier
    ) {
        Text(
            style = MaterialTheme.typography.bodyLarge,
            text = "$label: "
        )
        Text(
            style = MaterialTheme.typography.bodyLarge,
            color = valueColor,
            text = value
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ServerDetail(
    modifier: Modifier = Modifier,
    label: String,
    value: Int
) {
    val animatedValue by animateIntAsState(
        targetValue = value,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "server_detail_int"
    )
    Row(
        modifier = modifier
    ) {
        Text(
            style = MaterialTheme.typography.bodyLarge,
            text = "$label: "
        )
        Text(
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            text = animatedValue.toString()
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ServerDetail(
    modifier: Modifier = Modifier,
    label: String,
    value: Float
) {
    val animatedValue by animateFloatAsState(
        targetValue = value,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "server_detail_float"
    )
    Row(
        modifier = modifier
    ) {
        Text(
            style = MaterialTheme.typography.bodyLarge,
            text = "$label: "
        )
        Text(
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            text = "$animatedValue%"
        )
    }
}

@Preview
@Composable
private fun ServerDetailPreview() {
    RustHubTheme {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
            ServerDetail(label = "Map", value = "Procedural")
            ServerDetail(label = "Players", value = 132)
            ServerDetail(label = "Rating", value = 72f)
        }
    }
}
