package pl.cuyer.rusthub.util

import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.CancellationException

actual class GoogleAuthClient(
    private val activityProvider: ActivityProvider,
    private val manager: CredentialManager,
    private val clientId: String,
) {
    actual suspend fun signIn(): GoogleSignInResult {
        if (clientId.isBlank()) return GoogleSignInResult.Failed
        // Needs an activity on screen to host the sheet, but hands Credential
        // Manager the rebasing wrapper rather than the activity itself: the
        // sheet outlives a rotation, and a raw activity would be destroyed
        // under it (lint: CredManMutableContext).
        if (activityProvider.resumedActivity() == null) return GoogleSignInResult.Failed
        val context = activityProvider.credentialContext
        val signIn = GetSignInWithGoogleOption.Builder(clientId).build()

        val trySignIn = GetCredentialRequest.Builder().addCredentialOption(signIn).build()

        val response = try {
            manager.getCredential(context, trySignIn)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            // The user backed out of the sheet. Despite the name this is a
            // plain GetCredentialException, not a coroutine CancellationException,
            // so it has to be caught by name or it reads as a failure.
            return GoogleSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            // No Google account on the device, or none matched the request.
            // A device state rather than a fault, so it is not worth recording.
            return GoogleSignInResult.Failed
        } catch (e: Exception) {
            CrashReporter.recordException(e)
            return GoogleSignInResult.Failed
        }

        return handleSignIn(response.credential)
    }

    private fun handleSignIn(credential: Credential): GoogleSignInResult {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return try {
                GoogleSignInResult.Success(
                    GoogleIdTokenCredential.createFrom(credential.data).idToken
                )
            } catch (e: GoogleIdTokenParsingException) {
                CrashReporter.recordException(e)
                GoogleSignInResult.Failed
            }
        }
        return GoogleSignInResult.Failed
    }

    actual suspend fun signOut() {
        try {
            manager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CrashReporter.recordException(e)
        }
    }
}
