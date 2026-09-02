package pl.cuyer.rusthub.domain.usecase

import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource

/**
 * A sign-in or registration that succeeds while a guest session is active is
 * an account switch: the guest has no credentials, so it can only ever be
 * left behind. Its cached servers, follows, raids and Steam data must not
 * surface under the account about to be persisted.
 *
 * Called by every login and registration use case between the backend's
 * answer and [AuthDataSource.insertUser] — after the credentials have been
 * accepted, so a wrong password costs the guest nothing, and before the new
 * session is written, so nothing can sync the guest's queued operations under
 * it. A no-op when no guest session exists (onboarding) or when the session
 * is already a full account.
 */
internal suspend fun AuthDataSource.clearGuestDataBeforeSwitch() {
    if (getUserOnce()?.provider?.isAnonymous == true) {
        clearLocalUserData()
    }
}
