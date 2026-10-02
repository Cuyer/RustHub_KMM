package pl.cuyer.rusthub.data.local.auth

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CreateCredentialRequest
import androidx.credentials.CreateCredentialResponse
import androidx.credentials.CreateRestoreCredentialRequest
import androidx.credentials.CreateRestoreCredentialResponse
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.GetRestoreCredentialOption
import androidx.credentials.PasswordCredential
import androidx.credentials.RestoreCredential
import androidx.credentials.exceptions.ClearCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import androidx.credentials.exceptions.restorecredential.E2eeUnavailableException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.util.ActivityProvider
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Real preferences, ActivityProvider, and AndroidX request/response types; only GMS is controlled. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class AndroidRestoreCredentialStoreTest {
    private lateinit var app: Application
    private lateinit var activities: ActivityProvider
    private lateinit var provider: TestCredentialManager
    private var clock = 1_800_000_000_000L

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("restore_credentials", Context.MODE_PRIVATE).edit().clear().commit()
        activities = ActivityProvider(app)
        Robolectric.buildActivity(RestoreTestActivity::class.java).setup()
        provider = TestCredentialManager(app)
    }

    private fun store() = AndroidRestoreCredentialStore(app, provider, activities) { clock }

    @Test
    fun cloudCreationFallsBackOnlyWhenE2eeIsUnavailable() = runBlocking<Unit> {
        provider.e2eeUnavailable = true
        val store = store()
        val proof = assertNotNull(store.create("account", CREATION))
        assertEquals(listOf(true, false), provider.cloudRequests)
        assertTrue(store.markRegistered("account", proof.generation))
        assertTrue(store.isRegistered("account"))
        assertFalse(store.isRegistered("other-account"))
    }

    @Test
    fun registrationIsNotMarkedUntilTheServerUploadSucceeds() = runBlocking<Unit> {
        val store = store()
        store.create("account", CREATION)
        assertFalse(store.isRegistered("account"))
    }

    @Test
    fun renewsAfterNinetyDaysAndClearsThePreviousLocalKey() = runBlocking<Unit> {
        val store = store()
        val first = assertNotNull(store.create("account", CREATION))
        assertTrue(store.markRegistered("account", first.generation))
        clock += 89L * DAY
        assertTrue(store.isRegistered("account"))
        clock += DAY
        assertFalse(store.isRegistered("account"))
        val renewed = assertNotNull(store.create("account", CREATION))
        assertTrue(renewed.generation > first.generation)
        assertEquals(listOf(ClearCredentialStateRequest.TYPE_CLEAR_RESTORE_CREDENTIAL), provider.clears)
        assertTrue(store.markRegistered("account", renewed.generation))
        assertTrue(store.isRegistered("account"))
    }

    @Test
    fun retrievesOnlyARestoreCredentialWithASingleOption() = runBlocking<Unit> {
        val proof = assertNotNull(store().retrieve(RETRIEVAL))
        assertEquals(RESPONSE, proof.responseJson)
        val request = assertNotNull(provider.lastGet)
        assertEquals(1, request.credentialOptions.size)
        assertEquals(RETRIEVAL, assertIs<GetRestoreCredentialOption>(request.credentialOptions.single()).requestJson)
    }

    @Test
    fun rejectsOtherCredentialTypes() = runBlocking<Unit> {
        provider.unexpectedCredential = true
        assertFailsWith<IllegalStateException> { store().retrieve(RETRIEVAL) }
    }

    @Test
    fun absentKeyAvoidsRepeatedRequestsOnAnOrdinaryFreshInstall() = runBlocking<Unit> {
        provider.noKey = true
        assertNull(store().retrieve(RETRIEVAL))
        assertFalse(store().shouldRestore())
    }

    @Test
    fun backgroundRetrievalUsesApplicationContextWithoutAnActivity() = runBlocking<Unit> {
        val background = ActivityProvider(app)
        assertNull(background.currentActivity())
        val store = AndroidRestoreCredentialStore(app, provider, background,
            cacheMissingCredential = false)
        assertNotNull(store.retrieve(RETRIEVAL))
        assertEquals(app, provider.lastGetContext)
        assertNull(store.create("account", CREATION))
        assertTrue(provider.cloudRequests.isEmpty())
    }

    @Test
    fun delayedBackgroundKeyRemainsEligibleForForegroundFallback() = runBlocking<Unit> {
        val background = AndroidRestoreCredentialStore(app, provider, ActivityProvider(app),
            cacheMissingCredential = false)
        provider.noKey = true
        assertNull(background.retrieve(RETRIEVAL))
        assertTrue(store().shouldRestore())
        provider.noKey = false
        assertNotNull(store().retrieve(RETRIEVAL))
    }

    @Test
    fun transientProviderFailureCanBeRetriedOnTheNextLaunch() = runBlocking<Unit> {
        provider.getFailure = true
        assertFailsWith<GetCredentialUnknownException> { store().retrieve(RETRIEVAL) }
        provider.getFailure = false
        assertTrue(store().shouldRestore())
        assertNotNull(store().retrieve(RETRIEVAL))
    }

    @Test
    fun logoutClearsTheTypedCredentialAndRejectsLateResponses() = runBlocking<Unit> {
        val store = store()
        val proof = assertNotNull(store.create("account", CREATION))
        store.clear()
        assertEquals(listOf(ClearCredentialStateRequest.TYPE_CLEAR_RESTORE_CREDENTIAL), provider.clears)
        assertFalse(store.markRegistered("account", proof.generation))
        assertFalse(store.acceptRestoredSession("account", proof.generation))
        assertFalse(store().shouldRestore())
    }

    @Test
    fun failedProviderClearRemainsSuppressedAfterStoreRecreation() = runBlocking<Unit> {
        val store = store()
        val proof = assertNotNull(store.create("account", CREATION))
        provider.clearFailure = true
        assertFailsWith<ClearCredentialUnknownException> { store.clear() }
        assertFalse(store.markRegistered("account", proof.generation))
        assertFalse(store.acceptRestoredSession("account", proof.generation))
        assertFailsWith<ClearCredentialUnknownException> { store().shouldRestore() }
        provider.clearFailure = false
        assertFalse(store().shouldRestore())
        assertEquals(3, provider.clears.size)
    }

    @Test
    fun newExplicitLoginRetriesPendingClearAndReenrolls() = runBlocking<Unit> {
        provider.clearFailure = true
        assertFailsWith<ClearCredentialUnknownException> { store().clear() }
        provider.clearFailure = false
        val store = store()
        val proof = assertNotNull(store.create("new-account", CREATION))
        assertTrue(store.markRegistered("new-account", proof.generation))
        assertTrue(store.isRegistered("new-account"))
    }

    @Test
    fun interruptedCreationIsClearedBeforeAnotherAccountEnrolls() = runBlocking<Unit> {
        provider.holdCreation = CompletableDeferred()
        val store = store()
        val job = launch { store.create("old-account", CREATION) }
        provider.creationStarted.await()
        job.cancelAndJoin()
        provider.holdCreation = null
        assertNotNull(store.create("new-account", CREATION))
        assertEquals(listOf(ClearCredentialStateRequest.TYPE_CLEAR_RESTORE_CREDENTIAL), provider.clears)
    }

    @Test
    @Config(sdk = [26])
    fun unsupportedAndroidNeverInvokesTheProvider() = runBlocking<Unit> {
        val store = store()
        assertFalse(store.isSupported)
        assertFalse(store.shouldRestore())
        assertNull(store.create("account", CREATION))
        assertNull(store.retrieve(RETRIEVAL))
        store.clear()
        assertTrue(provider.cloudRequests.isEmpty() && provider.clears.isEmpty())
        assertNull(provider.lastGet)
    }

    private class TestCredentialManager(context: Context) : CredentialManager by CredentialManager.create(context) {
        val cloudRequests = mutableListOf<Boolean>()
        val clears = mutableListOf<String>()
        var lastGet: GetCredentialRequest? = null
        var lastGetContext: Context? = null
        var e2eeUnavailable = false
        var noKey = false
        var getFailure = false
        var clearFailure = false
        var unexpectedCredential = false
        var holdCreation: CompletableDeferred<Unit>? = null
        val creationStarted = CompletableDeferred<Unit>()

        override suspend fun createCredential(context: Context, request: CreateCredentialRequest): CreateCredentialResponse {
            val restore = request as CreateRestoreCredentialRequest
            cloudRequests += restore.isCloudBackupEnabled
            if (e2eeUnavailable && restore.isCloudBackupEnabled) throw E2eeUnavailableException("backup off")
            creationStarted.complete(Unit)
            holdCreation?.await()
            return CreateRestoreCredentialResponse(RESPONSE)
        }

        override suspend fun getCredential(context: Context, request: GetCredentialRequest): GetCredentialResponse {
            lastGet = request
            lastGetContext = context
            if (noKey) throw NoCredentialException()
            if (getFailure) throw GetCredentialUnknownException("transient")
            if (unexpectedCredential) return GetCredentialResponse(PasswordCredential("user", "password"))
            val bundle = Bundle().apply {
                putString("androidx.credentials.BUNDLE_KEY_GET_RESTORE_CREDENTIAL_RESPONSE", RESPONSE)
            }
            return GetCredentialResponse(Credential.createFrom(RestoreCredential.TYPE_RESTORE_CREDENTIAL, bundle))
        }

        override suspend fun clearCredentialState(request: ClearCredentialStateRequest) {
            clears += request.requestType
            if (clearFailure) throw ClearCredentialUnknownException("provider unavailable")
        }
    }

    private companion object {
        const val DAY = 24L * 60 * 60 * 1_000
        const val CREATION = """{"challenge":"Y2hhbGxlbmdl","rp":{"id":"rusthub.me","name":"RustHub"},"user":{"id":"YWNjb3VudA","name":"user","displayName":"RustHub"},"pubKeyCredParams":[{"type":"public-key","alg":-7}]}"""
        const val RETRIEVAL = """{"challenge":"Y2hhbGxlbmdl","rpId":"rusthub.me","userVerification":"discouraged"}"""
        const val RESPONSE = """{"id":"credential","type":"public-key","response":{}}"""
    }
}

class RestoreTestActivity : Activity()
