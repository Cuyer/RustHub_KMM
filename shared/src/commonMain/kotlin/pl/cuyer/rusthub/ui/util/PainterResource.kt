package pl.cuyer.rusthub.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import dev.icerock.moko.resources.ImageResource

/**
 * moko's compose painterResource casts skiko's SystemTheme to compose's on
 * iOS, which ClassCastExceptions under CMP 1.10 (moko 0.26.4, latest). Android
 * delegates to moko; iOS decodes the bundled image via skia directly.
 */
@Composable
expect fun painterResource(resource: ImageResource): Painter
