package pl.cuyer.rusthub.presentation.model

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import kotlinx.serialization.Serializable
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.billed_monthly
import pl.cuyer.rusthub.billed_yearly
import pl.cuyer.rusthub.lifetime
import pl.cuyer.rusthub.monthly
import pl.cuyer.rusthub.pay_once
import pl.cuyer.rusthub.yearly

@Serializable
@Immutable
enum class SubscriptionPlan(
    val productId: String,
    val basePlanId: String?
) {
    MONTHLY("rusthub_pro", "pro-monthly"),
    YEARLY("rusthub_pro", "pro-yearly"),
    LIFETIME("pro_lifetime", null); // No basePlanId for INAPP

    // Resolved on read rather than in the constructor. SharedRes goes through
    // the platform resource table, so holding these as constructor properties
    // pulled resource loading into enum class initialization and made the
    // whole enum — plan identity and entitlement checks included — unusable
    // anywhere resources are not available. Each SharedRes entry is a stored
    // val, so these getters keep returning the same instance.
    val label: StringResource
        get() = when (this) {
            MONTHLY -> SharedRes.strings.monthly
            YEARLY -> SharedRes.strings.yearly
            LIFETIME -> SharedRes.strings.lifetime
        }

    val billed: StringResource
        get() = when (this) {
            MONTHLY -> SharedRes.strings.billed_monthly
            YEARLY -> SharedRes.strings.billed_yearly
            LIFETIME -> SharedRes.strings.pay_once
        }

    companion object {
        const val SUBSCRIPTION_ID = "rusthub_pro"
    }
}
