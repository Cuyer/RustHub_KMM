# Plan — User Retention & Experience: Tier 0 (stop the leaks) + Tier 1 (instrument)

> Scope: Android client + `thedome` backend. iOS is blocked on push (see §7).
> Modules touched: `:shared` (commonMain + androidMain), `:androidApp`, and
> `~/Development/thedome` (Ktor/MongoDB backend).
> Build philosophy: per CLAUDE.md §12 we **do not run builds or tests** as part of this plan —
> verification is by static inspection and consistency with adjacent features.
> Status: **proposed** • Date: 2026-07-27

References used:
- Rust+ official companion app — https://rust.facepunch.com/companion/
- Rust+ alternatives roundup — https://rustminimap.com/guides/rust-plus-alternatives
- RUSTalyzer wipe calendar — https://www.rustalyzer.com/wipe-calendar
- XGamingServer wipe tracker — https://xgamingserver.com/tools/rust/wipe-tracker
- RustKit (competitor: decay timers, recycling optimizer) — https://www.rustkit.app/

---

## 1. Thesis

RustHub has **more shipped capability than it exposes, and no mechanism to bring anyone back.**
The app is a genuinely deep reference tool — 10 monument sub-pages, a 7-tab item detail with a real
raid calculator, nine filter dimensions — wrapped in a shell that never asks the user to return.
Every standard retention surface is absent: no widget, no shortcuts, no what's-new, no working
deep links.

Meanwhile the game has the strongest natural retention cadence in its genre: the **wipe cycle**.
Weekly server wipes, monthly force wipe on the first Thursday. Engagement is periodic and perfectly
predictable. The app already stores `nextWipe` / `nextMapWipe` per server, already has favourites,
already has push — and has never assembled them into a reason to open the app.

**Competitive position.** Rust+ owns the *in-session* loop (server pairing, smart alarms, teammate
map); that is not winnable. Raid calculators are commoditized. Wipe tracking is currently served by
*websites*, not apps. The defensible niche is the **between-sessions** loop: where do I play next
wipe, who am I raiding, when. Raid scheduling with Steam presence tracking is a feature no
competitor has.

**This document covers Tiers 0 and 1 only.** They are prerequisites: Tier 0 makes existing value
land, Tier 1 makes everything after it measurable. §6 summarises the deferred tiers so this note
stands alone.

---

## 2. Tier 0 — Stop the leaks

### 2.1 Deep-link notifications

**Problem.** `createPendingIntent()` (`shared/src/androidMain/.../util/NotificationPresenter.android.kt:236-251`)
builds an `Intent` targeting `MainActivity` by `ComponentName` with no extras, no data URI, and
`FLAG_ACTIVITY_CLEAR_TASK`. `MainActivity` has no `onNewIntent` and never reads `intent.data`.
Every push lands the user on the server list regardless of what it was about. The notification does
the hard work of pulling the user back and the app discards it.

Two secondary defects at the same site:
- Request code is `Random.nextInt()` — PendingIntents can never be updated or deduped.
- `FLAG_ACTIVITY_CLEAR_TASK` destroys any in-progress task on tap.

#### Backend — both changes are one-liners

Add stable semantic IDs to the FCM data payload. **Do not** send a serialized `AppDestination` —
that would couple the backend to the client's navigation contract.

The needed IDs are **already in scope at both send sites**; they are simply never written into the
payload.

| Notification | Path | Existing keys | Add | Where |
|---|---|---|---|---|
| `Wipe`, `MapWipe` | topic send | `type`, `name`, `timestamp` | `serverId` | `services/FcmService.kt:47-52` — `id` at `SendNotificationsUseCase.kt:63` is already the BattleMetrics server ID and is already used as the topic name |
| `RaidPresenceOnline/Offline` | token multicast | `type`, `raidName`, `name`, `playerNames`, `players`, `onlineCount`, `offlineCount`, `totalCount` | `raidId` | `services/RaidPresenceNotificationService.kt:133-142` — `raidId` is already a parameter at `:110-115` |

Both additive and backward-compatible — old clients ignore unknown keys.

The two paths differ: wipes go out as **FCM topics** named after server IDs (membership managed
server-side in `SubscriptionsService.kt:48`, with a monthly `ResubscribeScheduler` cron), while raid
presence is a per-device token multicast. The client-side `TopicSubscriber` abstraction is a dead
no-op precisely because topic membership is driven entirely from the server.

#### Shared (commonMain)

1. New `domain/model/NotificationDeepLink.kt`:

```kotlin
sealed interface NotificationDeepLink {
    data class Server(val id: Long, val name: String) : NotificationDeepLink
    data class Raid(val id: String) : NotificationDeepLink
}
```

Kept as a domain type rather than referencing `AppDestination` directly, so `util/NotificationPresenter`
does not depend on the navigation package. Matches existing layering.

2. Widen the `expect class NotificationPresenter` signatures to carry a nullable
   `deepLink: NotificationDeepLink?`; update both actuals.

#### Android

3. `NotificationPresenter.android.kt`
   - `createPendingIntent(deepLink: NotificationDeepLink?)` → `Intent(Intent.ACTION_VIEW, uri)`,
     component still set explicitly so it cannot be hijacked.
     URIs: `rusthub://open/server/{id}?name={encodedName}` · `rusthub://open/raid/{id}`
   - Flags → `FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_CLEAR_TOP` (drop `CLEAR_TASK`).
   - Request code → stable hash of the deep link; PendingIntent flags
     `FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT`.
4. `RustHubFirebaseMessagingService.kt:26-52` — parse `serverId` / `raidId` from `message.data`,
   build the `NotificationDeepLink`, pass to the presenter. Keys stay optional; a missing id
   degrades to today's behaviour.
5. `AndroidManifest.xml:49-54` — extend the existing `rusthub://open` filter with
   `android:pathPrefix="/server"` and `/raid`.
6. `MainActivity.kt` — add `onNewIntent`, parse `intent.data` on create and on new intent into a
   `MutableStateFlow<NotificationDeepLink?>`, hand to `NavigationRoot`, clear once consumed.
7. `NavigationRoot.kt` — `LaunchedEffect` on the deep-link flow: resolve to an `AppDestination`,
   find its owning top-level key, switch `topLevelStack`, push onto `subStacks[key]`. Needs the
   inverse of the existing `toBottomNavKey()` mapping (`NavigationRoot.kt:295-301`).
8. `RaidAlarmReceiver.kt` — same treatment for the local raid-start alarm.

#### Two blockers this exposes

**(a) Uncached servers.** `GetServerDetailsUseCase` calls `dataSource.getServerById(serverId)` —
local Room only. A wipe push for a server the user never opened deep-links to an empty screen.
Fix by wiring `ServerRepository.getServer` (`ServerClientImpl.kt:62-71`, `GET servers?id=X`) as a
network fallback. It is fully implemented today and has **zero callers**. This is housekeeping
promoted to a hard dependency of 2.1.

**(b) `RaidDetail` takes an object, not an id.** `RaidDetail(val raid: Raid)`
(`presentation/navigation/Destination.kt`). A notification only carries an id. Since raids are always
locally cached (they are the user's own), resolve id → `Raid` from Room before navigating; no new
destination type needed. If the lookup misses, fall back to `RaidScheduler`.

#### Verification
Static: `adb shell am start -a android.intent.action.VIEW -d "rusthub://open/server/123?name=Test"`.
Runtime: send a test FCM message with `serverId` set; confirm it opens Server Details with the
Servers tab selected, and that back returns to the server list rather than exiting the app.

### 2.2 Boot receiver for raid alarms

`grep -rn "BOOT_COMPLETED" androidApp/src shared/src` returns zero matches. AlarmManager alarms are
cleared on reboot, so Pro-gated raid reminders silently never fire. Add `RECEIVE_BOOT_COMPLETED` and
a receiver handling `BOOT_COMPLETED` + `MY_PACKAGE_REPLACED` that re-schedules future raids from Room
via a WorkManager one-shot (mirroring the existing `FavouriteSyncWorker` pattern).

**More severe than it first appears.** `raidStartReminderEnabled` is persisted on `RaidDocument`
(`domain/raids/RaidDocument.kt:14-27`) but **never read anywhere server-side** — no matching
`NotificationType`, no scheduler consumes it. The local AlarmManager alarm is the *only* delivery
mechanism for raid start reminders. There is no server-side fallback, so a reboot loses the reminder
with nothing to recover it — on a paid feature.

### 2.3 Item details: stop hiding the item

`ItemDetailsScreen` renders only a tab pager; there is no header image, name block, description, or
stats. When an item has none of the seven optional data sets, `ItemDetailsScreen.kt:272-305` shows
`( •_•)?` + "item unavailable" **even though name, image and description are loaded and present in
state**. Separately, `attributes` (21 stats — hydration, calories, temperature, yields, rad
resistance) renders only inside the **Table Recipe** tab (`ItemDetailsScreen.kt:765-774`), so it is
invisible for every food and clothing item lacking a mixing-table recipe.

Fetched and never rendered anywhere: `slug`, `url`, `description`, `shortName`, `stackSize`,
`categories`.

1. `ItemDetailsState.kt` — add a `header` model (image, name, description, categories, stackSize,
   shortName).
2. `ItemDetailsScreen.kt` — persistent header above the pager, rendered in **all** content states.
3. Delete the `Empty` sad-face path when basics exist; reserve it for a genuine 404.
4. `ItemDetailsViewModel.toItemDetailsPages` (`:172-192`) — promote `attributes` to its own
   always-present **Stats** tab, gated on `attributes.isNotEmpty()`.
5. New string keys → `base` + 7 locales (`de, es, fr, pl, pt, ru, uk`).

### 2.4 Favourite / subscribed badges on server rows

`ServerListItem.kt:50-56` has no parameter for either flag; `isFavorite` / `isSubscribed` drive only
the details-screen overflow menu. Users cannot see their own saved servers while browsing. Add both
to the composable signature and map them in `ServerUiMapper.toServerListItemUi`.

---

## 3. Tier 1 — Instrument

**Problem.** `MonetizationAnalytics` (`shared/src/commonMain/.../util/MonetizationAnalytics.kt`)
declares 13 methods. Five are dead code — `logAdsConsentUpdated`, `logAdLoadResult`,
`logAdImpression`, `logAdClick`, `logAdPaid` — never called anywhere. The eight that fire are all
subscription or rewarded-ad events. No screen-view tracking, no auth funnel, no feature-usage
tracking. The iOS actual is entirely `Unit`. The backend has no event logging either — only Ktor
`CallLogging`, which explicitly excludes `/servers` (`Application.kt:170-180`).

**Consequence: retention is currently unmeasurable.** Everything in Tier 2 would ship blind.

1. Rename to `Analytics` (`expect class`), keep the monetization methods, add a typed
   `AnalyticsEvent` sealed class in commonMain so names are not stringly-typed.
2. Wire `logAdImpression` / `logAdPaid` in `BannerAdCard` / `BannerAdPreloadManager` — ad-revenue
   attribution is worth having. Delete the other three dead methods.
3. Implement the iOS actual against Firebase Analytics.
4. **Screen views:** one integration point — observe `NavigationState.currentKey`
   (`navigation/NavigationState.kt:66`, already a `derivedStateOf`) in `NavigationRoot` and log on
   change. Covers every screen at once.

### Events to add

| Group | Events |
|---|---|
| Lifecycle | `screen_view`, `session_start` |
| Auth funnel | `auth_started(method)`, `auth_completed(method)`, `auth_failed(method, reason)`, `account_upgraded` |
| Engagement | `search_performed(feature, result_count)`, `filter_applied(dimensions)`, `server_viewed`, `item_viewed`, `monument_viewed`, `raid_created` |
| Retention | `favourite_added`, `notification_subscribed`, `notification_received(type)`, `notification_opened(type, had_deeplink)` |
| Monetization | `limit_hit(type)`, `paywall_shown(source)`, existing subscription events |

`notification_opened` is what proves 2.1 worked. `limit_hit` → `paywall_shown` → `purchase` is what
makes the free-tier question (§6, Tier 5) answerable rather than arguable.

### Funnels to stand up
- **Activation:** onboarding complete → first favourite → first notification *delivered* → D7 return.
- **Conversion:** `limit_hit` → `paywall_shown` → `subscription_purchase_completed`.

---

## 4. Sequencing

| Step | Work | Blocks |
|---|---|---|
| 1 | Tier 1 analytics scaffold + screen views | everything downstream — ship first so Tier 0 is measurable |
| 2 | Wire `getServer` network fallback | 2.1 |
| 3 | Backend: add `serverId` / `raidId` to FCM payloads | 2.1 |
| 4 | 2.1 deep links (client) | — |
| 5 | 2.2 boot receiver | — |
| 6 | 2.3 item details, 2.4 list badges | — |

Steps 5 and 6 are independent and can run in parallel with 2–4.

---

## 5. Time-sensitive: start collecting population history now

Not part of Tier 0 or 1, but it should start immediately because **the cost of waiting is
unrecoverable data**.

`ServerFetchService.kt:100-105` does a full-document `ReplaceOneModel` upsert every 10 minutes and
retains nothing. No BattleMetrics timeseries endpoint is called, so there is no server population
history and no way to reconstruct it. The fetch loop is *already running* — a small append-only
time-series collection written during the existing fetch costs almost nothing and makes "when is
this server busiest?" possible in a few weeks. Cheap to start, impossible to backfill.

---

## 6. Deferred tiers (context)

**Tier 2 — the wipe loop.** A Wipes surface (force-wipe countdown + wipe radar grouped
Today/Tomorrow/This week), a Glance home-screen widget, and broadcast push. This is the flagship
retention feature: it converts a look-it-up utility into a check-it-daily app.
*Cheaper than first estimated* — `ServersService.kt:121-154` already sorts by
`min(rust_next_wipe, rust_next_wipe_map)`, and `FcmService.sendToTopic` + `ResubscribeScheduler`
already exist, so `force_wipe_24h` / `force_wipe_1h` topics reuse the existing send path.

**Tier 3 — session depth.** Global search across servers/items/monuments; `shortName` search (the
`ItemEntity.short_name` Room index exists and **no query uses it** — players type "ak", "c4", "sar");
upkeep/decay and recycling calculators (competitors lead with these; today `decay`/`upkeep` are only
server rate multipliers).
*More expensive than first estimated:* item↔monument cross-linking. Both sides store untyped
`JsonElement` (`RustItem.kt:18-29`, `RustMonument.kt:13-20`) populated from scraped alt-text
(`scrape_rust_items.py:934-979`); neither stores the other's slug. Needs a real backfill migration,
and there is **no migration framework** on the backend. Scope as its own project.

**Tier 4 — raids as the moat.** `Raid` has no `ownerId`/`groupId`/invites, and `RaidsService.kt:16-32`
filters every query by exact owner `username`. Rust is a team game and the flagship feature has no
team. Invite-based shared raids are genuinely differentiated — Rust+ does team chat but not raid
planning, and no calculator app does this at all. Largest lift, highest ceiling.

**Tier 5 — free tier & re-engagement.** Free = 1 favourite, 1 notification, 1 raid; a user who saves
their second server hits a paywall on their second meaningful interaction, before the product has
demonstrated value. The string constant is named **`three_max`** but its value is `"1"`, so this was
tightened at some point — a natural comparison point once §3 is instrumented. Also: gate *after* the
first wipe notification fires, and add a what's-new screen (absent entirely) timed to Rust's monthly
force-wipe update.

**Tier 6 — housekeeping.** Delete `ItemRemoteMediator` (dead), the 0-byte `RaidPresenceDto.kt` /
`RaidPresenceRepository.kt`, the orphaned `RaidPresenceAlertStateEntity` + DAO, and the unused
`PruneSteamPresenceUseCase` Koin registration. Surface `region` on server details (fetched, stored,
never rendered). Fix the monument type filter, which does a substring `LIKE` against a serialized
JSON blob rather than a column. Cap the unbounded search history. Remove `ServerQuery.wipe`, which
the client sends (`ServerClientImpl.kt:38`) and the backend silently drops — its `Servers` resource
class has no `wipe` field.

### Backend data already stored but never exposed

Worth a DTO pass at some point — all of this is on the Mongo document and absent from the API:
`Details.rustWipes` (full wipe history; only `wipeType` of the first entry is exposed — would answer
"does this server actually wipe when it says it does?"), `monumentCounts` (structured per-type
breakdown vs. the flat `monuments` int), `rustQueuedPlayers` (**queue length**, directly useful on
wipe day), `biomePercentages`, `islands`, `mountains`, `rivers`, `iceLakes`, `barren`, `teamUILimit`,
`forceWipeType`, `entityCount`, `Attributes.country`.

---

## 7. iOS caveat

`MessagingTokenManager.ios.kt` returns `false` / `null` unconditionally — **push is not implemented
on iOS at all**. Deep linking (2.1), broadcast push (Tier 2), and most of the retention thesis are
Android-only until that is built. Worth factoring into the CLAUDE.md §10 migration block ordering.

---

## 8. CLAUDE.md corrections found during this analysis

- **§2/§3.1/§5 — persistence.** The app migrated from SQLDelight to **Room 3.0** (`androidx.room3`,
  `shared/build.gradle.kts:9,97-99,151`). No `.sq` files exist anywhere; entities live in
  `shared/src/commonMain/kotlin/database/RoomEntities.kt`, DAOs in `.../database/RustHubDaos.kt`.
- **§4 — monuments.** There are **10** detail sub-pages, not 7. The list omits Npcs, Renting, and
  Vending Machines.
- **§4/§9 — iOS Koin.** `ServerViewModel`, `ServerDetailsViewModel`, and all three Raid ViewModels
  **are** registered in `KoinInitializer.ios.kt` (`:312,331,347-395`). Only the SwiftUI screens
  remain stubs; the DI wiring is done.
