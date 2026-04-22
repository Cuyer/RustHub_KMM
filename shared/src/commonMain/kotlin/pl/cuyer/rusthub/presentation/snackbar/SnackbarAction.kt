package pl.cuyer.rusthub.presentation.snackbar

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

@Immutable
data class SnackbarEvent(
    val message: String,
    val action: SnackbarAction? = null,
    val duration: Duration = Duration.SHORT,
    val type: SnackbarType = SnackbarType.Default,
)

@Immutable
data class SnackbarAction(
    val name: String,
    val action: () -> Unit
)

@Immutable
enum class Duration {
    SHORT,
    LONG,
    INDEFINITE
}

@Immutable
enum class SnackbarType {
    Default,
    LongText
}

object SnackbarController {
    private val _events = MutableSharedFlow<SnackbarEvent>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events = _events.asSharedFlow()

    suspend fun sendEvent(event: SnackbarEvent) {
        _events.emit(event)
    }
}
