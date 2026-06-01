package pl.cuyer.rusthub.android.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun appDetailsContentPadding(
    top: Dp = spacing.medium,
    bottom: Dp = spacing.medium,
) = PaddingValues(
    top = top,
    bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding() + bottom,
    start = 0.dp,
    end = 0.dp,
)
