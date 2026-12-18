package pl.cuyer.rusthub.data.local.auth

import android.app.AlarmManager
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import database.CloneEntity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import androidx.credentials.*
import androidx.credentials.exceptions.NoCredentialException
import androidx.credentials.exceptions.restorecredential.E2eeUnavailableException
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.google.firebase.crashlytics.FirebaseCrashlytics
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.HttpStatusCode
import io.mockk.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.UserPreferencesProto
import pl.cuyer.rusthub.ThemeProto
import pl.cuyer.rusthub.data.local.backup.PortableCloneLibraryBackup
import pl.cuyer.rusthub.data.local.backup.PortablePreferencesBackup
import pl.cuyer.rusthub.data.local.backup.RestoreCredentialsBackupAgent
import pl.cuyer.rusthub.data.local.backup.RestoredNotificationRegistration
import pl.cuyer.rusthub.data.local.backup.RestoredMessagingInstallation
import pl.cuyer.rusthub.data.local.backup.createBackgroundRestoreClient
import pl.cuyer.rusthub.data.local.backup.restoreBackgroundRaids
import pl.cuyer.rusthub.data.local.backup.restoreBackgroundSession
import pl.cuyer.rusthub.presentation.di.UserPreferencesSerializer
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.data.local.raid.RaidDataSourceImpl
import pl.cuyer.rusthub.data.network.raid.RaidClientImpl
import pl.cuyer.rusthub.util.AlarmScheduler
import pl.cuyer.rusthub.util.RaidAlarmReceiver
import pl.cuyer.rusthub.data.local.secure.SecureTokenStorage
import pl.cuyer.rusthub.data.local.secure.SecureTokens
import pl.cuyer.rusthub.data.network.installRustHubClient
import pl.cuyer.rusthub.data.network.auth.AuthRepositoryImpl
import pl.cuyer.rusthub.data.network.auth.RestoreCredentialsRepositoryImpl
import pl.cuyer.rusthub.data.network.auth.model.TokenPairDto
import pl.cuyer.rusthub.data.network.auth.model.mapper.toDomain
import pl.cuyer.rusthub.data.network.util.NetworkConstants
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.*
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialsRepository
import pl.cuyer.rusthub.domain.usecase.*
import pl.cuyer.rusthub.util.ActivityProvider
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import java.io.File
import java.math.BigInteger
import java.nio.ByteBuffer
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.UUID
import kotlin.test.*

/** Live RustHub -> HTTP -> TheDome -> Mongo test. Only GMS, attestation, and external effects
 * are simulated. Room rows and restore preferences use real per-installation storage.
 * Opt in with RESTORE_E2E_STATE_FILE produced by TheDome's test-only server fixture. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
@OptIn(kotlin.time.ExperimentalTime::class)
class RestoreCredentialsLocalE2ETest {
    private val codec = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private lateinit var state: JsonObject
    private lateinit var app: Application
    private lateinit var activities: ActivityProvider
    private val devices = mutableListOf<Device>()

    @Before
    fun start() {
        val file = System.getenv("RESTORE_E2E_STATE_FILE")?.let(::File)
        assumeTrue("Run scripts/test-restore-e2e.sh for the live local E2E", file?.isFile == true)
        state = codec.parseToJsonElement(file!!.readText()).jsonObject
        require(state.text("baseUrl").startsWith("http://127.0.0.1:"))
        mockkObject(NetworkConstants)
        every { NetworkConstants.BASE_URL } returns state.text("baseUrl")
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns mockk(relaxed = true)
        app = RuntimeEnvironment.getApplication()
        activities = ActivityProvider(app)
        Robolectric.buildActivity(RestoreTestActivity::class.java).setup()
    }

    @After
    fun stop() {
        devices.forEach { it.client.close(); it.db.close() }
        unmockkObject(NetworkConstants)
        unmockkStatic(FirebaseCrashlytics::class)
    }

    @Test
    fun realClientAndServerCompleteRestoreAndRevocationLifecycle() = runBlocking<Unit> {
        val source = device()
        val initial = assertIs<Result.Success<TokenPair>>(
            source.authRepository.login(USER, PASSWORD).first(),
        ).data
        source.signIn(initial)
        source.restore.ensureKey()
        assertTrue(source.store.isRegistered(ACCOUNT))
        assertEquals(listOf(true, false), source.provider.cloudRequests)
        val backup = assertNotNull(source.provider.key)
        val enrolled = source.inspect()
        assertEquals(1, enrolled.getValue("keyCount").jsonPrimitive.int)
        assertTrue(enrolled.getValue("bsonDates").jsonPrimitive.boolean)
        checkpoint("enroll: real login, cloud fallback, signed registration, Mongo BSON dates")

        // Backup was taken before the source logs out; clearing must stay device-local.
        val destination = device().also { it.provider.key = backup }
        source.backupSettingsTo(destination)
        assertIs<Result.Success<Unit>>(
            LogoutUserUseCase(source.authRepository, source.auth)().first(),
        )
        assertNull(source.provider.key)
        assertNull(source.auth.getUserOnce())
        assertFalse(source.store.shouldRestore())
        assertEquals(1, source.inspect().getValue("keyCount").jsonPrimitive.int)
        destination.restoreInBackground()
        assertFalse(destination.restore.restoreSession()) // launcher sees the durable background session
        val restored = assertNotNull(destination.auth.getUserOnce())
        assertEquals(USER, restored.username)
        assertEquals(ACCOUNT, restored.obfuscatedId)
        assertEquals(AuthProvider.LOCAL, restored.provider)
        assertTrue(restored.subscribed && restored.emailConfirmed)
        assertEquals("restore-e2e@example.invalid", restored.email)
        assertEquals(USER, destination.client.get("__e2e/whoami").body<JsonObject>().text("username"))
        assertEquals(sha(restored.refreshToken!!.toByteArray()).hex(),
            destination.inspect().text("refreshHash"))
        assertIs<Result.Error>(source.authRepository.refresh(initial.refreshToken!!).first())
        val installationIds = destination.inspect().getValue("installationIds").jsonArray
        assertEquals(listOf("e2e-destination-fid"), installationIds.map { it.jsonPrimitive.content })
        checkpoint("background restore before launch: settings, clone library, no Activity, signed session, fresh FID")
        checkpoint("restore after source logout: real signature, JWT, flags, hashed refresh rotation")

        val proof = assertNotNull(destination.provider.lastAssertion)
        val challenge = assertNotNull(destination.provider.lastChallenge)
        val replay = destination.client.post("auth/restore/authentication/verify") {
            setBody(buildJsonObject { put("challengeId", challenge); put("response", proof) })
        }
        assertEquals(HttpStatusCode.Unauthorized, replay.status)
        // The real HTTP Auth policy must not refresh or attach a bearer to restore verification.
        assertEquals(0, destination.inspect().getValue("publicBearers").jsonPrimitive.int)
        destination.restore.ensureKey()
        assertTrue(destination.store.isRegistered(ACCOUNT))
        assertNotEquals(backup.id, assertNotNull(destination.provider.key).id)
        assertEquals(2, destination.inspect().getValue("keyCount").jsonPrimitive.int)
        destination.reopenDatabase()
        assertEquals(restored, destination.auth.getUserOnce())
        assertTrue(destination.store.isRegistered(ACCOUNT))
        checkpoint("replay rejection, destination renewal, multiple keys, Room persistence after restart")

        run {
            val local = RaidDataSourceImpl(destination.db)
            val scheduler = destination.alarmScheduler
            val getRaids = GetRaidsUseCase(RaidClientImpl(destination.client, codec, local), local,
                ReconcileRaidRemindersUseCase(local, destination.auth, scheduler))
            val editor = device()
            editor.signIn(initial.copy(accessToken = restored.accessToken,
                refreshToken = restored.refreshToken))
            val remote = RaidClientImpl(editor.client, codec, RaidDataSourceImpl(editor.db))
            val raid = local.observeRaids().first().single()
            assertIs<Result.Success<Unit>>(remote.updateRaid(
                raid.copy(raidStartReminderEnabled = false)).first())
            assertIs<Result.Success<List<Raid>>>(getRaids().first())
            val manager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            assertTrue(shadowOf(manager).scheduledAlarms.isEmpty())
            assertFalse(local.observeRaids().first().single().raidStartReminderEnabled)
            assertIs<Result.Success<Unit>>(remote.updateRaid(raid).first())
            assertIs<Result.Success<List<Raid>>>(getRaids().first())
            assertEquals(1, shadowOf(manager).scheduledAlarms.size)
            assertIs<Result.Success<Unit>>(remote.deleteRaid(raid.id).first())
            assertIs<Result.Success<List<Raid>>>(getRaids().first())
            assertTrue(local.observeRaids().first().isEmpty())
            assertTrue(shadowOf(manager).scheduledAlarms.isEmpty())
            checkpoint("cross-device remote disable, re-enable and deletion reconcile Room " +
                "and Android alarms through real HTTP routes and Mongo")
        }

        val impostor = device().also {
            it.provider.key = backup
            it.provider.origin = "android:apk-key-hash:" + encode(ByteArray(32) { 99 })
        }
        assertFalse(impostor.restore.restoreSession())
        assertNull(impostor.auth.getUserOnce())
        checkpoint("wrong signing origin: rejected before local session persistence")

        val forgotten = destination.client.post("auth/forgot-password") {
            setBody(buildJsonObject { put("email", restored.email) })
        }
        assertEquals(HttpStatusCode.NoContent, forgotten.status)
        val resetToken = destination.client.post("__e2e/mail") {
            setBody(buildJsonObject { put("email", restored.email) })
        }.body<JsonObject>().text("token")
        assertEquals(HttpStatusCode.NoContent, destination.client.post("auth/reset-password") {
            setBody(buildJsonObject { put("token", resetToken); put("password", NEW_PASSWORD) })
        }.status)
        val revoked = device().also { it.provider.key = backup }
        assertFalse(revoked.restore.restoreSession())
        assertNull(revoked.auth.getUserOnce())
        assertEquals(1, destination.inspect().getValue("restoreVersion").jsonPrimitive.int)
        checkpoint("password reset: real reset route invalidates every previously enrolled restore key")

        val expired = destination.client.get("__e2e/expired-token")
            .body<JsonObject>().text("accessToken")
        destination.signIn(TokenPair(expired, restored.refreshToken, restored.username,
            restored.email, restored.provider, restored.subscribed, restored.emailConfirmed,
            restored.obfuscatedId, restored.accountDurability, restored.anonymousExpiresAt))
        assertEquals(HttpStatusCode.Unauthorized, destination.client.get("__e2e/whoami").status)
        assertNull(destination.auth.getUserOnce())
        assertNull(destination.provider.key)
        assertFalse(destination.store.shouldRestore())
        checkpoint("revoked refresh: real HTTP pipeline clears Room session and typed local key")

        val signedInAgain = assertIs<Result.Success<TokenPair>>(
            destination.authRepository.login(USER, NEW_PASSWORD).first(),
        ).data
        destination.signIn(signedInAgain)
        destination.restore.ensureKey()
        val secondBackup = assertNotNull(destination.provider.key)
        val afterReset = device().also { it.provider.key = secondBackup }
        assertTrue(afterReset.restore.restoreSession())
        assertEquals(USER, afterReset.auth.getUserOnce()?.username)
        assertIs<Result.Success<Unit>>(
            DeleteAccountUseCase(destination.authRepository, destination.auth)(NEW_PASSWORD).first(),
        )
        assertNull(destination.auth.getUserOnce())
        assertFalse(destination.store.shouldRestore())
        val deleted = destination.inspect()
        assertFalse(deleted.getValue("exists").jsonPrimitive.boolean)
        assertEquals(0, deleted.getValue("keyCount").jsonPrimitive.int)
        val orphan = device().also { it.provider.key = secondBackup }
        assertFalse(orphan.restore.restoreSession())
        assertNull(orphan.auth.getUserOnce())
        checkpoint("account deletion: real delete route removes Mongo keys and clears local restore state")

        run {
            val guestSource = device()
            val guestTokens = guestSource.client.post("auth/anonymous")
                .body<TokenPairDto>().toDomain()
            guestSource.signIn(guestTokens)
            guestSource.restore.ensureKey()
            assertTrue(guestSource.store.isRegistered(guestTokens.obfuscatedId!!))
            val guestTarget = device().also { it.provider.key = guestSource.provider.key }
            assertTrue(guestTarget.restore.restoreSession())
            val guest = assertNotNull(guestTarget.auth.getUserOnce())
            assertEquals(AuthProvider.ANONYMOUS, guest.provider)
            assertEquals(AccountDurability.Expiring, guest.accountDurability)
            assertNotNull(guest.anonymousExpiresAt)
            assertNull(guest.email)
            assertEquals(guestTokens.username, guest.username)
            checkpoint("anonymous restore: provider, null email, durability and expiry preserved")
        }
        val empty = device()
        assertFalse(empty.restore.restoreSession())
        assertNull(empty.auth.getUserOnce())
        assertFalse(empty.store.shouldRestore())
        checkpoint("fresh installation without a restore key: normal unauthenticated state retained")

        // Validate ingress protection on the actual socket, without the configured client plugins.
        HttpClient(OkHttp).use { raw ->
            assertEquals(HttpStatusCode.Forbidden, raw.post(
                state.text("baseUrl") + "auth/restore/authentication/options",
            ) { setBody("{}"); header("Content-Type", "application/json") }.status)
            assertEquals(HttpStatusCode.Forbidden, raw.post(
                state.text("baseUrl") + "auth/restore/authentication/options",
            ) {
                setBody("{}"); header("Content-Type", "application/json")
                header("X-Origin-Secret", state.text("originSecret"))
            }.status)
        }
        checkpoint("loopback HTTP ingress rejects missing origin proof and missing App Check")
    }

    private fun device(): Device = Device().also(devices::add)

    private inner class Device {
        private val id = UUID.randomUUID().toString()
        private val context = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getPackageName() = "pl.cuyer.rusthub.android"
            override fun getFilesDir(): File = File(app.filesDir, id).also { it.mkdirs() }
            override fun getDatabasePath(name: String): File =
                app.getDatabasePath("restore-e2e-$id.db")
            override fun getSharedPreferences(name: String, mode: Int) =
                app.getSharedPreferences("$id-$name", mode)
        }
        val alarmScheduler get() = AlarmScheduler(context)
        val provider = SignedCredentialManager(context, state.text("origin"))
        val store = AndroidRestoreCredentialStore(context, provider, activities)
        private val secure = object : SecureTokenStorage {
            var tokens: SecureTokens? = null
            override suspend fun save(tokens: SecureTokens) { this.tokens = tokens }
            override suspend fun load() = tokens
            override suspend fun clear() { tokens = null }
        }
        var db = database()
            private set
        var auth = authDataSource()
            private set
        private val attestation = mockk<AppCheckTokenProvider>().also {
            coEvery { it.currentToken(any(), any()) } returns
                AppCheckTokenResult.Success(state.text("appCheckToken"))
        }
        var client: HttpClient = createClient()
            private set
        private fun createClient() = HttpClient(OkHttp) {
            installRustHubClient(codec, auth, attestation, UserEventController, { "en" }, { client })
            defaultRequest { header("X-Origin-Secret", state.text("originSecret")) }
        }
        val authRepository get() = AuthRepositoryImpl(client, codec)
        val restore get(): RestoreCredentialsUseCase {
            val delegate = RestoreCredentialsRepositoryImpl(client, codec)
            val observed = object : RestoreCredentialsRepository by delegate {
                override suspend fun finishAuthentication(
                    challengeId: String,
                    responseJson: String,
                ): TokenPair {
                    provider.lastChallenge = challengeId
                    return delegate.finishAuthentication(challengeId, responseJson)
                }
            }
            return RestoreCredentialsUseCase(observed, store, auth)
        }

        suspend fun backupSettingsTo(destination: Device) {
            val raid = Raid("restored-raid", "Transferred reminder",
                (Clock.System.now() + 2.hours).toLocalDateTime(TimeZone.currentSystemDefault()),
                persistentListOf(), null, raidStartReminderEnabled = true)
            assertIs<Result.Success<Unit>>(RaidClientImpl(client, codec,
                RaidDataSourceImpl(db)).createRaid(raid).first())
            val settings = File(context.filesDir, "datastore/user_preferences.pb")
            settings.parentFile!!.mkdirs()
            settings.outputStream().use { UserPreferencesSerializer().writeTo(
                UserPreferencesProto(themeConfig = ThemeProto.THEME_DARK, reviewOptedOut = true,
                    forceWipeReminders = false, widgetPinOffered = true,
                    wipeAlertPromptShown = true, freeRaidsLimit = 99), it,
            ) }
            PortablePreferencesBackup(context).prepare()
            val snapshot = File(context.filesDir, PortablePreferencesBackup.SNAPSHOT_PATH)
            val restored = File(destination.context.filesDir, PortablePreferencesBackup.SNAPSHOT_PATH)
            restored.parentFile!!.mkdirs()
            snapshot.copyTo(restored)
            PortablePreferencesBackup(context).discardSnapshot()
            db.cloneDao().upsert(CloneEntity("local-clone", "GGGYYY", "Favourite hemp", 3,
                "BRED", 1234))
            PortableCloneLibraryBackup(context).prepare()
            val sourceClones = File(context.filesDir, PortableCloneLibraryBackup.SNAPSHOT_PATH)
            val destinationClones = File(destination.context.filesDir,
                PortableCloneLibraryBackup.SNAPSHOT_PATH)
            sourceClones.copyTo(destinationClones)
            PortableCloneLibraryBackup(context).discardSnapshot()
        }

        fun restoreInBackground() {
            val backgroundActivities = ActivityProvider(app)
            assertNull(backgroundActivities.currentActivity())
            val backgroundStore = AndroidRestoreCredentialStore(context, provider,
                backgroundActivities, cacheMissingCredential = false)
            val undecorated = createBackgroundRestoreClient(state.text("baseUrl"), codec, attestation)
            val backgroundClient = undecorated.config {
                defaultRequest { header("X-Origin-Secret", state.text("originSecret")) }
            }
            val completedTopics = mutableListOf<Pair<String, Boolean>>()
            val agent = object : RestoreCredentialsBackupAgent() {
                init { attachBaseContext(context) }
                override suspend fun restoreSession(preferences: UserPreferencesProto) {
                    assertNull(backgroundActivities.currentActivity())
                    assertEquals(ThemeProto.THEME_DARK, preferences.themeConfig)
                    assertTrue(preferences.reviewOptedOut)
                    assertFalse(preferences.widgetPinOffered || preferences.wipeAlertPromptShown)
                    assertEquals(0, preferences.freeRaidsLimit)
                    assertEquals(listOf(CloneEntity("local-clone", "GGGYYY", "Favourite hemp",
                        3, "BRED", 1234)), db.cloneDao().observe().first())
                    val persistence = PersistedAuthSessionDataSource(db, secure)
                    val delegate = RestoreCredentialsRepositoryImpl(backgroundClient, codec)
                    val observed = object : RestoreCredentialsRepository by delegate {
                        override suspend fun finishAuthentication(
                            challengeId: String, responseJson: String,
                        ): TokenPair {
                            provider.lastChallenge = challengeId
                            return delegate.finishAuthentication(challengeId, responseJson)
                        }
                    }
                    val notifications = RestoredNotificationRegistration(backgroundClient,
                        object : RestoredMessagingInstallation {
                            override suspend fun installationId() = "e2e-destination-fid"
                            override suspend fun setTopic(topic: String, enabled: Boolean) {
                                kotlinx.coroutines.delay(1)
                                completedTopics += topic to enabled
                            }
                        })
                    restoreBackgroundSession(
                        RestoreCredentialsUseCase(observed, backgroundStore, persistence),
                        persistence, notifications, preferences,
                        clearRevokedSession = { error("Freshly restored JWT was revoked") },
                        restoreReminders = {
                            ShadowAlarmManager.setCanScheduleExactAlarms(false)
                            restoreBackgroundRaids(backgroundClient, codec, persistence,
                                RaidDataSourceImpl(db), AlarmScheduler(context))
                        },
                    )
                    assertNotNull(persistence.getUserOnce())
                    val alarms = shadowOf(context.getSystemService(Context.ALARM_SERVICE)
                        as AlarmManager).scheduledAlarms
                    val restored = alarms.single { shadowOf(it.operation).savedIntent
                        .getStringExtra(RaidAlarmReceiver.EXTRA_RAID_ID) == "restored-raid" }
                    assertEquals(ShadowAlarmManager.WINDOW_HEURISTIC, restored.windowLengthMs)
                    assertEquals("restored-raid", RaidDataSourceImpl(db).observeRaids()
                        .first().single().id)
                    checkpoint("background restore: real /raids route and Mongo snapshot arm " +
                        "an alarm without Activity or exact-alarm permission")
                }
            }
            try {
                agent.onRestoreFinished()
                assertEquals(listOf("force_wipe_24h" to false, "force_wipe_1h" to false,
                    "force_wipe_24h_v2" to false, "force_wipe_1h_v2" to false),
                    completedTopics)
                assertFalse(File(context.filesDir, PortablePreferencesBackup.SNAPSHOT_PATH).exists())
            } finally {
                backgroundClient.close()
                undecorated.close()
                app.unregisterActivityLifecycleCallbacks(backgroundActivities)
            }
        }

        private fun database() = Room.databaseBuilder<RustHubDatabase>(
            app, app.getDatabasePath("restore-e2e-$id.db").absolutePath,
        ).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()

        private fun authDataSource(): AuthDataSourceImpl {
            val raids = mockk<RaidDataSource>(relaxed = true)
            every { raids.observeRaids() } returns flowOf(emptyList())
            return AuthDataSourceImpl(db, mockk(relaxed = true), secure,
                mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true),
                mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true),
                mockk(relaxed = true), mockk(relaxed = true), raids,
                mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true),
                mockk(relaxed = true), store, mockk(relaxed = true), mockk(relaxed = true),
                mockk(relaxed = true), mockk(relaxed = true))
        }

        fun reopenDatabase() {
            client.close(); db.close()
            db = database(); auth = authDataSource(); client = createClient()
        }

        suspend fun signIn(tokens: TokenPair) = auth.insertUser(tokens.email, tokens.username,
            tokens.accessToken, tokens.refreshToken, tokens.obfuscatedId, tokens.provider,
            tokens.subscribed, tokens.emailConfirmed ?: false, tokens.accountDurability,
            tokens.anonymousExpiresAt)

        suspend fun inspect(): JsonObject = client.post("__e2e/state") {
            setBody(buildJsonObject { put("username", USER); put("accountId", ACCOUNT) })
        }.body()
    }

    private data class Key(val id: String, val pair: KeyPair, val handle: String, val rp: String)

    /** Produces genuine ES256 signatures and CBOR attestations; never returns a fabricated token. */
    private class SignedCredentialManager(context: Context, var origin: String) :
        CredentialManager by CredentialManager.create(context) {
        var key: Key? = null
        val cloudRequests = mutableListOf<Boolean>()
        var lastAssertion: JsonObject? = null
        var lastChallenge: String? = null

        override suspend fun createCredential(context: Context, request: CreateCredentialRequest):
            CreateCredentialResponse {
            val restore = request as CreateRestoreCredentialRequest
            cloudRequests += restore.isCloudBackupEnabled
            if (restore.isCloudBackupEnabled) throw E2eeUnavailableException("E2E cloud unavailable")
            val options = Json.parseToJsonElement(restore.requestJson).jsonObject
            val pair = KeyPairGenerator.getInstance("EC").run {
                initialize(ECGenParameterSpec("secp256r1")); generateKeyPair()
            }
            val credential = Key(encode(UUID.randomUUID().toString().toByteArray()), pair,
                options.getValue("user").jsonObject.text("id"), options.getValue("rp").jsonObject.text("id"))
            key = credential
            val pub = pair.public as ECPublicKey
            val cose = hex("a5010203262001215820") + coordinate(pub.w.affineX) +
                hex("225820") + coordinate(pub.w.affineY)
            val id = Base64.getUrlDecoder().decode(credential.id)
            val data = sha(credential.rp.toByteArray()) + byteArrayOf(0x49) + ByteArray(4) +
                ByteArray(16) + ByteBuffer.allocate(2).putShort(id.size.toShort()).array() + id + cose
            val attestation = hex("a363666d74646e6f6e656761747453746d74a068617574684461746158") +
                byteArrayOf(data.size.toByte()) + data
            return CreateRestoreCredentialResponse(response(credential, buildJsonObject {
                put("clientDataJSON", encode(clientData(options, "webauthn.create")))
                put("attestationObject", encode(attestation))
            }).toString())
        }

        override suspend fun getCredential(context: Context, request: GetCredentialRequest):
            GetCredentialResponse {
            val credential = key ?: throw NoCredentialException()
            assertEquals(1, request.credentialOptions.size)
            val option = assertIs<GetRestoreCredentialOption>(request.credentialOptions.single())
            val options = Json.parseToJsonElement(option.requestJson).jsonObject
            val clientData = clientData(options, "webauthn.get")
            val data = sha(options.text("rpId").toByteArray()) + byteArrayOf(0x19) + ByteArray(4)
            val signature = Signature.getInstance("SHA256withECDSA").run {
                initSign(credential.pair.private); update(data + sha(clientData)); sign()
            }
            val proof = response(credential, buildJsonObject {
                put("clientDataJSON", encode(clientData)); put("authenticatorData", encode(data))
                put("signature", encode(signature)); put("userHandle", credential.handle)
            })
            lastAssertion = proof
            // The repository observer captures the server challenge ID at verification time.
            val bundle = Bundle().apply {
                putString("androidx.credentials.BUNDLE_KEY_GET_RESTORE_CREDENTIAL_RESPONSE", proof.toString())
            }
            return GetCredentialResponse(Credential.createFrom(RestoreCredential.TYPE_RESTORE_CREDENTIAL, bundle))
        }

        override suspend fun clearCredentialState(request: ClearCredentialStateRequest) {
            assertEquals(ClearCredentialStateRequest.TYPE_CLEAR_RESTORE_CREDENTIAL, request.requestType)
            key = null
        }

        private fun clientData(options: JsonObject, type: String) = buildJsonObject {
            put("type", type); put("challenge", options.getValue("challenge"))
            put("origin", origin); put("crossOrigin", false)
        }.toString().toByteArray()

        private fun response(key: Key, response: JsonObject) = buildJsonObject {
            put("id", key.id); put("rawId", key.id); put("type", "public-key")
            put("response", response); put("clientExtensionResults", buildJsonObject {})
        }
    }

    private companion object {
        const val USER = "restore-e2e-user"
        const val ACCOUNT = "restore-e2e-account"
        const val PASSWORD = "e2e-original-password"
        const val NEW_PASSWORD = "e2e-new-password"
        fun checkpoint(message: String) = println("E2E PASS: $message")
        fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content
        fun encode(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
        fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
        fun hex(value: String) = value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        fun coordinate(value: BigInteger) = value.toByteArray().takeLast(32).toByteArray()
            .let { ByteArray(32 - it.size) + it }
    }
}
