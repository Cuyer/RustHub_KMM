# Restore Credentials implementation and setup

RustHub silently restores a TheDome session before initial navigation on a new Android device. The Android client and TheDome's WebAuthn verification are implemented together. The backend must be deployed and configured with the production signing origin before the feature can work in a shipped app.

## Client behavior

`RestoreCredentialsUseCase` requests server challenges and persists only a verified, complete session through the same session storage used by `AuthDataSource`. RustHub enables `allowBackup="true"` at the user's request. `RustHubBackupAgent.onRestoreFinished()` synchronously attempts silent sign-in and notification registration within a 20-second budget. `MainActivity` allows up to four seconds for foreground restoration if the background attempt did not finish. API levels below 28 retain their normal sign-in flow. These platform requirements follow [Google's implementation guide](https://developer.android.com/identity/sign-in/restore-credentials-implementation).

An application-scoped observer creates a key for existing signed-in users and after registration, login, guest upgrades, and account switches. Local ownership includes the stable account ID. A successful upload records its registration time; signed-in launches renew keys after 90 days, before the server's 180-day expiry. Creation tries cloud backup first and retries without it on `E2eeUnavailableException`. The provider holds the private key; RustHub stores only ownership, timing, and retry markers.

Explicit logout, account deletion, account switches, and refresh-token revocation clear the typed restore credential. Durable suppression is saved before provider clearing, so an unavailable provider cannot silently undo a logout on a later launch. Failed clearing is retried before subsequent restore operations. Generation checks reject registration results that arrive after clearing.

The backup process runs with a base Android `Application`, without the manifest's application subclass or initialized content providers. Its private runtime explicitly initializes Firebase and App Check, then opens only the database, Keystore token store, HTTP client, and restore provider. It does not start global Koin, WorkManager, VKID, ads, or UI. Retrieval accepts an application context; creation continues to require an Activity. A missing key during background restore is not cached as a final failure, preserving the launcher retry if Google delivers the key later.

After sign-in the agent refetches account raids and schedules enabled future reminders for subscribers, using an inexact alarm when the restored device lacks exact-alarm access. Raid rows are fetched from the server rather than copied in backup. See [notification recovery](notification-recovery.md) for recovery events, permission fallback, and device limits. The agent then awaits registration of a fresh Firebase Installation ID (FID) with TheDome and reapplies both force-wipe topics using the restored preference. A 401 clears the typed restore key and local session. Notification failure preserves a valid session for normal startup to retry. The existing startup path repeats FID registration and topic reconciliation. RustHub's FID mode rejects the legacy FCM token API, so background restoration uses the existing installation-based messaging protocol. iOS binds a no-op restore provider.

## Selective app backup

The user explicitly requested enabling app backup, overriding the skill's instruction to leave `allowBackup` unchanged. The new agent uses `fullBackupOnly="true"`, retaining Auto Backup rather than switching to key/value backups. Explicit include lists in `backup_rules.xml` (Android 11) and both sections of `data_extraction_rules.xml` (Android 12+) permit exactly three files. See [Android's Auto Backup guide](https://developer.android.com/identity/data/autobackup).

| Data | Backup decision |
| --- | --- |
| Theme, dynamic/system color choices, force-wipe reminder preference | Preserve in a curated ProtoBuf snapshot |
| Review opt-out, interaction count, last prompt time | Preserve so transfer does not restart review prompts |
| Plant-genetics clone library: genes, labels, quantity, source, creation time | Preserve in a separate versioned JSON export; these records are local-only |
| App language | Include AppCompat's locale record for Android 11–12; Android 13+ manages per-app locale backup |
| Notification permission education and widget offer markers | Reset for the destination device |
| Cached server plan limits | Reset and refetch |
| Access/refresh tokens and Android Keystore encrypted payload | Exclude; authenticate with the system-managed restore key instead |
| Credential ownership, enrollment, suppression and attempt markers | Exclude; the destination gets its own local state |
| Room database, sync queues, searches, filters, Steam data and reference caches | Exclude; account data and catalogs are fetched again, pending source-device operations are not replayed |
| Firebase/App Check identities, WorkManager, ads/consent SDK state, device identifiers | Exclude through the allow-list |

`PortablePreferencesBackup` creates `files/backup/user_preferences.pb` only during backup and deletes the temporary snapshot afterward. It selects known portable fields instead of copying the live DataStore, so future preference fields do not silently enter backups. Restore atomically writes `files/datastore/user_preferences.pb` before authentication and removes the snapshot. `PortableCloneLibraryBackup` reads the source database using a read-only SQLite connection, without migrations or destructive recovery, and exports only clone rows to `files/backup/clone_library.json`. Restore validates the complete export and upserts it in one transaction before attempting sign-in, so the library also returns when no restore key is available. Repeated restore is idempotent and preserves destination-only clones. Both snapshots are removed after restore; the original database is never included. The clone export is bounded to 10,000 entries and 1 MiB to remain well below Android's 25 MiB app-backup quota. A corrupt or oversized snapshot cannot block credential restoration. The restore key itself remains managed and transferred by Google, independently of these app-file rules.

## TheDome configuration

The server repository is `/Users/krystianchecinski/IdeaProjects/thedome`. Configure the deployment with:

| Variable | Value |
| --- | --- |
| `PACKAGE_NAME` | `pl.cuyer.rusthub.android` for the production app |
| `RESTORE_RP_ID` | `rusthub.me`, the default; keep it stable after enrollment |
| `RESTORE_ANDROID_ORIGINS` | Comma-separated exact `android:apk-key-hash:<base64url SHA-256>` origins |

Compute each origin from the SHA-256 fingerprint of the **Play App Signing certificate**, using the 32 fingerprint bytes encoded as URL-safe Base64 without padding. The upload certificate is usually different. Include each production signing certificate used during a supported rotation. For a development deployment, configure its own `.development` package and signing origins. PigeonTree uses its own app-specific keys and Firebase authentication; its token exchange is not reused here.

The Android signing-origin format follows [Google's server-origin guidance](https://developer.android.com/identity/passkeys/create-passkeys#verify-and-save).

An empty origin list deliberately leaves the restore endpoints disabled with HTTP 503. App Check, the existing Cloudflare origin protection, and the credential rate limiter still apply. Do not cache `/auth/restore/*` responses at the edge. No production configuration or deployment was performed as part of this implementation.

## API and storage

All four endpoints use POST. The options request is `{"packageName":"pl.cuyer.rusthub.android"}`. Options responses contain `challengeId` and a WebAuthn `options` object, which the client passes directly to Credential Manager. Verification requests contain `challengeId` and the provider's JSON `response` object.

| Endpoint | Authentication | Result |
| --- | --- | --- |
| `/auth/restore/registration/options` | Existing bearer session | Creation options |
| `/auth/restore/registration/verify` | Same authenticated account | `{"registered":true}` |
| `/auth/restore/authentication/options` | App Check, no bearer | Retrieval options |
| `/auth/restore/authentication/verify` | App Check, signed assertion | Normal TheDome token pair |

The server uses Yubico's WebAuthn library to validate the challenge, exact Android origin, RP ID, user handle, signature, and counter. User verification is discouraged for this silent system-managed flow. Five-minute challenges are consumed atomically and cannot be replayed. Registration is bound to the authenticated account and its revocation version. Request bodies are capped at 32 KiB.

Startup creates indexed `restore_keys` and `restore_challenges` collections. Restore keys have a 180-day TTL, extended on successful assertion, and registration prunes older keys beyond ten per account/package. Multiple source and destination devices can coexist. Ordinary logout leaves server keys available for a destination that already received a backup. Password reset increments the account's revocation version; session issuance compares that version atomically again. Account teardown deletes its keys and registration challenges. No TTL index is added to `users`.

TheDome's existing session model keeps one refresh token per account. A restore rotates that token like another login, so an older device's refresh can be rejected even though its transferred restore key remains valid. Supporting independent concurrent refresh sessions would require a separate session-storage migration.

## Verification

All 64 selected TheDome tests passed: 14 WebAuthn tests, 9 restore endpoint tests, 32 authentication tests, and 9 error-handler regression tests. They cover real signed assertions, replay and tampering rejection, origin/RP checks, source-device logout, password reset, deleted accounts, atomic JWT issuance, JWT/App Check requirements, rate limits, and request-body limits. The endpoint tests exposed an oversized-request error-handler bug, which now returns HTTP 413. Run them from TheDome with:

```sh
./gradlew test \
  --tests 'pl.cuyer.thedome.services.RestoreCredentialsServiceTest' \
  --tests 'pl.cuyer.thedome.routes.RestoreCredentialsEndpointTest' \
  --tests 'pl.cuyer.thedome.services.AuthServiceTest' \
  --tests 'pl.cuyer.thedome.ErrorHandlingTest'
```

All 78 selected RustHub tests passed after the user explicitly requested tests: 14 Android provider tests, 7 authentication-lifecycle tests, 5 HTTP repository tests, 9 credential orchestration tests, 3 bearer-policy tests, 16 session-refresh regression tests, 23 backup/settings/clone/notification tests, and 1 foreground dependency-graph test. The Android tests use a framework-only Robolectric application and a controlled Credential Manager; they exercise real restore request types and durable preferences without external services. Coverage includes cloud fallback, renewal, retry and cancellation, stale-generation rejection, logout/account deletion/revocation, account switches, full session fields, and failed server verification. Run them from RustHub with:

```sh
./gradlew :shared:testAndroidHostTest \
  --tests 'pl.cuyer.rusthub.data.local.backup.*' \
  --tests 'pl.cuyer.rusthub.data.local.auth.AndroidRestoreCredentialStoreTest' \
  --tests 'pl.cuyer.rusthub.data.local.auth.AuthRestoreLifecycleTest' \
  --tests 'pl.cuyer.rusthub.data.local.auth.RestoreCredentialsDependencyGraphTest' \
  --tests 'pl.cuyer.rusthub.domain.usecase.RestoreCredentialsUseCaseTest' \
  --tests 'pl.cuyer.rusthub.data.network.AuthRequestPolicyTest' \
  --tests 'pl.cuyer.rusthub.data.network.auth.RestoreCredentialsRepositoryTest' \
  --tests 'pl.cuyer.rusthub.data.network.SessionRefresherTest'
```

The Android host also compiled successfully with `./gradlew :androidApp:compileDevelopmentDebugKotlin`, verifying the launcher and agent compilation. Development-debug and production-release manifest processing, plus development resource linking, also passed; both merged manifests enable backup and point to the fully qualified agent and explicit XML policies. A real backup/restore across devices has not been exercised.

After server configuration, verify an existing login enrolls a key, then transfer the app to a second supported device and confirm silent sign-in, account flags, and notification registration. Exercise source-device logout after backup, destination logout, password reset, and a provider-clear failure. Also verify a device without cloud E2EE falls back to a local key and a device without Restore Credentials continues through normal onboarding.

## Local E2E verification — 2026-10-02

The local E2E journey passed with thirteen checkpoints and no skipped checks. It ran RustHub's production restore use case, Android restore store, HTTP authentication/App Check pipeline, auth repository and Room persistence against a live loopback Netty server using TheDome's production restore/auth/raid routes, WebAuthn verification, and Mongo repository. The destination executes the real synchronous backup-agent callback, curated settings restoration, isolated background HTTP client, shared background session/notification coordination, and production session writer without an Activity. Restored raid reminders are refetched through the production `/raids` route and scheduled without exact-alarm permission. Remote disable, re-enable and deletion reconcile the destination cache and alarms. The production `/fcm/installation` endpoint stores the fresh destination FID in Mongo. Native MongoDB 8.0.32 stored the challenges and keys in a disposable database.

The journey verified enrollment with cloud fallback; selected settings restoration, reset device flags, and the local clone-library round trip; background sign-in and fresh FID registration before the first launch; restore after source-device logout; real JWT issuance, account flags and hashed refresh rotation; replay rejection; multiple device keys and destination renewal; Room persistence after reopening the database; incorrect signing-origin rejection; password-reset revocation; refresh revocation clearing local session/key state followed by successful re-enrollment; account deletion and orphan-key rejection; anonymous account durability/expiry; a fresh installation without a key; and missing origin/App Check rejection on the live socket.

The credential provider generates real ES256 signatures and CBOR attestation responses, while **Google key transfer and Play Integrity attestation are simulated**. Secure token storage is controlled in memory; this run does not validate Android Keystore. Email delivery, Firebase topic operations and unrelated account-cache services are controlled. FID registration uses the real backend route and Mongo service; actual FID issuance and push delivery are simulated. Firebase/App Check bootstrap in Android's real restricted process still needs device verification. No real launcher UI, Google Backup/device transfer, notification delivery, or production deployment was exercised. The user selected local checks only.

To repeat the journey, provide a native Mongo binary and the backend checkout:

```sh
THEDOME_DIR=/path/to/thedome MONGOD=/path/to/mongod \
  scripts/test-restore-e2e.sh
```

Alternatively set `RESTORE_E2E_MONGO_URI=mongodb://127.0.0.1:<port>` for an existing local Mongo instance. The fixture creates and drops only its own uniquely named database. The runner binds services to loopback, shuts down its own processes, removes ephemeral credentials and prints the retained diagnostic-log directory. Its JUnit result is under `shared/build/test-results/testAndroidHostTest/TEST-pl.cuyer.rusthub.data.local.auth.RestoreCredentialsLocalE2ETest.xml`.

## Google backend reminders

The following five points are copied from the requested restore-credentials skill. TheDome implements their backend behavior; deployment and device verification remain necessary.

1. **Differentiate Restore Credentials from Passkeys in Backend Storage:**
   - Standard WebAuthn services typically assume user verification is always required. Restore credentials are hidden from the user and not managed by them.
   - **Guidance:** Modify your WebAuthn services to create new credential types or metadata fields that distinguish system-managed Restore Credentials from user-created passkeys. Don't display Restore Credentials in user-facing passkey management UIs, and ensure they are processed appropriately (e.g., bypassing explicit user verification during automatic background sign-in).
2. **Prevent Orphaned Keys:**
   - Uninstalling the app or clearing details in system settings deletes the local restore credential. Since these local client actions do not notify your backend, stale keys will remain registered on the server.
   - **Guidance:** Establish server-side cleanup policies that delete old restore keys when a new restore token is registered, or clean up inactive keys based on usage patterns. You could, for example, enforce a limit of one key per user per device.
3. **Balance Key Lifespan and TTL:**
   - If a user goes through Backup and Restore and then logs out from the old device, the local restore key is deleted from the source device. However, the key must remain valid on the server so the restored application on the destination device can still authenticate.
   - **Guidance:** Give restore keys sufficient time to live (TTL) to survive manual logouts during transition periods, and establish rules for server-side key deletion based on registration and usage rather than relying on client-side deletion callbacks.
4. **Support Multiple Devices:**
   - A user may own multiple active devices and initiate backups or restorations from any of them.
   - **Guidance:** Ensure the backend database schema allows mapping multiple active Restore Credentials to a single user account (e.g., one active restore key per device/device-id) rather than assuming a 1:1 relationship between the user and the restore credential.
5. **Server-side session invalidation:**
   - A user's session might be revoked remotely. This could be triggered by user actions such as when a user resets their password on the web or server actions that can cause the API to return HTTP `401 Unauthorized` indicating session expiry.
   - **Guidance:** If this applies, make sure to clear the user's restore credentials on the phone when it happens.
