# Console ↔ PC parity: list, details, monuments, shimmer: design

Status: awaiting owner approval · 2026-12-07

## Why

After console servers shipped (Android 1.8.48, iOS 1.0.14), the owner reviewed them and
reported:

- The console list still differs from the PC list "in its states and more".
- There is no refresh.
- It feels bare-bones.
- The monuments list looks the same on every server, is long, and should be a collapsible
  list built from the Settings screen's grouped rows.
- App-wide, the shimmer should come from a popular open-source library, not our own code.

The cause is that the console screens were built next to the PC screens instead of from the
same pieces. Most of PC's list machinery is already public in `ui/designsystem`; the console
screen simply does not use it.

**Owner rulings in this conversation:**
- The console list must work offline like PC, with servers cached on the phone.
- Never generate maps for console seeds.
- Fresh wipe is the default sort under "All", with no separate tab.

## Goals

- **G1:** the console list caches like PC. It is offline-first and refreshes in the
  background.
- **G2:** the console list behaves like PC:
  - the same loading, empty and error states, with no skeleton flash when switching tabs or
    filters;
  - pull-to-refresh;
  - the offline banner;
  - a top bar that slides away on scroll;
  - a scroll-to-top button;
  - recent searches;
  - a result count in the filter sheet.
- **G3:** a console row is the PC row card (`ServerListItem`).
- **G4:** console details behave like PC details: they show cached data first, refresh on
  pull-to-refresh, and show the offline banner.
- **G5:** monuments on console details become a collapsed-by-default grouped list in the
  Settings style, sorted A–Z.
- **G6:** every placeholder in the app animates through `compose-shimmer`.

## Non-goals

- **No offline follow queue for console.** PC queues follows in `FavouriteSyncWork`. A
  console follow made offline keeps today's behaviour: it is rolled back with a snackbar.
- **No data the source lacks:** player counts, online status, IPs or map images.
- **No backend changes.** `/console/servers` already returns `totalItems`, and the client
  just drops it today.
- **No other screens' empty or error states.** Items, monuments and raids also copy the
  kaomoji block; that cleanup is separate.
- **No promoted or sponsored servers.** That is a separate idea.
- **No changes to the Wiping soon tab or the forecast logic.**

## Anti-goals (failure even if it works)

- **The PC list changes behaviour or loses a performance hook.** It is the start
  destination and must keep all of these:
  - `TestTags.SERVER_LIST` / `SERVER_LIST_ITEM`, which the baseline-profile generator and
    macrobenchmark resolve;
  - `ReportFirstDrawWhen` (TTFD);
  - the ghost rows and the grace period;
  - the force-wipe card;
  - copy-IP on long press.
- **Cached console rows survive sign-out or account deletion.** `isFavorite` belongs to one
  user.
- **"No servers" shows when the request failed on an empty cache.** PC's
  `ServerQuerySyncCoordinatorImpl.refresh` explains why that is wrong.
- **An append failure is reported as end-of-list.** This is the same rule as PC's `append`.

## Constraints

- **Shared UI.** UI is Compose Multiplatform in `shared/commonMain`; iOS renders it through
  `ComposeRootView`. One change covers both platforms.
- **Database migration.**
  - Room KMP is at version 35; this design needs 36.
  - Write a manual `Room35To36Migration` in `RustHubMigrations.kt` and export
    `36.json`.
  - Add a migration test modelled on `commonTest/.../database/Room34To35MigrationTest.kt`.
  - Never stage the untracked `shared/schemas/.../34.json`.
- **Strings.** Reuse PC strings where the wording fits console:
  - `browse_all_servers`
  - `no_servers_available_offline`
  - `offline_cached_servers_info`
  - `error_fetching_servers`

  New strings ship in all 8 locales: en, de, es, fr, pl, pt (European), ru, uk.
- **Performance patterns.** Keep PC's: `derivedStateOf` state slices, memoized row
  lambdas, `contentType`, and `widthIn(max = SinglePaneListMaxWidth)`. The console's own
  `ConsoleListMaxWidth` goes.

## Approaches

**UI.** The owner handed over the how; the pick below is mine.

- **A. One shared list scaffold** (top bar, chrome, refresh, states, FAB, rows) used by
  both screens.
  - Pro: strongest guard against future drift.
  - Con: it restructures PC's start screen with all its PC-only parts. Highest regression
    risk.
- **B. Same building blocks.** Console composes the public pieces PC already uses, plus
  PC's private pieces promoted to the design system.
  - Pro: lowest risk.
  - Con: the orchestration stays duplicated, so drift can recur.
- **C. One screen for both platforms.** Rejected: the ids differ (`Long` vs `hashId`), as do
  the models, filters and follow coordinators.
- **Chosen: B, plus one extraction where the drift happened.** The block that turns
  pull-to-refresh plus `ListContentState` into the Loading/Empty/Error/Content crossfade
  moves out of `ServerScreenContent` into one shared composable, and both screens call it.
  The PC call passes its `SERVER_LIST` tag, so the benchmarks still resolve.

**Cache.**

- **X. Mirror PC's architecture** in console tables: a JSON-payload entity, a query-cache
  entity, a result entity, a RemoteMediator and a sync coordinator.
  - Pro: a proven pattern.
  - Pro: PC's tables stay untouched.
- **Y. Generalize PC's cache over both platforms**, with one set of tables and a platform
  column.
  - Pro: one implementation.
  - Con: it migrates PC's tested tables.
  - Con: PC's id is a `Long` while console's is a string `hashId`.
  - Con: favourites handling is PC-specific.
- **Z. Cache only the last page per query** in a key-value store. Not "like PC": offline
  paging stops at one page. Rejected by the owner's choice.
- **Chosen: X.** Reuse the parts that are already generic: `KeyedSingleFlightRunner`,
  `DataSyncState` and the metadata freshness check (`isFresh(5.minutes, now)`).

## Design

### 1. Console cache (data layer)

- **Room tables, added in migration 35 → 36:**
  - `consoleServerEntity`:
    - `hash_id TEXT PRIMARY KEY`
    - `favourite INTEGER DEFAULT 0`
    - `cached_at INTEGER`
    - `name TEXT`
    - `payload TEXT`

    `payload` is the JSON of the whole console server, including monuments, tags and wipe
    instants. This is the blob approach PC's `serverEntity.list_payload` already uses:
    filtering is server-side, so only what SQL touches gets a column (see
    `docs/refactor-server-storage.md`).
  - `consoleQueryCacheEntity`: same columns as `serverQueryCacheEntity`.
  - `consoleResultEntity(cache_key, generation, position, hash_id)`: the same indices as
    `serverResultEntity`.
  - `consoleSearchQueryEntity`: the same shape as `monumentSearchQueryEntity`, for recent
    searches.
- **Cache key.** `ConsoleQuery.toCacheKey()` gives a stable, explicit field order (tab,
  region, platform, official, teamLimit, pve, name). The tab carries the sort: Wiping soon
  is `order=NEXT_WIPE` on the wire, so there is no separate order field. It must never be built from a
  data-class `toString()`.
- **Sync.** A `ConsoleQueryCacheDataSource` and a `ConsoleQuerySyncCoordinator` with the
  same semantics as PC's:
  - single flight per key;
  - a fresh cache (under 5 min) skips the initial refresh;
  - a refresh writes a new generation, then deletes the stale rows;
  - an append dedups by `hashId`;
  - a recoverable failure with cached rows keeps the cache;
  - a failure on an empty cache throws, so Paging shows the error state;
  - an append failure throws and never ends pagination.
- **Paging.**
  - `ConsoleRemoteMediator` is the same as `ServerRemoteMediator`.
  - `GetPagedConsoleServersUseCase` builds a Pager with the mediator, a Room `PagingSource`
    and `enablePlaceholders = true`, as PC does. Placeholder rows render as shimmer rows.
- **Result count.** The backend already sends `total_items` (thedome's
  `ConsoleServersResponse`). `PagedConsoleServersDto` gains it (nullable, defaulting to
  null), and `PagedConsoleServers` keeps it. It is stored in the cache metadata and
  observed per key for the filter sheet's count.
- **Details.**
  - `GetConsoleServerDetailsUseCase` emits the cached row first, if one exists, then the
    network result, which it upserts into `consoleServerEntity` only.
  - Today's 404 handling ("no longer listed") stays.
  - A network failure with a cached row keeps the cached content.
- **One payload serves list and details.** Both endpoints return the same
  `ConsoleServerDto` (thedome maps both through `ConsoleServer.toDto`), so there is no
  details-only column.
- **Follows.**
  - A committed follow or unfollow updates the `favourite` column for that `hashId`.
  - That column is the truth: it overlays the decoded payload's `isFavorite` on every
    read, so the payload JSON is never edited in SQL.
  - It also removes the server from, or invalidates, the cached result lists for the
    Favourites tab. This is the equivalent of PC's `removeServerFromCachesWithFilter`, so
    the existing `listRefresh` reload in the Favourites tab really refetches instead of
    being skipped as fresh.
  - A follow does not bypass the 5-minute freshness skip for any other list.
- **Retention.** The same as PC:
  - no eviction (PC's `ClearServerCacheUseCase` has no caller);
  - each refresh deletes its key's stale generation;
  - everything is cleared on sign-out.
- **Tabs offline.**
  - The last `GET /console/tabs` answer is persisted, wherever the app keeps similar small
    flags, and used until a fresh one arrives. An offline cold start keeps the tab row as
    it was.
  - Reading cached rows applies the backend's live rule: a `nextWipeAt` older than now
    − 2h counts as absent. Offline rows never show a next wipe in the past.
- **Teardown.** Sign-out and account deletion clear all four console tables in the same
  step that clears PC's (`AuthDataSourceImpl`, `delete_servers`).

### 2. Console list (UI)

- **Top bar.** It shows, in order:
  - `RustSearchBarTopAppBar` with recent searches (delete one, or clear all, as on PC);
  - the platform switch;
  - the tabs row;
  - `OfflineCachedBanner`, driven by `ConnectivityObserver` as PC's is.

  The bar rides on the list (`Modifier.listChrome` with `listChromeSpacer`). The screen
  adds `ListScreenScrollToTopFab` and a one-time row entrance (`listEntranceNow`).
- **States.** The shared state block (see Approaches) uses `resolveListContentState`,
  `rememberDisplayedListContentState`, keyed by tab, filters and search, and
  `rememberPagerSwapGhostRows`:
  - **Loading:** 6 shimmer rows.
  - **Error:** kaomoji plus Refresh.
  - **Empty:**
    - In Favourites while online: the existing `console_no_favourites` copy, plus "Browse
      all servers", which switches to All. PC's `no_followed_servers` promises an alert
      *before* a wipe, which console cannot give.
    - Offline: the offline copy.
    - Otherwise: "no servers available" plus Refresh.

  The kaomoji message (`ServerStateMessage`) moves to the design system for both screens.
- **Refresh.**
  - Pull-to-refresh forces a sync of the current key. A failure sends a snackbar through
    `toUserMessage`, as PC's `refreshServers` does.
  - A pager refresh error while rows are on screen also sends a snackbar (PC's `OnError`).
- **Rows.** Console rows render through `ServerListItem`:
  - the region in the overline slot, where PC shows the online status;
  - no flag;
  - the same labels and details;
  - the follow heart.

  `ServerListItem` gains an optional overline text. Its PC call sites must render exactly
  as today.
- **Footer.** The source-note footer stays below the append footer.
- **Filter sheet.**
  - It keeps the console dimensions, which still apply on tap, inside PC's sheet frame:
    the header, a divider, and PC's `FilterApplyBar`, promoted to the design system, with
    the animated result count, Reset and Apply/close.
  - This is exactly PC's model: taps apply at once, the count is the applied key's total
    from the cache metadata, and the button only closes the sheet (PC wires
    `onApply = onDismiss`). There is no draft state.

### 3. Console details

- **Data.**
  - Cached data shows first, then refreshes.
  - Pull-to-refresh re-fetches and keeps the content on screen. A failure sends a
    snackbar.
  - PC's offline banner shows while offline.
  - Offline with nothing cached (for example, a notification deep link) shows PC's
    unavailable state with the banner, and Refresh retries.
- **Monuments.** A grouped list in the `SettingsGroup` style:
  - **Header:** a "Monuments" title with a count pill and `AppExpandCollapseChevron`.
  - **Collapsed by default.** The state is `rememberSaveable` per `hashId`, and
    `AppExpandableContent` animates the change.
  - **Rows:** the Settings row, promoted from `SettingsScreen`'s private `SettingsButton`
    into the design system. It keeps its look, the leading icon becomes optional, and
    `SettingsScreen` switches to the promoted one.
  - **Each row:**
    - the localized monument name (the existing `monumentNames`);
    - `×N` when the count is above 1;
    - an arrow;
    - a tap opens monument details, as today.
  - **Sorting:** rows sort A–Z by display name. Stored lists arrive in the source's order;
    only 110 of 4,285 are alphabetical.
  - **Map card:** its monument-count cell goes, because the header now carries the count.
- **Why the list looks identical everywhere.** It is real data, not a bug. On full-size
  (4500) maps, 29 monuments appear on at least 90% of servers, and only the water wells
  vary. Across 4,445 servers there are 1,299 distinct lists (prod Mongo, 2026-12-07).

### 4. Shimmer (app-wide)

- **Dependency.** Add `com.valentinilk.shimmer:compose-shimmer:1.5.0` to the version
  catalog and to `shared` commonMain.
  - It publishes android, iosArm64, iosSimulatorArm64 and iosX64.
  - It requires compose foundation 1.11 and Kotlin 2.3.20, below ours (CMP 1.13, Kotlin
    2.5), so it is compatible.
- **What changes in `ShimmerEffect.kt`.**
  - `@Composable fun Modifier.shimmer(): Modifier` keeps its signature, so the 72 call
    sites stay untouched.
  - The body becomes, in order:
    1. clip;
    2. the base fill (`surfaceContainerHighest`);
    3. the library shimmer.

    The library only modulates what is drawn beneath it; our node paints the fill itself.
    Without the fill, placeholder boxes with no background turn invisible.
  - One app-wide `Shimmer` with window bounds is provided by a CompositionLocal at the
    theme root, so placeholders sweep in unison as they do today.
  - The Reduce Motion static branch stays, and so does `clearAndSetSemantics {}`.
  - Inside sheets and dialogs, the library's behaviour is accepted as it comes.
  - `ShimmerNode` and `ShimmerElement` are deleted.
- **Checks.**
  - The same footprint on Android and iOS: a loading list, an image slot and the details
    skeleton.
  - No rise in recomposition count on a loading list, which is the reason `ShimmerNode`
    exists. A rise is a finding to report, not to patch around.
  - The license attribution stays correct on the About → open-source licenses screen on
    both platforms (Apache 2.0).

## Left to the builder

- DAO query text, mapper placement, and which designsystem files take the promoted
  components.
- Which reused PC strings read right for console. New copy goes in all 8 locales.
- Test names and fixtures. PC's coordinator, mediator and migration tests are the
  templates.

## Verification

- **Unit tests** (`./gradlew` shared host tests):
  - the cache key;
  - the coordinator: fresh skip, forced refresh, recoverable failure with cache, empty-cache
    failure throws, append failure, dedup;
  - the mediator;
  - follow invalidation;
  - the teardown clearing console tables;
  - the 35 → 36 migration;
  - the monument sort;
  - `ConsoleServerViewModel` refresh, `OnError` and Browse all.
- **On an Android emulator and an iOS simulator:**
  - an offline cold start shows the cached console list with the banner;
  - pull-to-refresh works on the list and details;
  - switching tabs and filters shows no skeleton flash;
  - an empty Favourites tab shows its call to action;
  - details work offline;
  - monuments collapse and expand;
  - the shimmer looks the same;
  - the PC list looks and behaves unchanged.
