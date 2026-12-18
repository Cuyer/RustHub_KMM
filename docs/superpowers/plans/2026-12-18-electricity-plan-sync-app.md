# Electricity Plan Sync (App) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Sync the electricity planner's plans between the phone and the live backend
(`POST /electricity/plans/sync`), so a plan survives a reinstall or a new phone and is never
lost by sync itself.

**Architecture:** Room keeps the bookkeeping next to the plans (server version, sync state,
unacknowledged push hashes, pending deletes, cursor and owning account). Pure reconciliation
rules decide what each server answer does to a local plan; a Room-backed sync store executes
those decisions in transactions; one `BackgroundWork` pushes and pulls in paced requests and is
hosted by WorkManager on Android and `IosBackgroundWorkRunner` on iOS. An in-memory edit guard
keeps a plan open in the editor from overwriting another phone's version.

**Tech Stack:** Kotlin Multiplatform, Room KMP 3.0.3 (bundled SQLite), Ktor 3.6.1 +
kotlinx.serialization, Koin 4.2.2, WorkManager, Moko resources, kotlin.test, Robolectric,
Ktor MockEngine, kotlinx-coroutines-test.

**Spec:** `docs/superpowers/specs/2026-12-18-electricity-plan-sync-design.md` (§5.1 and §6 are
the binding rules for this plan; §6.6 lists the backend review's rules for the app).

## Global Constraints

- The backend is live: `POST /electricity/plans/sync`, JWT only (no App Check), body ≤ 2 MiB,
  at most 20 push entries, JSON nesting ≤ 64, one plan ≤ 256 KiB, name ≤ 60 characters.
- Wire shapes match thedome's `domain/electricity/ElectricityPlanSync.kt` exactly:
  `PlanSyncRequest(cursor: Long = 0, push: List<PlanPush>)`,
  `PlanPush(id, baseVersion: Long? = null, deleted = false, plan: JsonElement? = null)`,
  `PlanPushResult(id, status: APPLIED|CONFLICT|LIMIT|INVALID, version: Long?, current: PlanChange?, reason: String?)`,
  `PlanChange(id, version: Long, deleted: Boolean, plan: JsonElement?)`,
  `PlanSyncResponse(results, changes, cursor: Long, hasMore, livePlans: Int, limit: Int)`.
- 409 and 429 mean "retry later"; 404 means "endpoint not deployed yet, retry later"; 401 after
  the client's own token refresh means the account is gone.
- One rule for leaving an account (§6.5): a plan that reached the server may leave the phone, a
  plan that did not never does. Leaving a guest keeps every plan. Account deletion clears all.
- Plan content never goes to Crashlytics or analytics: ids and counts only.
- User-visible copy comes from `SharedRes` in all 8 locales (`base, de, es, fr, pl, pt, ru, uk`).
- Room schema export: building the shared module writes
  `shared/schemas/pl.cuyer.rusthub.database.RustHubDatabase/38.json`; commit it with Task 1.
- CLAUDE.md forbids builds and tests unless asked: the user's choice of an execution method for
  this plan is that request. Test command for every task:
  `./gradlew :shared:testAndroidHostTest --tests '<pattern>'` (commonTest runs in it too);
  iOS compile check: `./gradlew :shared:compileKotlinIosSimulatorArm64`.
- Style: 4-space indent, lines ≤ 100 characters, commit prefixes `Feat:`/`Fix:`/`Docs:`/…,
  every commit ends with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- The `imported` flag (plan came from a share link) stays local: plans pulled from the server
  arrive with `imported = false`.
- Fresh tokens after a guest upgrade (§6.6) need no work: every upgrade use case already stores
  the tokens the backend returns (`dataSource.insertUser(...)`), and the HTTP client reads the
  stored token per request.
- Constructor changes add new parameters after the existing ones, with defaults where tests
  build the class directly, so existing call sites keep compiling; Koin passes them explicitly.

## Review Focus

1. A pull replaces or deletes the plan open in the editor while the player keeps editing: the
   other phone's version must survive and the player's edits must land in a conflict copy, not
   on top of it (Task 5 test `a save after a pull replaced the open plan goes to a conflict copy`).
2. Logout while offline, then signing back in to the same account: unsynced plans stay, synced
   ones leave and come back through a full pull (Task 8 test
   `signing out of a full account keeps unsynced plans and resets the cursor`).
3. A plan saved by a newer app arrives from the server: it is stored byte-for-byte, listed with
   its name, opens read-only and is never pushed back (Task 5 test
   `a plan from a newer app is stored as it came`).
4. This phone deletes a plan another phone edited meanwhile: the edit comes back instead of
   vanishing (Task 3 test `a delete that lost to an edit elsewhere restores the edit`).
5. A phone over the 100-plan limit: extra plans stay usable locally, show the over-limit line and
   upload once the account has room (Task 6 test `a plan over the limit waits for room`).

---

### Task 1: Schema v38 — sync columns, pending deletes, sync checkpoint

**Files:**
- Modify: `shared/src/commonMain/kotlin/database/RoomEntities.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/database/RustHubDatabase.kt` (version 38, two entities)
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/database/RustHubMigrations.kt`
- Modify: `shared/src/androidMain/kotlin/pl/cuyer/rusthub/data/local/DatabaseDriverFactory.android.kt`
- Modify: `shared/src/iosMain/kotlin/pl/cuyer/rusthub/data/local/DatabaseDriverFactory.ios.kt`
- Create: `shared/schemas/pl.cuyer.rusthub.database.RustHubDatabase/38.json` (generated)
- Test: `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/database/Room37To38SchemaParityTest.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/database/Room37To38MigrationTest.kt`

**Interfaces:**
- Produces:
  - `ElectricityPlanEntity` gains `server_version: Long?`, `sync_state: String` (NOT NULL, values
    of `PlanSyncState.name`), `unacked_hashes: String?` (comma-separated, newest last, ≤ 5).
  - `ElectricityPlanRow` gains `sync_state: String`.
  - `@Entity(tableName = "electricityPlanDeleteEntity") ElectricityPlanDeleteEntity(@PrimaryKey id: String, server_version: Long?, unacked_hashes: String?)`.
  - `@Entity(tableName = "electricityPlanSyncStateEntity") ElectricityPlanSyncStateEntity(@PrimaryKey id: Int = 0, owner_id: String?, cursor: Long, last_pull_at: Long, last_attempt_failed: Boolean, plan_limit: Int)`.
  - `object Room37To38Migration : Migration(37, 38)`.

- [ ] **Step 1: Write the failing tests**

`Room37To38SchemaParityTest.migrationCreatesThePlanSyncTablesExactlyAsRoomExportsThem` copies
`Room36To37SchemaParityTest`: open `:memory:`, run `Room36To37Migration` then
`Room37To38Migration`, and for `electricityPlanEntity`, `electricityPlanDeleteEntity`,
`electricityPlanSyncStateEntity` assert `sqlite_master.sql` equals 38.json's `createSql`
(without `IF NOT EXISTS`, `${TABLE_NAME}` replaced).

`Room37To38MigrationTest` (commonTest, like `Room36To37MigrationTest`):
- `existing plans keep their content and become pending`: insert a v37 row
  (`id="a"`, `payload="{}"`), migrate, assert the row's payload is unchanged,
  `sync_state = 'PENDING'`, `server_version IS NULL`, `unacked_hashes IS NULL`.
- `the sync checkpoint starts empty`: after migrating, `electricityPlanSyncStateEntity` has no rows.

- [ ] **Step 2: Run them to verify they fail**

Run: `./gradlew :shared:testAndroidHostTest --tests '*Room37To38*'`
Expected: FAIL — `Room37To38Migration` unresolved.

- [ ] **Step 3: Add the entities, bump the database to 38, write the migration**

The migration rebuilds the plans table so `sqlite_master` matches Room's text exactly:
`ALTER TABLE electricityPlanEntity RENAME TO electricityPlanEntity_v37`, then Room's 38
`createSql` for `electricityPlanEntity`, then
`INSERT INTO electricityPlanEntity (id, name, updated_at, element_count, imported, payload, server_version, sync_state, unacked_hashes) SELECT id, name, updated_at, element_count, imported, payload, NULL, 'PENDING', NULL FROM electricityPlanEntity_v37`,
then `DROP TABLE electricityPlanEntity_v37`, then the two new tables' `createSql`. Copy the SQL
from the generated 38.json (build once to generate it). Register the migration after
`Room36To37Migration` in both `DatabaseDriverFactory` actuals.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./gradlew :shared:testAndroidHostTest --tests '*Room3*'`
Expected: PASS (both 36→37 and 37→38 suites).

- [ ] **Step 5: Commit**

`Feat: add sync bookkeeping to the electricity plan schema` — entities, database, migration,
both driver factories, 38.json, both tests.

---

### Task 2: Player writes keep the sync bookkeeping

**Files:**
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/electricity/PlanSyncState.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/electricity/ElectricityPlanSummary.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/database/RustHubDaos.kt` (`ElectricityPlanDao`)
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/local/electricity/ElectricityPlanDataSourceImpl.kt`
- Test: `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/data/local/electricity/ElectricityPlanDataSourceImplTest.kt`

**Interfaces:**
- Consumes: Task 1 entities.
- Produces:
  - `enum class PlanSyncState { SYNCED, PENDING, OVER_LIMIT, INVALID }`.
  - `ElectricityPlanSummary.syncState: PlanSyncState`.
  - `ElectricityPlanDataSourceImpl(db: RustHubDatabase, onLocalChange: () -> Unit = {})`;
    `onLocalChange` runs after every successful `insert`, `update`, `rename`, `delete`.
  - `ElectricityPlanDao.update(...)` and the insert path write `sync_state = 'PENDING'`;
    `insert` writes `server_version = NULL`. `update`/`rename` keep `server_version` and
    `unacked_hashes`.

- [ ] **Step 1: Write the failing tests** (seed SYNCED rows through
  `db.electricityPlanDao().insert(...)` directly)

```kotlin
@Test fun `a new plan starts pending`()        // insert -> observePlans().first().single().syncState == PENDING
@Test fun `an autosave marks a synced plan pending`()   // seed SYNCED v3, update -> PENDING, server_version still 3
@Test fun `a rename marks a synced plan pending`()
@Test fun `deleting a plan the server knows leaves a pending delete`()
    // seed SYNCED v3 + unacked "h1" -> delete -> electricityPlanDeleteEntity row (id, 3, "h1")
@Test fun `deleting a plan whose push is unacknowledged leaves a pending delete`()
    // seed PENDING, server_version null, unacked "h1" -> delete -> delete row (id, null, "h1")
@Test fun `deleting a plan that never reached the server leaves nothing`()
    // seed PENDING, server_version null, unacked null -> delete -> no delete row
@Test fun `every player write reports a local change and a failed one does not`()
    // counter lambda: insert, update, rename, delete -> 4; update of a missing id (GONE) -> still 4
```

- [ ] **Step 2: Run them to verify they fail**

Run: `./gradlew :shared:testAndroidHostTest --tests '*ElectricityPlanDataSourceImplTest*'`
Expected: FAIL — `syncState` unresolved.

- [ ] **Step 3: Implement**

`delete(id)` runs in one write transaction: read the row; when `server_version != null` or
`unacked_hashes != null`, upsert `ElectricityPlanDeleteEntity(id, server_version, unacked_hashes)`;
delete the row. Map `sync_state` with `PlanSyncState.valueOf` (unknown text → `PENDING`).

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./gradlew :shared:testAndroidHostTest --tests '*ElectricityPlan*'`
Expected: PASS (data source, use cases, plans view model).

- [ ] **Step 5: Commit**

`Feat: mark electricity plans pending on every player write`

---

### Task 3: Reconciliation rules, canonical hashing, conflict names

**Files:**
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/electricity/sync/PlanReconciliation.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/electricity/sync/PlanJsonTools.kt`
- Modify: `shared/src/commonMain/moko-resources/*/strings.xml` (8 locales)
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/analytics/AnalyticsEvent.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/model/electricity/sync/PlanReconciliationTest.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/model/electricity/sync/PlanJsonToolsTest.kt`

**Interfaces:**
- Produces (`PlanJsonTools.kt`):
  - `fun canonicalPlanJson(text: String): String?` — `Json.parseToJsonElement(text).toString()`
    for a JSON object, null otherwise.
  - `fun planHash(canonical: String): String` — 64-bit FNV-1a over UTF-8 bytes, 16 lowercase hex.
  - `data class PlanHeader(val name: String, val updatedAtMs: Long, val elementCount: Int)` and
    `fun planHeaderOf(json: String): PlanHeader?` — reads `name`, `updatedAtMs` (0 when absent),
    `elements` array size (0 when absent) from the raw object, any schema version.
  - `fun withIdAndName(json: String, id: String, name: String): String?` — the same object with
    `id` and `name` replaced, compact.
  - `fun conflictCopyName(name: String, format: (String) -> String): String` — `format(base)`
    where `base` is `name` cut (never inside a surrogate pair) until the result is
    ≤ `ElectricityPlan.NAME_MAX_LENGTH`.
- Produces (`PlanReconciliation.kt`):
  - `data class LocalPlanSnapshot(val syncState: PlanSyncState, val serverVersion: Long?, val unackedHashes: List<String>, val payloadHash: String)`
  - `data class PendingDeleteSnapshot(val serverVersion: Long?, val unackedHashes: List<String>)`
  - `data class RemotePlanState(val version: Long, val deleted: Boolean, val payloadHash: String?)`
  - `sealed interface Reconciliation { Ignore; TakeRemote; OwnWrite(version: Long, stillPending: Boolean); Conflict; RestoreRemote; RebaseDelete(version: Long); DropDelete }`
    (objects except the two data classes).
  - `fun reconcile(local: LocalPlanSnapshot?, pendingDelete: PendingDeleteSnapshot?, remote: RemotePlanState, fromConflict: Boolean): Reconciliation`
- Strings: `electricity_plan_conflict_name` = `%1$s (conflict)` (localized; PL `%1$s (konflikt)`).
- `AnalyticsEvent.ElectricityPlanConflict` — `name = "electricity_plan_conflict"`, no params.

`reconcile` rules, in order (the version check is skipped when `fromConflict`, because a
`CONFLICT` result is the server's authoritative state):
- `local != null`:
  1. `!fromConflict && local.serverVersion != null && remote.version <= local.serverVersion` → `Ignore` (echo of a push).
  2. `!remote.deleted && remote.payloadHash in local.unackedHashes` → `OwnWrite(remote.version, stillPending = local.payloadHash != remote.payloadHash)`.
  3. `local.syncState == SYNCED` → `TakeRemote` (replace, or delete for a tombstone).
  4. otherwise → `Conflict` (any non-SYNCED state holds local edits).
- `local == null && pendingDelete != null`:
  1. `!fromConflict && pendingDelete.serverVersion != null && remote.version <= pendingDelete.serverVersion` → `Ignore`.
  2. `remote.deleted` → `DropDelete`.
  3. `remote.payloadHash in pendingDelete.unackedHashes` → `RebaseDelete(remote.version)`.
  4. otherwise → `RestoreRemote` (an edit elsewhere beats a delete here; nothing is lost).
- both null: `remote.deleted` → `Ignore`, else `TakeRemote`.

- [ ] **Step 1: Write the failing tests**

`PlanJsonToolsTest`:
```kotlin
@Test fun `canonical form drops whitespace and keeps key order and numbers`() {
    assertEquals("""{"b":1,"a":12.0}""", canonicalPlanJson("{ \"b\": 1,\n \"a\": 12.0 }"))
}
@Test fun `canonical form refuses anything but an object`()  // "[]", "1", "oops" -> null
@Test fun `hash is stable and sixteen hex characters`()      // planHash("{}") == planHash("{}"), length 16, matches [0-9a-f]{16}
@Test fun `hash differs for different plans`()
@Test fun `header reads a plan from a newer schema`()        // {"schemaVersion":99,"name":"X","elements":[{},{}]} -> PlanHeader("X", 0, 2)
@Test fun `id and name are replaced and nothing else`()
@Test fun `a long name keeps the whole conflict suffix`() {
    val name = conflictCopyName("x".repeat(60)) { "$it (conflict)" }
    assertTrue(name.length <= 60); assertTrue(name.endsWith(" (conflict)"))
}
@Test fun `a conflict name never splits an emoji`()           // "🔌".repeat(30) -> no lone surrogate
```

`PlanReconciliationTest` — one test per rule above, named after the case, e.g.:
```kotlin
@Test fun `an echo of this phone's push changes nothing`()            // SYNCED v5, remote v5 -> Ignore
@Test fun `a lost response is recognised as this phone's own write`()  // PENDING null, unacked [h1], remote v4 h1 -> OwnWrite(4, false)
@Test fun `an edit after a lost response stays pending`()             // payloadHash h2 -> OwnWrite(4, true)
@Test fun `a synced plan takes the server's version`()                // -> TakeRemote
@Test fun `a pending plan that changed elsewhere is a conflict`()     // PENDING v3, remote v5 h9 -> Conflict
@Test fun `a tombstone for a pending plan is a conflict`()            // remote deleted -> Conflict
@Test fun `a conflict result skips the version check`()               // PENDING v5, remote v4, fromConflict -> Conflict
@Test fun `a delete that lost to an edit elsewhere restores the edit`() // pending delete v3, remote v5 live -> RestoreRemote
@Test fun `a delete whose own create landed is rebased`()             // pending delete null [h1], remote v2 h1 -> RebaseDelete(2)
@Test fun `a delete already done on the server is dropped`()          // remote deleted -> DropDelete
@Test fun `an unknown tombstone is ignored`()                         // both null, deleted -> Ignore
```

- [ ] **Step 2: Run them to verify they fail**

Run: `./gradlew :shared:testAndroidHostTest --tests '*PlanReconciliationTest*' --tests '*PlanJsonToolsTest*'`
Expected: FAIL — unresolved references.

- [ ] **Step 3: Implement both files, the string in 8 locales and the analytics event**

- [ ] **Step 4: Run the tests to verify they pass** (same command) — Expected: PASS.

- [ ] **Step 5: Commit**

`Feat: add reconciliation rules for electricity plan sync`

---

### Task 4: Sync client

**Files:**
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/electricity/sync/PlanSyncModels.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/repository/electricity/ElectricityPlanSyncRepository.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/network/electricity/model/PlanSyncDtos.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/network/electricity/mapper/PlanSyncMapper.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/network/electricity/ElectricityPlanSyncClientImpl.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/data/network/electricity/ElectricityPlanSyncClientTest.kt`

**Interfaces:**
- Produces (domain):
  - `data class PlanPushEntry(val id: String, val baseVersion: Long?, val deleted: Boolean, val payload: String?)`
  - `enum class PlanPushStatus { APPLIED, CONFLICT, LIMIT, INVALID }`
  - `data class RemotePlan(val id: String, val version: Long, val deleted: Boolean, val payload: String?)` — `payload` is compact JSON text.
  - `data class PlanPushOutcome(val id: String, val status: PlanPushStatus, val version: Long?, val current: RemotePlan?)`
  - `data class PlanSyncPage(val results: List<PlanPushOutcome>, val changes: List<RemotePlan>, val cursor: Long, val hasMore: Boolean, val livePlans: Int, val limit: Int)`
  - `sealed interface PlanSyncOutcome { data class Page(val page: PlanSyncPage); data object RetryLater; data object SignedOut; data object Rejected }`
  - `interface ElectricityPlanSyncRepository { suspend fun sync(cursor: Long, push: List<PlanPushEntry>): PlanSyncOutcome }`
- Produces (data): `ElectricityPlanSyncClientImpl(httpClient: HttpClient) : ElectricityPlanSyncRepository`,
  posting to `electricity/plans/sync`. DTOs mirror the backend (Global Constraints). Request
  `plan` = `Json.parseToJsonElement(payload)`; response payload = `plan.toString()`.
  Status mapping: 2xx → `Page`; 401 → `SignedOut`; 400 and 413 → `Rejected`; everything else
  (404, 408, 409, 429, 5xx) and any non-cancellation exception → `RetryLater` (Napier warning,
  no Crashlytics: offline is normal). Cancellation is rethrown.

- [ ] **Step 1: Write the failing tests** (MockEngine client with the app's JSON content
  negotiation, as the other client tests do)

```kotlin
@Test fun `the request carries the cursor and plans as JSON objects`()
    // capture body: {"cursor":7,"push":[{"id":"a","plan":{"id":"a",...}}, {"id":"b","baseVersion":3,"deleted":true}]}
    // assert push[0].plan is a JsonObject, not a string; push[1] has no plan
@Test fun `a page maps results, conflicts and changes`()
    // response with APPLIED v4, CONFLICT current{v9,plan}, one change -> Page with payload text == compact JSON
@Test fun `a conflict with no server plan has no current`()
@Test fun `busy, throttled, missing and failing servers mean retry later`()   // 409, 429, 404, 503
@Test fun `an unauthorised answer means signed out`()                          // 401
@Test fun `a refused request is rejected`()                                    // 400, 413
@Test fun `a network failure means retry later`()                              // engine throws IOException
```

- [ ] **Step 2: Run them to verify they fail**

Run: `./gradlew :shared:testAndroidHostTest --tests '*ElectricityPlanSyncClientTest*'`
Expected: FAIL — unresolved references.

- [ ] **Step 3: Implement models, DTOs, mapper and client**

- [ ] **Step 4: Run the tests to verify they pass** (same command) — Expected: PASS.

- [ ] **Step 5: Commit**

`Feat: add the electricity plan sync client`

---

### Task 5: Sync store and edit guard

**Files:**
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/electricity/sync/ElectricityPlanEditGuard.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/repository/electricity/local/ElectricityPlanSyncStore.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/local/electricity/ElectricityPlanSyncStoreImpl.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/database/RustHubDaos.kt` (new `ElectricityPlanSyncDao`, registered in `RustHubDatabase`)
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/repository/electricity/local/ElectricityPlanDataSource.kt` and its impl (`saveCopy`)
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/usecase/electricity/SaveElectricityPlanUseCase.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/di/KoinInitializer.kt`
- Test: `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/data/local/electricity/ElectricityPlanSyncStoreImplTest.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/usecase/electricity/ElectricityPlanUseCasesTest.kt`

**Interfaces:**
- Consumes: Task 1 tables, Task 2 `PlanSyncState`, Task 3 rules and tools, Task 4 models.
- Produces:
  - `class ElectricityPlanEditGuard` — `suspend fun <T> withLock(block: suspend () -> T): T`;
    `suspend fun open(planId: String)`; `suspend fun close(planId: String)` (also drops the
    redirect); inside `withLock` only: `fun isOpen(planId): Boolean`,
    `fun copyIdFor(planId): String?`, `fun redirect(planId: String, copyId: String)`.
  - `data class PlanSyncCheckpoint(val ownerId: String?, val cursor: Long, val lastPullAtMs: Long, val lastAttemptFailed: Boolean, val planLimit: Int)` (defaults: null, 0, 0, false, 100).
  - `data class PushedPlan(val entry: PlanPushEntry, val hash: String?)` (null for deletes).
  - `interface ElectricityPlanSyncStore`:
    - `suspend fun checkpoint(): PlanSyncCheckpoint`; `fun observeCheckpoint(): Flow<PlanSyncCheckpoint>`
    - `suspend fun adoptAccount(ownerId: String)`
    - `suspend fun nextPush(maxCount: Int, maxBytes: Int): List<PushedPlan>`
    - `suspend fun applyResults(pushed: List<PushedPlan>, results: List<PlanPushOutcome>)`
    - `suspend fun applyChanges(changes: List<RemotePlan>)`
    - `suspend fun finishPage(cursor: Long, hasMore: Boolean, livePlans: Int, limit: Int, nowMs: Long)`
    - `suspend fun markAttempt(failed: Boolean)`; `suspend fun markInvalid(ids: List<String>)`
    - `suspend fun hasPendingWork(): Boolean`
    - `suspend fun dropSyncedPlans()`; `suspend fun clearAll()`
  - `ElectricityPlanSyncStoreImpl(db: RustHubDatabase, guard: ElectricityPlanEditGuard, newId: () -> String = ::randomElectricityId, conflictName: (String) -> String, onConflict: () -> Unit)`.
  - `ElectricityPlanDataSource.saveCopy(plan: ElectricityPlan, copyId: String, name: String): PlanWriteResult`
    — inserts `plan` under `copyId` with `name`, `PENDING`, when absent; otherwise behaves like `update`.
  - `SaveElectricityPlanUseCase(dataSource, clock = Clock.System, guard: ElectricityPlanEditGuard = ElectricityPlanEditGuard(), conflictName: (String) -> String = { it })`.
  - Koin (`KoinInitializer.kt`): `single { ElectricityPlanEditGuard() }`; the save use case gets
    `guard = get()` and `conflictName = { get<StringProvider>().get(SharedRes.strings.electricity_plan_conflict_name, it) }`.

Store behaviour:
- `adoptAccount(owner)`: when the stored owner differs, in one transaction: every plan gets
  `server_version = NULL`, `unacked_hashes = NULL`, `sync_state = 'PENDING'`; all pending
  deletes go; checkpoint becomes `(owner, cursor 0, lastPull 0)`. Same owner: nothing.
- `nextPush`: pending deletes first, then `PENDING` plans by `updated_at`; stop at `maxCount`
  entries or when the next payload would pass `maxBytes` (always take at least one). A payload
  whose canonical UTF-8 size exceeds 262,144 bytes, or that is not a JSON object, becomes
  `INVALID` and is skipped. Each taken entry appends its hash to `unacked_hashes` unless it is
  already the newest (keep the last 5) before returning; `baseVersion` is `server_version`.
- `applyResults`, per result, inside `guard.withLock` and one transaction:
  - `APPLIED` plan: `server_version = version`; `SYNCED` when the stored payload's hash equals
    the pushed hash, else stay `PENDING`; clear `unacked_hashes`. `APPLIED` delete: drop the
    pending delete.
  - `CONFLICT` with `current == null`: plan → `server_version = NULL`, clear unacked, `PENDING`;
    pending delete → drop.
  - `CONFLICT` with `current`: run `reconcile(..., fromConflict = true)` and execute it (below).
  - `LIMIT` → `OVER_LIMIT`. `INVALID` → `INVALID` plus one `CrashReporter.recordException`
    carrying the plan id and `reason` only.
- `applyChanges`: per change, `reconcile(..., fromConflict = false)` and execute it.
- Executing a decision for plan id X:
  - `TakeRemote`: live → write the payload, `planHeaderOf` columns, `server_version`, `SYNCED`,
    `imported = false` (insert or replace); tombstone → delete the row. If X is open in the
    editor, `guard.redirect(X, newId())` (the copy is written by the editor's next save).
  - `OwnWrite(v, stillPending)`: `server_version = v`, `SYNCED` unless `stillPending`, clear unacked.
  - `Conflict`: write a copy of the local row first — `withIdAndName(payload, newId, conflictName(name))`,
    `PENDING`, no server version — then `TakeRemote` for X; `onConflict()`; if X is open,
    `guard.redirect(X, copyId)`.
  - `RestoreRemote`: drop the pending delete, then `TakeRemote`.
  - `RebaseDelete(v)`: pending delete `server_version = v`, clear its unacked hashes.
  - `DropDelete`: drop the pending delete. `Ignore`: nothing.
- `finishPage`: store the cursor and `plan_limit`; when `!hasMore`, `last_pull_at = nowMs`;
  when `livePlans < limit`, every `OVER_LIMIT` plan → `PENDING`.
- `hasPendingWork`: any pending delete or `PENDING` plan.
- `dropSyncedPlans`: delete `SYNCED` plans, cursor → 0 (owner kept).
- `clearAll`: delete every plan, every pending delete and the checkpoint.
- `SaveElectricityPlanUseCase`: inside `guard.withLock`, `copyIdFor(plan.id)` null → `update`
  as today; non-null → `saveCopy(plan, copyId, conflictName(plan.name))`.

- [ ] **Step 1: Write the failing tests**

`ElectricityPlanSyncStoreImplTest` (Robolectric in-memory database like the data source test):
```kotlin
@Test fun `adopting a new account uploads kept plans into it`()
@Test fun `adopting the same account changes nothing`()
@Test fun `a push batch takes deletes first and respects count and bytes`()
@Test fun `a plan over the size limit is marked invalid and not pushed`()
@Test fun `a pushed plan records its hash until acknowledged`()
@Test fun `an applied push marks the plan synced`()
@Test fun `an applied push of a plan edited since stays pending with the new version`()
@Test fun `a conflict keeps both versions and reports it once`()
    // server version under the id (SYNCED), local edit under a new id named "<name> (conflict)", PENDING
@Test fun `a conflict with no server plan pushes again as new`()
@Test fun `a lost response is not a conflict`()            // CONFLICT current == unacked hash -> SYNCED, no copy
@Test fun `a pulled tombstone deletes a synced plan`()
@Test fun `an echo of this phone's push changes nothing`()
@Test fun `a plan from a newer app is stored as it came`()  // schemaVersion 99 payload byte-equal, name listed, never in nextPush
@Test fun `room on the account returns over-limit plans to pending`()
@Test fun `dropping synced plans keeps the rest and resets the cursor`()
@Test fun `clearing removes every plan, delete and checkpoint`()
@Test fun `a save after a pull replaced the open plan goes to a conflict copy`()
    // guard.open("a"); applyChanges(remote v9 for "a"); SaveElectricityPlanUseCase(plan a edited)
    // -> row "a" holds v9's payload unchanged; a new PENDING row "<name> (conflict)" holds the edit
@Test fun `a save after a pull deleted the open plan goes to a conflict copy`()
```
`ElectricityPlanUseCasesTest`: `a save with no redirect updates the plan as before`.

- [ ] **Step 2: Run them to verify they fail**

Run: `./gradlew :shared:testAndroidHostTest --tests '*ElectricityPlanSyncStoreImplTest*' --tests '*ElectricityPlanUseCasesTest*'`
Expected: FAIL — unresolved references.

- [ ] **Step 3: Implement the guard, the DAO, the store, `saveCopy` and the save use case**

Keep the SQL in `ElectricityPlanSyncDao`; the store only sequences calls inside
`db.useWriterConnection { it.immediateTransaction { … } }` (the pattern `Queries.writeTransaction`
already wraps).

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./gradlew :shared:testAndroidHostTest --tests '*ElectricityPlan*'`
Expected: PASS.

- [ ] **Step 5: Commit**

`Feat: apply electricity plan sync answers to the local store`

---

### Task 6: Sync run

**Files:**
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/sync/background/ElectricityPlanSyncWork.kt`
- Test: `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/data/sync/background/ElectricityPlanSyncWorkTest.kt`

**Interfaces:**
- Consumes: Task 4 `ElectricityPlanSyncRepository`, Task 5 `ElectricityPlanSyncStore`,
  `AuthDataSource.getUserOnce()`.
- Produces: `ElectricityPlanSyncWork(authDataSource: AuthDataSource, repository: ElectricityPlanSyncRepository, store: ElectricityPlanSyncStore, clock: Clock = Clock.System, paceMs: Long = 1_000, maxRequests: Int = 40) : BackgroundWork`;
  `hasPendingWork()` delegates to the store.

`run()`:
1. No user, or `obfuscatedId == null` → `SUCCESS`.
2. `store.adoptAccount(obfuscatedId)`.
3. Loop at most `maxRequests` times, waiting `paceMs` before every request after the first:
   `pushed = store.nextPush(20, 1_048_576)`; `outcome = repository.sync(checkpoint.cursor, pushed.map { it.entry })`.
   - `Page`: `applyResults`, `applyChanges`, `finishPage(...)`. Continue while `page.hasMore`
     or `store.hasPendingWork()`; otherwise `markAttempt(false)` and `SUCCESS`.
   - `RetryLater` → `markAttempt(true)`, `RETRY`.
   - `SignedOut` → `SUCCESS` (session handling signs out; §6.5 keeps unsynced plans).
   - `Rejected`: no plans in the batch → `markAttempt(true)`, `RETRY`; otherwise
     `markInvalid(plan ids)`, one `CrashReporter.recordException` with the count, continue.
4. Request budget spent → `RETRY`.

- [ ] **Step 1: Write the failing tests** (real Room store, fake repository that records calls
  and answers from a script, `runTest` virtual time)

```kotlin
@Test fun `does nothing without a signed-in account`()
@Test fun `uploads plans already on the phone after the update`()
@Test fun `pulls every page until hasMore is false and saves the cursor`()
@Test fun `a busy or throttled server means retry later`()      // RetryLater -> RETRY, plans PENDING, lastAttemptFailed
@Test fun `a signed-out answer ends the run quietly`()
@Test fun `a rejected batch marks its plans invalid and goes on`()
@Test fun `a lost response does not make a conflict copy`()
    // run 1: fake stores push h1, answers RetryLater; the player edits (h2); run 2: CONFLICT
    // current == h1 -> version taken, still PENDING; next request APPLIED -> SYNCED, one plan
@Test fun `a plan over the limit waits for room`()
    // LIMIT -> OVER_LIMIT, run ends SUCCESS; next run's page livePlans 99/100 -> pushed and APPLIED
@Test fun `switching accounts uploads kept plans into the new account`()
@Test fun `requests are paced`()                                 // second request at >= 1000 ms virtual time
@Test fun `a run that never settles stops at its request budget`()
```

- [ ] **Step 2: Run them to verify they fail**

Run: `./gradlew :shared:testAndroidHostTest --tests '*ElectricityPlanSyncWorkTest*'`
Expected: FAIL — `ElectricityPlanSyncWork` unresolved.

- [ ] **Step 3: Implement `ElectricityPlanSyncWork`**

- [ ] **Step 4: Run the tests to verify they pass** (same command) — Expected: PASS.

- [ ] **Step 5: Commit**

`Feat: push and pull electricity plans in a background sync`

---

### Task 7: Scheduling, triggers and editor wiring

**Files:**
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/util/ElectricityPlanSyncScheduler.kt` (expect)
- Create: `shared/src/androidMain/kotlin/pl/cuyer/rusthub/util/ElectricityPlanSyncScheduler.android.kt`
- Create: `shared/src/iosMain/kotlin/pl/cuyer/rusthub/util/ElectricityPlanSyncScheduler.ios.kt`
- Create: `shared/src/androidMain/kotlin/pl/cuyer/rusthub/work/ElectricityPlanSyncWorker.kt`
- Modify: `shared/src/androidMain/kotlin/pl/cuyer/rusthub/work/CustomWorkerFactory.kt` (+ its dependencies provider)
- Modify: `shared/src/iosMain/kotlin/pl/cuyer/rusthub/work/IosBackgroundWorkKind.kt`, `IosBackgroundWorkRunner.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/sync/background/BackgroundWorkEntry.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/usecase/electricity/RequestElectricityPlanSyncUseCase.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/electricity/editor/ElectricityPlanAutosaver.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/electricity/editor/ElectricityEditorViewModel.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/electricity/plans/ElectricityPlansViewModel.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/startup/StartupViewModel.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/di/KoinInitializer.kt`, `KoinInitializer.android.kt`, `KoinInitializer.ios.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/data/sync/background/BackgroundWorkEntryTest.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/presentation/features/electricity/editor/ElectricityPlanAutosaverTest.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/usecase/electricity/RequestElectricityPlanSyncUseCaseTest.kt`
- Test: `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/presentation/features/electricity/plans/ElectricityPlansViewModelTest.kt`
- Test: `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/presentation/features/electricity/editor/ElectricityEditorViewModelTest.kt`

**Interfaces:**
- Consumes: Task 5 guard and store, Task 6 work.
- Produces:
  - `expect class ElectricityPlanSyncScheduler { fun schedule(); fun syncNow(); fun cancel() }` —
    `schedule()` runs the work 15 seconds after the latest call (replace), `syncNow()` right away
    (replace), both requiring a network.
  - Android: unique work `"electricity_plan_sync"`, `ExistingWorkPolicy.REPLACE`,
    `NetworkType.CONNECTED`, `setInitialDelay(15, SECONDS)` for `schedule()`; `ElectricityPlanSyncWorker`
    hosts the work like `FavouriteSyncWorker`.
  - iOS: `IosBackgroundWorkKind.ELECTRICITY_PLAN_SYNC(replacesQueuedRun = true)`;
    `IosBackgroundWorkRunner.enqueue(kind: IosBackgroundWorkKind, delaySeconds: Long = 0)`;
    `BackgroundWorkEntry.enqueueReplacing(now: Long, delaySeconds: Long = 0)` sets
    `oneTimeDueAt = now + delaySeconds`. The iOS provider maps the new kind to `ElectricityPlanSyncWork`.
  - `RequestElectricityPlanSyncUseCase(store, scheduler, clock)` — `suspend operator fun invoke()`:
    `syncNow()` when `store.hasPendingWork()` or `now - lastPullAtMs >= 5 minutes`.
  - `ElectricityPlanAutosaver(save, scope, debounceMs = DEFAULT_DEBOUNCE_MS, guard: ElectricityPlanEditGuard = ElectricityPlanEditGuard(), onReleased: () -> Unit = {})`
    gains `suspend fun open(planId: String)` (`guard.open`) and
    `fun release(planId: String, discard: Boolean = false)`: in its scope, write the pending plan
    (or drop it when `discard`), `guard.close(planId)`, then `onReleased()` unless discarded. The
    editor keeps its constructor: it reaches the guard through the autosaver.
  - Editor: the coroutine in `init` that loads the plan first awaits `autosaver.open(planId)`;
    `onCleared` calls `autosaver.release(planId, discard = deleting)` in place of today's
    `flushAsync`.
  - Plans list: `init` invokes `RequestElectricityPlanSyncUseCase`.
  - Startup: when a user is present (the existing `getUserUseCase().map { it != null }` stream),
    invoke `RequestElectricityPlanSyncUseCase`.
  - Koin: `ElectricityPlanDataSourceImpl(db, onLocalChange = { get<ElectricityPlanSyncScheduler>().schedule() })`;
    single `ElectricityPlanSyncStoreImpl` with `guard = get()`, the same `conflictName` lambda as
    the save use case (Task 5) and
    `onConflict = { get<AppAnalytics>().log(AnalyticsEvent.ElectricityPlanConflict) }`;
    `ElectricityPlanSyncClientImpl` bound to the repository; the work as a factory; the autosaver
    with `guard = get()` and `onReleased = { get<ElectricityPlanSyncScheduler>().syncNow() }`; the
    scheduler in both platform modules.

- [ ] **Step 1: Write the failing tests**

```kotlin
// BackgroundWorkEntryTest
@Test fun `a delayed replace is due after the delay`()   // enqueueReplacing(100, 15).isDue(114) false, isDue(115) true
// ElectricityPlanAutosaverTest
@Test fun `release writes the pending plan, frees it and asks for a sync`()
// RequestElectricityPlanSyncUseCaseTest
@Test fun `pending changes sync right away`()
@Test fun `a recent pull is not repeated`()               // lastPull 4 min ago, nothing pending -> no syncNow
@Test fun `a pull older than five minutes runs again`()
// ElectricityPlansViewModelTest
@Test fun `opening the list asks for a sync`()
// ElectricityEditorViewModelTest
@Test fun `the editor holds its plan open until it is cleared`()   // guard.isOpen(planId) true after init, false after onCleared + release
```

- [ ] **Step 2: Run them to verify they fail**

Run: `./gradlew :shared:testAndroidHostTest --tests '*BackgroundWorkEntryTest*' --tests '*ElectricityPlanAutosaverTest*' --tests '*RequestElectricityPlanSyncUseCaseTest*' --tests '*ElectricityPlansViewModelTest*' --tests '*ElectricityEditorViewModelTest*'`
Expected: FAIL — unresolved references.

- [ ] **Step 3: Implement the scheduler pair, worker, iOS kind and delay, use case, autosaver,
  view model triggers and Koin wiring**

- [ ] **Step 4: Run the tests and the iOS compile**

Run: the Step 2 command, then `./gradlew :shared:compileKotlinIosSimulatorArm64`
Expected: PASS; iOS compile `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

`Feat: schedule electricity plan sync after edits, on open and at start`

---

### Task 8: Accounts

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/usecase/LogoutUserUseCase.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/usecase/DeleteAccountUseCase.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/local/auth/AuthDataSourceImpl.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/di/KoinInitializer.kt`
- Test: `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/data/local/auth/AuthDataSourceImplPlanTest.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/usecase/AccountPlanRulesTest.kt`

**Interfaces:**
- Consumes: Task 5 store, Task 6 work, Task 7 scheduler.
- Produces:
  - `LogoutUserUseCase(repository, dataSource, syncPlansBeforeSignOut: suspend () -> Unit = {})` —
    before `repository.logout()`: `withTimeoutOrNull(10.seconds) { syncPlansBeforeSignOut() }`,
    any non-cancellation failure ignored. Koin: `{ get<ElectricityPlanSyncWork>().run() }`.
  - `DeleteAccountUseCase(repository, dataSource, clearPlans: suspend () -> Unit = {})` — after a
    successful `deleteUser()`, `clearPlans()`. Koin: `{ get<ElectricityPlanSyncStore>().clearAll() }`.
  - `AuthDataSourceImpl` gains `planSyncStore: ElectricityPlanSyncStore` and
    `planSyncScheduler: ElectricityPlanSyncScheduler`; `deleteUser()` reads the user first, then
    (inside its existing `deleteStep` pattern) cancels the plan sync and, when the user was **not**
    anonymous, calls `planSyncStore.dropSyncedPlans()`. A guest keeps every plan; the next
    account's `adoptAccount` re-marks them `PENDING`. `clearLocalUserData()` (guest switch)
    leaves plans alone for the same reason.

- [ ] **Step 1: Write the failing tests**

```kotlin
// AuthDataSourceImplPlanTest (Robolectric, real database; fakes for the rest of the constructor)
@Test fun `signing out of a full account keeps unsynced plans and resets the cursor`()
@Test fun `a guest signing out keeps every plan`()
@Test fun `switching away from a guest leaves plans for the next account`()
// AccountPlanRulesTest
@Test fun `logout syncs plans before signing out`()          // order: sync, then repository.logout
@Test fun `logout goes on when the plan sync fails or hangs`() // throws / never returns -> logout still Success (virtual 10 s)
@Test fun `deleting the account clears every plan`()
@Test fun `a failed account deletion keeps the plans`()
```

- [ ] **Step 2: Run them to verify they fail**

Run: `./gradlew :shared:testAndroidHostTest --tests '*AuthDataSourceImplPlanTest*' --tests '*AccountPlanRulesTest*'`
Expected: FAIL — unresolved parameters.

- [ ] **Step 3: Implement and wire in Koin**

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./gradlew :shared:testAndroidHostTest --tests '*Auth*' --tests '*Logout*' --tests '*DeleteAccount*' --tests '*AccountPlanRulesTest*'`
Expected: PASS.

- [ ] **Step 5: Commit**

`Feat: keep unsynced electricity plans across sign-out`

---

### Task 9: Plans list status, docs

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/electricity/plans/ElectricityPlansState.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/electricity/plans/ElectricityPlansViewModel.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/usecase/electricity/ObserveElectricityPlanSyncUseCase.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/electricity/ElectricityPlansScreen.kt`
- Modify: `shared/src/commonMain/moko-resources/*/strings.xml` (8 locales)
- Modify: `shared/src/androidMain/.../KoinInitializer.android.kt`, `shared/src/iosMain/.../KoinInitializer.ios.kt` (VM constructor)
- Modify: `docs/electricity-planner.md` (storage and sync sections),
  `docs/superpowers/specs/2026-12-13-electricity-planner-design.md` (non-goal note points to the sync design)
- Test: `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/presentation/features/electricity/plans/ElectricityPlansViewModelTest.kt`

**Interfaces:**
- Consumes: Task 2 `ElectricityPlanSummary.syncState`, Task 5 `observeCheckpoint()`,
  `ConnectivityObserver.isConnected`.
- Produces:
  - `enum class PlanCloudBadge { NONE, NOT_SYNCED, OVER_LIMIT }`; `PlanRowUi.cloud: PlanCloudBadge`;
    `ElectricityPlansState.planLimit: Int` (from the checkpoint, default 100).
  - Badge rule: `OVER_LIMIT` state → `OVER_LIMIT`; `INVALID` → `NOT_SYNCED`; `PENDING` →
    `NOT_SYNCED` when offline or `lastAttemptFailed`, else `NONE`; `SYNCED` → `NONE`.
  - `ObserveElectricityPlanSyncUseCase(store, connectivity)` emits `(checkpoint, isConnected)`.
  - Strings: `electricity_plan_not_synced` ("Not synced yet", icon description) and
    `electricity_plan_over_limit` ("Only on this phone: %1$d plans are in the cloud").
  - Row: trailing `Icons.Filled.CloudOff` with the not-synced description for `NOT_SYNCED`;
    for `OVER_LIMIT`, trailing `Icons.Filled.PhoneAndroid` and the over-limit line appended to
    the supporting text.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `a pending plan shows no badge while the phone is online and sync works`()
@Test fun `a pending plan shows not synced when the phone is offline`()
@Test fun `a pending plan shows not synced after a failed attempt`()
@Test fun `an invalid plan shows not synced`()
@Test fun `a plan over the limit shows the limit`()       // badge OVER_LIMIT, state.planLimit == 100
```

- [ ] **Step 2: Run them to verify they fail**

Run: `./gradlew :shared:testAndroidHostTest --tests '*ElectricityPlansViewModelTest*'`
Expected: FAIL — `cloud` unresolved.

- [ ] **Step 3: Implement the use case, state, view model mapping, row UI, strings and docs**

- [ ] **Step 4: Run the whole shared suite and the iOS compile**

Run: `./gradlew :shared:testAndroidHostTest` then `./gradlew :shared:compileKotlinIosSimulatorArm64`
Expected: all tests pass; iOS compile `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

`Feat: show electricity plan sync status on the plans list`

---

## After the last task

- [ ] Build the production debug APK (`./gradlew :androidApp:assembleProductionDebug`) and, on a
  device signed in to an account, check: a new plan reaches the server (row loses no badge after
  ~15 s online), reinstall restores it, airplane mode shows the cloud-off badge. Expected: each
  observation as described; note anything the device run could not cover.
