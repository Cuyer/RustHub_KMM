package pl.cuyer.rusthub.ui.designsystem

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
import androidx.compose.ui.semantics.semantics
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing

@Composable
fun ServerDetail(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.primary
) {
    Row(
        // Label and value are two Text nodes; merging keeps them a single
        // TalkBack stop reading "Map: Procedural" instead of two unrelated ones.
        modifier = modifier.semantics(mergeDescendants = true) {}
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
        modifier = modifier.semantics(mergeDescendants = true) {}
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
        modifier = modifier.semantics(mergeDescendants = true) {}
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
