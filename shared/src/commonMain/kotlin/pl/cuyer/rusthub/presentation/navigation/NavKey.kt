package pl.cuyer.rusthub.presentation.navigation
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

// androidx.navigation3:navigation3-runtime is multiplatform, so the old
// expect/actual pair collapsed into a plain alias once the UI moved to
// commonMain — the expect interface was opaque there, which broke every
// entry<K : NavKey> bound.
typealias NavKey = androidx.navigation3.runtime.NavKey

@Serializable
@Immutable
sealed interface AppDestination : NavKey
