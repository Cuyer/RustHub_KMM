package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

/**
 * What a sign-in or sign-up reports once its session is stored.
 *
 * [created] is the backend's word on whether this very request created the
 * account. It is the one source for `auth_completed.is_new_user` that holds for
 * every method: a social sign-in reads the same whether it registered someone or
 * welcomed them back. Null when the backend did not say.
 */
@Immutable
data class AuthOutcome(val created: Boolean?)
