package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.SubcomposeAsyncImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.cancel
import pl.cuyer.rusthub.dismiss
import pl.cuyer.rusthub.error_image_emote
import pl.cuyer.rusthub.map_gesture_hint
import pl.cuyer.rusthub.zoom_in
import pl.cuyer.rusthub.zoom_out
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.ImageResource

@Composable
fun MapDialog(
    imageUrl: String,
    contentDescription: String,
    onDismiss: () -> Unit
) {
    ZoomableImageDialog(
        imageModel = ZoomableImageModel.Url(imageUrl),
        contentDescription = contentDescription,
        onDismiss = onDismiss
    )
}

@Composable
fun DrawableMapDialog(
    imageResId: ImageResource,
    contentDescription: String,
    onDismiss: () -> Unit
) {
    ZoomableImageDialog(
        imageModel = ZoomableImageModel.DrawableResource(imageResId),
        contentDescription = contentDescription,
        onDismiss = onDismiss
    )
}

private const val MinZoom = 1f
private const val MaxZoom = 5f

/** One press of the "Zoom in" accessibility action; five steps span the range. */
private const val ZoomActionStep = 1.4f

@Immutable
private sealed interface ZoomableImageModel {
    @Immutable
    data class Url(val value: String) : ZoomableImageModel

    @Immutable
    data class DrawableResource(val resId: ImageResource) : ZoomableImageModel
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ZoomableImageDialog(
    imageModel: ZoomableImageModel,
    contentDescription: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        var zoom by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        var zoomAnimationJob by remember { mutableStateOf<Job?>(null) }
        var viewportSize by remember { mutableStateOf(IntSize.Zero) }
        val animationScope = rememberCoroutineScope()
        val doubleTapSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

        /**
         * Zoom about the middle of the viewport, the way the double-tap path
         * zooms about the tap. Used by the accessibility actions, which have no
         * pointer position to anchor to.
         */
        fun zoomBy(factor: Float) {
            zoomAnimationJob?.cancel()
            zoomAnimationJob = null
            val oldZoom = zoom
            val newZoom = (oldZoom * factor).coerceIn(MinZoom, MaxZoom)
            if (newZoom == oldZoom) return
            offset = if (newZoom == MinZoom) {
                Offset.Zero
            } else {
                val center = Offset(viewportSize.width / 2f, viewportSize.height / 2f)
                (offset + center / oldZoom) - (center / newZoom)
            }
            zoom = newZoom
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onSizeChanged { viewportSize = it }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { tapPosition ->
                            zoomAnimationJob?.cancel()
                            val startZoom = zoom
                            val startOffset = offset
                            val targetZoom: Float
                            val targetOffset: Offset
                            if (startZoom > 1f) {
                                targetZoom = 1f
                                targetOffset = Offset.Zero
                            } else {
                                targetZoom = 2.5f
                                targetOffset = (startOffset + tapPosition / startZoom) -
                                    (tapPosition / targetZoom)
                            }
                            zoomAnimationJob = animationScope.launch {
                                AnimationState(initialValue = 0f).animateTo(
                                    targetValue = 1f,
                                    animationSpec = doubleTapSpec,
                                ) {
                                    zoom = startZoom + (targetZoom - startZoom) * value
                                    offset = startOffset + (targetOffset - startOffset) * value
                                }
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, gestureZoom, _ ->
                        zoomAnimationJob?.cancel()
                        zoomAnimationJob = null
                        val oldZoom = zoom
                        val newZoom = (zoom * gestureZoom).coerceIn(MinZoom, MaxZoom)
                        offset = (offset + centroid / oldZoom) - (centroid / newZoom + pan / oldZoom)
                        zoom = newZoom
                    }
                }
        ) {

            val sd = stringResource(SharedRes.strings.map_gesture_hint)
            val zoomInLabel = stringResource(SharedRes.strings.zoom_in)
            val zoomOutLabel = stringResource(SharedRes.strings.zoom_out)
            val imageModifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    translationX = -offset.x * zoom
                    translationY = -offset.y * zoom
                    scaleX = zoom
                    scaleY = zoom
                    transformOrigin = TransformOrigin(0f, 0f)
                }
                // Merged so the image's own content description, the gesture
                // hint and the actions below all land on the single node
                // TalkBack focuses — split across two nodes, focus went to
                // the inner image and the actions were unreachable.
                .semantics(mergeDescendants = true) {
                    stateDescription = sd
                    // Pinch and double-tap were the only ways to zoom, which
                    // leaves out anyone driving the app through a screen
                    // reader or a switch — the hint above told them about a
                    // gesture they cannot make. These put the same range in
                    // the actions menu.
                    customActions = listOf(
                        CustomAccessibilityAction(zoomInLabel) {
                            zoomBy(ZoomActionStep)
                            true
                        },
                        CustomAccessibilityAction(zoomOutLabel) {
                            zoomBy(1f / ZoomActionStep)
                            true
                        },
                    )
                }
            when (imageModel) {
                // Drawn by the painter: Coil has no fetcher for moko's resource type, so the
                // bundled legend used to open as the error face.
                is ZoomableImageModel.DrawableResource -> Image(
                    modifier = imageModifier.fillMaxSize(),
                    painter = painterResource(imageModel.resId),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Fit,
                )

                is ZoomableImageModel.Url -> SubcomposeAsyncImage(
                    modifier = imageModifier,
                    model = imageModel.value,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Fit,
                    loading = {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .shimmer()
                        )
                    },
                    error = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(SharedRes.strings.error_image_emote),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                            )
                        }
                    }
                )
            }
            val dismissLabel = stringResource(SharedRes.strings.dismiss)
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .align(Alignment.TopEnd)
                    .padding(spacing.medium)
                    .semantics {
                        onClick(label = dismissLabel) {
                            onDismiss()
                            true
                        }
                    }
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(SharedRes.strings.cancel),
                    tint = Color.White
                )
            }
        }
    }
}
