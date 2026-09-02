package pl.cuyer.rusthub.domain.model

/**
 * A proof of identity obtained from a social provider, kept only as long as
 * it takes to decide what to do with it. Google and Apple hand back tokens
 * that can be presented again; a VK authorization code is single-use, so a
 * second sign-in needs a fresh one.
 */
sealed interface SocialCredential {
    data class Google(val idToken: String) : SocialCredential
    data class Apple(val identityToken: String, val displayName: String?) : SocialCredential
    data class Vk(val authCode: VkAuthCode) : SocialCredential
}
