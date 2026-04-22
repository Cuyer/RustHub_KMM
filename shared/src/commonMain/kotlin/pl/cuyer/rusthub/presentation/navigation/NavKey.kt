package pl.cuyer.rusthub.presentation.navigation
import kotlinx.serialization.Serializable
import androidx.compose.runtime.Immutable
@Immutable
expect interface NavKey
@Serializable
sealed interface AppDestination : NavKey
