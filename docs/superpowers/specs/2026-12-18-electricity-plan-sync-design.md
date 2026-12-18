# Electricity plan sync — design

Date: 2026-12-18 · Repos: RustHub_KMM (app) and thedome (backend) · Status: draft for owner review

## 1. Intent

Electricity plans live only in the phone's database today (`electricityPlanEntity`). Players
lose them on reinstall, a cleared app, a lost or new phone, and Android Auto Backup does not
include them. The owner's ask: plans must sync with the backend so a plan cannot easily
disappear. Durability is the goal; using one plan on two phones is a welcome side effect, not
the driver.

This reverses a non-goal of the planner design (2026-12-13-electricity-planner-design.md, "Accounts
and sync. Plans live on the phone"). Sharing a plan by link (that design's §6, "Plan 4") stays a
separate, later feature; nothing here builds it, and nothing here should block it.

## 2. Goals, non-goals, anti-goals

Goals
- G1. Every plan of an account reaches the server without the player doing anything, and comes
  back after a reinstall or on another phone signed in to the same account.
- G2. Editing stays offline-first: the editor, autosave and the plans list never wait on the network.
- G3. No silent loss: when two phones change the same plan, both versions survive.
- G4. A deleted plan stays deleted on every phone of the account.
- G5. Up to 100 plans per account sync, for every player; Premium changes nothing (owner decision).

Non-goals
- Live collaboration, sharing by link, plan history or undo across devices.
- Merging two edits of one plan element by element.
- Moving plans between two accounts on the server (an unsynced plan follows the phone into the
  next account, §6.5, but the server never copies between accounts).
- Two phones signed in to one account at the same time (owner decision). The backend keeps one
  refresh token per account, so signing in on a second phone signs the first out within about an
  hour; that stays as it is. Conflicts (G3) still arise, from a phone that edited offline before
  the account moved on.

Anti-goals (a failure even if sync "works")
- Autosave or the editor slowed down or blocked by the network.
- A plan disappearing because of a conflict, a logout, an account switch or a guest upgrade.
- Sync traffic eating the 60 requests/minute per-account budget that the rest of the app shares.

## 3. Constraints found in the code

Backend (thedome)
- Users are identified by the JWT `username` claim; `username` changes when a guest upgrades
  (`AuthService.kt:239, :346, :495`) while the user document's `_id` stays. Plans are keyed by
  `ownerId: ObjectId`, resolved from the username per request, never by username.
- No sync protocol exists anywhere (no versions, cursors or tombstones). Raids are online-only CRUD.
- Per-route body caps (`contentLength` + `readRemaining` → `PayloadTooLargeException` → 413).
- One shared limiter: 60 requests per 60 s per account.
- Account teardown is `AuthService.tearDownDeletedAccount`; unconfirmed LOCAL accounts are deleted
  by `UserCleanupService.deleteUnconfirmedAccounts` (24 h after the confirmation mail, unless
  subscribed) without teardown, so plans also need an orphan sweep in `CleanupService.cleanup`.
- One refresh token per account (`User.refreshToken`): a sign-in elsewhere or a password reset
  signs this phone out at its next refresh, and the app then runs `SessionInvalidator` →
  `deleteUser()` → `clearUserScopedData()` with no dialog.
- Tests mock `MongoCollection` (MockK + `SimpleFindPublisher`), routes use `testApplication`.

App (RustHub_KMM)
- Everyone past onboarding has an account: a guest (`AuthProvider.ANONYMOUS`) or a full one.
- On Android a guest survives a reinstall through Restore Credentials; on iOS the guest's tokens
  sit in the Keychain and whether they survive a reinstall is not verified. A full account is the
  sure way back.
- Plans: one row per plan, `payload` is the plan JSON (`ElectricityPlanCodec`, `schemaVersion`),
  client UUID ids, `updatedAtMs` inside the payload. Saves are UPDATE-not-upsert; delete is a hard
  DELETE; autosave debounces 600 ms.
- Database version 37; migrations are hand-written in `RustHubMigrations.kt` and registered on both
  platforms, with migration and schema-parity tests.
- Offline queues exist for favourites (`favouriteSyncEntity` + `FavouriteSyncWork`); background work
  is written once as `BackgroundWork` and hosted by WorkManager / `IosBackgroundWorkRunner` (new
  `IosBackgroundWorkKind`, never a new BGTask identifier).
- Logout clears user-scoped tables (`AuthDataSourceImpl.clearUserScopedData`), but not plans today.

## 4. Approaches considered

A. **Per-plan versioned sync with a change cursor (chosen).** The phone keeps editing locally and
   marks changed plans; a background job pushes them with the server version it last saw and pulls
   everything changed since its cursor. The server detects concurrent edits by version; the
   losing side is kept as a copy. Fits offline-first editing and the request budget.

B. Online-only writes like raids. Every save goes to the server first. Rejected: autosave every
   600 ms, offline use in-game, and the request budget all break it.

C. Platform backup (Android Auto Backup of the plans, iOS iCloud backup). Cheap, but it does not
   follow the account to a new phone or across platforms, and the owner asked for backend sync.
   Not built; it could still be added later as a belt to these braces.

D. Upload the whole library as one snapshot. Rejected: no per-plan conflict handling, large
   bodies, and one stale phone could overwrite another's work.

## 5. Protocol

One endpoint carries both directions, so a first upload of up to 100 plans costs a handful of
requests, not a hundred.

`POST /electricity/plans/sync` — authenticated (`auth-jwt`), not App Check attested, body ≤ 2 MiB.

Request
```
{ "cursor": 0,                       // last change number this phone has seen; 0 = none
  "push": [                          // at most 20 entries
    { "id": "uuid", "baseVersion": 3,   // server version this edit started from; null = new plan
      "deleted": false,
      "plan": { ...plan JSON... } }     // absent when deleted
  ] }
```

Response
```
{ "results": [ { "id": "uuid", "status": "APPLIED", "version": 4 } ],
  "changes": [ { "id": "uuid", "version": 4, "deleted": false, "plan": { ... } } ],
  "cursor": 57, "hasMore": false }
```

Server rules
- Change numbers: each owner has a counter; every applied write (create, update, delete) takes the
  next number as the plan's `version` and as its change number. `changes` lists every plan of the
  owner whose change number is above `cursor`, oldest first, at most 50 per response, `hasMore`
  when more remain; the phone repeats the call with an empty `push` until `hasMore` is false.
- Push results, per entry:
  - `APPLIED`: `baseVersion` equals the stored version (or the plan is new and absent): stored, new
    version returned.
  - `CONFLICT`: the stored version differs from `baseVersion`, the plan was deleted on the server
    while this phone edited it, or a "new" plan id already exists. Nothing is written; the phone
    gets the server's current state in `changes` of the same response.
  - `LIMIT`: a new plan would be the owner's 101st live plan (`PLANS_LIMIT`, default 100, same for
    subscribers; also exposed in `GET /config/limits`).
  - `INVALID`: not a JSON object, `plan.id` ≠ `id`, missing or non-integer `schemaVersion` < 1, name
    longer than 60 characters, or one plan larger than 256 KiB.
- The server stores the plan JSON as it came (as a JSON value), so a newer app's schema passes
  through untouched; older apps already open such plans read-only (`NewerSchema`).
- Deletes leave a tombstone (`deleted: true`, no plan body) that is kept as long as the account
  exists, so a phone that was offline for months still learns about the delete. Tombstones are a
  few dozen bytes each; they do not count against the limit.
- Collection `electricity_plans`: `{ ownerId, planId, version, deleted, plan, updatedAt }`, unique on
  `{ ownerId, planId }` (a plan id is unique per account, not globally: an abandoned guest keeps its
  copies of plans that moved on with the phone), index `{ ownerId: 1, version: 1 }`; the per-owner
  counter lives in its own small collection. No TTL.
- Teardown: `tearDownDeletedAccount` deletes the owner's plans and counter; `CleanupService` daily
  deletes plans whose owner no longer exists, as a safety net.
- Unconfirmed accounts (owner decision): `deleteUnconfirmedAccounts` skips an account that holds live
  plans or that was a durable guest before it set an email and password. Such an account stays,
  unconfirmed, with its data; this also protects the favourites and raids such guests lose today.
  The durable-guest mark has to survive the upgrade (builder: choose where it lives).
- The first applied push makes a guest durable (`anonymousDurabilityUpdates`), as raids do, so the
  guest reaper never removes an account that holds plans.

### 5.1 Protocol details settled while planning

These refine the rules above; where they differ, these win.
- **One sync at a time per account.** The server takes a 30-second per-account lease for the
  whole request; a second request meanwhile gets 409 `ElectricityPlanSyncBusyException` and
  retries later. This keeps every pull a complete prefix of the change numbers, so a cursor
  never skips a change that another request was still writing.
- **Conflicts carry the server's state in the result:** a `CONFLICT` result has `current`
  (`{version, deleted, plan}`), or `current: null` when the server has no such plan, which means
  "push it again as a new plan". `changes` never repeats a plan already reported in `results`
  of the same response (this also keeps a just-applied plan from echoing back).
- **Retries are harmless.** An upsert whose plan is identical to the stored live plan is
  `APPLIED` with the stored version and no new change; a delete of a plan the server does not
  hold, or holds as a tombstone, is `APPLIED` with the stored version (or null).
- **Response also returns** `livePlans` (live plans on the account after this push) and `limit`,
  so the phone knows when an `OVER_LIMIT` plan can be retried.
- **Pages** stop at 50 changes or about 1 MiB of plan JSON, whichever comes first.
- **A cursor above the account's latest change number** (a phone holding a cursor from another
  account) is treated as 0: the response is a full resync.
- **Ids:** 1-64 characters of `A-Z a-z 0-9 -`; the same id twice in one push makes the second
  `INVALID`. Plans are stored as compact JSON text, so a newer schema passes through byte-stable.
- **A JWT whose account no longer exists** gets 401, so the app's session handling signs out.
- **The unconfirmed-account exemption** reads two latches on the user document, both never
  cleared: `anonDurable` (already kept through a guest's upgrade) and a new
  `hasElectricityPlans`, set before the account's first plan write. A squatted email is still
  recoverable: password reset finds an account by email whether or not it is confirmed.

## 6. App behaviour

### 6.1 What the player sees
- Nothing new while things work. Plans sync in the background.
- On the plans list, a small cloud-off icon on a row whose changes have not reached the server yet
  because the phone is offline or the last attempt failed, and a distinct icon with a one-line
  explanation on a plan that is over the 100-plan limit ("Only on this phone: 100 plans are in the
  cloud"). Synced rows show no icon.
- A conflict copy appears as a new plan named "<name> (conflict)" (localized, trimmed to 60
  characters), next to the original, which now holds the other phone's version.

### 6.2 Local bookkeeping
- `electricityPlanEntity` gains `server_version` (nullable) and `sync_state` (`SYNCED`, `PENDING`,
  `OVER_LIMIT`). The migration marks every existing plan `PENDING`, so plans already on phones upload
  after the update.
- A new table records pending deletes of plans the server knows (`server_version` not null); a plan
  deleted before it ever synced leaves no trace.
- The account's sync cursor and the id of the account it belongs to (`obfuscatedId`, which stays
  the same when a guest upgrades) are stored next to the plans.
- Every write that changes a plan (create, autosave, rename, duplicate, import later) sets
  `PENDING` in the same transaction as the write.

### 6.3 When sync runs
- A `ElectricityPlanSyncWork` (`BackgroundWork`; Android `CoroutineWorker`, iOS new
  `IosBackgroundWorkKind`) pushes pending changes in batches, then pulls until `hasMore` is false.
- It is scheduled about 15 seconds after the last plan write (replace-on-schedule, so continuous
  editing does not send every autosave), right away when the editor closes, on app start and when
  the plans list opens (the pull at most once every 5 minutes), and requires a network.
- It finishes with success and does nothing when no account is signed in.

### 6.4 Applying the server's answer
- `APPLIED`: store the version; mark `SYNCED` unless the plan was edited again since the push.
- Pulled change for a plan that is `SYNCED` or absent locally: write it as is (insert or replace);
  a pulled tombstone deletes the local plan.
- Pulled change for a plan that is `PENDING` (a conflict): the server's version takes the plan's id;
  the local edit is saved as a new plan with a new id, the conflict name and `PENDING`. A pulled
  tombstone for a `PENDING` plan works the same way: the local edit survives as a new plan.
- `LIMIT`: mark `OVER_LIMIT`; retry only when a plan is deleted on the account or the next pull shows
  room.
- `INVALID`: keep the plan local, mark it so it is not retried in a loop, and report to Crashlytics.
- A plan open in the editor that a pull replaces or deletes: the editor keeps the player's open
  copy and saves it as a conflict copy on its next save, so the screen never changes under the
  player's finger. (Builder: pick the simplest mechanism that guarantees this.)

### 6.5 Accounts

One rule covers every way the phone leaves an account: **a plan that has reached the server may
leave the phone, a plan that has not never does.**

- Any sign-out (logout from Settings, a session the server ended, a guest signing in to another
  account): try one sync first when online; then delete the plans that are `SYNCED` (they come back
  on sign-in) and keep every other plan with its pending deletes.
- Next sign-in to the same account (same `obfuscatedId`): sync as usual; the kept plans push with
  their server versions, so a real conflict still makes a conflict copy and nothing duplicates.
- Next sign-in to a different account, including the new guest that onboarding makes after a
  logout: the kept plans drop their server versions, become `PENDING` and upload into that account;
  the pending deletes are dropped (they belonged to the other account). The cursor resets.
- Guest upgrades to a full account: nothing happens to plans; the server keeps them under the same
  `_id` and `obfuscatedId` does not change.
- Account deletion: the player asked for the data to go, so the server deletes the plans and the
  phone clears all of them, synced or not.
- The plans list shows kept, not-yet-synced plans with the same cloud-off icon as any pending plan;
  no extra dialog at logout.
- Leaving a **guest** for another account (signing in to an existing account): the guest's synced
  plans stay on a guest account the player can no longer reach, so dropping them from the phone
  would lose them. Leaving a guest therefore keeps **all** plans, synced ones re-marked `PENDING`,
  and they upload into the account signed in to. Leaving a full account follows the rule above,
  since signing back in restores its plans. (Builder's call after the backend review; the cost is
  duplicate plans if the player ever returns to the same guest.)

### 6.6 Rules from the backend review

The backend cannot tell these cases apart, so the app must:

- **Lost response.** Keep the canonical text of the last pushed payload (or its hash) per plan, and
  any pending delete, until a response acknowledges it. A `CONFLICT` whose `current.plan` equals
  that payload is the phone's own write landing: take its version and mark the plan `SYNCED`, with
  no conflict copy. A plan deleted locally while a push of it is unacknowledged records a pending
  delete, so the next pull cannot bring it back.
- **Echo of a push.** A pushed plan can come back in `changes` on a later page. A pulled version
  equal to or lower than the plan's stored server version is a no-op, even for a `PENDING` plan.
- **Account change.** Reset the cursor to 0 on every account change: a cursor from another account
  that is not ahead of this account's counter cannot be detected by the server.
- **Pacing.** A full resync of 100 large plans takes about 25 requests against a limit of 60 a
  minute per account. Pace page requests and treat 429 and 409 (another sync running, or the
  server at its sync limit) as "retry later".
- **Fresh tokens.** Upgrading a guest renames the account; use the tokens the upgrade returns, since
  a JWT carrying the old username gets 401.
- **Request size.** A push holds at most 20 plans and 2 MiB, and JSON nested deeper than 64 levels
  is refused, so batch by bytes as well as by count.

## 7. Rollout and housekeeping
- Backend ships first; the app's sync work treats a 404 from the endpoint as "not yet" and retries later.
- Older app versions are unaffected; their plans upload when they update.
- Analytics: one event when a conflict copy is made (`electricity_plan_conflict`), to learn how often it happens.
- Docs: thedome README (env var `PLANS_LIMIT`, feature section), `openapi/documentation.yaml`, AGENTS.md
  architecture table; app `docs/electricity-planner.md` (storage and sync sections) and the planner
  design's non-goal note.
- Owner tasks outside the repos: privacy policy on rusthub.me, Play Data safety and App Store privacy
  labels now that plans are stored on the server.

## 8. Left to the builder
- Exact names of classes, columns, tables, DTOs and the counter collection.
- Batch sizes within the stated maximums, backoff details, and how the 15 s delay maps onto each
  platform's scheduler.
- Icon choice and exact copy for the list states and the conflict suffix, in all 8 locales.
- Whether `push` entries in one request are applied in parallel or in order (each is independent).
