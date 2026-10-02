package pl.cuyer.rusthub.data.local.backup

import android.content.Context
import androidx.credentials.CredentialManager
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.bearerAuth
import kotlinx.coroutines.flow.first
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.SharedBuildConfig
import pl.cuyer.rusthub.UserPreferencesProto
import pl.cuyer.rusthub.data.local.DatabaseDriverFactory
import pl.cuyer.rusthub.data.local.auth.AndroidRestoreCredentialStore
import pl.cuyer.rusthub.data.local.auth.PersistedAuthSessionDataSource
import pl.cuyer.rusthub.data.local.secure.AndroidSecureTokenStorage
import pl.cuyer.rusthub.data.local.raid.RaidDataSourceImpl
import pl.cuyer.rusthub.data.network.raid.RaidClientImpl
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.domain.usecase.GetRaidsUseCase
import pl.cuyer.rusthub.domain.usecase.ReconcileRaidRemindersUseCase
import pl.cuyer.rusthub.util.AlarmScheduler
import pl.cuyer.rusthub.data.network.AppCheckPlugin
import pl.cuyer.rusthub.data.network.auth.RestoreCredentialsRepositoryImpl
import pl.cuyer.rusthub.domain.repository.auth.AuthSessionDataSource
import pl.cuyer.rusthub.domain.usecase.RestoreCredentialsUseCase
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import pl.cuyer.rusthub.util.NotificationPresenter
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

/** A private graph: no Application subclass, global Koin, WorkManager, VKID, ads, or UI. */
class BackgroundRestoreRuntime(
    private val context: Context,
    private val baseUrl: String,
    private val isDebug: Boolean,
) {
    suspend fun restore(preferences: UserPreferencesProto) {
        // FirebaseInitProvider is absent in the restricted process. Initialize explicitly.
        checkNotNull(FirebaseApp.initializeApp(context)) { "Firebase is not configured" }
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(appCheckFactory(), true)
        NotificationPresenter(context).createDefaultChannels()

        val store = AndroidRestoreCredentialStore(
            context, CredentialManager.create(context), null, cacheMissingCredential = false,
        )
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        val database = DatabaseDriverFactory(context).create()
        var client: HttpClient? = null
        try {
            val restoreClient = createBackgroundRestoreClient(baseUrl, json, AppCheckTokenProvider())
            client = restoreClient
            val tokens = AndroidSecureTokenStorage(context, json)
            val session = PersistedAuthSessionDataSource(database, tokens)
            restoreBackgroundSession(
                RestoreCredentialsUseCase(
                    RestoreCredentialsRepositoryImpl(restoreClient, json), store, session,
                ),
                session,
                RestoredNotificationRegistration(restoreClient),
                preferences,
                restoreReminders = {
                    restoreBackgroundRaids(restoreClient, json, session,
                        RaidDataSourceImpl(database), AlarmScheduler(context))
                },
                clearRevokedSession = {
                    try {
                        store.clear()
                    } finally {
                        try { tokens.clear() } finally { database.authDao().deleteUser() }
                    }
                    ReconcileRaidRemindersUseCase(
                        RaidDataSourceImpl(database), session, AlarmScheduler(context),
                    )()
                },
            )
        } finally {
            client?.close()
            database.close()
        }
    }

    private fun appCheckFactory(): AppCheckProviderFactory {
        if (isDebug) {
            // The debug provider is a debug-only dependency; release uses Play Integrity.
            val type = Class.forName(
                "com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory",
            )
            return type.getDeclaredMethod("getInstance").invoke(null) as AppCheckProviderFactory
        }
        return PlayIntegrityAppCheckProviderFactory.getInstance()
    }
}

/** Shared by the native runtime and local E2E; the launcher retries deferred network operations. */
internal suspend fun restoreBackgroundSession(
    restoreCredentials: RestoreCredentialsUseCase,
    session: AuthSessionDataSource,
    notifications: RestoredNotificationRegistration,
    preferences: UserPreferencesProto,
    clearRevokedSession: suspend () -> Unit,
    restoreReminders: suspend () -> Unit = {},
) {
    restoreCredentials.restoreSession()
    val user = session.getUserOnce()
    if (user != null) {
        try {
            restoreReminders()
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            CrashReporter.recordException(e)
            // A raid sync failure must not prevent this install receiving server push alerts.
        }
    }
    if (user != null && notifications.register(user.accessToken) == HttpStatusCode.Unauthorized) {
        clearRevokedSession()
    }
    notifications.restoreTopics(preferences.forceWipeReminders)
}

/** Restricted backup process uses the new JWT directly, without starting WorkManager or Koin. */
internal suspend fun restoreBackgroundRaids(
    client: HttpClient,
    json: Json,
    session: AuthSessionDataSource,
    raids: RaidDataSource,
    alarms: AlarmScheduler,
) {
    val user = session.getUserOnce() ?: return
    val authenticated = client.config { defaultRequest { bearerAuth(user.accessToken) } }
    try {
        GetRaidsUseCase(
            RaidClientImpl(authenticated, json, raids), raids,
            ReconcileRaidRemindersUseCase(raids, session, alarms),
        )().first()
    } finally {
        authenticated.close()
    }
}

/** Restore authentication has no bearer/refresh loop; notification registration adds its new JWT. */
internal fun createBackgroundRestoreClient(
    baseUrl: String,
    json: Json,
    appCheckTokenProvider: AppCheckTokenProvider,
): HttpClient = HttpClient(OkHttp) {
    install(ContentNegotiation) { json(json) }
    install(AppCheckPlugin) {
        provider = appCheckTokenProvider
        bypassToken = SharedBuildConfig.APP_CHECK_BYPASS_TOKEN
    }
    install(HttpTimeout) {
        requestTimeoutMillis = 5_000L
        connectTimeoutMillis = 5_000L
        socketTimeoutMillis = 5_000L
    }
    defaultRequest {
        url(baseUrl)
        contentType(ContentType.Application.Json)
    }
}
