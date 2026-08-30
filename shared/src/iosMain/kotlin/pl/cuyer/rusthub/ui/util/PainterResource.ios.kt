package pl.cuyer.rusthub.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import dev.icerock.moko.resources.ImageResource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.Image
import platform.Foundation.NSData
import platform.UIKit.UIImage
import platform.UIKit.UIImagePNGRepresentation
import platform.posix.memcpy

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun painterResource(resource: ImageResource): Painter = remember(resource) {
    val uiImage: UIImage? = resource.toUIImage()
    val data: NSData? = uiImage?.let { UIImagePNGRepresentation(it) }
    if (data == null || data.length.toInt() == 0) {
        ColorPainter(Color.Transparent)
    } else {
        val bytes = ByteArray(data.length.toInt())
        bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
        BitmapPainter(Image.makeFromEncoded(bytes).toComposeImageBitmap())
    }
}
