package pl.cuyer.rusthub.data.billing

import pl.cuyer.rusthub.domain.model.AuthProvider
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SubscriptionTransferCoordinatorTest {

    private val guest = AuthIdentity(id = "obf-1", provider = AuthProvider.ANONYMOUS)
    private val account = AuthIdentity(id = "obf-1", provider = AuthProvider.LOCAL)
    private val other = AuthIdentity(id = "obf-2", provider = AuthProvider.GOOGLE)

    @Test
    fun theFirstEmissionIsNotASignIn() {
        // A cold start restoring a session that already existed. Treating it
        // as a sign-in would configure RevenueCat on the launch path of every
        // returning user, which is the cost RevenueCatInitializer exists to
        // avoid — and there is nothing to transfer, because nothing moved.
        assertFalse(isSignInTransition(seen = false, previous = null, current = account))
    }

    @Test
    fun signingInFromSignedOutTransfers() {
        assertTrue(isSignInTransition(seen = true, previous = null, current = account))
    }

    @Test
    fun switchingAccountsTransfers() {
        assertTrue(isSignInTransition(seen = true, previous = account, current = other))
    }

    @Test
    fun upgradingAGuestTransfersEvenWhenTheIdIsUnchanged() {
        // An anonymous → credentialed upgrade can keep the same obfuscated id.
        // It is still a genuine auth transition, and the account it produces
        // deserves to be re-asked about.
        assertTrue(isSignInTransition(seen = true, previous = guest, current = account))
    }

    @Test
    fun anUnchangedIdentityDoesNotTransfer() {
        assertFalse(isSignInTransition(seen = true, previous = account, current = account))
    }

    @Test
    fun signingOutDoesNotTransfer() {
        // The identity stream handles the log-out; there is no purchase to
        // move to nobody.
        assertFalse(isSignInTransition(seen = true, previous = account, current = null))
    }
}
