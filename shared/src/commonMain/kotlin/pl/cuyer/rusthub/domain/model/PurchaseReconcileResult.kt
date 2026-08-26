package pl.cuyer.rusthub.domain.model

enum class PurchaseReconcileResult {
    /** At least one owned purchase was confirmed with the backend. */
    CONFIRMED,

    /** Nothing confirmed; a subscription is suspended over a payment issue. */
    SUSPENDED_FOUND,

    /** Nothing confirmed, but an owned purchase is still awaiting payment. */
    PENDING_FOUND,

    /** No owned purchases needed (or allowed) confirmation. */
    NOTHING,
}
