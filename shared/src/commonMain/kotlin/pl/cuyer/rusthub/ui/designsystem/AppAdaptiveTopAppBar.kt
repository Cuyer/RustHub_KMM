package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.util.rememberIsShortWindow

/**
 * The medium flexible top bar every detail and top-level screen uses, except
 * in a short window, where it is the single-row [TopAppBar] instead.
 *
 * A medium bar opens at 112 dp and a phone on its side has 427 dp in total;
 * with the banner and the navigation underneath, the bar alone was a quarter
 * of the screen and the content got one line. The small bar keeps the same
 * title, subtitle, navigation icon and actions, so the screen reads the same
 * and nothing about it has to know which bar it got. Both variants take the
 * same [scrollBehavior]: exit-until-collapsed hides the small bar entirely on
 * scroll, which is exactly what a short window wants.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppAdaptiveTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: (@Composable () -> Unit)? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    colors: TopAppBarColors = appTopAppBarColors(),
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    if (rememberIsShortWindow()) {
        if (subtitle != null) {
            TopAppBar(
                title = title,
                subtitle = subtitle,
                modifier = modifier,
                navigationIcon = navigationIcon,
                actions = actions,
                colors = colors,
                scrollBehavior = scrollBehavior,
            )
        } else {
            TopAppBar(
                title = title,
                modifier = modifier,
                navigationIcon = navigationIcon,
                actions = actions,
                colors = colors,
                scrollBehavior = scrollBehavior,
            )
        }
    } else {
        MediumFlexibleTopAppBar(
            title = title,
            modifier = modifier,
            subtitle = subtitle,
            navigationIcon = navigationIcon,
            actions = actions,
            colors = colors,
            scrollBehavior = scrollBehavior,
        )
    }
}
