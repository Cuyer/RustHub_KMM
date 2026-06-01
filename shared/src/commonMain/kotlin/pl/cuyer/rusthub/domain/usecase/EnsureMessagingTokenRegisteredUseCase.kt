package pl.cuyer.rusthub.domain.usecase

import pl.cuyer.rusthub.util.MessagingTokenManager

class EnsureMessagingTokenRegisteredUseCase(
    private val tokenManager: MessagingTokenManager,
) {
    suspend operator fun invoke(): Boolean = tokenManager.currentToken() != null
}
