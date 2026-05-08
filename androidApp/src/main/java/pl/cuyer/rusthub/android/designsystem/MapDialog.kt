package pl.cuyer.rusthub.android.designsystem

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.SubcomposeAsyncImage
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.spacing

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
    imageResId: Int,
    contentDescription: String,
    onDismiss: () -> Unit
) {
    ZoomableImageDialog(
        imageModel = ZoomableImageModel.DrawableResource(imageResId),
        contentDescription = contentDescription,
        onDismiss = onDismiss
    )
}

@Immutable
private sealed interface ZoomableImageModel {
    @Immutable
    data class Url(val value: String) : ZoomableImageModel

    @Immutable
    data class DrawableResource(val resId: Int) : ZoomableImageModel
}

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
        fun updateZoom(targetZoom: Float, focus: Offset? = null) {
            val oldZoom = zoom
            val newZoom = targetZoom.coerceIn(1f, 5f)
            if (focus != null) {
                offset = (offset + focus / oldZoom) - (focus / newZoom)
            }
            zoom = newZoom
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { tapPosition ->
                            if (zoom > 1f) {
                                zoom = 1f
                                offset = Offset.Zero
                            } else {
                                updateZoom(2.5f, tapPosition)
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, gestureZoom, _ ->
                        val oldZoom = zoom
                        val newZoom = (zoom * gestureZoom).coerceIn(1f, 5f)
                        offset = (offset + centroid / oldZoom) - (centroid / newZoom + pan / oldZoom)
                        zoom = newZoom
                    }
                }
        ) {

            val sd = stringResource(SharedRes.strings.map_gesture_hint.resourceId)
            SubcomposeAsyncImage(
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        translationX = -offset.x * zoom
                        translationY = -offset.y * zoom
                        scaleX = zoom
                        scaleY = zoom
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                    .semantics {
                        stateDescription = sd
                },
                model = when (imageModel) {
                    is ZoomableImageModel.DrawableResource -> imageModel.resId
                    is ZoomableImageModel.Url -> imageModel.value
                },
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
                            text = stringResource(SharedRes.strings.error_image_emote.resourceId),
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }
                }
            )
            val dismissLabel = stringResource(SharedRes.strings.dismiss.resourceId)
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
                    contentDescription = stringResource(SharedRes.strings.cancel.resourceId),
                    tint = Color.White
                )
            }
        }
    }
}
