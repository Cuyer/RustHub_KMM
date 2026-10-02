# Android notification recovery

Reviewed the [Android developer discussion](https://www.reddit.com/r/androiddev/comments/1rxhmu3/what_i_learned_keeping_an_android_app_alive_247/)
and [DontKillMyApp](https://dontkillmyapp.com/) on 2026-10-02. Their OEM observations
are useful device-test scenarios. Implementation follows Android and Firebase APIs;
it does not require a continuously running process.

## Raid start reminders

Raid notification flags and times are persisted by TheDome. A successful `/raids`
fetch atomically replaces the account cache, including changed flags and removed
raids. `GetRaidsUseCase` then cancels removed/disabled reminders and re-arms enabled
future reminders for the signed-in subscriber. Failed fetches preserve the cache.
A stable raid URI identifies each PendingIntent: repeated recovery replaces an
existing alarm; identical raid names remain independent.

| Event | Recovery |
| --- | --- |
| Reboot after unlock | Local re-arm without a network constraint, plus connected server refresh |
| App update | Same idempotent reconciliation |
| Exact-alarm permission grant | Confirm current access, re-arm precise alarms, refresh account raids |
| Clock or time-zone change | Re-read persisted instants and reconcile; refresh heals legacy wall-clock rows |
| Activity resume | Re-arm locally and queue connected refresh; repair alarms lost after force-stop |
| Sign-in, restored session, account or subscription change | Process account observer queues both recovery steps |
| Backup agent after silent sign-in | Fetch `/raids` with the new JWT and re-arm directly in the restricted process |
| Remote disable/delete discovered by refresh | Replace snapshot and cancel obsolete alarm |
| Local logout/account switch | Existing auth teardown cancels alarms before clearing the cache |

Local recovery uses separate unique WorkManager work without connectivity requirements.
Remote refresh uses connected work, retries with WorkManager's backoff, and keeps an
already queued retry when another resume occurs. Cancellation propagates instead of
being converted to a retry. The shared `RaidReminderWork` is also wired into the iOS
background runner; Android recovery broadcasts remain Android-specific.

Raid storage already uses absolute instants. Time-zone recovery reads those rows again
before scheduling, keeping the same moment when the user travels. Legacy wall-clock
rows keep their existing compatibility parser until a successful server refresh.

The scheduler checks `canScheduleExactAlarms()` and uses `setExactAndAllowWhileIdle`
when permitted. Without permission, it uses `setAndAllowWhileIdle`: the reminder is
retained, but delivery can be delayed. Granting access upgrades the same PendingIntent
without duplication. A scheduling SecurityException also falls back to the inexact API.
Editing a reminder into the past cancels its previous alarm. Android clears exact
alarms on permission revocation, and Android 14 device restore does not grant exact
alarm access. See [Android alarm guidance](https://developer.android.com/develop/background-work/services/alarms).

The alarm receiver uses bounded `goAsync()` work (eight seconds), awaits application
initialization, and rechecks the current account, subscription, raid flag and due time
from disk. A deleted, disabled, signed-out or rescheduled future raid cannot display
an obsolete queued broadcast. It creates channels before posting, respects notification
permission, uses the current raid name, and identifies notifications by raid ID.

## Wipe and presence push

TheDome already sends these visible alerts with Android HIGH priority. Presence messages
have a 15-minute TTL; wipe TTL follows the wipe time with a minimum delivery window.
Android renders notifications inside `onMessageReceived`, without waiting for Koin or
launching a detached HTTP request. This matches [Firebase priority and processing guidance](https://firebase.google.com/docs/cloud-messaging/android-message-priority).

Restore registers the new Firebase Installation ID with the new session, and reapplies
force-wipe topics. Foreground startup retries registration; existing connected retry
work and the 30-day periodic registration schedule remain. In-memory registration
coalescing now includes account identity, so switching accounts on the same installation
cannot skip registration for the new account. No legacy FCM token API is introduced.

## What the platform can prevent

Force-stop intentionally stops background execution. Android 15 also cancels PendingIntents;
user interaction is required to leave that state. Recovery runs when the user returns,
but reminders missed while stopped are not replayed. See [Android stopped-state behavior](https://developer.android.com/about/versions/15/behavior-changes-all#stopped-state).

OEM auto-start, sleeping-app lists, restricted battery mode, disabled notification channels
and denied notification permission can still prevent or delay delivery. WorkManager is
deferrable, including local re-arming after boot; it is not a guarantee of immediate execution.
For affected devices, enable notifications and precise alarms, permit background activity,
and follow the relevant [Samsung](https://dontkillmyapp.com/samsung),
[Xiaomi](https://dontkillmyapp.com/xiaomi), or [Huawei](https://dontkillmyapp.com/huawei)
settings guidance. Manufacturer instructions vary by OS version. No wake-lock name spoofing,
watchdog alarm clocks, unrelated foreground services or battery-exemption prompts are added.

## Verification

On 2026-10-02, 111 targeted notification/restore regression tests passed with no failures
or skips. The live local E2E passed all 13 checkpoints. Android host and iOS simulator
Kotlin compilation passed; both development-debug and production-release merged manifests
contain all five recovery broadcasts. Actual device delivery remains unverified.

Robolectric checks exercise real AlarmManager state, real Room persistence and a controlled
HTTP transport: permission denial/grant, idle-capable scheduling, replacement/cancellation,
remote changes/deletions, offline recovery, time-zone travel, delivery eligibility and
cancellation. Receiver/scheduler checks cover every recovery action and separate local/network
constraints. A dependency-graph check resolves the narrow session port via AuthDataSource.

The local E2E runs the real backup-agent callback and restricted restore pipeline against
TheDome's production `/raids` routes and MongoDB. It verifies restored reminders are fetched
and scheduled without an Activity or exact-alarm access, then verifies remote disable,
re-enable and deletion reconcile Room and Android alarm state. Firebase issuance, GMS
transfer, actual notifications and OEM execution remain simulated or untested.

Run notification checks with:

```sh
./gradlew :shared:testAndroidHostTest \
  --tests '*AlarmSchedulerTest' --tests '*RaidReminderRecoveryTest' \
  --tests '*RaidRecoverySchedulingTest' --tests '*MessagingAccountRegistrationTest' \
  --tests '*RestoreCredentialsDependencyGraphTest'
THEDOME_DIR=/path/to/thedome MONGOD=/path/to/mongod scripts/test-restore-e2e.sh
```

Physical-device coverage remains outstanding (the user requested local checks only): reboot
in airplane mode; background/Doze delivery; exact-alarm revoke/grant; force-stop then reopen;
Samsung sleeping-app, Xiaomi auto-start and Huawei app-launch restrictions; notification
permission/channel denial; actual Google Backup transfer.
