package pl.cuyer.rusthub.ui

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource

/**
 * One indirection over moko so screens read the same on both platforms and the
 * resource plumbing can change in one place.
 */
@Composable
internal fun stringRes(resource: StringResource): String = stringResource(resource)
