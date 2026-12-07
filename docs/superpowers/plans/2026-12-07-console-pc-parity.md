# Console ↔ PC Parity Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the console server list and details look and behave like PC's, offline cache included. Turn console monuments into a collapsible grouped list. Move every shimmer onto `compose-shimmer`.

**Architecture:**
- **Cache:** console servers get their own Room cache, mirroring PC's query cache: JSON-payload rows, a per-query result index, a RemoteMediator and a single-flight sync coordinator. It lives in DB version 36.
- **UI:** PC's private list pieces (state message, state switch, filter apply bar, offline banner, Settings row) move into `ui/designsystem`. PC keeps rendering exactly as before, and the console screens are rebuilt from those pieces.
- **Shimmer:** `Modifier.shimmer()` keeps its signature and delegates to the library.

**Tech Stack:**
- Kotlin 2.5 and Compose Multiplatform 1.13 (one UI for Android and iOS through `ComposeRootView`).
- Room 3 (`androidx.room3`, KSP, schemas in `shared/schemas`), Paging 3 and Koin.
- moko-resources: strings live in `shared/src/commonMain/moko-resources/<locale>/strings.xml`.
- MockK, plus `kotlin.test`, for tests.

**Spec:** `docs/superpowers/specs/2026-12-07-console-pc-parity-design.md`

## Global Constraints

- **Repo:** all paths are relative to `/Users/kchecinski/AndroidStudioProjects/RustHub`. Commits go on `main`, the owner's standing rule. Push only when told to.
- **Never stage:** `.DS_Store`, `*.xcuserstate`, `iosApp/iosApp/InfoPlist.xcstrings`, `local.properties`, or the untracked `shared/schemas/pl.cuyer.rusthub.database.RustHubDatabase/34.json`.
- **Test command:**
  - Whole suite: `./gradlew :shared:testAndroidHostTest`. It runs `commonTest` and `androidHostTest`.
  - One class: append `--tests '<fully.qualified.Class>'`.
- **Build checks:**
  - Android: `./gradlew :androidApp:assembleProductionDebug`.
  - iOS: `./gradlew :shared:compileKotlinIosSimulatorArm64`.
  - Never use the `development` flavour. Its backend is dead and shares prod Mongo.
- **PC list:** it must render and behave exactly as today. Keep all of these intact:
  - `TestTags.SERVER_LIST` and `TestTags.SERVER_LIST_ITEM`;
  - `ReportFirstDrawWhen`;
  - ghost rows and the grace period;
  - the force-wipe card;
  - copy-IP on long press.
- **Strings:**
  - Reuse these, which exist in all 8 locales: `console_no_favourites`, `browse_all_servers`, `no_servers_available_offline`, `offline_cached_servers_info`, `error_fetching_servers`, `error_oops`, `refresh`, `monuments`.
  - Any new key goes into all 8 locales: base, de, es, fr, pl, pt (European Portuguese), ru, uk.
- **Cache freshness:** 5 minutes, the same value as PC (`isFresh(5.minutes, now)`). Page size is 25.
- **Live forecast rule:** a `nextWipeAt` counts only while it is later than now − 2 hours. This matches thedome's `ConsoleWipeForecast.LIVE_GRACE`.
- **No UI test harness:** this repo has no Compose UI tests. Decision logic is pulled into pure functions with tests. Layout is verified by building and by looking at it on the Android emulator and the iOS simulator.

## Review Focus

1. **Upgrading from v35 with data in place.** The migration must create exactly what Room 3 validates against `36.json`, or every upgraded install crashes on launch. This is pinned in Task 2 by `Room35To36SchemaParityTest`.
2. **Sign-out, then sign-in as someone else.** No console hearts or cached rows may survive. This is pinned in Task 6 by `clearLocalUserData clears console cache and console search history`.
3. **An offline cold start days after the last sync.** Cached rows must not show a next wipe in the past. This is pinned in Task 3 by `forecast older than the live grace reads as absent`.
4. **Following or unfollowing while the Favourites cache is under 5 minutes old.** The row must appear or vanish on the next load, not after the cache expires. This is pinned in Task 3 by `follow change makes favourites caches stale` and in Task 6 by `committed follow updates the cache`.
5. **An empty list when offline in Favourites.** The offline copy must win over "you follow nothing". This is pinned in Task 9 by `offline empty favourites shows the offline copy`.

---

### Task 1: Shimmer from `compose-shimmer`

**Files:**
- Modify: `gradle/libs.versions.toml`, `shared/build.gradle.kts` (commonMain dependencies)
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/designsystem/ShimmerEffect.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/theme/Theme.kt` (`RustHubTheme` provides the shared shimmer)

**Interfaces:**
- Produces: `@Composable fun Modifier.shimmer(): Modifier`. The signature is unchanged and all 72 call sites stay as they are.
- Produces: `val LocalAppShimmer: ProvidableCompositionLocal<Shimmer>`, provided in `RustHubTheme` as `rememberShimmer(ShimmerBounds.Window)`.

Ruling for the executor: this is a dependency swap behind an unchanged API, and there is no UI harness. The proof is the build plus the visual check in Step 4, not a red/green unit test.

- [ ] **Step 1:** Add `compose-shimmer = "1.5.0"` and `compose-shimmer = { module = "com.valentinilk.shimmer:compose-shimmer", version.ref = "compose-shimmer" }` to the catalog. Add `implementation(libs.compose.shimmer)` to `shared` commonMain.
- [ ] **Step 2: Rewrite the body of `Modifier.shimmer()`.**
  - Keep the `prefersReducedMotion()` static branch exactly as it is.
  - Otherwise apply, in order: `clip(MaterialTheme.shapes.extraSmall)`, then `background(surfaceContainerHighest.copy(alpha = 0.7f))`, then the library's `shimmer(LocalAppShimmer.current)`, then `clearAndSetSemantics {}`.
  - `LocalAppShimmer` is built with `rememberShimmer(ShimmerBounds.Window, theme)`. The theme is the library default with `shaderColors = [White(alpha 0.71), White, White(alpha 0.71)]`, so the effective alpha sweeps 0.5–0.7, today's band, over 1000 ms.
  - The fill must come before the library modifier. The library only modulates what is drawn under it, and many placeholder boxes have no background of their own.
  - Delete `ShimmerElement` and `ShimmerNode`.
- [ ] **Step 3: Build.** Run `./gradlew :androidApp:assembleProductionDebug :shared:compileKotlinIosSimulatorArm64`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 4: Check on the Android emulator and the iOS simulator.**
  - The server list skeleton, an item image loading slot and the server details skeleton keep the same size, shape and tone.
  - All placeholders sweep together.
  - With Reduce Motion on (Android: Remove animations; iOS: Reduce Motion), the fill is flat.
  - Open About → open-source licenses on both platforms and confirm compose-shimmer is listed. If the iOS screen is hand-maintained, add it there.
- [ ] **Step 5: Commit.** `git commit -m "Refactor: shimmer via compose-shimmer"`, staging only the four files above (plus a licenses file if Step 4 touched one).

### Task 2: Room 36: console tables and migration

**Files:**
- Modify: `shared/src/commonMain/kotlin/database/RoomEntities.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/database/RustHubDaos.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/database/RustHubDatabase.kt` (entities, `version = 36`, DAO accessors)
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/database/RustHubMigrations.kt` (`Room35To36Migration`)
- Modify: `shared/src/androidMain/kotlin/pl/cuyer/rusthub/data/local/DatabaseDriverFactory.android.kt` and `shared/src/iosMain/kotlin/pl/cuyer/rusthub/data/local/DatabaseDriverFactory.ios.kt` (register the migration after `Room34To35Migration`)
- Create (generated by the build): `shared/schemas/pl.cuyer.rusthub.database.RustHubDatabase/36.json`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/database/Room35To36MigrationTest.kt`, `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/database/Room35To36SchemaParityTest.kt`

**Interfaces:**
- Produces the entities. Column names copy PC's snake_case style.
  - `ConsoleServerEntity(@PrimaryKey hash_id: String, favourite: Long = 0 (default "0"), cached_at: Long, name: String, payload: String)` → table `consoleServerEntity`.
  - `ConsoleQueryCacheEntity`: the same fields and defaults as `ServerQueryCacheEntity` → table `consoleQueryCacheEntity`.
  - `ConsoleResultEntity(cache_key: String, generation: Long, position: Long, hash_id: String)`:
    - table `consoleResultEntity`;
    - primary key (`cache_key`, `generation`, `position`);
    - indices `consoleResultEntity_cache_generation_index` (`cache_key`, `generation`) and `consoleResultEntity_hash_id_index` (`hash_id`).
  - `ConsoleSearchQueryEntity(@PrimaryKey(autoGenerate) id: Long = 0, query: String, timestamp: String)` → table `consoleSearchQueryEntity`, with a unique index on `query`.
- Produces the DAOs.
  - `ConsoleServerDao`:
    - `pagingSource(cacheKey): PagingSource<Int, ConsoleServerEntity>`, with the same join and order as PC's `ServerDao` paging query, keyed by `hash_id`;
    - `get(hashId)`;
    - `observe(hashId): Flow<ConsoleServerEntity?>`;
    - `upsert(entity)`;
    - `setFavourite(hashId, favourite: Long)`;
    - `delete(hashId)`;
    - `clear()`.
  - `ConsoleQueryCacheDao`:
    - mirrors `ServerQueryCacheDao`, with `hash_id: String` in place of `server_id: Long`;
    - plus `removeFromCaches(hashId, cacheKeyPattern)`;
    - plus `markCachesStale(cacheKeyPattern)`, which sets `last_success_at = NULL`.
  - `ConsoleSearchQueryDao`: mirrors `MonumentSearchQueryDao` (`observe`, `upsert`, `clear`, `deleteByQuery`).
- Produces `object Room35To36Migration : Migration(35, 36)`.

- [ ] **Step 1: Write the failing tests.**
  - `Room35To36MigrationTest` follows `Room34To35MigrationTest`'s raw-connection pattern. Before migrating, it creates `serverEntity` and inserts one row.
  - `migration adds the four console tables and keeps the PC cache`: after `Room35To36Migration.migrate(connection)`, `sqlite_master` lists `consoleServerEntity`, `consoleQueryCacheEntity`, `consoleResultEntity` and `consoleSearchQueryEntity`, and the `serverEntity` row is still there.
  - `Room35To36SchemaParityTest` runs on the host JVM, with the working directory set to the `shared` module.
    - It reads `schemas/pl.cuyer.rusthub.database.RustHubDatabase/36.json`.
    - It runs the migration on an in-memory connection.
    - For each of the four new tables, it asserts that `sqlite_master.sql` equals the JSON `createSql`, with `${TABLE_NAME}` substituted and `IF NOT EXISTS` stripped.
    - It asserts the same for every index's `createSql`.
- [ ] **Step 2: Run the tests.** Command: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.database.Room35To36*'`. Expected: FAIL. They do not compile, because neither the migration nor `36.json` exists yet.
- [ ] **Step 3: Add the code.**
  - Add the entities and DAOs, register them in `RustHubDatabase`, and bump to `version = 36`.
  - Build once (`./gradlew :shared:compileKotlinAndroid`) so KSP writes `36.json`.
  - Write `Room35To36Migration`, copying each `createSql` and index SQL verbatim from `36.json`.
  - Register the migration in both driver factories.
- [ ] **Step 4: Run the tests again.** Use the same command as Step 2. Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "Feat: console cache tables (Room 36)"`. Stage the files above and `36.json`, and never `34.json`.

### Task 3: Console cache data source, payload and cache key

**Files:**
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/ConsoleQueryCacheKey.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/local/payload/ConsoleServerPayload.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/repository/console/ConsoleServerCacheDataSource.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/local/cache/ConsoleServerCacheDataSourceImpl.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/di/KoinInitializer.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/model/ConsoleQueryCacheKeyTest.kt`, `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/data/local/cache/ConsoleServerCacheDataSourceImplTest.kt`

**Interfaces:**
- Consumes: the Task 2 entities and DAOs.
- Produces `fun ConsoleQuery.toCacheKey(): String`. The format is exactly `console|tab=<TAB>|region=<R>|platform=<P>|official=<B>|teamLimit=<N>|pve=<B>|search=<s>`.
  - An unset value is written as an empty string.
  - `search` is trimmed and lowercased.
- Produces `@Serializable data class ConsoleServerPayload` with every `ConsoleServer` field except `isFavorite`.
  - It provides `fun ConsoleServer.toPayload()` and `fun ConsoleServerPayload.toDomain(isFavorite: Boolean, now: Instant): ConsoleServer`.
  - `toDomain` sets `nextWipeAt` to null when it is not later than `now − 2.hours`.
- Produces `interface ConsoleServerCacheDataSource`:
  - `getMetadata(cacheKey): ServerQueryCacheMetadata?`, reusing PC's type and its `isFresh`;
  - `getActiveResultCount(cacheKey): Long`;
  - `observeResultCount(cacheKey): Flow<Int?>`;
  - `markFailed(cacheKey)`;
  - `replaceResults(cacheKey, servers: List<ConsoleServer>, totalPages: Int, totalItems: Int?, syncedAt: Instant)`;
  - `appendResults(cacheKey, page: Int, servers: List<ConsoleServer>, totalPages: Int, totalItems: Int?, syncedAt: Instant)`;
  - a null `totalItems` is stored as null, and the count then reads as unknown;
  - `pagingSource(cacheKey): PagingSource<Int, ConsoleServerEntity>`;
  - `getServer(hashId): ConsoleServer?`;
  - `upsertServer(server: ConsoleServer)`, which touches no result rows;
  - `deleteServer(hashId)`;
  - `onFollowChanged(hashId: String, following: Boolean)`;
  - `clearAll()`, which clears all three cache tables;
  - `fun ConsoleServerEntity.toDomain(now: Instant): ConsoleServer`, which decodes the payload and overlays `favourite != 0` as `isFavorite`.
- Write semantics mirror `ServerQueryCacheDataSourceImpl`. Replace writes a new generation, then deletes the stale rows. Append dedups by `hashId` against the active generation.
- Follow semantics are those of `onFollowChanged`:
  - set the `favourite` column;
  - when unfollowing, remove `hashId` from the results of every cache key containing `tab=FAVOURITES`;
  - then mark those caches stale, so the next load refetches instead of being skipped as fresh.

- [ ] **Step 1: Write the failing tests.**
  - `ConsoleQueryCacheKeyTest`:
    - `default query key` equals `"console|tab=ALL|region=|platform=|official=|teamLimit=|pve=|search="`.
    - `each field changes the key`: each of the 7 fields, set on its own, yields a distinct key.
    - `search is trimmed and lowercased`: `"  Rusty "` gives the same key as `"rusty"`.
  - `ConsoleServerCacheDataSourceImplTest` uses `Room.inMemoryDatabaseBuilder<RustHubDatabase>()` with `BundledSQLiteDriver`.
    - `replace writes a new generation and drops the old rows`
    - `append skips servers already in the active generation`
    - `favourite column overlays the payload on read`
    - `follow change makes favourites caches stale`: the metadata of a `tab=FAVOURITES` key reads not fresh, and an ALL key stays fresh.
    - `unfollow removes the row from favourites caches only`
    - `forecast older than the live grace reads as absent`: `nextWipeAt = now − 3h` reads null, and `now − 1h` is kept.
    - `observeResultCount emits total items for the key`
    - `clearAll empties every console table`
- [ ] **Step 2: Run the tests.** Command: `./gradlew :shared:testAndroidHostTest --tests '*ConsoleQueryCacheKeyTest' --tests '*ConsoleServerCacheDataSourceImplTest'`. Expected: FAIL, because nothing compiles yet.
- [ ] **Step 3: Implement.** Write the payload, the key and the data source, then bind `ConsoleServerCacheDataSourceImpl` to `ConsoleServerCacheDataSource` in Koin. If Room's generated constructor is not reachable from host tests, rule it and ledger the ruling. Fall back to the raw-connection pattern from Task 2 for the SQL-level cases, and keep the overlay and forecast cases as pure mapping tests.
- [ ] **Step 4: Run the tests again.** Use the same command as Step 2. Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "Feat: console server cache data source"`

### Task 4: Sync coordinator, mediator, paging and `total_items`

**Files:**
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/repository/console/ConsoleQuerySyncCoordinator.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/sync/console/ConsoleQuerySyncCoordinatorImpl.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/repository/console/ConsoleRemoteMediator.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/usecase/GetPagedConsoleServersUseCase.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/network/console/model/ConsoleServerDto.kt`, `.../mapper/ConsoleServerMapper.kt`, `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/ConsoleServer.kt`
- Delete: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/network/console/ConsoleServerPagingSource.kt` and its test `ConsoleServerPagingSourceTest.kt`
- Modify: `KoinInitializer.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/data/sync/console/ConsoleQuerySyncCoordinatorImplTest.kt`, `shared/src/commonTest/kotlin/pl/cuyer/rusthub/data/sync/console/ConsoleRemoteMediatorTest.kt`, plus a case in `ConsoleServerMapperTest.kt`

**Interfaces:**
- Consumes: `ConsoleServerCacheDataSource` and `toCacheKey()` from Task 3, and `ConsoleServerRepository.getConsoleServers`.
- Produces:
  - `PagedConsoleServersDto.totalItems: Int? = null`, read with `@SerialName("total_items")`;
  - `PagedConsoleServers.totalItems: Int?`.
- Produces `interface ConsoleQuerySyncCoordinator`:
  - `observeResultCount(cacheKey): Flow<Int?>`;
  - `suspend fun refresh(query: ConsoleQuery, force: Boolean): ServerQuerySyncResult`;
  - `suspend fun append(query: ConsoleQuery): ServerQuerySyncResult`.

  `ServerQuerySyncResult` is PC's type, reused. Every behaviour copies `ServerQuerySyncCoordinatorImpl`, comments included:
  - `KeyedSingleFlightRunner` per key;
  - a fresh cache with rows skips the network unless `force` is set;
  - a recoverable failure (`ConnectivityException`, `TooManyRequestsException` or `ServiceUnavailableException`) with cached rows and no `force` returns the cached `endReached`;
  - any other failure, including every failure on an empty cache, throws;
  - an append failure always throws.
- Produces `class ConsoleRemoteMediator(query: ConsoleQuery, cache: ConsoleServerCacheDataSource, coordinator: ConsoleQuerySyncCoordinator) : RemoteMediator<Int, ConsoleServerEntity>`, the same as `ServerRemoteMediator`.
- Produces `GetPagedConsoleServersUseCase(cache: ConsoleServerCacheDataSource, coordinator: ConsoleQuerySyncCoordinator)`:
  - `invoke(query): Flow<PagingData<ConsoleServer>>`;
  - Pager config: `pageSize = 25`, `initialLoadSize = 25`, `prefetchDistance = 50`, `maxSize = 200`, `enablePlaceholders = true`;
  - rows map through `toDomain(now)`.

- [ ] **Step 1: Write the failing tests.** Fake the cache data source and the repository.
  - Coordinator:
    - `fresh cache with rows skips the network`
    - `forced refresh fetches page 0 and replaces results`
    - `recoverable failure with cached rows keeps the cache`
    - `failure on empty cache throws`
    - `append fetches the next page and appends`
    - `append failure throws and never ends pagination`
    - `concurrent refreshes of one key make one request`
  - Mediator, modelled on `ItemsRemoteMediatorTest`:
    - `initialize skips refresh when cache is fresh with rows`
    - `initialize launches refresh otherwise`
    - `refresh error becomes MediatorResult.Error`
    - `prepend ends at once`
  - Mapper: `total_items is read from the page`.
- [ ] **Step 2: Run the tests.** Command: `./gradlew :shared:testAndroidHostTest --tests '*ConsoleQuerySyncCoordinatorImplTest' --tests '*ConsoleRemoteMediatorTest' --tests '*ConsoleServerMapperTest'`. Expected: FAIL.
- [ ] **Step 3: Implement.** Write the coordinator, the mediator and the use case, add the DTO field and update Koin. Delete the paging source and its test.
- [ ] **Step 4: Run the tests again.** Use the same command as Step 2. Expected: PASS. Then run the whole suite. Expected: PASS. `ConsoleServerViewModelTest` mocks the use case, so it is unaffected.
- [ ] **Step 5: Commit.** `git commit -m "Feat: offline-first console list paging"`

### Task 5: Console search history

**Files:**
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/repository/search/ConsoleSearchQueryDataSource.kt`, `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/local/search/ConsoleSearchQueryDataSourceImpl.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/usecase/{Save,Get,Delete}ConsoleSearchQuer{y,ies}UseCase.kt`, mirroring the three `*MonumentSearchQuer*UseCase` files
- Modify: `KoinInitializer.kt`
- Test: `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/data/local/search/ConsoleSearchQueryDataSourceImplTest.kt`

**Interfaces:**
- Produces `ConsoleSearchQueryDataSource`, with the same four methods as `MonumentSearchQueryDataSource`: `getQueries(): Flow<List<SearchQuery>>`, `upsertQuery`, `clearQueries` and `deleteByQuery`. It is backed by `ConsoleSearchQueryDao` from Task 2.
- Produces three use cases with the monument use cases' signatures.

- [ ] **Step 1: Write the failing tests.** Use in-memory Room, as in Task 3.
  - `upsert keeps one row per query with the newest timestamp`
  - `deleteByQuery removes only that query`
  - `clearQueries empties history`
- [ ] **Step 2: Run the tests.** Command: `./gradlew :shared:testAndroidHostTest --tests '*ConsoleSearchQueryDataSourceImplTest'`. Expected: FAIL.
- [ ] **Step 3: Implement** the data source, the use cases and the Koin bindings.
- [ ] **Step 4: Run the tests again.** Use the same command as Step 2. Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "Feat: console search history"`

### Task 6: Details cache-first, follow sync, sign-out teardown, tabs offline

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/usecase/GetConsoleServerDetailsUseCase.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/usecase/GetConsoleTabsUseCase.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/console/ConsoleFollowCoordinator.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/local/auth/AuthDataSourceImpl.kt`
- Modify: `UserPreferencesProto.kt`, `domain/repository/user/UserPreferencesRepository.kt`, `data/local/user/UserPreferencesRepositoryImpl.kt` and the `UserPreferences` model (a `consoleWipingSoon: Boolean = false` field)
- Modify: `KoinInitializer.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/usecase/GetConsoleServerDetailsUseCaseTest.kt`, `.../GetConsoleTabsUseCaseTest.kt`, `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/data/local/auth/AuthDataSourceImplConsoleTeardownTest.kt`, plus cases in `androidHostTest/.../console/ConsoleFollowCoordinatorTest.kt`

**Interfaces:**
- Consumes: `ConsoleServerCacheDataSource` from Task 3.
- Produces `GetConsoleServerDetailsUseCase(repository, cache, clock: () -> Instant)`, with `invoke(hashId): Flow<Result<ConsoleServer>>`.
  - It emits `Success(cached)` first, if a row exists.
  - It then emits either `Success(fresh)`, after `upsertServer`, or the network `Error`.
  - On `NotFoundException` it also calls `deleteServer(hashId)`.
- Produces `GetConsoleTabsUseCase(repository, userPreferencesRepository)`, with `invoke(): Flow<ConsoleTabs>`. The return type changes from `Flow<Result<ConsoleTabs>>`.
  - It emits the stored `consoleWipingSoon` first.
  - It then emits the network answer on success and stores it.
  - A network failure emits nothing further.
- Produces `UserPreferencesRepository.setConsoleWipingSoon(available: Boolean)`.
- `ConsoleFollowCoordinator` takes `ConsoleServerCacheDataSource`. Whenever a follow is committed (`changed = true`, including the 404-on-unfollow case it already treats as committed), it calls `onFollowChanged(hashId, following)`.
- `AuthDataSourceImpl` takes `ConsoleServerCacheDataSource` and `ConsoleSearchQueryDataSource`, the latter from Task 5. In `clearUserScopedData` it adds `deleteStep("delete_console_servers") { clearAll() }` and `deleteStep("clear_console_search_queries") { clearQueries() }`.

- [ ] **Step 1: Write the failing tests.**
  - Details use case:
    - `cached row is emitted before the network answer`
    - `fresh answer is stored and emitted`
    - `not found deletes the cached row and emits the error`
    - `network failure after a cached row emits the error last`
  - Tabs use case:
    - `stored answer comes first`
    - `fresh answer is stored`
    - `failure keeps the stored answer only`
  - Follow coordinator:
    - `committed follow updates the cache`
    - `failed follow leaves the cache`
    - `already-gone unfollow updates the cache as unfollowed`
  - Teardown, with `RustHubDatabase` as a relaxed mock and the rest mocked: `clearLocalUserData clears console cache and console search history`.
- [ ] **Step 2: Run the tests.** Command: `./gradlew :shared:testAndroidHostTest --tests '*GetConsoleServerDetailsUseCaseTest' --tests '*GetConsoleTabsUseCaseTest' --tests '*ConsoleFollowCoordinatorTest' --tests '*AuthDataSourceImplConsoleTeardownTest'`. Expected: FAIL.
- [ ] **Step 3: Implement.** Make the changes above and update Koin. In `ConsoleServerViewModel`, collect the tabs flow instead of calling `.first()`. Task 8 owns the rest of that view model.
- [ ] **Step 4: Run the tests again.** Use the same command as Step 2. Expected: PASS. Then run the whole suite. Expected: PASS.
- [ ] **Step 5: Commit.** `git commit -m "Feat: console details cache, follow sync and sign-out teardown"`

### Task 7: Promote PC's list pieces to the design system (no PC change)

**Files:**
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/designsystem/ListStateMessage.kt`. This is `ServerStateMessage`, moved and made public.
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/designsystem/ServerListStates.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/designsystem/AppGroupedRow.kt`. This is `SettingsButton`, moved, renamed and made public, with two changes:
  - `icon: ImageVector? = null`;
  - `trailingIcon: @Composable () -> Unit`, defaulting to today's `ArrowRight` icon.
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/designsystem/DetailsOfflineBanner.kt`. This is `ServerDetailsOfflineBanner`, moved and made public.
- Modify: `ui/designsystem/FilterBottomSheet.kt` (`FilterApplyBar` becomes public), `ui/designsystem/ServerListItem.kt` (optional `overline`), `ui/feature/server/ServerScreen.kt`, `ui/feature/server/ServerDetailsScreen.kt`, `ui/feature/settings/SettingsScreen.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/ui/designsystem/ServerListItemOverlineTest.kt`

**Interfaces:**
- Produces `@Composable fun ListStateMessage(icon: String, message: String, actionLabel: String, onAction: () -> Unit, modifier: Modifier = Modifier)`.
- Produces `ServerListStates`:

  ```kotlin
  @Composable fun ServerListStates(
      contentState: ListContentState,
      isRefreshing: Boolean,
      onRefresh: () -> Unit,
      pullToRefreshState: PullToRefreshState,
      chromeHeight: Dp,
      listTestTag: String,
      empty: @Composable () -> Unit,
      modifier: Modifier = Modifier,
      content: @Composable () -> Unit,
  )
  ```

  It is the body of PC's `ServerScreenContent` minus the filter sheet:
  - `AppPullToRefreshBox` with `indicatorPadding = top chromeHeight`;
  - the `AnimatedContent` crossfade;
  - Loading: 6 `ServerListItemShimmer` rows after `listChromeSpacer`;
  - Error: `(×_×)`, `error_oops` and `refresh` → `onRefresh`;
  - Empty: the `empty()` slot centred in the viewport, as `ServerEmptyContent` does today;
  - Content: `content()`.

  Every LazyColumn it creates is tagged `listTestTag`.
- Produces `fun serverListItemOverline(statusText: String, overline: String?): String`, with `overline ?: statusText`. `ServerListItem` gains `overline: String? = null`.
  - It uses this function for both the overline text and the merged description.
  - When `overline` is set, the overline is drawn in `onSurfaceVariant` instead of the online/offline colour, and the leading flag tile is left out.
  - With no `overline`, PC renders exactly as today, including the flag tile for a null flag.
- `FilterApplyBar(resultCount: Int?, onReset: () -> Unit, onApply: () -> Unit)` becomes public. Its signature is unchanged.

Ruling for the executor: this is a move-only refactor with no behaviour change. The pure overline choice gets a red/green test. The rest is proven by the build plus before/after screenshots of PC.

- [ ] **Step 1: Take "before" screenshots on the Android emulator.** Capture:
  - the PC list (content);
  - PC Favourites, empty;
  - PC with an empty search result;
  - PC server details;
  - Settings.
- [ ] **Step 2: Write the failing test.** `ServerListItemOverlineTest`:
  - `status shows when no overline is given`: `serverListItemOverline("Online", null) == "Online"`.
  - `overline replaces status`: `serverListItemOverline("Online", "Europe") == "Europe"`.
- [ ] **Step 3: Run the test.** Command: `./gradlew :shared:testAndroidHostTest --tests '*ServerListItemOverlineTest'`. Expected: FAIL.
- [ ] **Step 4: Move, rename and promote the pieces.**
  - PC's `ServerScreenContent` calls `ServerListStates` with `TestTags.SERVER_LIST`. It keeps its own empty-slot logic and the `remember { }` capture of the follow and connected flags.
  - `SettingsScreen` calls `AppGroupedRow`.
  - `ServerDetailsScreen` calls `DetailsOfflineBanner`.
- [ ] **Step 5: Run the test again and build.**
  - Run the Step 3 command. Expected: PASS.
  - Run `./gradlew :androidApp:assembleProductionDebug :shared:compileKotlinIosSimulatorArm64`. Expected: BUILD SUCCESSFUL.
  - Take "after" screenshots and compare them with "before". Expected: identical.
- [ ] **Step 6: Commit.** `git commit -m "Refactor: share PC list pieces through the design system"`

### Task 8: Console list ViewModel parity

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/console/ConsoleServerViewModel.kt`, `ConsoleServerState.kt`, `ConsoleServerAction.kt`, `KoinInitializer.kt`
- Test: `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/presentation/features/console/ConsoleServerViewModelTest.kt`

**Interfaces:**
- Consumes:
  - `ConsoleQuerySyncCoordinator` (Task 4);
  - `GetConsoleTabsUseCase` returning `Flow<ConsoleTabs>` (Task 6);
  - the console search use cases (Task 5);
  - `ConnectivityObserver.isConnected: Flow<Boolean>`.
- Produces the state fields:
  - `isConnected: Boolean = true`
  - `isRefreshing: Boolean = false`
  - `searchQueries: ImmutableList<SearchQueryUi> = persistentListOf()`
  - `resultCount: Int? = null`
  - `scrollToIndex: Int? = null`
- Produces the actions:
  - `OnRefresh`
  - `OnError(val exception: Throwable)`
  - `DeleteSearchQueries`
  - `DeleteSearchQueryByQuery(val query: String)`
  - `OnScrollConsumed`

  "Browse all servers" reuses `OnTabChange(ConsoleListTab.ALL)`.
- Behaviour, copied from PC's `ServerViewModel`:
  - **Refresh:** `OnRefresh` is ignored while a refresh is running. Otherwise it calls `coordinator.refresh(query, force = true)`. A failure sends a snackbar with `toUserMessage(stringProvider) ?: error_fetching_servers`.
  - **Errors:** `OnError` sends a snackbar with `toUserMessage ?: error_unknown`.
  - **Search:** a non-blank search saves to history.
  - **Result count:** `resultCount` follows `coordinator.observeResultCount(query.toCacheKey())`.
  - **Scroll:** any change to the query sets `scrollToIndex = 0`.

- [ ] **Step 1: Write the failing tests** in `ConsoleServerViewModelTest`:
  - `refresh forces a sync of the current query and clears isRefreshing`
  - `refresh failure sends a snackbar`
  - `refresh while refreshing is ignored`
  - `OnError sends a snackbar`
  - `isConnected follows connectivity`
  - `search saves to history`
  - `history deletes one query and all`
  - `result count follows the current key`
  - `wiping soon follows the tabs flow`
  - `query change scrolls to top`
- [ ] **Step 2: Run the tests.** Command: `./gradlew :shared:testAndroidHostTest --tests '*ConsoleServerViewModelTest'`. Expected: FAIL. The new cases fail, and the existing ones still pass once the code compiles.
- [ ] **Step 3: Implement** the changes above and update the Koin factory.
- [ ] **Step 4: Run the tests again.** Use the same command as Step 2. Expected: PASS, with all old and new cases green.
- [ ] **Step 5: Commit.** `git commit -m "Feat: console list refresh, offline and search history state"`

### Task 9: Console list screen and filter sheet

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/console/ConsoleServerScreen.kt`, `ConsoleFilterSheet.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/console/ConsoleListEmptyState.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/testing/TestTags.kt` (`CONSOLE_SERVER_LIST`)
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/ui/feature/console/ConsoleListEmptyStateTest.kt`

**Interfaces:**
- Consumes: the Task 7 pieces and the Task 8 state and actions.
- Produces `enum class ConsoleListEmpty { NO_FOLLOWS, OFFLINE, NO_RESULTS }` and `fun consoleListEmpty(tab: ConsoleListTab, isConnected: Boolean): ConsoleListEmpty`:
  - `!isConnected` → OFFLINE;
  - FAVOURITES → NO_FOLLOWS;
  - otherwise → NO_RESULTS.
- The screen's layout mirrors `ServerScreen`:
  - the top bar (search with history, platform switch, tabs row, `OfflineCachedBanner`) rides `Modifier.listChrome`;
  - `ListScreenScrollToTopFab` and a one-time `listEntranceNow` entrance;
  - `ServerListStates` with `TestTags.CONSOLE_SERVER_LIST`;
  - `rememberDisplayedListContentState(contentState, generation = query)` and `rememberPagerSwapGhostRows`;
  - a `LaunchedEffect` that sends `OnError` on a refresh error and consumes `scrollToIndex`.
- **Empty states** use `ListStateMessage`:
  - NO_FOLLOWS: `(♥‿♥)`, `console_no_favourites`, `browse_all_servers` → `OnTabChange(ALL)`;
  - OFFLINE: `( •_•)?`, `no_servers_available_offline`, `refresh` → `OnRefresh`;
  - NO_RESULTS: `( •_•)?`, `no_servers_available`, `refresh` → `OnRefresh`.

  The empty kind is captured with `remember` when the Empty state appears, for the same reason as on PC.
- **Rows** use `ServerListItem` with:
  - `overline = region label` (rows with no region pass the platform label), `flag = null` and `isOnline = true` (ignored once an overline is set);
  - labels from `server.chips()`;
  - details: slots, team limit, last wipe, next wipe;
  - the follow heart (`onToggleFollow`).

  A `null` paged item renders `ServerListItemShimmer`. The source-note footer stays below the append footer. `ConsoleListMaxWidth` gives way to `SinglePaneListMaxWidth`.
- **Filter sheet:** keep its five sections. Add the PC header divider, and replace the Reset text button with `FilterApplyBar(resultCount, onReset = reset query, onApply = onDismiss)`.

- [ ] **Step 1: Write the failing test.** `ConsoleListEmptyStateTest`:
  - `offline empty favourites shows the offline copy`
  - `online empty favourites shows no follows`
  - `online empty all shows no results`
- [ ] **Step 2: Run the test.** Command: `./gradlew :shared:testAndroidHostTest --tests '*ConsoleListEmptyStateTest'`. Expected: FAIL.
- [ ] **Step 3: Implement** the empty-state function, the screen and the sheet.
- [ ] **Step 4: Run the test again, then build and check on the emulator.**
  - Run the Step 2 command. Expected: PASS.
  - Build both targets. Expected: BUILD SUCCESSFUL.
  - On the Android emulator, check each of these against the PC list:
    - pull-to-refresh;
    - switching tabs and filters shows no skeleton flash;
    - the empty Favourites tab offers Browse all;
    - airplane mode on a cold start shows cached rows with the banner;
    - the bar slides away on scroll and the FAB appears;
    - the filter sheet shows the count.
- [ ] **Step 5: Commit.** `git commit -m "Feat: console list matches the PC list"`

### Task 10: Console details: refresh, offline and collapsible monuments

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/console/ConsoleServerDetailsViewModel.kt`, `ConsoleServerDetailsState.kt`, `ConsoleServerDetailsAction.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/console/ConsoleServerDetailsScreen.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/console/ConsoleMonumentRows.kt`
- Test: `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/presentation/features/console/ConsoleServerDetailsViewModelTest.kt`, `shared/src/commonTest/kotlin/pl/cuyer/rusthub/presentation/features/console/ConsoleMonumentRowsTest.kt`

**Interfaces:**
- Consumes:
  - `GetConsoleServerDetailsUseCase` (Task 6), which emits the cached row, then the network answer;
  - `ConnectivityObserver`;
  - `AppGroupedRow`, `DetailsOfflineBanner` and `ListStateMessage` (Task 7).
- Produces the state fields `isConnected: Boolean = true` and `isRefreshing: Boolean = false`, and the action `OnRefresh`. `OnRetry` stays.
- Produces `data class ConsoleMonumentRowUi(val slug: String, val name: String, val count: Int)` and `fun consoleMonumentRows(monuments: List<ConsoleMonument>, names: Map<String, String>): List<ConsoleMonumentRowUi>`.
  - `name` is `names[slug] ?: slugToName(slug)`.
  - Rows sort by `name` with `String.CASE_INSENSITIVE_ORDER`.
- **View model rules:**
  - An `Error` that arrives while a server is already shown keeps the content.
  - If that error is a `NotFoundException`, the content is replaced by the unavailable state.
  - A failed `OnRefresh` with content on screen sends a snackbar through `toUserMessage ?: error_oops`.
  - Nothing cached plus an error gives `hasError`, as today. The screen adds `DetailsOfflineBanner` while offline.
- **Screen layout:**
  - `AppPullToRefreshBox` around the content.
  - `DetailsOfflineBanner(!isConnected)` above it.
  - The Map card drops its monument-count cell.
  - Monuments render as one tonal container built from `SettingsGroupDefaults` (container shape and colour, `rowShapes(position)`). It does not use `SettingsGroup` itself, whose heading would repeat the header row.
    - The header row is an `AppGroupedRow` showing `monuments`, a `label` with the count, and `trailingIcon = AppExpandCollapseChevron`.
    - It is collapsed by default, through `rememberSaveable(hashId)`.
    - Collapsed, the header is `SettingsRowPosition.ONLY`. Expanded, it is FIRST, and the monument rows follow inside the same container with positions from `settingsRowPosition`, so the last one is LAST.
    - The monument rows sit inside one `AppExpandableContent`. Each is an `AppGroupedRow` with `label = "×N"` only when `count > 1`.
    - A tap on a monument row sends `OnMonumentClick(slug)`.
  - The error and unavailable states use `ListStateMessage`.

- [ ] **Step 1: Write the failing tests.**
  - `ConsoleMonumentRowsTest`:
    - `rows sort by display name ignoring case`
    - `missing translation falls back to the slug name`
    - `counts are kept`
  - `ConsoleServerDetailsViewModelTest`:
    - `cached row shows before the network answers`
    - `network failure after cached row keeps content without error`
    - `not found after cached row shows unavailable`
    - `refresh failure with content sends a snackbar`
    - `refresh sets and clears isRefreshing`
    - `isConnected follows connectivity`
- [ ] **Step 2: Run the tests.** Command: `./gradlew :shared:testAndroidHostTest --tests '*ConsoleMonumentRowsTest' --tests '*ConsoleServerDetailsViewModelTest'`. Expected: FAIL.
- [ ] **Step 3: Implement** the view model, the row function and the screen.
- [ ] **Step 4: Run the tests again, then build and check.**
  - Run the Step 2 command. Expected: PASS.
  - Build both targets. Expected: BUILD SUCCESSFUL.
  - On the emulator:
    - details open from cache in airplane mode, with the banner;
    - pull-to-refresh works;
    - monuments start collapsed, expand A–Z, and a tap opens the monument.
- [ ] **Step 5: Commit.** `git commit -m "Feat: console details refresh, offline and collapsible monuments"`

### Task 11: Whole-app verification

**Files:** none, unless a check fails. A failure is fixed in the task that owns the code, test first.

- [ ] **Step 1: Run the whole suite.** Command: `./gradlew :shared:testAndroidHostTest`. Expected: PASS, with 0 failures.
- [ ] **Step 2: Test an upgrade on the Android emulator.**
  - Install the current Play build (369, DB v35) and open the console and PC lists so both caches fill.
  - Install the new debug build over it.
  - Expected: no crash on launch, the PC list is still cached, and the console list fills.
- [ ] **Step 3: Check on the iOS simulator.**
  - A console list offline cold start shows cached rows with the banner.
  - Pull-to-refresh works on the list and on details.
  - Monuments collapse and expand.
  - The shimmer looks the same.
  - The PC list is unchanged.
- [ ] **Step 4: Ledger the result.** Write it in the executor's ledger. Do not push, and do not cut a release. Shipping is the owner's call (`fastlane android beta`, then `promote`; `ios beta_local`, then `submit_review`).
