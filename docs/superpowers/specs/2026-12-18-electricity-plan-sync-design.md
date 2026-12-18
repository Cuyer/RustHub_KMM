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
- Moving plans between two accounts on the server (a plan follows the phone into a new account,
  §6.3, but the server never copies between accounts).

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
  by `UserCleanupService.deleteUnconfirmedAccounts` without teardown, so plans also need an
  orphan sweep in `CleanupService.cleanup`.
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
- Collection `electricity_plans`: `{ _id: plan id, ownerId, version, deleted, plan, updatedAt }`,
  index `{ ownerId: 1, version: 1 }`; the per-owner counter lives in its own small collection. No TTL.
- Teardown: `tearDownDeletedAccount` deletes the owner's plans and counter; `CleanupService` daily
  deletes plans whose owner no longer exists (covers unconfirmed-account deletion).
- The first applied push makes a guest durable (`anonymousDurabilityUpdates`), as raids do, so the
  guest reaper never removes an account that holds plans.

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
- The account's sync cursor is stored next to the plans and cleared with them.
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
- Guest upgrades to a full account: nothing happens to plans; the server keeps them under the same `_id`.
- Logout: run a sync first; if pending plans remain (offline, server down), the logout dialog says how
  many plans are only on this phone and will be removed; then plans, the pending-delete table and the
  cursor are cleared with the other user-scoped data. Signing in again pulls them back.
- A guest signing in to a different, existing account: the guest's local plans are kept, their
  server versions dropped and all marked `PENDING`, so they upload into the account being signed in
  to (same ids; UUIDs do not collide). Plans the guest had only on the server and not on this phone
  are not moved.
- Account deletion: the server deletes the plans; the phone clears them with the rest of the
  account's data.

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
