package pl.cuyer.rusthub.android.util.composeUtil

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Deprecated(
    message = "Use androidx.lifecycle.compose.LifecycleEventEffect or LifecycleStartEffect / LifecycleResumeEffect instead",
    replaceWith = ReplaceWith("androidx.lifecycle.compose.LifecycleEventEffect(event) { /* ... */ }")
)
@Composable
fun OnLifecycleEvent(onEvent: (Lifecycle.Event) -> Unit) {
    // Deprecated compatibility wrapper: keep original behaviour for any callers
    // (so we don't break code immediately), but prefer using the native
    // LifecycleEventEffect API which expresses a single event handler.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val current = rememberUpdatedState(onEvent)

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            current.value(event)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
}
