package pl.cuyer.rusthub.common

import kotlin.experimental.ExperimentalNativeApi

@OptIn(ExperimentalNativeApi::class)
actual object Urls {
    actual val PRIVACY_POLICY_URL: String
        get() = "https://rusthub.me/privacy"

    actual val TERMS_URL: String
        get() = "https://rusthub.me/terms"
}

