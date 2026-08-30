package pl.cuyer.rusthub.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import dev.icerock.moko.resources.ImageResource

@Composable
actual fun painterResource(resource: ImageResource): Painter =
    dev.icerock.moko.resources.compose.painterResource(resource)
