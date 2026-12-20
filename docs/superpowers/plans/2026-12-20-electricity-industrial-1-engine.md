# Electricity Industrial 1 (Data and Engine) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The engine moves items between containers through conveyors, splitters and
combiners as the game does. Plans store conveyor filters and start contents. Container and
item data come from a new thedome endpoint and are cached offline.

**Architecture:**
- **Backend:** thedome adds `GET /items/storage`: the containers that take an adaptor and
  every item's stack size and category.
- **Cache:** the app keeps both lists in Room (version 39) and refreshes them after the io
  catalog.
- **Plans:** they gain `ElementSettings.conveyor` and `contents`. The codec writes schema 2
  only for plans with industrial content.
- **Engine:** it ports `IndustrialConveyor`, `FindContainerSource`, the industrial splitter
  and combiner, and a container node: an `IndustrialStorageAdaptor` over an item container.
  It runs the industrial job queue once per frame and reports transfers, container fill and
  Max events into readings and the forecast.
- **No UI changes:** the palette keeps industrial parts hidden. Industrial 2 builds the
  palette, sheets, tokens and log on this API.

**Tech Stack:**
- app: Kotlin Multiplatform, Room 3 (KMP), Ktor client, kotlinx.serialization, kotlin.test;
- thedome: Ktor server, MongoDB Kotlin driver, MockK.

**Spec:** `docs/superpowers/specs/2026-12-20-electricity-circuits-and-industrial-design.md`
(part B: B1–B3, B6's flag and reference circuits).

## Global Constraints

- **Where commits go:**
  - app: branch `feat/electricity-circuits-industrial` in the worktree
    `.claude/worktrees/electricity-circuits-industrial`, after the circuits plan;
  - thedome: branch `feat/items-storage` in its own worktree, cut from its `main`;
  - stage by explicit path;
  - never push, merge or deploy without the owner's OK.
- **Never stage:**
  - `.DS_Store`, `*.xcuserstate`, `iosApp/iosApp/InfoPlist.xcstrings`, `local.properties`;
  - the untracked `shared/schemas/pl.cuyer.rusthub.database.RustHubDatabase/34.json`;
  - in thedome: `local.properties`, `service-account.json`, `build/`, `out/`.
- **Code and commits:**
  - lines ≤ 100 characters, 4-space indent;
  - prefixes `Feat:` / `Fix:` / `Docs:` / `Chore:`;
  - messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **Engine conventions** are Plan 1's Global Constraints
  (`docs/superpowers/plans/2026-12-13-electricity-planner-1-engine.md`):
  - every game number is a rule key in `RuleKeys` and `ElectricityRules.Default`, citing its
    doc section;
  - the only randomness is `IoHost.random`;
  - game files never enter either repo. Doc §11 cites `File.cs` and member names and never
    pastes code. The decompiled source is
    `~/Development/rust-decompiled/258552-6773091159195243897/src`.
- **Component tasks (5–8)** run Plan 1's protocol ("How the component tasks run", lines
  117–142 of that plan), with doc §11 in place of §7:
  - a heading `### 11.N <GameClass>`;
  - the rule;
  - a rule-keys table (key, value, source, confidence);
  - the slot mapping;
  - a golden table whose rows are named for their tests.
- **The planner never splits a transfer across frames.** `industrialFrameBudgetMs` is server
  load, not a rule. Doc §11.6 says so.
- **Builds and tests** are allowed (memory "build and verify manually"):
  - app: `./gradlew :shared:testAndroidHostTest --tests '<class>'` and
    `./gradlew :shared:compileKotlinIosSimulatorArm64`;
  - thedome: `./gradlew test --tests '<class>'`.
- **Deploy order:** the endpoint should be live on Heroku before testers get an app build
  with Task 4. The app never depends on it (Review Focus 4).
- **Out of scope:** the editor, palette, sheets and board drawing. `PaletteTest`'s hidden list
  stays as it is.

## Review Focus

1. **A plan whose industrial parts were all removed.** It encodes as schema 1 again, so older
   apps open it.
   - Test: `a plan whose industrial parts were removed encodes as schema 1` (Task 2).
2. **Start contents that cannot fit:** a slot past the capacity, two stacks in one slot, an
   amount above the stack size, an item the furnace refuses. The container skips or clamps
   each as doc §11.1 says, and never throws.
   - Test: `start contents that do not fit are skipped or clamped` (Task 5).
3. **A pipe loop:** a conveyor's output led back through a splitter and a combiner into its
   own input, or one box as both source and destination. The walk ends, and the move does
   what the code does.
   - Test: `a pipe loop ends and follows the code` (Task 6).
4. **The storage download fails** (thedome not deployed yet, a 404, offline after the io
   download). The io refresh still succeeds and the planner works; only the storage lists
   stay empty.
   - Test: `a storage download failure leaves the catalog refresh successful` (Task 4).
5. **A plan with containers opened before the storage lists ever downloaded.** Each
   container is an `UNKNOWN_ELEMENT` problem, and the rest of the plan simulates.
   - Test: `a container without storage data is unknown and the rest still runs` (Task 6).

---

### Task 1: thedome `GET /items/storage`

Repository: `~/Development/thedome`. All paths below are under `src/`.

**Files:**
- Create: `main/kotlin/pl/cuyer/thedome/domain/items/ItemStorageSummary.kt`
- Modify: `main/kotlin/pl/cuyer/thedome/resources/Items.kt`
- Modify: `main/kotlin/pl/cuyer/thedome/services/ItemsService.kt`
- Modify: `main/kotlin/pl/cuyer/thedome/routes/ItemsEndpoint.kt`
- Modify: `main/kotlin/pl/cuyer/thedome/utils/RateLimiting.kt`: add `"/items/storage"` to
  `PUBLIC_READ_PATHS`
- Test: `test/kotlin/pl/cuyer/thedome/services/ItemsServiceTest.kt`
- Test: `test/kotlin/pl/cuyer/thedome/routes/ItemsEndpointTest.kt`
- Test: `test/kotlin/pl/cuyer/thedome/utils/RateLimitingTest.kt`

**Interfaces:**
- Produces the JSON field names that are the app's contract (Task 3):

```kotlin
@Serializable
data class StorageContainerSummary(
    val id: Long,
    @SerialName("short_name") val shortName: String? = null,
    val name: String? = null,
    val image: String? = null,
    val slots: Int? = null,
    @SerialName("adaptor_sockets") val adaptorSockets: Int? = null,
)

@Serializable
data class StorageItemSummary(
    val id: Long,
    @SerialName("short_name") val shortName: String? = null,
    val name: String? = null,
    val image: String? = null,
    @SerialName("stack_size") val stackSize: Int? = null,
    val categories: List<Category> = emptyList(),
)

/** `GET /items/storage`: adaptor containers and every item, unpaged. */
@Serializable
data class ItemsStorageResponse(
    val containers: List<StorageContainerSummary>,
    val items: List<StorageItemSummary>,
)

@Serializable
@Resource("/items/storage")
class ItemsStorage

// ItemsService
suspend fun getStorageItems(language: String): ItemsStorageResponse
```

- **Containers:** match `schema_version` 2 and `storage.storage_adaptor` true. `slots` and
  `adaptor_sockets` are projected from `$storage.slots` and `$storage.adaptor_sockets`.
- **Items:** match `schema_version` 2.
- **Both queries:**
  - sort by `short_name`, `id` before the projection;
  - the name comes from `localizedExpression(language, "name")`;
  - both lists are cached together per language for `IO_CACHE_TTL_MS`, as `getIoItems`
    caches.
- **The route:** answers like `get<ItemsIo>`, with `resolveContentLanguage` and
  `applyReferenceDataCache`.

- [ ] **Step 1: Write the failing tests:**
  - `getStorageItems returns adaptor containers and every item under the translated name`
    captures both pipelines, as the io test does:
    - the container pipeline renders `"storage.storage_adaptor": true`, `"$storage.slots"`,
      `"$storage.adaptor_sockets"` and `"$translations.de.name"`;
    - the item pipeline renders `"stack_size"`, `"categories"` and
      `"$translations.de.name"`;
    - in both, `$sort` comes before `$project`.
  - `getStorageItems keeps each language in memory for the ttl`: as the io TTL test, with
    two aggregations per miss.
  - `items storage endpoint is public and cacheable per language`: `GET
    /items/storage?language=de` gives 200, `Cache-Control` `public, max-age=3600,
    stale-while-revalidate=86400`, and `service.getStorageItems("de")` was called.
  - `items storage is a public read path`: `globalRateKey("/items/storage", null, "1.1.1.1")`
    is `"ip:1.1.1.1"`.
- [ ] **Step 2: Run them.**
  - Run: `./gradlew test --tests '*ItemsServiceTest' --tests '*ItemsEndpointTest' --tests
    '*RateLimitingTest'`.
  - Expected: FAIL to compile.
- [ ] **Step 3: Implement** the summaries, the resource, the service method, the route and the
  path.
- [ ] **Step 4: Run the three classes, then `./gradlew test`.** Expected: PASS.
- [ ] **Step 5: Commit in thedome.**
  `Feat: GET /items/storage for the electricity planner's industrial parts`
- [ ] **Step 6: Note the facts Task 5's fixture needs.** After the owner deploys, read them
  from `https://api.rusthub.me/items/storage?language=en`. Until then, read them from the
  app's item details (`/items/details`).
  - `slots` of `box.wooden`, `box.wooden.large`, `furnace` and `furnace.large`;
  - `stack_size` and category of wood, stones, metal.ore, sulfur.ore, hq.metal.ore,
    metal.fragments, sulfur, metal.refined, charcoal and scrap.

### Task 2: Plan model and the schema rule

All app paths are under `shared/src/commonMain/kotlin/pl/cuyer/rusthub/`, tests under
`shared/src/commonTest/kotlin/pl/cuyer/rusthub/`.

**Files:**
- Create: `domain/model/electricity/IndustrialParts.kt`
- Modify: `domain/model/electricity/ElectricityPlan.kt`
- Modify: `domain/model/electricity/ElectricityPlanCodec.kt`
- Test: `domain/model/electricity/ElectricityPlanCodecTest.kt`

**Interfaces:**
- Produces:

```kotlin
@Serializable
enum class ConveyorMode { ANY, ALL, EXCEPT }

/** One conveyor filter: exactly one of [item] (a short name) or [category] (the game's
 *  ItemCategory name). Each limit is 0 for none. */
@Immutable
@Serializable
data class ConveyorFilter(
    val item: String? = null,
    val category: String? = null,
    val maxInDestination: Int = 0,
    val buffer: Int = 0,
    val keepInSource: Int = 0,
)

@Immutable
@Serializable
data class ConveyorSettings(
    val mode: ConveyorMode = ConveyorMode.ANY,
    val filters: List<ConveyorFilter> = emptyList(),
)

/** One stack: start contents in a plan, live contents in a reading. */
@Immutable
@Serializable
data class SlotStack(val slot: Int, val item: String, val amount: Int)

// ElementSettings gains, after startLevelPercent:
//     val conveyor: ConveyorSettings? = null,
//     val contents: List<SlotStack> = emptyList(),

/** Which game rules a container follows (doc §11.1). */
enum class ContainerRules { PLAIN, FURNACE, LARGE_FURNACE }

object IndustrialParts {
    const val CONVEYOR = "industrial.conveyor"
    const val SPLITTER = "industrial.splitter"
    const val COMBINER = "industrial.combiner"
    const val ADAPTOR = "storageadaptor"

    /** Stage 1's containers. Every other adaptor container stays out (spec B1). */
    val containers: Map<String, ContainerRules> = mapOf(
        "box.wooden" to ContainerRules.PLAIN,
        "box.wooden.large" to ContainerRules.PLAIN,
        "furnace" to ContainerRules.FURNACE,
        "furnace.large" to ContainerRules.LARGE_FURNACE,
    )

    /** The short names that make a plan schema 2: the three parts and the containers. */
    val shortNames: Set<String>
}

/**
 * 2 when the plan holds an industrial part, a wire of kind INDUSTRIAL, or conveyor
 * settings or contents on any element; otherwise 1.
 */
fun ElectricityPlan.requiredSchema(): Int
```

- `ElectricityPlan.CURRENT_SCHEMA` becomes 2.
- `ElectricityPlanCodec.encode(plan)` encodes `plan.copy(schemaVersion =
  plan.requiredSchema())`.
- `decode` is unchanged: it accepts 1 and 2 and refuses anything above.

- [ ] **Step 1: Write the failing tests** in `ElectricityPlanCodecTest`:
  - `a plan without industrial content encodes as schema 1`: a plan with one `ceilinglight`;
    the JSON contains `"schemaVersion":1`.
  - `a conveyor makes a plan schema 2`, `a pipe makes a plan schema 2` and `start contents
    make a plan schema 2`: each holds one such thing and encodes `"schemaVersion":2`.
  - `a plan whose industrial parts were removed encodes as schema 1`:
    1. Decode a schema 2 JSON holding a conveyor, a box and a pipe.
    2. Remove those elements and the wire.
    3. Encode it: `"schemaVersion":1`.
  - `industrial settings round-trip and omit defaults`:
    - setup: an element with `ConveyorSettings(EXCEPT, listOf(ConveyorFilter(item =
      "metal.ore", maxInDestination = 1000)))` and `contents = listOf(SlotStack(0, "wood",
      1000))`;
    - the JSON has no `"buffer"`, no `"keepInSource"` and no `"category"`;
    - decoding it gives the plan back with `schemaVersion` 2.
  - `thirty full large boxes stay under the sync cap`: 30 `box.wooden.large` elements, each
    with 48 `SlotStack(slot, "metal.fragments", 1000)`. The encoded UTF-8 size is below
    262 144 bytes (thedome's `MAX_PLAN_BYTES`).
  - The existing test for a newer schema runs against `CURRENT_SCHEMA + 1`; check it still
    does.
- [ ] **Step 2: Run them.**
  - Run: `./gradlew :shared:testAndroidHostTest --tests '*ElectricityPlanCodecTest'`.
  - Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run the codec tests, then the whole shared suite.**
  - Run: `./gradlew :shared:testAndroidHostTest`.
  - Expected: PASS. Fix any test that pinned `CURRENT_SCHEMA` 1 by asking what it meant:
    "the plan's written version" now comes from `requiredSchema()`.
- [ ] **Step 5: Commit.** `Feat: conveyor filters and start contents in electricity plans`

### Task 3: Storage catalog download

**Files:**
- Create: `domain/model/electricity/StorageCatalog.kt`
- Create: `data/network/electricity/model/ElectricityStorageDto.kt`
- Create: `data/network/electricity/mapper/ElectricityStorageMapper.kt`
- Modify: `domain/repository/electricity/ElectricityCatalogRepository.kt`
- Modify: `data/network/electricity/ElectricityCatalogClientImpl.kt`
- Test: `data/network/electricity/ElectricityStorageMapperTest.kt`

**Interfaces:**
- Consumes: Task 1's JSON.
- Produces:

```kotlin
@Immutable
data class StorageContainer(
    val shortName: String,
    val name: String,
    val iconUrl: String?,
    val slots: Int,
    val adaptorSockets: Int,
)

@Immutable
data class StorageItem(
    val shortName: String,
    val name: String,
    val iconUrl: String?,
    val stackSize: Int,
    /** The game's ItemCategory name; null when thedome's category has none. */
    val category: String?,
)

@Immutable
data class StorageCatalog(
    val containers: Map<String, StorageContainer> = emptyMap(),
    val items: Map<String, StorageItem> = emptyMap(),
) {
    val isEmpty: Boolean get() = containers.isEmpty() || items.isEmpty()

    companion object {
        val Empty = StorageCatalog()
    }
}

fun ElectricityStorageResponseDto.toStorageCatalog(): StorageCatalog

// ElectricityCatalogRepository gains, served from httpClient.get("items/storage"):
fun getStorageCatalog(language: Language): Flow<Result<StorageCatalog>>
```

**Mapper rules:**
- An entry without a short name is dropped. So is a container without slots, or with 0.
- `adaptorSockets` null becomes 1.
- `name` null becomes the short name.
- `stackSize` null or below 1 becomes 1 (spec, Left to the builder).
- The category is the first of `categories`, mapped to the game's `ItemCategory` name:
  - Weapons → Weapon, Ammo → Ammunition, Clothes → Attire, Tools → Tool,
    Components → Component;
  - Fun, Items, Food, Medical, Electrical, Construction, Resources, Misc and Traps keep their
    names;
  - World, Uncategorized and any other value give null.

- [ ] **Step 1: Write the failing tests:**
  - `a container needs a short name and slots`;
  - `a missing stack size counts as one`;
  - `thedome categories map to the game's category names`, one assertion per name above,
    plus `World` → null;
  - `names fall back to the short name`.
- [ ] **Step 2: Run them.**
  - Run: `--tests '*ElectricityStorageMapperTest'`.
  - Expected: FAIL.
- [ ] **Step 3: Implement** the model, DTOs, mapper and client method.
- [ ] **Step 4: Run them.** Expected: PASS.
- [ ] **Step 5: Commit.** `Feat: download the electricity storage lists`

### Task 4: Storage catalog cache (Room 39)

**Files:**
- Modify: `shared/src/commonMain/kotlin/database/RoomEntities.kt`
- Modify: `database/RustHubDatabase.kt` (both entities, `version = 39`, the DAO accessor)
- Modify: `database/RustHubDaos.kt`
- Modify: `database/RustHubMigrations.kt`
- Modify: `shared/src/androidMain/kotlin/pl/cuyer/rusthub/data/local/DatabaseDriverFactory.android.kt`
- Modify: `shared/src/iosMain/kotlin/pl/cuyer/rusthub/data/local/DatabaseDriverFactory.ios.kt`
- Create (generated by the build, committed): `shared/schemas/pl.cuyer.rusthub.database.RustHubDatabase/39.json`
- Create: `data/local/electricity/StorageRecord.kt`
- Create: `data/local/electricity/ElectricityStorageCatalogDataSourceImpl.kt`
- Create: `domain/repository/electricity/local/ElectricityStorageCatalogDataSource.kt`
- Create: `domain/usecase/electricity/RefreshElectricityStorageCatalogUseCase.kt`
- Create: `domain/usecase/electricity/ObserveElectricityStorageCatalogUseCase.kt`
- Modify: `domain/usecase/electricity/RefreshElectricityCatalogUseCase.kt`
- Modify: `presentation/di/KoinInitializer.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/database/Room38To39MigrationTest.kt`
- Test: `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/database/Room38To39SchemaParityTest.kt`
- Test: `domain/usecase/electricity/RefreshElectricityCatalogUseCaseTest.kt`

**Interfaces:**
- Consumes: Task 3.
- Produces:

```kotlin
@Entity(tableName = "electricityContainerEntity")
data class ElectricityContainerEntity(@PrimaryKey val short_name: String, val payload: String)

@Entity(tableName = "electricityItemEntity")
data class ElectricityItemEntity(@PrimaryKey val short_name: String, val payload: String)

object Room38To39Migration : Migration(38, 39)

interface ElectricityStorageCatalogDataSource {
    /** Both cached lists; empty until the first download. */
    fun observeStorage(): Flow<StorageCatalog>

    /** Swaps both lists in one transaction. */
    suspend fun replaceStorage(catalog: StorageCatalog)
}

class RefreshElectricityStorageCatalogUseCase(
    repository: ElectricityCatalogRepository,
    dataSource: ElectricityStorageCatalogDataSource,
) {
    suspend operator fun invoke(language: Language): Result<Unit>
}

class ObserveElectricityStorageCatalogUseCase(dataSource: ElectricityStorageCatalogDataSource) {
    operator fun invoke(): Flow<StorageCatalog>
}

// RefreshElectricityCatalogUseCase gains a third constructor parameter:
//     private val refreshStorage: RefreshElectricityStorageCatalogUseCase,
```

**Rules:**
- **Rows:** a `StorageRecord` is the cache's own row format, as `ComponentRecord` is. A row
  this version cannot read drops out.
- **The migration:** it only creates the two tables, with SQL equal to 39.json's.
- **`RefreshElectricityStorageCatalogUseCase`:** Polish asks for English, as the io refresh
  does. A download with `isEmpty` is an error and keeps the old copy.
- **`RefreshElectricityCatalogUseCase`:** after its io swap succeeds, it runs
  `refreshStorage(language)` and ignores that result. It returns the io result as before.
  Industrial 2's retry calls `RefreshElectricityStorageCatalogUseCase` itself.
- **Koin:** the data source is a `singleOf … bind`, like `ElectricityCatalogDataSourceImpl`.
  The use cases are singles next to `RefreshElectricityCatalogUseCase`.

- [ ] **Step 1: Write the failing tests:**
  - `Room38To39MigrationTest`, following `Room37To38MigrationTest`'s shape:
    - `bothStorageTablesStartEmpty`;
    - `existingComponentsSurvive`: one `electricityComponentEntity` row, inserted at 38, is
      read back after the migration.
  - `Room38To39SchemaParityTest`: copy `Room37To38SchemaParityTest` for the two new tables
    against 39.json.
  - `RefreshElectricityCatalogUseCaseTest`, with fakes for the repository and both data
    sources:
    - `a storage download failure leaves the catalog refresh successful`: io Success, storage
      Error → `Result.Success`, storage data source untouched;
    - `an empty storage download keeps the old copy`;
    - `polish asks for the english storage lists`;
    - `an io failure skips the storage download`.
- [ ] **Step 2: Run them.**
  - Run: `--tests '*Room38To39*'` and `--tests '*RefreshElectricityCatalogUseCaseTest'`.
  - Expected: FAIL.
- [ ] **Step 3: Implement.** The first build writes 39.json; check it holds both tables.
- [ ] **Step 4: Run the tests, the whole shared suite and the iOS compile.**
  - Run: the tests above, `./gradlew :shared:testAndroidHostTest` and
    `./gradlew :shared:compileKotlinIosSimulatorArm64`.
  - Expected: PASS and BUILD SUCCESSFUL.
- [ ] **Step 5: Commit**, staging 39.json by path.
  `Feat: cache the electricity storage lists offline (Room 39)`

### Task 5: Items in containers

**Files:**
- Modify: `data/electricity/engine/EntitySpec.kt`
- Modify: `data/electricity/engine/Simulation.kt` (create, build and copy pass `storage`)
- Modify: `domain/usecase/electricity/ElectricitySimulationSession.kt`
- Modify: `domain/usecase/electricity/StartElectricitySimulationUseCase.kt`
- Create: `data/electricity/engine/industrial/ItemContainer.kt`
- Create: `data/electricity/engine/industrial/OvenAccept.kt`
- Modify: `domain/model/electricity/ElectricityRules.kt` (`RuleKeys` and `Default`)
- Modify: `docs/electricity-planner.md` (a new §11 with its intro, and §11.1)
- Create (test fixture): `data/electricity/TestStorage.kt`
- Test: `data/electricity/industrial/ItemContainerTest.kt`

**Interfaces:**
- Consumes: Tasks 2 and 3.
- Produces:

```kotlin
data class EntitySpec(
    val element: PlacedElement,
    val component: ElectricityComponent,
    val rules: ElectricityRules,
    val storage: StorageCatalog = StorageCatalog.Empty,
)

// Simulation.create(plan, catalog, rules, factory = IoEntityFactory::create,
//     storage: StorageCatalog = StorageCatalog.Empty)
// ElectricitySimulationSession(plan, catalog, rules, storage = StorageCatalog.Empty)
// StartElectricitySimulationUseCase.invoke(plan, catalog, rules, storage = StorageCatalog.Empty)

/** BaseOven's fuelSlots, inputSlots and outputSlots (doc §11.1). */
data class OvenSlots(val fuel: Int, val input: Int, val output: Int)

/** ItemContainer and Item.MoveToContainer for one container (doc §11.1). */
class ItemContainer(
    val capacity: Int,
    /** Null for plain storage. */
    val oven: OvenSlots?,
    private val items: Map<String, StorageItem>,
) {
    /** The item's stack size; 1 when the item list does not know it. */
    fun stackSize(item: String): Int

    /** BaseOven.GetAllowedSlots for ovens, every slot for plain storage; null = refused. */
    fun allowedSlots(item: String): IntRange?

    /** Moves up to [amount] into [range] by the game's stacking rules; returns what moved. */
    fun insert(item: String, amount: Int, range: IntRange): Int

    /** Takes up to [amount] from [slot]; returns what was taken. */
    fun remove(slot: Int, amount: Int): Int

    fun stacks(): List<SlotStack>
    val usedSlots: Int
    fun fillPercent(): Int

    /** Start contents, with doc §11.1's skip and clamp rules. */
    fun load(start: List<SlotStack>)

    fun copyFrom(source: ItemContainer)
}

object OvenAccept {
    val fuel: Set<String>   // wood
    val input: Set<String>  // metal.ore, sulfur.ore, hq.metal.ore
    val output: Set<String> // metal.fragments, sulfur, metal.refined, charcoal
}
```

**Rule keys** (§11.1):
- `furnace.fuelSlots` 1, `furnace.inputSlots` 2, `furnace.outputSlots` 3. These are medium
  confidence: `BaseOven.InputSlotRange` (0, 2) and `OutputSlotRange` (3, 5) with the catalog's
  slot count.
- `furnace.large.fuelSlots`, `furnace.large.inputSlots`, `furnace.large.outputSlots`:
  - fuel plus input is 7 and output is 10, from the ranges (0, 6) and (7, 16);
  - the split between fuel and input comes from an outside source, at low confidence;
  - check the total against the catalog's slots and say so in §11.1.

**What the planner leaves out:** `IsMaterialInput` accepts any cookable whose temperature
range holds the oven's, and the game cooks more than three ores (empty cans, for example).
§11.1 records that `OvenAccept` is the spec's stage 1 list, at low confidence, and that stage 2
replaces it with catalog data.

**`TestStorage` fixture:** `object TestStorage { val catalog: StorageCatalog }`. It holds the
four containers and the ten items from Task 1 Step 6, with their real slots, stack sizes and
categories. `simOf` gains `storage: StorageCatalog = TestStorage.catalog`.

- [ ] **Step 1: Write the new §11 intro and §11.1.**
  - The intro covers: scope (stage 1), the item facts' source, the container node, and the
    rule that the planner never splits a transfer.
  - §11.1 ports `ItemContainer` and `Item.MoveToContainer` (stacking onto the same item,
    then the first free slot, `MaxStackable`, `maxStackSize`) and
    `BaseOven.GetAllowedSlots`.
  - Golden rows:
    - `an item stacks onto its own stack before taking a free slot`;
    - `a full stack spills into the next free slot in range`;
    - `insert stops at the end of the range and returns what fit`;
    - `a furnace takes wood only in its fuel slot`;
    - `a furnace takes ore only in its input slots and refuses stones`;
    - `a furnace takes metal fragments only in its output slots`;
    - `an item the list does not know stacks to one`;
    - `fill counts used slots of all slots`;
    - `start contents that do not fit are skipped or clamped`:
      - a slot at or past the capacity is skipped;
      - a second stack in one slot is skipped;
      - an amount of 0 or less is skipped;
      - an amount above the stack size is clamped to it;
      - an item the oven refuses in that slot is skipped.
- [ ] **Step 2: Write one failing test per row** in `ItemContainerTest`.
- [ ] **Step 3: Run them.**
  - Run: `--tests '*ItemContainerTest'`.
  - Expected: FAIL.
- [ ] **Step 4: Implement.** Add `storage` to `EntitySpec`, `Simulation`, the session and the
  use case, with `Empty` defaults so existing callers compile unchanged. Add the keys.
- [ ] **Step 5: Run the engine suite.**
  - Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.data.electricity.*'`.
  - Expected: PASS.
- [ ] **Step 6: Commit.** `Feat: item containers for the electricity engine`

### Task 6: Container node, splitter, combiner and the walk through pipes

**Files:**
- Modify: `domain/model/electricity/IndustrialParts.kt` (`containerComponents`)
- Create: `data/electricity/engine/entity/IndustrialStorageAdaptor.kt`
- Create: `data/electricity/engine/industrial/ContainerSearch.kt`
- Modify: `data/electricity/engine/IoEntityFactory.kt`
- Modify: `data/electricity/CatalogFixtures.kt` (test)
- Modify: `data/electricity/engine/NetworkBuildTest.kt` (test)
- Modify: `docs/electricity-planner.md` (§11.2, §11.3)
- Test: `domain/model/electricity/IndustrialPartsTest.kt`
- Test: `data/electricity/industrial/StorageAdaptorTest.kt`
- Test: `data/electricity/industrial/ContainerSearchTest.kt`

**Interfaces:**
- Consumes: Task 5.
- Produces:

```kotlin
// IndustrialParts
/**
 * Each allow-listed container in [storage] as a placeable part: the container's short name,
 * name and icon, with the adaptor's ports and consumption from [catalog]. Empty when the
 * catalog has no `storageadaptor`.
 */
fun containerComponents(
    storage: StorageCatalog,
    catalog: Map<String, ElectricityComponent>,
): List<ElectricityComponent>

/** The container node: IndustrialStorageAdaptor over the container it sits on. */
class IndustrialStorageAdaptor(spec: EntitySpec) : IoEntity(spec) {
    val container: ItemContainer
    /** IIndustrialStorage.InputSlotRange: where conveyors put items. */
    fun inputSlotRange(): IntRange
    /** IIndustrialStorage.OutputSlotRange: where conveyors take items from. */
    fun outputSlotRange(): IntRange
}

/** IOEntity.ContainerInputOutput: a storage found through pipes, and the stack size a move
 *  to it may take. */
data class ContainerInputOutput(val storage: IndustrialStorageAdaptor, val maxStackSize: Int)

/** IOEntity.FindContainerSource. */
fun IoEntity.findContainerSource(
    found: MutableList<ContainerInputOutput>,
    depth: Int,
    input: Boolean,
    maxStackSize: Int,
)
```

Further parameters of the game method (`ignoreEntity`, `parentId`) are added as the port needs
them.

**Factory registration:**
- `industrial.splitter` and `industrial.combiner` → `::IoEntity`. They are plain IO entities
  in the game; there is no class for them.
- Each `IndustrialParts.containers` key → `IndustrialStorageAdaptor`, but only when
  `spec.storage.containers` holds it. Otherwise the factory returns null, giving
  `UNKNOWN_ELEMENT`.

**Traps:**
- **`ioType`:** the adaptor's first catalog port is industrial, so the default would make
  its `ioType` INDUSTRIAL and its Power In would never act. Override `ioType` to ELECTRIC.
  The main power input is "Power In".
- **The adaptor's 1 rW** is `IOEntity`'s default `ConsumptionAmount`. It comes from the
  catalog like every part's consumption, so it needs no rule key. The spec listed one; this
  is the planner's correction, also made in the spec.

**Slot mapping:**
- container node: inputs 0 "Industrial In", 1 "Power In"; outputs 0 "Industrial Out", 1
  "Passthrough";
- splitter: input 0 "Industrial In"; outputs 0–2 "Industrial Out 1–3";
- combiner: inputs 0–2 "Industrial In 1–3"; output 0 "Industrial Out".

**Fixtures:**
- `CatalogFixtures` gets the real rows of `storageadaptor`, `industrial.conveyor`,
  `industrial.splitter` and `industrial.combiner`, from the catalog export
  `~/Development/rust-decompiled/catalog/items-io.json`. The real conveyor row replaces the
  synthetic `industrialConveyor`.
- `CatalogFixtures.all` also holds the four container parts from `containerComponents`.
- `NetworkBuildTest`'s `hidden components are not built` uses a new synthetic industrial-only
  `hopper` row instead of the conveyor.

- [ ] **Step 1: Write §11.2 and §11.3.**
  - **§11.2 `IndustrialStorageAdaptor` and the container node:**
    - covers: consumption, passthrough, slot ranges by the parent (`BaseOven`, plain storage
      `0..capacity-1`), the allow-list with the game rule behind each entry, and why lockers
      and drop boxes wait;
    - golden rows:
      - `the adaptor needs 1 rW and passes the rest through`;
      - `an adaptor on a box offers every slot both ways`;
      - `an adaptor on a furnace takes in through fuel and input and gives out from its
        outputs`;
      - `a container without storage data is unknown and the rest still runs`.
  - **§11.3 `FindContainerSource`:**
    - golden rows:
      - `a conveyor finds the box on its input pipe`;
      - `a splitter divides the stack size by its connected outputs`;
      - `the walk passes combiners and splitters and stops at a conveyor`;
      - `a storage is found at most twice`;
      - `the walk stops at depth 32 and at 32 storages`;
      - `a pipe loop ends and follows the code`.
    - The limits (depth 32, 32 found, twice each) are rule keys.
- [ ] **Step 2: Write the failing tests:** one per row, plus in `IndustrialPartsTest`:
  - `containers carry the adaptor's ports and consumption under their own name and icon`;
  - `no adaptor in the catalog means no containers`;
  - `only allow-listed containers become parts`.
- [ ] **Step 3: Run them.**
  - Run: `--tests '*IndustrialPartsTest' --tests '*StorageAdaptorTest' --tests
    '*ContainerSearchTest'`.
  - Expected: FAIL.
- [ ] **Step 4: Implement, register and add the keys.**
- [ ] **Step 5: Run the engine suite and `PaletteTest`.** Expected: PASS, with containers
  still hidden from the palette.
- [ ] **Step 6: Commit.** `Feat: container node and the walk through industrial pipes`

### Task 7: The conveyor and the industrial queue

**Files:**
- Create: `data/electricity/engine/entity/IndustrialConveyor.kt`
- Modify: `data/electricity/engine/IoHost.kt`
- Modify: `data/electricity/engine/IoEntity.kt`
- Modify: `data/electricity/engine/Simulation.kt`
- Modify: `data/electricity/engine/IoEntityFactory.kt`
- Modify: `domain/model/electricity/SimulationResults.kt` (`ItemTransfer`)
- Modify: `domain/model/electricity/ElectricityRules.kt`
- Modify: `docs/electricity-planner.md` (§11.4–§11.6)
- Test: `data/electricity/industrial/IndustrialConveyorTest.kt`

**Interfaces:**
- Consumes: Tasks 5 and 6.
- Produces:

```kotlin
// IoHost gains:
/** IndustrialEntity.Queue.Add: [entity]'s job runs once at this frame's industrial step. */
fun enqueueIndustrial(entity: IoEntity)

/** One conveyor move, for the transfer log. */
fun recordTransfer(transfer: ItemTransfer)

// IoEntity gains:
/** IndustrialEntity.RunJob. */
open fun runIndustrialJob() {}

@Immutable
data class ItemTransfer(
    val gameSeconds: Double,
    val conveyorId: String,
    val fromId: String,
    val toId: String,
    val item: String,
    val amount: Int,
)

// Simulation gains, like events and takeEvents:
//     val transfers: List<ItemTransfer>
//     fun takeTransfers(): List<ItemTransfer>
```

**The port:**
- **Slot mapping:** inputs 0 "Industrial Input", 1 "Power In", 2 "Turn On", 3 "Turn Off";
  outputs 0 "Industrial Output", 1 "Passthrough", 2 "Filter Fail", 3 "Filter Pass".
- **`ioType`** is overridden to ELECTRIC, as on the adaptor.
- **On and off:** the On flag comes from power, Turn On and Turn Off, as `IndustrialConveyor`
  sets it.
- **Moves:**
  - while on, a move is scheduled every `Server.conveyorMoveFrequency`. Use the random spread
    if it is found in `FacepunchBehaviour`; otherwise use exact intervals at medium confidence
    (spec B3);
  - a move enqueues the conveyor on the industrial queue;
  - `Simulation.stepFrame` runs the queue once per frame, at the point in the frame the game
    runs it relative to the IO queues. §11.6 cites where that order comes from.
- **`RunConveyor`, member by member:**
  - the filter lookups by mode;
  - `CheckIfAnyInputPassesFilters`;
  - per destination, each passing stack moves `Min(MaxStackSizePerMove, stackable) /
    destination count`;
  - Max in destination for Any and All;
  - Keep in source (`MinAmountInInput`);
  - Buffer, with its active buffers (`IndustrialFilterBuffer`, `GetBufferRemainingForFilter`,
    `DeductBufferRemaining`, `ClearBufferForFilter`);
  - `QuickIndustrialPreCheck`, splitting, and `MoveToContainer` within the destination's
    input range.
- **Outputs:** Filter Pass and Filter Fail follow `UpdateFilterPassthroughs`.
- **Filters:** the conveyor clamps each limit as the game's filter RPC clamps it, citing
  the RPC in §11.4. A filter with both or neither of item and category matches nothing, and
  so does one naming an item the list does not know. A category filter matches
  `StorageItem.category`, at low confidence until the in-game check (Task 9).
- **The 12-stack cap:** `maxItemStacksMovedPerTickIndustrial` is kept as decompiled, so it
  never binds. A test pins that.

**Rule keys** (§11.4):
- `IndustrialConveyor.MaxStackSizePerMove` 128;
- `IndustrialConveyor.MAX_FILTER_SIZE` 30: filters past it are ignored;
- `Server.conveyorMoveFrequency` 5;
- `Server.maxItemStacksMovedPerTickIndustrial` 12;
- the move's random spread, if modelled.

- [ ] **Step 1: Write §11.4 `IndustrialConveyor`, §11.5 (the splitter and combiner as plain
  entities, already registered) and §11.6 (the industrial queue, its order, and the no-split
  ruling).** §11.4 golden rows:
  - `a conveyor without power moves nothing`;
  - `a powered conveyor moves 128 of a stack every 5 s`: box to box with Any and no filters,
    one stack of 1000 metal.ore; 128 after the first move, 256 after the second;
  - `turn off stops the moves and turn on resumes them`;
  - `a splitter to two furnaces divides each move`;
  - `max in destination stops a flow at the limit`;
  - `buffer waits for its amount and keep in source leaves that much behind`;
  - `all mode moves only when every filter passes`;
  - `except mode moves everything but the filters`;
  - `a full destination keeps the items in the source`;
  - `a furnace refuses stones and they stay in the box`;
  - `filter pass and filter fail follow what the filters see`;
  - `the twelve-stack cap never binds as decompiled`: 20 stacks move in one run;
  - `a filter on an unknown item matches nothing`;
  - `filter limits are clamped as the game clamps them`;
  - `a category filter matches the item's category`;
  - `moves run on the industrial queue in the game's order`.
- [ ] **Step 2: Write one failing test per row.** Each test name is its row's name.
- [ ] **Step 3: Run them.**
  - Run: `--tests '*IndustrialConveyorTest'`.
  - Expected: FAIL.
- [ ] **Step 4: Implement, register `industrial.conveyor`, and add the keys.**
- [ ] **Step 5: Run the engine suite.** Expected: PASS.
- [ ] **Step 6: Commit.** `Feat: the industrial conveyor in the electricity engine`

### Task 8: Events, readings, forecast and replay

**Files:**
- Modify: `domain/model/electricity/SimulationResults.kt`
- Modify: `data/electricity/engine/IoHost.kt` (`emit` gains two optional parameters)
- Modify: `data/electricity/engine/IoEntity.kt`
- Modify: `data/electricity/engine/Simulation.kt` (readings, `LIMIT_REACHED` logging)
- Modify: `data/electricity/engine/ForecastRunner.kt`
- Modify: `data/electricity/engine/entity/IndustrialStorageAdaptor.kt`
- Modify: `data/electricity/engine/entity/IndustrialConveyor.kt` (both: `copyStateFrom`,
  readings, levels)
- Modify: `docs/electricity-planner.md` (§11.7)
- Test: `data/electricity/industrial/IndustrialResultsTest.kt`
- Test: `data/electricity/engine/EnginePerformanceTest.kt`
- Modify (test): `data/electricity/PerformancePlan.kt`

**Interfaces:**
- Consumes: Task 7.
- Produces:

```kotlin
// SimulationEventType gains LIMIT_REACHED. SimulationEvent gains, last and defaulted:
//     val relatedId: String? = null,   // LIMIT_REACHED: the destination container
//     val filterIndex: Int? = null,    // LIMIT_REACHED: the filter, in the conveyor's list
// IoHost.emit(entity, type, relatedId: String? = null, filterIndex: Int? = null)

@Immutable
data class ItemAmount(val item: String, val amount: Int)

enum class ConveyorIdle {
    NO_POWER, OFF, NO_SOURCE, NO_DESTINATION, NOTHING_MATCHES, DESTINATION_FULL,
    LIMIT_REACHED,
}

@Immutable
data class ConveyorReading(val lastMoved: List<ItemAmount>, val idle: ConveyorIdle?)

// ElementReading gains, last and defaulted:
//     val contents: List<SlotStack>? = null,       // containers only
//     val conveyor: ConveyorReading? = null,       // conveyors only
// IoEntity gains open fun contents(): List<SlotStack>? = null and
// open fun conveyorReading(): ConveyorReading? = null, which reading() copies in.

@Immutable
data class LimitForecast(
    val conveyorId: String,
    val destinationId: String,
    val filterIndex: Int,
    val atSeconds: Double,
)

// ForecastResult gains, last and defaulted:
//     val limits: List<LimitForecast> = emptyList()
```

**Rules:**
- **Containers** return `levelPercent() = fillPercent()`. The existing watch then logs FULL
  and EMPTY, and the forecast's `storages` gets each container's first empty and full time
  with no new code. `PlanTotals` stays batteries and water only.
- **`LIMIT_REACHED`** is logged once when a filter's Max in destination first stops a move to
  that destination. It is logged again only after a move under that filter to that
  destination has happened since.
- **`ConveyorReading`:** `lastMoved` sums the last run's transfers by item. `idle` is null
  after a run that moved something; otherwise it is the first reason that applies, in enum
  order.
- **The forecast** records the first `LIMIT_REACHED` per (conveyor, destination, filter) as
  a `LimitForecast`. It discards the transfers.
- **`copyStateFrom`** copies container stacks, active buffers, the last run and the filter
  outputs' state. A copy carries `storage`.

- [ ] **Step 1: Write §11.7 (events, readings, forecast).** Its golden rows:
  - `each move is one transfer record`;
  - `a container that fills logs full and one that empties logs empty`;
  - `max in destination logs limit reached once until a move happens again`;
  - `a container reading carries its contents and fill`;
  - `a conveyor reading says what it moved last run or why it is idle`: one case per
    `ConveyorIdle` value;
  - `the forecast records when containers empty or fill and when each max is reached`;
  - `a replay after a day equals the live run`: copy at 0, run both 24 h with the same
    actions, and compare the contents of every container. Use the existing copy rigs in
    `CopyRigs.kt`.
- [ ] **Step 2: Write the failing tests:** one per row, plus in `EnginePerformanceTest`:
  - `forecast of a hundred elements with ten conveyors over one day is fast`;
  - it uses `hundredElementsIndustrialPlan()` in `PerformancePlan.kt`: ten box → conveyor →
    box chains (each source box 12 full stacks, 30 elements in all) plus 70 elements of the
    existing plan's mix, with each conveyor's Power In wired from that mix's sources;
  - after the same warm-up, the forecast takes under 200 ms, the existing budget.
- [ ] **Step 3: Run them.**
  - Run: `--tests '*IndustrialResultsTest' --tests '*EnginePerformanceTest'`.
  - Expected: FAIL.
- [ ] **Step 4: Implement.**
- [ ] **Step 5: Run the whole shared suite and the iOS compile.** Expected: PASS and BUILD
  SUCCESSFUL. If the budget fails, profile before changing the engine; never loosen the
  budget without the owner.
- [ ] **Step 6: Commit.** `Feat: industrial events, readings and forecast`

### Task 9: Reference circuits, the flag and the docs

**Files:**
- Modify: `docs/electricity-planner.md`:
  - §11.8 "Reference industrial circuits";
  - §9: the storage lists, Room 39 and the refresh rule;
  - §10.8: the flag gates only the Industrial tab.
- Test: `data/electricity/ReferenceIndustrialCircuitsTest.kt`
- Modify: `util/RemoteConfig.kt` (`RemoteConfigKeys.ELECTRICITY_INDUSTRIAL_ENABLED`)
- Modify: `shared/src/androidMain/kotlin/pl/cuyer/rusthub/util/RemoteConfig.android.kt`
- Modify: `shared/src/iosMain/kotlin/pl/cuyer/rusthub/util/RemoteConfig.ios.kt`

**Interfaces:**
- Produces: the key `ELECTRICITY_INDUSTRIAL_ENABLED`, default `false` in both defaults maps.
  Industrial 2 reads it.

- [ ] **Step 1: Write §11.8** in doc §8's format: each circuit's parts, wiring, settings,
  actions and time, and the counts to check in game. The circuits:
  1. box to box;
  2. a splitter to two furnaces;
  3. Max in destination;
  4. Buffer;
  5. All mode;
  6. Filter Pass and Fail;
  7. a category filter (Resources), since category matching is low confidence.

  Also: "The owner builds these in game before `ELECTRICITY_INDUSTRIAL_ENABLED` goes on."
- [ ] **Step 2: Write one test per circuit** in `ReferenceIndustrialCircuitsTest`, named for
  its row, asserting the §11.8 counts.
- [ ] **Step 3: Run them.**
  - Run: `--tests '*ReferenceIndustrialCircuitsTest'`.
  - Expected: PASS, since the engine exists. A mismatch is a doc or engine bug: find which,
    never edit the expected count to fit.
- [ ] **Step 4: Add the flag key and its defaults; write the §9 and §10.8 notes.**
- [ ] **Step 5: Run the whole shared suite and the iOS compile once more.** Expected: PASS and
  BUILD SUCCESSFUL.
- [ ] **Step 6: Commit.** `Docs: reference industrial circuits and the industrial flag`
