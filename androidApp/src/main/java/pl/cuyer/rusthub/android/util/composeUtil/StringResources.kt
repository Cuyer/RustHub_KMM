package pl.cuyer.rusthub.android.util.composeUtil

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import dev.icerock.moko.resources.StringResource

@Composable
fun stringResource(res: StringResource, vararg args: Any): String {
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val localizedContext = remember(context, configuration) {
        context.createConfigurationContext(configuration)
    }
    return if (args.isEmpty()) {
        res.getString(localizedContext)
    } else {
        localizedContext.getString(res.resourceId, *args)
    }
}
