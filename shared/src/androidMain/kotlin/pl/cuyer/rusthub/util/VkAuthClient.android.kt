package pl.cuyer.rusthub.util

import android.util.Base64
import com.vk.id.AccessToken
import com.vk.id.VKID
import com.vk.id.VKIDAuthFail
import com.vk.id.auth.AuthCodeData
import com.vk.id.auth.VKIDAuthCallback
import com.vk.id.auth.VKIDAuthParams
import com.vk.id.logout.VKIDLogoutCallback
import com.vk.id.logout.VKIDLogoutFail
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import pl.cuyer.rusthub.domain.model.VkAuthCode

actual class VkAuthClient {
    actual suspend fun signIn(): VkSignInResult {
        val codeVerifier = generateCodeVerifier()
        val codeChallenge = generateCodeChallenge(codeVerifier)
        val authResult = CompletableDeferred<VkSignInResult>()
        val callback = object : VKIDAuthCallback {
            override fun onAuth(accessToken: AccessToken) {
                authResult.complete(VkSignInResult.Failed)
            }

            override fun onAuthCode(data: AuthCodeData, isCompletion: Boolean) {
                authResult.complete(
                    VkSignInResult.Success(
                        VkAuthCode(
                            code = data.code,
                            deviceId = data.deviceId,
                            codeVerifier = codeVerifier,
                        )
                    )
                )
            }

            override fun onFail(fail: VKIDAuthFail) {
                if (fail is VKIDAuthFail.Canceled) {
                    authResult.complete(VkSignInResult.Cancelled)
                } else {
                    CrashReporter.recordException(IllegalStateException(fail.description))
                    authResult.complete(VkSignInResult.Failed)
                }
            }
        }

        return try {
            VKID.instance.authorize(
                callback = callback,
                params = VKIDAuthParams {
                    scopes = setOf("email")
                    this.codeChallenge = codeChallenge
                }
            )
            authResult.await()
        } catch (e: CancellationException) {
            authResult.cancel()
            throw e
        } catch (e: Exception) {
            CrashReporter.recordException(e)
            VkSignInResult.Failed
        }
    }

    actual suspend fun signOut() {
        val logoutResult = CompletableDeferred<Unit>()
        val callback = object : VKIDLogoutCallback {
            override fun onSuccess() {
                logoutResult.complete(Unit)
            }

            override fun onFail(fail: VKIDLogoutFail) {
                if (fail !is VKIDLogoutFail.NotAuthenticated &&
                    fail !is VKIDLogoutFail.AccessTokenTokenExpired
                ) {
                    CrashReporter.recordException(IllegalStateException(fail.description))
                }
                logoutResult.complete(Unit)
            }
        }

        try {
            VKID.instance.logout(callback)
            logoutResult.await()
        } catch (e: CancellationException) {
            logoutResult.cancel()
            throw e
        } catch (e: Exception) {
            CrashReporter.recordException(e)
        }
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(CODE_VERIFIER_BYTES)
        SecureRandom().nextBytes(bytes)
        return base64Url(bytes)
    }

    private fun generateCodeChallenge(codeVerifier: String): String {
        val digest = MessageDigest
            .getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        return base64Url(digest)
    }

    private fun base64Url(bytes: ByteArray): String {
        return Base64.encodeToString(
            bytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
        )
    }

    private companion object {
        const val CODE_VERIFIER_BYTES = 32
    }
}
