package pl.cuyer.rusthub.presentation.navigation
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

// `@Immutable` lives on AppDestination rather than on NavKey: the Android
// actual is a typealias to androidx.navigation3.runtime.NavKey, which cannot
// carry the expect declaration's annotations.
expect interface NavKey
@Serializable
@Immutable
sealed interface AppDestination : NavKey
