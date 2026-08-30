package pl.cuyer.rusthub.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.plus
import pl.cuyer.rusthub.util.CrashReporter

/**
 * androidx ViewModel on both platforms — lifecycle-viewmodel is multiplatform.
 * Collapsed from an expect/actual pair whose iOS half never extended ViewModel,
 * which broke every koinViewModel<T> bound once navigation moved to commonMain
 * (and leaked scopes: iOS used a bare MainScope with no clear()).
 */
abstract class BaseViewModel : ViewModel() {
    val exceptionHandler: CoroutineExceptionHandler =
        CoroutineExceptionHandler { _, throwable ->
            if (throwable is CancellationException) return@CoroutineExceptionHandler
            CrashReporter.recordException(throwable)
            Napier.e("Unhandled coroutine exception", throwable)
        }

    val coroutineScope: CoroutineScope
        get() = viewModelScope + exceptionHandler
}
