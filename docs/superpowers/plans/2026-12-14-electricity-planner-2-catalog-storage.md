# Electricity Planner, Plan 2 of 4: Catalog and Storage

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The planner's data layer. It has five parts:
- a thedome endpoint listing every item that has ports;
- an offline cache of that list;
- saved plans in Room 37;
- a plan JSON codec that refuses newer schemas;
- Remote Config overrides for `ElectricityRules`.

All of it sits behind use cases that Plan 3's screens call.

**Architecture:**
- **Backend:** `GET /items/io`, in thedome's `ItemsService` and `ItemsEndpoint`.
  - One localized response holds every item whose `io` is a non-empty object.
  - The response is cached per language for an hour and read through a partial index.
  - It is rate-limited like the other public item reads.
- **Catalog in the app:**
  - `ElectricityCatalogClientImpl` downloads the list.
  - A mapper turns each item into Plan 1's `ElectricityComponent`. An item the app cannot
    represent drops out.
  - `ElectricityCatalogDataSourceImpl` caches one row per short name, and a refresh replaces
    the cache in one transaction.
- **Plans:**
  - `electricityPlanEntity` holds one row per plan: the plan's JSON plus the list columns.
  - `ElectricityPlanCodec` decodes a row to `Decoded`, `NewerSchema` or `Invalid`.
  - Use cases create, save, rename, duplicate and delete plans.
  - A save is an SQL `UPDATE`, so a late autosave never brings back a deleted plan.
- **Rules:**
  - `parseRuleOverrides` reads Remote Config `ELECTRICITY_RULES`.
  - `ElectricityRules.withOverrides` drops values that would stall the engine.

**Tech Stack:**
- **thedome:**
  - Ktor 3 server with Resources;
  - the MongoDB Kotlin coroutine driver;
  - kotlinx.serialization;
  - tests with mockk and `ktor-server-test-host`.
- **App:**
  - Kotlin 2.5 Multiplatform `:shared`;
  - Ktor client 3.6;
  - Room KMP 3.0.3 (`androidx.room3`);
  - kotlinx.serialization and Koin 4.2;
  - tests with kotlin.test, Robolectric, mockk and Ktor's `MockEngine`.

**Spec:** `docs/superpowers/specs/2026-12-13-electricity-planner-design.md`. This plan covers:
- §1: the backend endpoint, the Room cache, the refresh and `ELECTRICITY_RULES`;
- §2: storage.
  - This means Room 37, and versioned JSON with list columns.
  - It also covers "update the app" for a newer schema. That arrives here as a result type;
    Plan 3 shows the copy.
- the codec half of §6: "the same JSON is the share payload".

Not in this plan:
- Plan 3: autosave debounce, undo, the empty state, the palette (which hides the
  industrial items doc §2 marks hidden) and every screen.
- Plan 4: upload, import and the website.

**Builds on Plan 1 (`8994a4d7`):**
- The plan types: `ElectricityPlan`, `ElectricityPlanJson`, `ElectricityComponent`, `IoPort`,
  `IoKind` and `PortDirection`.
- `ElectricityRules`, and `Simulation.create(plan, catalog, rules)`.

An element whose item is missing from the catalog already becomes the engine's
`UNKNOWN_ELEMENT` problem, so this plan only has to keep the catalog honest.

## Global Constraints

- **Repos:**
  - The app's paths are relative to `/Users/kchecinski/AndroidStudioProjects/RustHub`.
  - In file lists, `.../` stands for `shared/src/commonMain/kotlin/pl/cuyer/rusthub/`.
  - The backend is `~/Development/thedome`, its own git repository: branch `main`, with
    remotes `origin` (GitHub) and `heroku`.
- **Commits:**
  - App commits go on `main`, the owner's rule.
    - Stage them by path.
    - Use the prefixes `Feat:`, `Fix:`, `Docs:`, `Refactor:` and `Chore:`.
    - End each message with the session's attribution line.
  - thedome commits go on its `main`, also staged by path.
    - Write plain-sentence messages, as in its log ("Add …").
    - End each with the same attribution line.
- **Never stage:**
  - `.DS_Store`, `*.xcuserstate` and `iosApp/iosApp/InfoPlist.xcstrings`;
  - `local.properties` in either repository;
  - the untracked `shared/schemas/pl.cuyer.rusthub.database.RustHubDatabase/34.json`;
  - thedome's `service-account.json` and its untracked `docs/superpowers/` files.
- **Ask before pushing or deploying.**
  - Nothing is pushed to either repository and nothing is deployed to Heroku without the
    owner's yes.
  - The spec's deploy order is backend, then website, then app.
  - The final checks end by asking.
- **Other sessions edit these trees at the same time.**
  - Each edit asserts the text it replaces.
  - Read `git diff` for your paths before each commit, and leave other changes alone.
- **Room version:**
  - Read `version =` in `RustHubDatabase.kt` before Task 3. If it is no longer 36, use the
    next free number everywhere: entity, migration name, schema file and tests. Ledger a
    ruling.
  - Migrations are hand-written and must match the exported schema exactly; the parity test
    checks this.
- **Style:**
  - 4-space indent and lines of at most 100 characters. The awk check counts bytes, so
    multibyte characters inflate it.
  - Public types get KDoc that says why.
- **Layering:**
  - DTOs stay in `data/network/electricity/`.
  - The domain gains only plan and catalog types.
  - One class per use case, with `operator fun invoke`.
- **No user-visible copy in this plan.** Plan 3 adds strings for the empty state, "update the
  app" and errors.
- **Polish asks the API for English,** as `GetPagedItemsUseCase` does, because the API has no
  Polish catalog.
- **Test commands:**
  - App: `./gradlew :shared:testAndroidHostTest --tests '<pattern>'`.
    - This runs both commonTest and androidHostTest.
    - Results land in `shared/build/test-results/testAndroidHostTest/`.
  - iOS compile: `./gradlew :shared:compileKotlinIosSimulatorArm64`.
  - thedome, in `~/Development/thedome`: `./gradlew test --tests '<pattern>'`.

## Review Focus

These five cases are pinned by the tests named after each one:

1. **An open editor during a catalog refresh never sees an empty catalog.** The clear and the
   insert run in one transaction, so observers see the old list, then the new one.
   - Task 4, `aReplaceNeverEmitsAnEmptyCatalog`.
2. **An autosave that lands after the player deleted the plan does not bring it back.**
   - Task 7, `updateOfADeletedPlanDoesNotBringItBack`.
   - Task 8, ``save of a deleted plan reports false``.
3. **Upstream adds a port type or direction this app does not know.** That item drops out and
   the rest of the catalog still loads.
   - Task 2, ``drops an item with an unknown port kind``.
   - Task 2, ``toComponents keeps what it can read and the first of a repeated short name``.
4. **A Remote Config typo leaves the game value in place** rather than freezing the clock.
   This covers a string, zero, a negative number and broken JSON.
   - Task 6.
5. **A long plan name is never cut through an emoji, and a pasted newline never reaches the
   plans list.**
   - Task 5, ``normalizeName never splits an emoji at the cap``.
   - Task 5, ``normalizeName folds whitespace and newlines``.

---

## File structure

**thedome** (`src/main/kotlin/pl/cuyer/thedome/`):

| Path | Change |
|------|--------|
| `domain/items/ItemIoSummary.kt` | new: one catalog row and the response |
| `resources/Items.kt` | `ItemsIo` resource |
| `services/ItemsService.kt` | `getIoItems` and its per-language cache |
| `routes/ItemsEndpoint.kt` | registers `GET /items/io` |
| `utils/RateLimiting.kt` | `/items/io` joins the public read paths |
| `di/KoinModules.kt` | partial index `items_io_short_name` |

**App** (`shared/src/commonMain/kotlin/pl/cuyer/rusthub/` unless the path says otherwise):

| Path | Change |
|------|--------|
| `data/network/electricity/model/ElectricityCatalogDto.kt` | new: response DTOs |
| `data/network/electricity/mapper/ElectricityCatalogMapper.kt` | new: DTO to component |
| `data/network/electricity/ElectricityCatalogClientImpl.kt` | new: `GET items/io` |
| `domain/repository/electricity/ElectricityCatalogRepository.kt` | new: remote interface |
| `domain/repository/electricity/local/ElectricityCatalogDataSource.kt` | new |
| `domain/repository/electricity/local/ElectricityPlanDataSource.kt` | new |
| `data/local/electricity/ComponentRecord.kt` | new: the cache's own JSON record |
| `data/local/electricity/ElectricityCatalogDataSourceImpl.kt` | new |
| `data/local/electricity/ElectricityPlanDataSourceImpl.kt` | new |
| `domain/model/electricity/ElectricityPlanCodec.kt` | new: encode, decode, result type |
| `domain/model/electricity/ElectricityPlan.kt` | `coerceInputValues`, names, ids |
| `domain/model/electricity/ElectricityPlanSummary.kt` | new: one row of the plans list |
| `domain/model/electricity/ElectricityRuleOverrides.kt` | new: `parseRuleOverrides` |
| `domain/model/electricity/ElectricityRules.kt` | `withOverrides` drops unsafe values |
| `domain/usecase/electricity/*.kt` | new: ten use cases |
| `util/RemoteConfig.kt` | `RemoteConfigKeys.ELECTRICITY_RULES` |
| `shared/src/commonMain/kotlin/database/RoomEntities.kt` | two entities, one list row |
| `database/RustHubDaos.kt` | two DAOs |
| `database/RustHubDatabase.kt` | version 37 |
| `database/RustHubMigrations.kt` | `Room36To37Migration` |
| `shared/src/{android,ios}Main/.../data/local/DatabaseDriverFactory.*.kt` | register it |
| `shared/schemas/pl.cuyer.rusthub.database.RustHubDatabase/37.json` | generated, committed |
| `presentation/di/KoinInitializer.kt` | `appModule` registrations |
| `docs/electricity-planner.md` | §9 Catalog and storage |

---

### Task 1: Backend `GET /items/io` (thedome)

All paths are relative to `~/Development/thedome`.

**Files:**
- Create: `src/main/kotlin/pl/cuyer/thedome/domain/items/ItemIoSummary.kt`
- Modify:
  - `src/main/kotlin/pl/cuyer/thedome/resources/Items.kt`
  - `src/main/kotlin/pl/cuyer/thedome/services/ItemsService.kt`
  - `src/main/kotlin/pl/cuyer/thedome/routes/ItemsEndpoint.kt`
  - `src/main/kotlin/pl/cuyer/thedome/utils/RateLimiting.kt`
  - `src/main/kotlin/pl/cuyer/thedome/di/KoinModules.kt`
  - `src/main/resources/application.conf`: the comment above `publicRateLimit`.
- Test:
  - `src/test/kotlin/pl/cuyer/thedome/services/ItemsServiceTest.kt`
  - `src/test/kotlin/pl/cuyer/thedome/routes/ItemsEndpointTest.kt`
  - `src/test/kotlin/pl/cuyer/thedome/utils/RateLimitingTest.kt`

**Interfaces:**
- Produces, over HTTP (Task 2 consumes it): `GET /items/io?language=<code>` answers 200 with
  `{"items":[{"id","short_name","name","image","categories","io"}]}`.
  - Items are sorted by `short_name`, then `id`.
  - `name` is the translation for the language, else the English name.
  - `io` is the stored object, unchanged.
- Produces, in Kotlin:
  - `@Serializable data class ItemIoSummary(val id: Long, @SerialName("short_name") val
    shortName: String? = null, val name: String? = null, val image: String? = null, val
    categories: List<Category> = emptyList(), val io: JsonElement? = null)`
  - `@Serializable data class ItemsIoResponse(val items: List<ItemIoSummary>)`
  - `@Serializable @Resource("/items/io") class ItemsIo`
  - `class ItemsService(collection, ioCacheTtlMs: Long = IO_CACHE_TTL_MS, nowMs: () -> Long =
    System::currentTimeMillis)`, with the companion constant `IO_CACHE_TTL_MS = 3_600_000L`
  - `suspend fun getIoItems(language: String): ItemsIoResponse`

- [ ] **Step 1: Write the failing tests.**

  Mirror the existing tests in each file. `ItemsServiceTest` already has `renderPipeline()`
  and the JSON builders. The fixture is:

  ```kotlin
  private val pump = ItemIoSummary(
      id = -1284169891L,
      shortName = "waterpump",
      name = "Wasserpumpe",
      image = "https://cdn.rusthub.me/waterpump.webp",
      io = buildJsonObject { put("types", buildJsonArray { add(JsonPrimitive("Electric")) }) },
  )
  ```

  | Test | Setup | Assertions |
  |---|---|---|
  | ``getIoItems returns items with io under the translated name`` (`ItemsServiceTest`) | relaxed mock collection; capture the pipeline of `aggregate<ItemIoSummary>(…)` and answer `listOf(pump)`; call `getIoItems("de")` | `response.items == listOf(pump)`; the rendered pipeline contains `"schema_version": 2`, `"$type": 3`, `"$ne": {}`, `"$translations.de.name"` and `{"$sort": {"short_name": 1, "id": 1}}`, and `$project` comes before `$sort` |
  | ``getIoItems keeps each language in memory for the ttl`` (`ItemsServiceTest`) | `ItemsService(collection, nowMs = { now })`; `aggregate` answers a fresh `AggregateFlow` on every call | `en` at 0 and at `IO_CACHE_TTL_MS - 1` → 1 aggregate; then `de` → 2; then `en` at `IO_CACHE_TTL_MS` → 3 (`verify(exactly = n)`) |
  | ``items io endpoint is public and cacheable per language`` (`ItemsEndpointTest`) | `testApplication` with `ContentNegotiation`, `Resources` and the endpoint, as the other items tests; `getIoItems` returns `ItemsIoResponse(emptyList())` | `GET /items/io?language=de` → 200; `Cache-Control` is `public, max-age=3600, stale-while-revalidate=86400`; `coVerify { service.getIoItems("de") }` |
  | ``jwt-less items io reads get a per-address bucket`` (`RateLimitingTest`) | — | `globalRateKey("/items/io", null, "1.1.1.1") == "ip:1.1.1.1"` |

- [ ] **Step 2: Run the tests and watch them fail.**

  Run: `./gradlew test --tests 'pl.cuyer.thedome.services.ItemsServiceTest' --tests
  'pl.cuyer.thedome.routes.ItemsEndpointTest' --tests 'pl.cuyer.thedome.utils.RateLimitingTest'`

  Expected: test compilation fails, because `ItemIoSummary`, `getIoItems` and
  `ItemsIoResponse` are unresolved.

- [ ] **Step 3: Implement.**
  - **`ItemIoSummary.kt`:** the two types, as in Interfaces.
  - **`Items.kt`:** add `ItemsIo`.
  - **`ItemsService.getIoItems`:** an aggregate of three stages.
    1. `match`: `Filters.and(eq("schema_version", 2), type("io", BsonType.DOCUMENT),
       ne("io", Document()))`.
    2. `project`: exclude `_id`; include `id`, `short_name`, `image`, `categories` and `io`;
       compute `name` with the existing `localizedExpression(language, "name")`.
    3. `sort`: `ascending("short_name", "id")`.

    Cache the response in a `ConcurrentHashMap<String, CachedIo>` keyed by language, where
    `CachedIo` holds the response and its expiry, `now + ioCacheTtlMs`.
    - No mutex. Two simultaneous misses cost one extra query, and the key set is bounded by
      `normalizeLanguageCode`.
    - Add a comment that `io` is not translated, so only `name` changes per language.
  - **`ItemsEndpoint`:** add `get<ItemsIo>`, shaped like `get<ItemsDetails>`:
    `resolveContentLanguage()`, then the service call, then `applyReferenceDataCache(language)`,
    then `respond`.
  - **`RateLimiting.kt`:** add `"/items/io"` to `PUBLIC_READ_PATHS`. Also add `/items/io` to
    the list in the `application.conf` comment above `publicRateLimit`.
  - **`KoinModules.kt`:** after the items indexes, create the partial index.

    ```kotlin
    collection.createIndex(
        Document.parse("{ 'short_name': 1 }"),
        IndexOptions()
            .name("items_io_short_name")
            .partialFilterExpression(
                Document.parse("{ 'schema_version': 2, 'io': { '\$type': 3 } }"),
            ),
    )
    ```

    - The explicit name matters: startup drops any index named `short_name_1`.
    - The comment should say that a cache miss then reads the roughly 110 items with ports
      instead of scanning every item document, which average a quarter megabyte.

- [ ] **Step 4: Run the tests and watch them pass.**
  - Run the Step 2 command. Expected: BUILD SUCCESSFUL, and the four new tests pass.
  - Then run the whole suite: `./gradlew test`. Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit, in thedome.**

  ```bash
  git add src/main/kotlin/pl/cuyer/thedome/domain/items/ItemIoSummary.kt \
    src/main/kotlin/pl/cuyer/thedome/resources/Items.kt \
    src/main/kotlin/pl/cuyer/thedome/services/ItemsService.kt \
    src/main/kotlin/pl/cuyer/thedome/routes/ItemsEndpoint.kt \
    src/main/kotlin/pl/cuyer/thedome/utils/RateLimiting.kt \
    src/main/kotlin/pl/cuyer/thedome/di/KoinModules.kt src/main/resources/application.conf \
    src/test/kotlin/pl/cuyer/thedome/services/ItemsServiceTest.kt \
    src/test/kotlin/pl/cuyer/thedome/routes/ItemsEndpointTest.kt \
    src/test/kotlin/pl/cuyer/thedome/utils/RateLimitingTest.kt
  git commit -m "Add the items io catalog endpoint for the electricity planner" -m "<attribution>"
  ```

---

### Task 2: Catalog DTO, mapper and client

**Files:**
- Create:
  - `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/network/electricity/model/ElectricityCatalogDto.kt`
  - `.../data/network/electricity/mapper/ElectricityCatalogMapper.kt`
  - `.../data/network/electricity/ElectricityCatalogClientImpl.kt`
  - `.../domain/repository/electricity/ElectricityCatalogRepository.kt`
- Test:
  - `shared/src/commonTest/kotlin/pl/cuyer/rusthub/data/network/electricity/CatalogJsonFixtures.kt`
  - `shared/src/commonTest/kotlin/pl/cuyer/rusthub/data/network/electricity/ElectricityCatalogMapperTest.kt`
  - `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/data/network/electricity/ElectricityCatalogClientImplTest.kt`

**Interfaces:**
- Consumes:
  - Task 1's JSON;
  - the existing `ItemIoDto`, `IoRateDto` and `IoConnectionDto`
    (`data/network/item/model/ItemIoDto.kt`), which keep types as raw strings on purpose;
  - `BaseApiResponse.safeApiCall`, `appendNonNull` and `Language.toApiValue()`;
  - Plan 1's `ElectricityComponent`, `IoPort`, `IoKind` and `PortDirection`.
- Produces:
  - `@Serializable data class ElectricityCatalogResponseDto(val items:
    List<ElectricityCatalogItemDto> = emptyList())`
  - `@Serializable data class ElectricityCatalogItemDto(val id: Long, @SerialName("short_name")
    val shortName: String? = null, val name: String? = null, val image: String? = null, val io:
    ItemIoDto? = null)`
    - There is no `categories` field. The app's `Json` ignores unknown keys, and the palette's
      four groups come from the engine (spec §4).
  - `fun ElectricityCatalogItemDto.toComponentOrNull(): ElectricityComponent?`
  - `fun ElectricityCatalogResponseDto.toComponents(): List<ElectricityComponent>`
  - `interface ElectricityCatalogRepository { fun getCatalog(language: Language):
    Flow<Result<List<ElectricityComponent>>> }`
  - `class ElectricityCatalogClientImpl(private val httpClient: HttpClient, json: Json) :
    ElectricityCatalogRepository, BaseApiResponse(json)`
  - Test fixtures in commonTest, which androidHostTest compiles too:
    - `CatalogJsonFixtures.json`;
    - the strings `WATER_PUMP`, `AND_SWITCH` and `POOL`;
    - the components `waterPump` and `andSwitch`.

**Mapping rules:**
- **Kinds,** ignoring case:

  | Catalog string | `IoKind` |
  |---|---|
  | `Electric` | `ELECTRIC` |
  | `Fluidic` | `FLUID` |
  | `Kinetic` | `KINETIC` |
  | `Industrial` | `INDUSTRIAL` |
  | `Generic` | `GENERIC` |

- **Directions,** ignoring case: `Input` → `INPUT`, `Output` → `OUTPUT`.
- **Drop rules:** `toComponentOrNull` returns null when any of these holds.
  - The short name is null or blank.
  - `io` is null, or it has no connections. Pools have `io` but no ports.
  - A connection's kind or direction is unknown, or its name is blank.
  - An entry of `types` is unknown.
- **`kinds`:** the mapped `types`. When `types` is null or empty, use the kinds of the ports.
- **Rates:**
  - `consumption` and `generation` are the rate's `value`, rounded to `Int`.
  - They are null when the value is missing or not finite.
  - The rate's own `type` is not read: the engine takes the number, in the units of doc §2.
- **`name`:** the name if it is not blank, else the short name.
- **`iconUrl`:** `image` if it is not blank.
- **`toComponents`:** keeps the order received. For a repeated short name, the first item wins.

- [ ] **Step 1: Write the fixtures and the failing tests.**

  `CatalogJsonFixtures` has the following parts:
  - `json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }`,
    the app's Koin settings.
  - The strings below, copied from the 2026-12-13 export.
  - The expected components.

  ```kotlin
  const val WATER_PUMP = """{"id":-1284169891,"short_name":"waterpump","name":"Water Pump",
      "image":"https://cdn.rusthub.me/waterpump.webp","categories":["Electrical"],
      "io":{"types":["Electric","Fluidic"],
      "consumption":{"type":"Electric","value":5,"unit":"rW"},
      "generation":{"type":"Fluidic","value":510,"unit":"ml/min"},
      "connections":[{"type":"Electric","direction":"Input","name":"Power In"},
      {"type":"Fluidic","direction":"Output","name":"Water Output"}]}}"""
  const val AND_SWITCH = """{"id":1171735914,"short_name":"electric.andswitch",
      "name":"AND Switch","image":"https://cdn.rusthub.me/electric.andswitch.webp",
      "categories":["Electrical"],"io":{"types":["Electric"],
      "connections":[{"type":"Electric","direction":"Input","name":"Input A"},
      {"type":"Electric","direction":"Input","name":"Input B"},
      {"type":"Electric","direction":"Output","name":"Power Out"}]}}"""
  const val POOL = """{"id":1,"short_name":"abovegroundpool","name":"Above Ground Pool",
      "io":{"types":["Fluidic"]}}"""

  val waterPump = ElectricityComponent(
      shortName = "waterpump", name = "Water Pump",
      iconUrl = "https://cdn.rusthub.me/waterpump.webp",
      kinds = setOf(IoKind.ELECTRIC, IoKind.FLUID), consumption = 5, generation = 510,
      ports = listOf(
          IoPort("Power In", PortDirection.INPUT, IoKind.ELECTRIC),
          IoPort("Water Output", PortDirection.OUTPUT, IoKind.FLUID),
      ),
  )
  // andSwitch likewise: kinds {ELECTRIC}, no rates, its three ports in catalog order.
  ```

  `ElectricityCatalogMapperTest`, with two helpers:
  - `item(text)` decodes a single item DTO with `CatalogJsonFixtures.json`.
  - ``port(type = "Fluidic", direction = "Output", name = "Water Output")`` builds
    `{"id":1,"short_name":"test.port","io":{"connections":[{…}]}}` with no `types`.

  | Test | Assertion |
  |---|---|
  | ``maps the water pump with both kinds and its numbers`` | `assertEquals(waterPump, item(WATER_PUMP).toComponentOrNull())` |
  | ``keeps the catalog port order`` | AND switch inputs `["Input A", "Input B"]`, outputs `["Power Out"]` |
  | ``matches kinds and directions ignoring case`` | `port("fluidic", "OUTPUT")` has the single port `IoPort("Water Output", OUTPUT, FLUID)` |
  | ``drops an item with an unknown port kind`` | `port(type = "Pneumatic")` → null |
  | ``drops an item with an unknown direction`` | `port(direction = "Both")` → null |
  | ``drops an item with a blank port name`` | `port(name = " ")` → null |
  | ``drops an item without ports`` | `POOL` → null |
  | ``drops an item without a short name`` | `WATER_PUMP` with `"short_name":"waterpump",` removed → null |
  | ``drops an item whose types list an unknown kind`` | `"types":["Pneumatic"]` with one known Electric port → null |
  | ``takes the kinds from the ports when types are missing`` | `port()` gives `kinds == setOf(FLUID)` |
  | ``falls back to the short name when the name is missing`` | `port()` gives `name == "test.port"` |
  | ``toComponents keeps what it can read and the first of a repeated short name`` | `{"items":[AND_SWITCH, POOL, WATER_PUMP, WATER_PUMP with "Water Pump" → "Other"]}` → `listOf(andSwitch, waterPump)` |

  `ElectricityCatalogClientImplTest`, mirroring `ServerClientImplTest`:
  - **`asksForItemsIoInTheGivenLanguage`:**
    - A `MockEngine` records the request and answers `{"items":[WATER_PUMP]}`, status 200,
      with `Content-Type: application/json`.
    - The client is called with `getCatalog(Language.GERMAN).first()`.
    - Assert the path ends with `/items/io` and `parameters["language"] == "de"`.
    - Assert the result is `Result.Success(listOf(waterPump))`.
  - **`aServerErrorIsAnError`:** `respondError(HttpStatusCode.ServiceUnavailable)` gives a
    `Result.Error`.

- [ ] **Step 2: Run the tests and watch them fail.**

  Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.data.network.electricity.*'`

  Expected: compilation fails, because the DTOs, the mapper and the client are unresolved.

- [ ] **Step 3: Implement the four files to the mapping rules above.**
  - The client sends `GET "items/io"` with `appendNonNull("language" to
    language.toApiValue())`, as `ItemsClientImpl.getItems` does.
  - Polish is not converted here; Task 8 owns that.
  - If `BaseApiResponse` needs the client's content negotiation to read the body, install it
    in the test's `HttpClient` the way `HttpClientFactory` does, and ledger a note.

- [ ] **Step 4: Run the tests and watch them pass.** Run the Step 2 command. Expected: BUILD
  SUCCESSFUL, 14 tests.

- [ ] **Step 5: Commit.** Stage the seven files by path. Message: `Feat: electricity catalog
  download and mapping`.

---

### Task 3: Room 37, the electricity tables

**Files:**
- Modify:
  - `shared/src/commonMain/kotlin/database/RoomEntities.kt`
  - `shared/src/commonMain/kotlin/pl/cuyer/rusthub/database/RustHubDaos.kt`
  - `shared/src/commonMain/kotlin/pl/cuyer/rusthub/database/RustHubDatabase.kt`
  - `shared/src/commonMain/kotlin/pl/cuyer/rusthub/database/RustHubMigrations.kt`
  - `shared/src/androidMain/kotlin/pl/cuyer/rusthub/data/local/DatabaseDriverFactory.android.kt`
  - `shared/src/iosMain/kotlin/pl/cuyer/rusthub/data/local/DatabaseDriverFactory.ios.kt`
- Create (generated by KSP, then committed):
  `shared/schemas/pl.cuyer.rusthub.database.RustHubDatabase/37.json`
- Test:
  - `shared/src/commonTest/kotlin/pl/cuyer/rusthub/database/Room36To37MigrationTest.kt`
  - `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/database/Room36To37SchemaParityTest.kt`

**Interfaces — Produces** (Tasks 4 and 7 consume these):

```kotlin
// RoomEntities.kt, package database
/** One cached catalog item; [payload] is the catalog data source's own JSON record. */
@Entity(tableName = "electricityComponentEntity")
data class ElectricityComponentEntity(
    @PrimaryKey val short_name: String,
    val payload: String,
)

/** One saved plan: [payload] is ElectricityPlanCodec's JSON; the rest feeds the plans list. */
@Entity(tableName = "electricityPlanEntity")
data class ElectricityPlanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val updated_at: Long,
    val element_count: Long,
    val imported: Boolean,
    val payload: String,
)

/** A plans-list row: the list never loads the payloads. */
data class ElectricityPlanRow(
    val id: String,
    val name: String,
    val updated_at: Long,
    val element_count: Long,
    val imported: Boolean,
)

// RustHubDaos.kt
@Dao
interface ElectricityComponentDao {
    @Query("SELECT * FROM electricityComponentEntity ORDER BY short_name")
    fun observe(): Flow<List<ElectricityComponentEntity>>

    @Insert
    suspend fun insertAll(entities: List<ElectricityComponentEntity>)

    @Query("DELETE FROM electricityComponentEntity")
    suspend fun clear()
}

@Dao
interface ElectricityPlanDao {
    @Query(
        "SELECT id, name, updated_at, element_count, imported FROM electricityPlanEntity " +
            "ORDER BY updated_at DESC"
    )
    fun observeRows(): Flow<List<ElectricityPlanRow>>

    @Query("SELECT * FROM electricityPlanEntity WHERE id = :id")
    suspend fun get(id: String): ElectricityPlanEntity?

    @Insert
    suspend fun insert(entity: ElectricityPlanEntity)

    /** Leaves `imported` alone; returns the rows changed, 0 when the plan is gone. */
    @Query(
        "UPDATE electricityPlanEntity SET name = :name, updated_at = :updatedAt, " +
            "element_count = :elementCount, payload = :payload WHERE id = :id"
    )
    suspend fun update(
        id: String,
        name: String,
        updatedAt: Long,
        elementCount: Long,
        payload: String,
    ): Int

    @Query("DELETE FROM electricityPlanEntity WHERE id = :id")
    suspend fun delete(id: String)
}
```

`RustHubDatabase` changes:
- add both entities;
- set `version = 37`;
- add `abstract fun electricityComponentDao(): ElectricityComponentDao` and `abstract fun
  electricityPlanDao(): ElectricityPlanDao`.

`RustHubMigrations.kt` gains `object Room36To37Migration : Migration(36, 37)`.

- [ ] **Step 1: Write the failing tests.**
  - **`Room36To37MigrationTest`** is shaped like `Room35To36MigrationTest`. Its test is
    `migrationAddsTheElectricityTablesAndKeepsExistingRows`:
    1. Create `cloneEntity (id TEXT NOT NULL PRIMARY KEY, genes TEXT NOT NULL)` with the row
       `('c1', 'GGGYYY')`.
    2. Run `Room36To37Migration.migrate(connection)`.
    3. Assert that `electricityComponentEntity` and `electricityPlanEntity` are in
       `sqlite_master`, and that `SELECT genes FROM cloneEntity WHERE id = 'c1'` still reads
       `GGGYYY`.
  - **`Room36To37SchemaParityTest`** copies `Room35To36SchemaParityTest` with these changes:
    - file `37.json`;
    - migration `Room36To37Migration`;
    - tables `electricityComponentEntity` and `electricityPlanEntity`;
    - test name `migrationCreatesTheElectricityTablesExactlyAsRoomExportsThem`.

- [ ] **Step 2: Run them and watch them fail.**

  Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.database.Room36To37*'`

  Expected: compilation fails, because `Room36To37Migration` is unresolved.

- [ ] **Step 3: Add the entities, the row, the DAOs, version 37 and the DAO accessors.**

  Run the Step 2 command again. Expected:
  - Main compiles, and KSP writes
    `shared/schemas/pl.cuyer.rusthub.database.RustHubDatabase/37.json` containing both
    tables.
  - The tests still fail on the missing migration.

- [ ] **Step 4: Write `Room36To37Migration`.**
  - It has two `CREATE TABLE IF NOT EXISTS` statements, copied from the `createSql` in
    `37.json`, with `${TABLE_NAME}` filled in as the other migrations do.
  - Add a KDoc saying it creates the planner's catalog cache and plans.
  - Register it after `Room35To36Migration` in both `DatabaseDriverFactory` files.

- [ ] **Step 5: Run the tests and watch them pass.**
  - Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.database.*'`.
    Expected: BUILD SUCCESSFUL, with the earlier migration tests still green.
  - Then run `./gradlew :shared:compileKotlinIosSimulatorArm64`. Expected: BUILD SUCCESSFUL.

- [ ] **Step 6: Commit.** Stage the six modified files, `37.json` and the two tests by path.
  Do not stage `34.json`. Message: `Feat: electricity tables in Room 37`.

---

### Task 4: Catalog cache

**Files:**
- Create:
  - `.../domain/repository/electricity/local/ElectricityCatalogDataSource.kt`
  - `.../data/local/electricity/ComponentRecord.kt`
  - `.../data/local/electricity/ElectricityCatalogDataSourceImpl.kt`
- Test:
  `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/data/local/electricity/ElectricityCatalogDataSourceImplTest.kt`

**Interfaces:**
- Consumes:
  - Task 3's `ElectricityComponentEntity` and `ElectricityComponentDao`;
  - `Queries` (`writeTransaction`, `safeExecuteAsync`);
  - Task 2's `CatalogJsonFixtures.waterPump` and `andSwitch`.
- Produces:

  ```kotlin
  interface ElectricityCatalogDataSource {
      /** The cached catalog by short name; empty until the first download succeeds. */
      fun observeCatalog(): Flow<List<ElectricityComponent>>

      /** Swaps the whole cache in one transaction: observers see the old list, then the new. */
      suspend fun replaceCatalog(components: List<ElectricityComponent>)
  }

  class ElectricityCatalogDataSourceImpl(db: RustHubDatabase) :
      ElectricityCatalogDataSource, Queries(db)
  ```

- **The cache's own record:** the row payload is one of these, encoded with a private
  `Json { ignoreUnknownKeys = true }`. It is not the DTO and not the domain class, so either
  can change without breaking stored rows.

  ```kotlin
  @Serializable
  internal data class ComponentRecord(
      val name: String,
      val iconUrl: String? = null,
      val kinds: List<IoKind>,
      val consumption: Int? = null,
      val generation: Int? = null,
      val ports: List<PortRecord>,
  )

  @Serializable
  internal data class PortRecord(val name: String, val input: Boolean, val kind: IoKind)
  ```

  A row whose payload no longer decodes is skipped, as `CloneDataSourceImpl` skips rows the
  domain rejects. The next refresh rewrites it.
- **Error handling:** mirrors `CloneDataSourceImpl`.
  - `observeCatalog` uses `flowOn(Dispatchers.Default)`, and its `catch` records and rethrows.
  - `replaceCatalog` runs `withContext(Dispatchers.IO) { safeExecuteAsync { writeTransaction {
    clear(); insertAll(…) } } }`.

- [ ] **Step 1: Write the failing tests.**

  Use Robolectric with an in-memory database, set up exactly as
  `ConsoleSearchQueryDataSourceImplTest`.

  | Test | Steps | Expected |
  |---|---|---|
  | `replaceCatalogRoundTripsEveryField` | replace `[waterPump, andSwitch]` | `observeCatalog().first() == listOf(andSwitch, waterPump)`: by short name, every field equal |
  | `replaceCatalogDropsItemsMissingFromTheNewList` | replace both, then `[waterPump]` | `[waterPump]` |
  | `aRowThatNoLongerDecodesIsSkipped` | replace `[waterPump]`, then `db.electricityComponentDao().insertAll(listOf(ElectricityComponentEntity("broken", "{")))` | `[waterPump]` |
  | `aReplaceNeverEmitsAnEmptyCatalog` | see below | no empty emission |

  Steps for `aReplaceNeverEmitsAnEmptyCatalog`:
  1. Replace `[andSwitch]`.
  2. Collect `observeCatalog()` on `Dispatchers.IO` into a `CopyOnWriteArrayList`.
  3. Wait, with a 5 s `withTimeout`, for the first emission.
  4. Replace `[waterPump]`.
  5. Wait until the last emission is `[waterPump]`.
  6. Cancel the collector, then `assertTrue(seen.none { it.isEmpty() }, "$seen")`.

- [ ] **Step 2: Run them and watch them fail.**

  Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.data.local.electricity.*'`

  Expected: compilation fails, because the data source is unresolved.

- [ ] **Step 3: Implement the three files.**

- [ ] **Step 4: Run the tests and watch them pass.** Run the Step 2 command. Expected: BUILD
  SUCCESSFUL, 4 tests.

- [ ] **Step 5: Commit.** Stage the four files by path. Message: `Feat: electricity catalog
  cache`.

---

### Task 5: Plan codec and plan names

**Files:**
- Create: `.../domain/model/electricity/ElectricityPlanCodec.kt`
- Modify: `.../domain/model/electricity/ElectricityPlan.kt`
- Test:
  `shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/model/electricity/ElectricityPlanCodecTest.kt`

**Interfaces — Produces:**

```kotlin
sealed interface PlanDecodeResult {
    data class Decoded(val plan: ElectricityPlan) : PlanDecodeResult

    /** Saved by a newer app; Plans 3 and 4 show "update the app". */
    data class NewerSchema(val schemaVersion: Int) : PlanDecodeResult

    data object Invalid : PlanDecodeResult
}

object ElectricityPlanCodec {
    fun encode(plan: ElectricityPlan): String

    /** Never throws. */
    fun decode(json: String): PlanDecodeResult
}

// In ElectricityPlan's companion:
const val NAME_MAX_LENGTH = 60
fun normalizeName(raw: String): String?

// Top level in ElectricityPlan.kt; Plan 3 uses it for elements and wires too.
fun randomElectricityId(): String
```

- **`decode` rules:**
  1. Parse to a `JsonElement`. Anything that is not an object is `Invalid`.
  2. `schemaVersion` must be a JSON number that holds an `Int`. Missing, or written as text
     (`"1"`), is `Invalid`.
  3. A version above `CURRENT_SCHEMA` is `NewerSchema`. This is checked before anything else
     is read.
  4. Otherwise decode with `ElectricityPlanJson`. A `SerializationException` or an
     `IllegalArgumentException` is `Invalid`.
- **`ElectricityPlanJson` gains `coerceInputValues = true`.**
  - An unknown wire colour or water source then reads as null instead of failing the plan.
    This is the case of a plan written by a newer app on the same schema.
  - An unknown wire kind still fails: it needs a schema bump.
  - This closes Plan 1's deferred minor about unknown enum values.
- **`normalizeName` rules:**
  1. Trim, and fold each run of whitespace, newlines included, into one space.
  2. Cap at `NAME_MAX_LENGTH` UTF-16 units. If the cut leaves a high surrogate at the end,
     drop it.
  3. Trim the end again.
  4. A blank result is null.

  Plan 4's backend caps names with the same rule.
- **`randomElectricityId`** is `Uuid.random().toString()`. Opt in with
  `@OptIn(ExperimentalUuidApi::class)` if the compiler asks.

- [ ] **Step 1: Write the failing tests.**

  The fixture is `plan = ElectricityPlan(id = "p1", name = "Base", createdAtMs = 1,
  updatedAtMs = 2, …)` with:
  - one `PlacedElement("e1", "electric.andswitch", 1f, 2f, ElementSettings(waterSource =
    WaterSource.SALT))`;
  - one `Wire("w1", "e1", "Power Out", "e2", "Power In", IoKind.ELECTRIC, WireColor.RED)`.

  `decode(x)` is `ElectricityPlanCodec.decode(x)`, and `encoded` is
  `ElectricityPlanCodec.encode(plan)`.

  | Test | Assertion |
  |---|---|
  | ``round trips a plan`` | `decode(encoded) == Decoded(plan)` |
  | ``refuses a newer schema before reading the rest`` | `decode("""{"schemaVersion":2,"elements":"from the future"}""") == NewerSchema(2)` |
  | ``reads a plan that leaves the optional fields out`` | `{"id":"p","name":"N","schemaVersion":1,"createdAtMs":1,"updatedAtMs":2}` → `Decoded(ElectricityPlan(id = "p", name = "N", createdAtMs = 1, updatedAtMs = 2))` |
  | ``a plan without a schema version is invalid`` | the same JSON without `schemaVersion` → `Invalid` |
  | ``a schema version written as text is invalid`` | `"schemaVersion":"1"` → `Invalid` |
  | ``text that is not a plan is invalid`` | each of `""`, `"null"`, `"[]"`, `"{"`, `"42"`, `{"schemaVersion":1}` → `Invalid` |
  | ``an unknown wire colour reads as no colour`` | `encoded.replace("\"RED\"", "\"TEAL\"")` decodes to the plan with `color = null` |
  | ``an unknown water source reads as none`` | `encoded.replace("\"SALT\"", "\"BRACKISH\"")` decodes to the plan with `waterSource = null` |
  | ``an unknown wire kind makes the plan invalid`` | `encoded.replace("\"ELECTRIC\"", "\"PNEUMATIC\"")` → `Invalid` |
  | ``normalizeName folds whitespace and newlines`` | `"  My \n base\t 2 "` → `"My base 2"` |
  | ``normalizeName refuses a blank name`` | `" \n "` → null |
  | ``normalizeName caps the length`` | `"a".repeat(70)` → `"a".repeat(60)` |
  | ``normalizeName never splits an emoji at the cap`` | `"a".repeat(59) + "🔋"` → `"a".repeat(59)` |

- [ ] **Step 2: Run them and watch them fail.**

  Run: `./gradlew :shared:testAndroidHostTest --tests
  'pl.cuyer.rusthub.domain.model.electricity.ElectricityPlanCodecTest'`

  Expected: compilation fails, because `ElectricityPlanCodec` and `normalizeName` are
  unresolved.

- [ ] **Step 3: Implement the codec, the `ElectricityPlanJson` flag, `normalizeName` and
  `randomElectricityId`.**

- [ ] **Step 4: Run the tests and watch them pass.**

  Run: `./gradlew :shared:testAndroidHostTest --tests
  'pl.cuyer.rusthub.domain.model.electricity.*' --tests 'pl.cuyer.rusthub.data.electricity.*'`

  Expected: BUILD SUCCESSFUL. The engine suite stays green with the new Json flag.

- [ ] **Step 5: Commit.** Stage the two source files and the test by path. Message: `Feat:
  electricity plan codec and plan names`.

---

### Task 6: Rules overrides from Remote Config

**Files:**
- Create:
  - `.../domain/model/electricity/ElectricityRuleOverrides.kt`
  - `.../domain/usecase/electricity/GetElectricityRulesUseCase.kt`
- Modify:
  - `.../domain/model/electricity/ElectricityRules.kt` (`withOverrides`)
  - `.../util/RemoteConfig.kt` (`RemoteConfigKeys`)
- Test:
  - `shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/model/electricity/ElectricityRuleOverridesTest.kt`
  - `shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/model/electricity/ElectricityRulesTest.kt`
  - `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/domain/usecase/electricity/GetElectricityRulesUseCaseTest.kt`

**Interfaces — Produces:**
- **`fun parseRuleOverrides(json: String): Map<String, Double>`**
  - It reads a flat JSON object and keeps the entries whose value is a JSON number.
  - It skips quoted strings, booleans, null, arrays and objects.
  - Blank or malformed text gives an empty map. It never throws.
- **`ElectricityRules.withOverrides`** also drops:
  - negative values;
  - zero, where the receiver's value is above zero. Zero frames per second stalls the clock,
    and a zero repeat runs an invoke every frame.

  Zero stays allowed where the game value is zero.
- **`RemoteConfigKeys.ELECTRICITY_RULES = "ELECTRICITY_RULES"`**
  - Its KDoc says what it is for: a JSON object of `RuleKeys` names to numbers, for fixing a
    rule after the owner's in-game check without a release.
  - It has no in-app default. Unset reads `""`, which means no overrides.
- **`class GetElectricityRulesUseCase(private val remoteConfig: RemoteConfig)`**
  - `operator fun invoke(): ElectricityRules` returns
    `ElectricityRules.Default.withOverrides(parseRuleOverrides(remoteConfig.getString(
    RemoteConfigKeys.ELECTRICITY_RULES)))`.
  - Plan 3 calls it when a run starts, so an override fetched mid-session applies to the next
    run.

- [ ] **Step 1: Write the failing tests.**

  `ElectricityRuleOverridesTest`:

  | Test | Assertion |
  |---|---|
  | ``reads numbers by key`` | `{"Engine.framesPerSecond": 30, "water.barrel.maxStackSize": 25000}` → `mapOf(RuleKeys.FRAMES_PER_SECOND to 30.0, "water.barrel.maxStackSize" to 25_000.0)` |
  | ``skips values that are not numbers`` | `{"a":"30","b":true,"c":null,"d":{"x":1},"e":[1],"f":2.5}` → `mapOf("f" to 2.5)` |
  | ``blank or malformed text means no overrides`` | each of `""`, `"  "`, `"{"`, `"[1,2]"`, `"42"`, `"null"` → empty map |

  `ElectricityRulesTest` additions, each on `ElectricityRules.Default.withOverrides(…)`:

  | Test | Override | Expected |
  |---|---|---|
  | ``override drops a negative value`` | `FRAMES_PER_SECOND` to -1.0 | `param(FRAMES_PER_SECOND) == 60.0` |
  | ``override drops zero where the game value is positive`` | `FRAMES_PER_SECOND` to 0.0 and `TIMER_ADVANCE_SECONDS` to 0.0 | 60.0 and 0.1 |
  | ``override accepts a positive value where the game value is zero`` | `WATER_CONTAINERS_LEAVE_WATER_BEHIND` to 1.0 | 1.0 |

  `GetElectricityRulesUseCaseTest` uses mockk on `RemoteConfig`. mockk does not run the
  constructor, so Firebase is never touched.
  - **`appliesTheRemoteOverrides`:** `getString("ELECTRICITY_RULES")` returns
    `{"Engine.framesPerSecond": 30}`, and `param(FRAMES_PER_SECOND)` is 30.0.
  - **`unsetMeansTheGameValues`:** `getString` returns `""`, and the result equals
    `ElectricityRules.Default`.

- [ ] **Step 2: Run them and watch them fail.**

  Run: `./gradlew :shared:testAndroidHostTest --tests
  'pl.cuyer.rusthub.domain.model.electricity.*' --tests
  'pl.cuyer.rusthub.domain.usecase.electricity.*'`

  Expected:
  - Compilation fails, because `parseRuleOverrides`, `ELECTRICITY_RULES` and the use case are
    unresolved.
  - Once those exist, the two sign tests fail against the old `withOverrides`.

- [ ] **Step 3: Implement the four changes.**

- [ ] **Step 4: Run the tests and watch them pass.** Run the Step 2 command. Expected: BUILD
  SUCCESSFUL.

- [ ] **Step 5: Commit.** Stage the four source files and three tests by path. Message: `Feat:
  electricity rules overrides from Remote Config`.

---

### Task 7: Plan storage

**Files:**
- Create:
  - `.../domain/model/electricity/ElectricityPlanSummary.kt`
  - `.../domain/repository/electricity/local/ElectricityPlanDataSource.kt`
  - `.../data/local/electricity/ElectricityPlanDataSourceImpl.kt`
- Test:
  `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/data/local/electricity/ElectricityPlanDataSourceImplTest.kt`

**Interfaces:**
- Consumes:
  - Task 3's `ElectricityPlanEntity`, `ElectricityPlanRow` and `ElectricityPlanDao`;
  - Task 5's `ElectricityPlanCodec` and `PlanDecodeResult`.
- Produces:

  ```kotlin
  data class ElectricityPlanSummary(
      val id: String,
      val name: String,
      val updatedAtMs: Long,
      val elementCount: Int,
      val imported: Boolean,
  )

  interface ElectricityPlanDataSource {
      /** Newest change first. */
      fun observePlans(): Flow<List<ElectricityPlanSummary>>

      /** Null when no plan has this id. */
      suspend fun getPlan(id: String): PlanDecodeResult?

      /** A new row; [imported] marks a plan that came from a link (Plan 4). */
      suspend fun insert(plan: ElectricityPlan, imported: Boolean)

      /** Rewrites an existing row and keeps its imported flag; false when the row is gone. */
      suspend fun update(plan: ElectricityPlan): Boolean

      suspend fun delete(id: String)
  }

  class ElectricityPlanDataSourceImpl(db: RustHubDatabase) : ElectricityPlanDataSource, Queries(db)
  ```

- **Columns:**
  - `name` = `plan.name`;
  - `updated_at` = `plan.updatedAtMs`;
  - `element_count` = `plan.elements.size`;
  - `payload` = `ElectricityPlanCodec.encode(plan)`.
- **Error handling,** as in `CloneDataSourceImpl`:
  - `observePlans` records and rethrows;
  - `insert` and `delete` use `safeExecuteAsync`;
  - `getPlan` uses `safeQueryAsync(null)`;
  - `update` uses `safeQueryAsync(false)`.

  All of these run on `Dispatchers.IO`.

- [ ] **Step 1: Write the failing tests.**

  Use Robolectric and an in-memory database, as in Task 4. The helper is `plan(id, updatedAtMs,
  elements = 0, name = id)`, which builds `elements` copies of `PlacedElement("e$i",
  "electric.andswitch", 0f, 0f)`.

  | Test | Steps | Expected |
  |---|---|---|
  | `insertedPlansListNewestFirst` | insert `plan("old", 100, elements = 2)` with imported false, and `plan("new", 200)` with imported true | `[Summary("new", "new", 200, 0, true), Summary("old", "old", 100, 2, false)]` |
  | `getPlanReadsBackWhatWasInserted` | insert `plan("p", 100, elements = 1)` | `getPlan("p") == Decoded(that plan)` |
  | `updateReplacesThePlanAndKeepsTheImportedFlag` | insert `plan("p", 100)` with imported true; `update(plan("p", 300, elements = 3, name = "Renamed"))` | returns true; list is `[Summary("p", "Renamed", 300, 3, true)]`; `getPlan` decodes the edited plan |
  | `updateOfADeletedPlanDoesNotBringItBack` | insert `p`, delete `p`, then update `p` | false; list empty; `getPlan("p") == null` |
  | `aPlanSavedByANewerAppReadsAsNewerSchema` | `dao.insert(ElectricityPlanEntity("p", "Future", 1, 0, false, """{"schemaVersion":2}"""))` | `getPlan("p") == NewerSchema(2)` |
  | `getPlanOfAnUnknownIdIsNull` | — | `getPlan("nope") == null` |

- [ ] **Step 2: Run them and watch them fail.**

  Run: `./gradlew :shared:testAndroidHostTest --tests
  'pl.cuyer.rusthub.data.local.electricity.ElectricityPlanDataSourceImplTest'`

  Expected: compilation fails, because the data source and the summary are unresolved.

- [ ] **Step 3: Implement the three files.**

- [ ] **Step 4: Run the tests and watch them pass.** Run the Step 2 command. Expected: BUILD
  SUCCESSFUL, 6 tests.

- [ ] **Step 5: Commit.** Stage the four files by path. Message: `Feat: electricity plan storage`.

---

### Task 8: Catalog and plan use cases

**Files:**
- Create, all in `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/usecase/electricity/`:
  - `ObserveElectricityCatalogUseCase.kt`
  - `RefreshElectricityCatalogUseCase.kt`
  - `ObserveElectricityPlansUseCase.kt`
  - `GetElectricityPlanUseCase.kt`
  - `CreateElectricityPlanUseCase.kt`
  - `SaveElectricityPlanUseCase.kt`
  - `RenameElectricityPlanUseCase.kt`
  - `DuplicateElectricityPlanUseCase.kt`
  - `DeleteElectricityPlanUseCase.kt`
- Test, all in `shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/usecase/electricity/`:
  - `ElectricityFakes.kt`
  - `ElectricityCatalogUseCasesTest.kt`
  - `ElectricityPlanUseCasesTest.kt`

**Interfaces:**
- Consumes:
  - the `ElectricityCatalogRepository` (Task 2);
  - the `ElectricityCatalogDataSource` (Task 4);
  - `PlanDecodeResult`, `normalizeName` and `randomElectricityId` (Task 5);
  - the `ElectricityPlanDataSource` and `ElectricityPlanSummary` (Task 7).
- Produces. The time is `kotlin.time.Clock`, opted in as `SearchSteamUserUseCase` does, and
  tests pass a fixed clock.

  ```kotlin
  class ObserveElectricityCatalogUseCase(dataSource: ElectricityCatalogDataSource) {
      operator fun invoke(): Flow<List<ElectricityComponent>>
  }
  class RefreshElectricityCatalogUseCase(
      repository: ElectricityCatalogRepository,
      dataSource: ElectricityCatalogDataSource,
  ) {
      suspend operator fun invoke(language: Language): Result<Unit>
  }
  class ObserveElectricityPlansUseCase(dataSource: ElectricityPlanDataSource) {
      operator fun invoke(): Flow<List<ElectricityPlanSummary>>
  }
  class GetElectricityPlanUseCase(dataSource: ElectricityPlanDataSource) {
      suspend operator fun invoke(id: String): PlanDecodeResult?
  }
  class CreateElectricityPlanUseCase(
      dataSource: ElectricityPlanDataSource,
      clock: Clock = Clock.System,
      newId: () -> String = ::randomElectricityId,
  ) {
      suspend operator fun invoke(name: String): ElectricityPlan?
  }
  class SaveElectricityPlanUseCase(dataSource: ElectricityPlanDataSource, clock: Clock = Clock.System) {
      suspend operator fun invoke(plan: ElectricityPlan): Boolean
  }
  class RenameElectricityPlanUseCase(dataSource: ElectricityPlanDataSource, clock: Clock = Clock.System) {
      suspend operator fun invoke(id: String, name: String): Boolean
  }
  class DuplicateElectricityPlanUseCase(
      dataSource: ElectricityPlanDataSource,
      clock: Clock = Clock.System,
      newId: () -> String = ::randomElectricityId,
  ) {
      suspend operator fun invoke(id: String, name: String): ElectricityPlan?
  }
  class DeleteElectricityPlanUseCase(dataSource: ElectricityPlanDataSource) {
      suspend operator fun invoke(id: String)
  }
  ```

- **Rules:**
  - **Refresh:**
    1. Ask in English for Polish.
    2. Take `getCatalog(...).first()`.
    3. A non-empty success replaces the cache and returns `Success(Unit)`.
    4. An empty success leaves the cache alone and returns `Error(IllegalStateException(…))`.
       An empty catalog would make every saved element unknown.
    5. An error is passed through, and the cache is left alone.
  - **Create:**
    1. Normalize the name; null means null.
    2. Build `ElectricityPlan(id = newId(), name, createdAtMs = now, updatedAtMs = now)`.
    3. Insert it as not imported, and return it.
  - **Save:** `update(plan.copy(updatedAtMs = now))`. Plan 3 debounces the calls.
  - **Rename:**
    1. Normalize the name; null means false.
    2. Only a `Decoded` plan can be renamed. Anything else means false.
    3. `update(plan.copy(name = normalized, updatedAtMs = now))`.
  - **Duplicate:**
    1. Normalize the name; null means null.
    2. Only a `Decoded` source can be duplicated.
    3. Copy it with `id = newId()`, the new name and `createdAtMs = updatedAtMs = now`.
    4. Insert it as not imported. A copy is the player's own.
  - **Observe, Get and Delete** only delegate, so they have no tests of their own. Task 9's
    graph test resolves them.

- [ ] **Step 1: Write the fakes and the failing tests.**

  `ElectricityFakes.kt` holds four fakes:
  - **`FakePlanDataSource`:**
    - It keeps `plans: LinkedHashMap<String, Pair<PlanDecodeResult, Boolean>>`, mapping each
      id to its decode result and its imported flag.
    - `update` keeps the flag, and returns false when the id is missing.
    - `observePlans` returns a flow of the summaries.
    - `stored(id)` returns the decoded plan, if any.
  - **`FakeCatalogDataSource`:** `var cached: List<ElectricityComponent>`.
  - **`FakeCatalogRepository(var result)`:** records each `Language` it is asked for.
  - **`FixedClock(ms)`.**

  Tests use `runBlocking`, a `FixedClock(5_000)`, and ids from `listOf("id-1",
  "id-2").iterator()::next`.

  `ElectricityCatalogUseCasesTest`:

  | Test | Assertion |
  |---|---|
  | ``refresh asks in English for Polish`` | after `refresh(Language.POLISH)`, the repository's asked list is `[ENGLISH]` |
  | ``refresh replaces the cache with the download`` | cache `[andSwitch]`, download `[waterPump]` → `Success(Unit)`; cache is `[waterPump]` |
  | ``an empty download leaves the cache alone`` | download `[]` → `Result.Error`; cache still `[andSwitch]` |
  | ``a failed download leaves the cache alone`` | `Error(IllegalStateException("offline"))` → the same error back; cache still `[andSwitch]` |

  `ElectricityPlanUseCasesTest`:

  | Test | Assertion |
  |---|---|
  | ``create makes an empty plan with a fresh id and the clock's time`` | `create(" My  base ")` returns `ElectricityPlan(id = "id-1", name = "My base", createdAtMs = 5_000, updatedAtMs = 5_000)`; `plans["id-1"] == Decoded(it) to false` |
  | ``create refuses a blank name`` | `create("  ")` → null; nothing stored |
  | ``save stamps the time and keeps the rest`` | after inserting `p` (updated 1), save `p` with one element added → true; stored is that plan with `updatedAtMs = 5_000` |
  | ``save of a deleted plan reports false`` | false; nothing stored |
  | ``rename changes the name inside the stored plan`` | `rename("p", "  New ")` → true; stored name `New`, `updatedAtMs` 5 000 |
  | ``rename refuses a blank name`` | false; stored plan unchanged |
  | ``rename of a plan this app cannot read reports false`` | stored `NewerSchema(2)` → false |
  | ``duplicate copies the plan under a new id as the player's own`` | source `p` (imported, with an element and a wire) → returns the copy: id `id-1`, name `Copy`, times 5 000, the same elements and wires; `plans["id-1"].second == false`; `p` unchanged |
  | ``duplicate of an unknown plan is null`` | null; nothing stored |

- [ ] **Step 2: Run them and watch them fail.**

  Run: `./gradlew :shared:testAndroidHostTest --tests
  'pl.cuyer.rusthub.domain.usecase.electricity.*'`

  Expected: compilation fails, because the use cases are unresolved.

- [ ] **Step 3: Implement the nine use cases.**

- [ ] **Step 4: Run the tests and watch them pass.** Run the Step 2 command. Expected: BUILD
  SUCCESSFUL, 13 new tests plus Task 6's two.

- [ ] **Step 5: Commit.** Stage the twelve files by path. Message: `Feat: electricity catalog and
  plan use cases`.

---

### Task 9: Koin wiring and the docs

**Files:**
- Modify:
  - `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/di/KoinInitializer.kt` (`appModule`)
  - `docs/electricity-planner.md`
- Test:
  `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/presentation/di/ElectricityDependencyGraphTest.kt`

**Interfaces:**
- Consumes everything above.
- Produces the `appModule` bindings that Plan 3's view models resolve:

  ```kotlin
  singleOf(::ElectricityCatalogClientImpl) bind ElectricityCatalogRepository::class
  singleOf(::ElectricityCatalogDataSourceImpl) bind ElectricityCatalogDataSource::class
  singleOf(::ElectricityPlanDataSourceImpl) bind ElectricityPlanDataSource::class
  ```

  It also adds one `single { …UseCase(get()…) }` for each of the ten use cases, relying on the
  default clock and id generator.

- [ ] **Step 1: Write the failing graph test.**

  The test is `appModuleResolvesTheElectricityUseCasesAgainstOneDatabase`. It runs under
  Robolectric with the in-memory database of Task 4, shaped like
  `RestoreCredentialsDependencyGraphTest`.
  1. Build `koinApplication { modules(appModule, module { … }) }`. The extra module overrides:
     - `single<RustHubDatabase> { db }`;
     - `single { HttpClient(MockEngine { respondError(HttpStatusCode.ServiceUnavailable) }) }`;
     - `single<RemoteConfig> { mockk { every { getString(any()) } returns "" } }`.
  2. Create a plan named "Base" with `CreateElectricityPlanUseCase`.
  3. Assert that `ObserveElectricityPlansUseCase()().first().map { it.name } == listOf("Base")`.
  4. Assert that `RefreshElectricityCatalogUseCase()(Language.ENGLISH)` is a `Result.Error`.
  5. Assert that `GetElectricityRulesUseCase()() == ElectricityRules.Default`.
  6. Resolve the remaining six use cases with `koin.get`.
  7. Close the application and the database.

- [ ] **Step 2: Run it and watch it fail.**

  Run: `./gradlew :shared:testAndroidHostTest --tests
  'pl.cuyer.rusthub.presentation.di.ElectricityDependencyGraphTest'`

  Expected: FAIL with Koin's `NoDefinitionFoundException` for `CreateElectricityPlanUseCase`.

- [ ] **Step 3: Register the bindings in `appModule`,** next to the farming ones.

- [ ] **Step 4: Run it and watch it pass.** Run the Step 2 command. Expected: BUILD
  SUCCESSFUL.

- [ ] **Step 5: Write the docs.** Append `## 9. Catalog and storage` to
  `docs/electricity-planner.md`. Cite code paths and do not paste code.
  - **9.1 Source:**
    - `GET api.rusthub.me/items/io?language=…`, served by thedome's `getIoItems`;
    - items whose `io` is a non-empty object;
    - the localized name, with English as the fallback;
    - a one-hour cache per language and the partial index `items_io_short_name`;
    - Polish asks for English.
  - **9.2 Mapping:** the kind and direction tables, the drop rules, the kinds fallback,
    rounded rates, and the first of a repeated short name.
  - **9.3 Cache:**
    - `electricityComponentEntity` holds one JSON record per short name.
    - It is replaced in one transaction.
    - An empty download keeps the old cache.
    - The table is empty until the first download, which is Plan 3's empty state.
  - **9.4 Plans:**
    - the `electricityPlanEntity` columns;
    - the three decode results;
    - `coerceInputValues` for unknown colours and water sources;
    - a save is an UPDATE, so a deleted plan stays deleted;
    - the name rule (60 UTF-16 units, never half an emoji), which Plan 4's backend reuses.
  - **9.5 Rule overrides:**
    - `ELECTRICITY_RULES`, for example `{"Engine.framesPerSecond": 60,
      "water.barrel.maxStackSize": 20000}`;
    - keys are the `RuleKeys` names or `<shortName>.<field>`, and values are numbers only;
    - unknown keys, negatives and zero where the game value is positive are dropped;
    - overrides apply when a run starts.

- [ ] **Step 6: Commit.** Stage `KoinInitializer.kt`, the test and the doc by path. Message:
  `Feat: electricity planner data wiring`.

---

## Final checks

Run these after Task 9. Compare each output with its Expected line.

1. **The whole shared suite:** `./gradlew :shared:testAndroidHostTest`.
   Expected: BUILD SUCCESSFUL, with 0 failures in `shared/build/test-results/testAndroidHostTest/`.
   This includes the engine's 236 tests and the older migration and parity tests.
2. **iOS:** `./gradlew :shared:compileKotlinIosSimulatorArm64`. Expected: BUILD SUCCESSFUL.
3. **thedome:** `./gradlew test` in `~/Development/thedome`. Expected: BUILD SUCCESSFUL.
4. **Line lengths:** run `awk 'length > 100 { print FILENAME ":" FNR ": " length }'` over every
   file this plan touched in both repositories. Expected: no output, apart from lines that
   only multibyte characters push over.
5. **Ask the owner, without acting first:**
   - push RustHub `main`;
   - push thedome to `origin`;
   - deploy thedome to Heroku.

   Plan 3's device checks need `/items/io` to be live.
