package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.defaultShimmerTheme
import com.valentinilk.shimmer.rememberShimmer
import pl.cuyer.rusthub.ui.util.prefersReducedMotion
import com.valentinilk.shimmer.shimmer as libraryShimmer

/**
 * Loading shimmer used by every placeholder row and [AppAsyncImage] loading slot in the app,
 * drawn by compose-shimmer.
 *
 * Every placeholder shares one window-bound [Shimmer] from [LocalAppShimmerHost], so they all
 * sweep in unison however late each one appears.
 */
@Composable
fun Modifier.shimmer(): Modifier {
    val color = MaterialTheme.colorScheme.surfaceContainerHighest
    // This is the app's most pervasive animation - every skeleton row, every
    // image loading slot - and it ran an unconditional infinite frame loop. The
    // raid list alone paints 32 concurrently animating surfaces on first paint,
    // so ignoring Reduce Motion here undid the setting more than anywhere else.
    // A flat fill keeps the identical footprint, so layout does not shift.
    if (prefersReducedMotion()) {
        return this
            .clip(MaterialTheme.shapes.extraSmall)
            .drawBehind { drawRect(color.copy(alpha = StaticAlpha)) }
            .clearAndSetSemantics {}
    }
    val host = LocalAppShimmerHost.current
    DisposableEffect(host) {
        host.acquire()
        onDispose { host.release() }
    }
    val shimmer = host.shimmer
    val clipped = this.clip(MaterialTheme.shapes.extraSmall)
    // The library masks only what is drawn inside it (to its right in the chain), so the
    // fill comes after it; many placeholder boxes have no background of their own. Until
    // the shared instance exists - the first frame after the first placeholder appears -
    // the fill stands still at the top of the sweep.
    val swept = if (shimmer != null) clipped.libraryShimmer(shimmer) else clipped
    return swept
        .background(color.copy(alpha = SweepFillAlpha))
        .clearAndSetSemantics {}
}

private const val StaticAlpha = 0.6f

/** With [AppShimmerTheme]'s 0.71 shader edges this sweeps 0.5-0.7, the band the app always had. */
private const val SweepFillAlpha = 0.7f

/**
 * compose-shimmer's default look on the app's old timing: a continuous 1 s sweep with no
 * pause. Under the default DstIn blend only alpha counts, so the edges dim the fill to 0.71.
 */
private val AppShimmerTheme = defaultShimmerTheme.copy(
    animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1_000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
    ),
    shaderColors = listOf(
        Color.White.copy(alpha = 0.71f),
        Color.White,
        Color.White.copy(alpha = 0.71f),
    ),
)

/**
 * Owns the one [Shimmer] every placeholder shares.
 *
 * compose-shimmer animates an instance for as long as the composable that remembered it
 * stays composed, drawn or not. Remembered unconditionally at the theme root it would ask
 * for a frame on every vsync for the app's whole life - on iOS a full redraw each time - so
 * [AppShimmerDriver] composes it only while at least one placeholder is attached.
 */
@Stable
internal class AppShimmerHost {
    private var users by mutableIntStateOf(0)

    val isActive by derivedStateOf { users > 0 }

    var shimmer: Shimmer? by mutableStateOf(null)

    fun acquire() {
        users++
    }

    fun release() {
        users--
    }
}

internal val LocalAppShimmerHost: ProvidableCompositionLocal<AppShimmerHost> =
    staticCompositionLocalOf { error("RustHubTheme provides LocalAppShimmerHost") }

/** Placed once, at the theme root; emits no UI. */
@Composable
internal fun AppShimmerDriver(host: AppShimmerHost) {
    if (host.isActive) {
        val shimmer = rememberShimmer(ShimmerBounds.Window, AppShimmerTheme)
        DisposableEffect(shimmer) {
            host.shimmer = shimmer
            onDispose { host.shimmer = null }
        }
    }
}
