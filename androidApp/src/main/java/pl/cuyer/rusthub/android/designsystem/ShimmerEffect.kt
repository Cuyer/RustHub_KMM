package pl.cuyer.rusthub.android.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics

fun Modifier.shimmer(): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "shimmer")

    // 1. Używamy delegaty 'by', co zwraca Float zamiast State<Float>.
    // To ułatwi odczyt w fazie rysowania.
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerAnimation"
    )

    // 2. Pobieramy kolory i kształty RAZ, aby nie robić tego w pętli rysowania
    val shimmerColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val shape = MaterialTheme.shapes.extraSmall

    Modifier
        // 3. graphicsLayer pozwala na przycięcie do kształtu bez wymuszania rekompozycji
        .graphicsLayer {
            this.shape = shape
            clip = true
        }
        // 4. Używamy drawBehind zamiast background()
        .drawBehind {
            // TUTAJ następuje odczyt 'translateAnim'.
            // Ponieważ jesteśmy w bloku rysowania, Compose pominie fazę kompozycji
            // i zaktualizuje tylko piksele na ekranie (0 rekompozycji!).
            val brush = Brush.linearGradient(
                colors = listOf(
                    shimmerColor.copy(alpha = 0.5f),
                    shimmerColor.copy(alpha = 0.7f),
                    shimmerColor.copy(alpha = 0.5f)
                ),
                start = Offset.Zero,
                end = Offset(x = translateAnim, y = translateAnim)
            )
            drawRect(brush)
        }
        .clearAndSetSemantics {}
}