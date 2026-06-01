package pl.cuyer.rusthub.data.network.util

import kotlin.experimental.ExperimentalNativeApi

actual object NetworkConstants {
    @OptIn(ExperimentalNativeApi::class)
    actual val BASE_URL: String
        get() = "https://api.rusthub.me/"
}

