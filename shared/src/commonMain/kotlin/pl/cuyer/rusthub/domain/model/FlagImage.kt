package pl.cuyer.rusthub.domain.model

import dev.icerock.moko.resources.ImageResource
import pl.cuyer.rusthub.common.getImageByFileName

/** Flag → moko image, both platforms. Android-only `toDrawable()` stays for legacy callers. */
fun Flag?.toImageResource(): ImageResource = when (this) {
    Flag.IN -> getImageByFileName("ind")
    Flag.AS -> getImageByFileName("asm")
    Flag.DO -> getImageByFileName("dom")
    Flag.IS -> getImageByFileName("isl")
    Flag.US -> getImageByFileName("us_modified")
    else -> getImageByFileName(this?.name?.lowercase() ?: "pl")
}
