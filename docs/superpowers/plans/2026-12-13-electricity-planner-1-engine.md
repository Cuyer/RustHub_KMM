# Electricity Planner, Plan 1 of 4: Simulation Engine

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A tested, deterministic engine in `:shared` that runs a planner circuit of power and
water the way a Rust server does. It supplies the time behaviour, event log, problems and
forecast that the planner's UI will show.

**Architecture:**
- **A port, not a model.**
  - `data/electricity/engine/IoEntity.kt` ports the game's `IOEntity`.
  - Each game class with its own IO logic becomes one Kotlin class, named after it and using
    the game's method names (`updateFromInput`, `getPassthroughAmount`, `updateOutputs`, …).
  - Every class cites its section of `docs/electricity-planner.md`, and every section cites
    the decompiled C#.
- **One simulation per run.** `Simulation`:
  - builds the network from a plan and the catalog;
  - runs the game's process queue frame by frame, with a Unity-style `Invoke` scheduler;
  - skips idle frames;
  - logs player actions.

  A forecast replays that log into a fresh `Simulation`. Nothing copies live state.
- **Shared types.** The plan, catalog component, rules and result types live in
  `domain/model/electricity`. Plans 2–4 build on them.

**Tech Stack:**
- Kotlin 2.5 Multiplatform (`commonMain`, `commonTest`), kotlinx.serialization and
  kotlin.test.
- Research tools, installed outside the repo: DepotDownloader, the .NET SDK and `ilspycmd`.

**Spec:** `docs/superpowers/specs/2026-12-13-electricity-planner-design.md`. This plan covers:
- §1: behaviour per type, the generic fallback and `ElectricityRules`;
- the model half of §2;
- all of §3;
- the engine parts of Verification.

**The four plans:**
1. **Engine:** this plan.
2. **Catalog and storage:** the thedome endpoint, Room 37, the repository and the Remote
   Config parsing for `ElectricityRules.withOverrides`.
3. **Editor and Base tab:** the board, palette, simulation panel, navigation, flag, ads and
   analytics.
4. **Sharing:** the image, `/plans`, the website page and import.

Plans 2–4 are written after this one, against the interfaces it produces.

## Global Constraints

- **Repo and commits:**
  - Paths are relative to `/Users/kchecinski/AndroidStudioProjects/RustHub`.
  - Commits go on `main`, the owner's standing rule, and are staged by path. Push only when
    told to.
  - Commit messages use the project prefixes and end with the session's attribution line.
- **Never stage:** `.DS_Store`, `*.xcuserstate`, `iosApp/iosApp/InfoPlist.xcstrings`,
  `local.properties`, or the untracked
  `shared/schemas/pl.cuyer.rusthub.database.RustHubDatabase/34.json`.
- **Game files stay out of the repo.**
  - The DLL and the decompiled C# live in `~/Development/rust-decompiled/`.
  - Docs and code name what they port (`ElectricBattery.cs`, `CheckDischarge`) but never
    paste it.
- **Test command:** `./gradlew :shared:testAndroidHostTest`, which runs `commonTest`.
  - One class: append `--tests '<fully.qualified.Class>'`.
  - The whole engine: append `--tests 'pl.cuyer.rusthub.data.electricity.*'`.
  - Test names are backticked sentences, as elsewhere in `commonTest`.
- **Common code only.**
  - No `java.*`, Compose, Koin or new dependencies.
  - Time measurement uses `kotlin.time`.
  - The `Simulation` is single-threaded; a forecast builds its own instance.
- **Numbers:**
  - Every game parameter lives in `ElectricityRules.Default` under a key from `RuleKeys`,
    with a comment naming its doc section. Entity classes contain no literal game numbers.
  - Keys are `<GameClass>.<field>` for class-wide values and `<shortName>.<field>` for
    per-item values. `<field>` is spelled exactly as in the C#, typos included.
- **Units:**
  - Power is an `Int` in rW.
  - Water is an `Int` in the game's unit (doc §5).
  - Time is frames (`Long`) inside the engine, and game seconds (`Double`) at its API.
- **Determinism:**
  - No wall clock.
  - No randomness except `IoHost.random`, seeded with 0 in each `Simulation`.
  - Only ordered collections: `mutableMapOf`, `LinkedHashSet`, lists.
- **Spec rulings the engine encodes:**
  - Height is not modelled. Every fluid connection behaves as in a correctly built base (spec
    non-goal "Base building").
  - Solar panels are unshaded and face the best direction.
  - A wind turbine's output comes from its `windPercent` setting, which defaults to the
    game's average.
  - Simulations start at the plan's `startHour`, 12:00 by default.
  - Batteries and containers start at their `startLevelPercent`, 0 by default.
  - Presence sensors toggle on tap. Buttons pulse for as long as they do in game.
  - Catchers collect at the game's base rate, and at the rain rate while rain is switched on.
    The forecast keeps the weather as it is.

## Review Focus

1. **A plan that no longer matches the catalog.** Examples: an item was removed, a port
   renamed, or the plan comes from a newer app.
   - Expected: the simulation builds without the missing parts and reports them. It never
     throws.
   - Pinned in Task 3 by `unknown element and unknown port become problems`.
2. **Malformed wiring in an imported plan.** Examples: two wires into one input, a power wire
   into a water port, an element wired to itself.
   - Expected: the first valid wire wins and the rest are reported.
   - Pinned in Task 3 by `invalid wires are dropped and reported`.
3. **A feedback loop**, such as an XOR fed back by its own output through a branch.
   - Expected: `settle()` and forecasts return, and the loop oscillates at the game's rate.
   - Pinned in Task 8 by `xor feedback loop oscillates and settle returns`.
4. **Out-of-range settings in an imported plan.** Examples: a branch amount above the input,
   a timer of 0 s, a counter target of 0, a start level of 140 %, a frequency out of range.
   - Expected: each is clamped as the game clamps it.
   - Pinned by the `clamps out of range …` tests in Tasks 6, 7, 9, 10 and 11.
5. **A long fast-forward** of ten in-game days.
   - Expected: levels stay within their bounds, and a replay reproduces the live run exactly.
   - Pinned in Task 4 by `replay after ten days equals live run` and in Task 6 by
     `battery stays in bounds over ten days`.

## How the component tasks (5–12) run

Each component task adds one subsection to doc §7 per game class, in this shape:

- **Heading:** `### 7.N <GameClass>`, followed by the short names it serves.
- **Rule:** the rule in prose, citing members of the C# (and of base classes it inherits
  from).
- **Rule keys:** a table of key, value, source and confidence.
- **Slot mapping:** port name → slot index, and the main power input, checked against §2.
- **Golden table:** setup, actions and time, and the expected readings. Each row is named
  for the test that encodes it.

Each task's steps are the same:
1. Write the subsection.
2. Write one failing test per golden row, plus the extra tests the task names.
3. Run them and watch them fail.
4. Implement the classes. Register their short names in `IoEntityFactory`, and add their keys
   to `RuleKeys` and `ElectricityRules.Default`.
5. Run the whole engine suite and watch it pass.
6. Commit.

Classes that doc §2 assigns to a task, beyond those named here, follow the same shape in that
task.

---

### Task 1: Game code, catalog inventory and core rules

**Files:**
- Create: `docs/electricity-planner.md`
- Outside the repo: `~/Development/rust-decompiled/` (download list, DLL, decompiled C#)

**Interfaces:**
- Produces `docs/electricity-planner.md` with these sections. Later tasks fill in §7 and §8.
  - **§1 Sources:**
    - the Steam manifest or build id, and the date;
    - the tool versions;
    - the exact commands to repeat the download and the decompile.
  - **§2 Inventory:** one row per catalog item with non-empty `io`, giving:
    - short name, English name, kinds, consumption and generation;
    - ports in catalog order, each with its name, direction, kind, game slot index and
      whether it is the main power input;
    - the game class, the handling (`own class → Task N`, `generic` or `hidden`), and the
      confidence of the class mapping.

    Flag any item whose port names repeat.
  - **§3 Core:** how `IOEntity` handles each of these, cited:
    - `UpdateFromInput`, `UpdateHasPower`, `GetPassthroughAmount`, `ConsumptionAmount`,
      `UpdateOutputs` and `IOStateChanged`;
    - the process queue, and any per-frame or response-time guard on it;
    - root entities;
    - what an unconnected output passes;
    - the order of invokes and the queue within one frame;
    - the initial enqueue when a network is built;
    - the frame rate the planner uses, and why.

    It ends with golden tables for a generic consumer, a generic source, and the queue.
  - **§4 Time:**
    - the day and night lengths, sunrise and sunset;
    - how game seconds map to the in-game hour;
    - the sun curve the solar panel reads, and wind;
    - the spec's fixed choices for both;
    - golden rows for the clock.
  - **§5 Fluids:**
    - how water moves: amounts, ticks, containers pushing water out;
    - fresh and salt water;
    - the gravity rule, and the planner's no-height assumption;
    - rain, and the catchers' base and rain rates;
    - the water unit.
  - **§6 Wire colours:** the names of `WireTool.WireColour`, in order.
  - **§7 Components:** an empty heading.
  - **§8 Reference circuits:** an empty heading.
- **Citations:** every rule cites `File.cs` and the member. A value that lives in a prefab
  rather than in C# cites its source (a catalog field, rusthelp, or a community source) and
  a confidence, as `docs/farming-calculator.md` §2 does.

- [ ] **Step 1: Ask the owner before installing tools.**
  - In the coordinating session, list each download with its source and size, and wait for
    a yes:
    - Homebrew cask `dotnet-sdk`;
    - `dotnet tool install -g ilspycmd` (NuGet, ICSharpCode);
    - Homebrew formula `depotdownloader`, or SteamRE's GitHub release.
  - The game file itself is already approved (owner, 2026-12-13).
- [ ] **Step 2: Fetch only the server's code file.**
  1. Write `~/Development/rust-decompiled/files.txt` containing
     `regex:^RustDedicated_Data/Managed/Assembly-CSharp\.dll$`.
  2. Run `DepotDownloader -app 258550 -os linux -filelist ~/Development/rust-decompiled/files.txt -dir ~/Development/rust-decompiled/dl`.

  Expected: one DLL of tens of MB, and a manifest id in the output; record the id.
  - Never download the full server.
  - If only a full download works and space runs short, stop. The owner named Dota 2 as
    removable, but confirm with them before deleting anything.
- [ ] **Step 3: Decompile.** Run
  `ilspycmd -p -o ~/Development/rust-decompiled/<build id>/src ~/Development/rust-decompiled/dl/RustDedicated_Data/Managed/Assembly-CSharp.dll`.
  Expected: a project containing `IOEntity.cs`, `ElectricBattery.cs` and `WaterPump.cs`.
- [ ] **Step 4: Export the catalog.** Run a read-only query of thedome's Mongo `items`
  collection, through the MongoDB connector or `mongosh`. Take documents with non-empty
  `io`, language `en`, with the fields `short_name`, `name` and `io`.
- [ ] **Step 5: Write §1–§6 and the §2 table.**
  - Map each item to its class by name and behaviour.
  - Set the handling:
    - **own class:** the class overrides an IO member listed for §3, or schedules IO work
      with `Invoke`;
    - **generic:** an `ELECTRIC` item with base behaviour;
    - **hidden:** industrial, generic and kinetic items.
  - Give each own class the task of its group:
    - sources: Task 5;
    - batteries: Task 6;
    - routing: Task 7;
    - gates: Task 8;
    - stateful logic and time: Task 9;
    - player input, sensors and RF: Task 10;
    - water storage and routing: Task 11;
    - water machines: Task 12.
- [ ] **Step 6: Commit.**
  `git add -- docs/electricity-planner.md && git commit -m "Docs: electricity planner mechanics, core rules" -- docs/electricity-planner.md`

### Task 2: Domain model and test kit

**Files:**
- Create in `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/electricity/`:
  `ElectricityComponent.kt`, `ElectricityPlan.kt`, `ElectricityRules.kt`,
  `SimulationResults.kt`
- Create in `shared/src/commonTest/kotlin/pl/cuyer/rusthub/data/electricity/`:
  `CatalogFixtures.kt`, `PlanBuilder.kt`
- Test in `shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/model/electricity/`:
  `ElectricityPlanJsonTest.kt`, `ElectricityRulesTest.kt`

**Interfaces:**
- Consumes: doc §2, §3, §4 and §6.
- Produces, in `pl.cuyer.rusthub.domain.model.electricity`:

```kotlin
@Serializable enum class IoKind { ELECTRIC, FLUID, INDUSTRIAL, GENERIC }
enum class PortDirection { INPUT, OUTPUT }
data class IoPort(val name: String, val direction: PortDirection, val kind: IoKind)
data class ElectricityComponent(
    val shortName: String,
    val name: String,
    val iconUrl: String?,
    val kinds: Set<IoKind>,
    val consumption: Int?,
    val generation: Int?,
    val ports: List<IoPort>,                 // catalog order
) {
    val inputs: List<IoPort>                 // INPUT ports, in order
    val outputs: List<IoPort>                // OUTPUT ports, in order
}

@Serializable data class ElectricityPlan(
    val id: String,
    val name: String,
    val schemaVersion: Int = CURRENT_SCHEMA,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val startHour: Double = 12.0,
    val elements: List<PlacedElement> = emptyList(),
    val wires: List<Wire> = emptyList(),
) {
    val isSupportedVersion: Boolean          // schemaVersion <= CURRENT_SCHEMA
    companion object { const val CURRENT_SCHEMA = 1 }
}
@Serializable data class PlacedElement(
    val id: String,
    val shortName: String,
    val x: Float,
    val y: Float,
    val settings: ElementSettings = ElementSettings(),
)
@Serializable data class ElementSettings(
    val label: String? = null,
    val branchAmount: Int? = null,
    val timerSeconds: Int? = null,
    val counterTarget: Int? = null,
    val rfFrequency: Int? = null,
    val switchedOn: Boolean = false,
    val waterSource: WaterSource? = null,
    val windPercent: Int? = null,
    val startLevelPercent: Int = 0,
)
@Serializable enum class WaterSource { FRESH, SALT }
@Serializable data class Wire(
    val id: String,
    val fromElementId: String,
    val fromPort: String,
    val toElementId: String,
    val toPort: String,
    val kind: IoKind,
    val color: WireColor? = null,            // null for water
)
@Serializable enum class WireColor { /* doc §6 names in SCREAMING_CASE, same order */ }
val ElectricityPlanJson: Json                // ignoreUnknownKeys = true, encodeDefaults = false

data class ElectricityRules(val params: Map<String, Double>) {
    fun param(key: String): Double           // IllegalStateException naming the key if absent
    fun withOverrides(overrides: Map<String, Double>): ElectricityRules  // known keys only
    companion object { val Default: ElectricityRules }
}
object RuleKeys {
    const val FRAMES_PER_SECOND = "Engine.framesPerSecond"
    // plus the clock keys doc §4 needs
}
```

- `SimulationResults.kt` produces:

```kotlin
data class ElementReading(
    val input: Int,
    val output: Int,
    val needed: Int,
    val powered: Boolean,
    val on: Boolean,
    val levelPercent: Int?,
    val stored: Int?,
)
data class WireReading(val amount: Int)
data class SimulationSnapshot(
    val gameSeconds: Double,
    val hourOfDay: Double,
    val raining: Boolean,
    val elements: Map<String, ElementReading>,   // by element id
    val wires: Map<String, WireReading>,         // by wire id
)
enum class SimulationEventType {
    POWER_LOST, POWER_RESTORED, EMPTY, FULL, TRIGGERED, RELEASED,
    SWITCHED_ON, SWITCHED_OFF, RAIN_STARTED, RAIN_STOPPED,
}
data class SimulationEvent(
    val gameSeconds: Double,
    val elementId: String?,
    val type: SimulationEventType,
)
enum class PlanProblemType {
    UNKNOWN_ELEMENT, UNKNOWN_PORT, INVALID_WIRE, INPUT_UNCONNECTED,
    UNDERPOWERED, NON_ROOT_SOURCE, NO_FLUID_SOURCE, NOT_WORKING,
}
data class PlanProblem(
    val type: PlanProblemType,
    val elementId: String? = null,
    val wireId: String? = null,
)
sealed interface PlayerAction {
    data class Toggle(val elementId: String) : PlayerAction
    data class Press(val elementId: String) : PlayerAction
    data class SetRain(val raining: Boolean) : PlayerAction
}
data class TimedAction(val frame: Long, val action: PlayerAction)
data class LevelSample(val gameSeconds: Double, val levels: Map<String, Int>)
data class StorageForecast(
    val elementId: String,
    val minPercent: Int,
    val minAtSeconds: Double,
    val emptyAtSeconds: Double?,
    val fullAtSeconds: Double?,
)
data class ForecastResult(val samples: List<LevelSample>, val storages: List<StorageForecast>)
```

- The test kit produces:
  - **`object CatalogFixtures`:**
    - one `val` per doc §2 row that is not hidden, named after the short name in camelCase
      (for example `electricBatteryRechargableLarge`);
    - `genericSource` (`test.source`: `ELECTRIC`, generation 100, one output) and
      `genericConsumer` (`test.consumer`: `ELECTRIC`, consumption 5, one input and one
      output). No class claims these short names, so they build as `GenericSource` and
      `IoEntity` whatever doc §2 maps;
    - one `INDUSTRIAL`-only fixture, `industrialConveyor`;
    - `val all: Map<String, ElectricityComponent>`, every fixture above by short name.
  - **`class PlanBuilder`:**
    - `fun add(component: ElectricityComponent, id: String, settings: ElementSettings = ElementSettings()): String`;
    - `fun wire(from: String, fromPort: String, to: String, toPort: String, color: WireColor? = null): String`.
      The wire kind is the source port's kind, and ids run `w1`, `w2`, …;
    - `fun build(startHour: Double = 12.0): ElectricityPlan`, with timestamps of 0.

- [ ] **Step 1: Write the failing tests.**
  - `ElectricityPlanJsonTest`:
    - `round trips through json`: a plan with two elements, one coloured wire and
      non-default settings encodes with `ElectricityPlanJson` and decodes to an equal plan.
    - `ignores unknown fields`: decoding
      `{"id":"p","name":"n","createdAtMs":0,"updatedAtMs":0,"extra":1}` gives a plan with no
      elements and `startHour == 12.0`.
    - `newer schema is not supported`: `copy(schemaVersion = CURRENT_SCHEMA + 1).isSupportedVersion`
      is `false`.
  - `ElectricityRulesTest`:
    - `override replaces a known key`:
      `Default.withOverrides(mapOf(RuleKeys.FRAMES_PER_SECOND to 5.0)).param(RuleKeys.FRAMES_PER_SECOND) == 5.0`.
    - `override drops an unknown key`:
      `Default.withOverrides(mapOf("Nope.x" to 1.0)).params == Default.params`.
    - `missing key names itself`: `ElectricityRules(emptyMap()).param("A.b")` throws an
      `IllegalStateException` whose message contains `A.b`.
- [ ] **Step 2: Run the tests.**
  `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.domain.model.electricity.*'`.
  Expected: FAIL, because nothing compiles.
- [ ] **Step 3: Add the code.**
  - Add the types above.
  - Add `RuleKeys` and `Default` with the engine and clock keys from doc §3–§4.
  - Add the test kit, with fixtures copied from doc §2.
- [ ] **Step 4: Run the tests again.** Use the same command. Expected: PASS.
- [ ] **Step 5: Commit.** `Feat: electricity planner domain model`

### Task 3: IoEntity, the network and the process queue

**Files:**
- Create in `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/electricity/engine/`:
  `EntitySpec.kt`, `IoSlot.kt`, `IoHost.kt`, `IoEntity.kt`, `IoEntityFactory.kt`,
  `Simulation.kt`, `entity/GenericSource.kt`
- Modify: `docs/electricity-planner.md` §3, with anything the implementation had to settle
- Modify: `PlanBuilder.kt`. It gains
  `fun simOf(plan: ElectricityPlan, rules: ElectricityRules = ElectricityRules.Default, catalog: Map<String, ElectricityComponent> = CatalogFixtures.all, factory: (EntitySpec) -> IoEntity? = IoEntityFactory::create): Simulation`.
- Test in `shared/src/commonTest/kotlin/pl/cuyer/rusthub/data/electricity/`:
  `engine/NetworkBuildTest.kt`, `engine/ProcessQueueTest.kt`,
  `entity/GenericEntitiesTest.kt`

**Interfaces:**
- Consumes: Task 2; doc §3.
- Produces, in `pl.cuyer.rusthub.data.electricity.engine`:

```kotlin
class EntitySpec(
    val element: PlacedElement,
    val component: ElectricityComponent,
    val rules: ElectricityRules,
)
class IoSlot(val index: Int, val name: String, val kind: IoKind) {
    var connectedTo: IoEntity? = null
    var connectedToSlot: Int = -1
    var wireId: String? = null
    var lastSent: Int = 0                    // what updateOutputs last sent through this output
}
interface IoHost {
    val frame: Long
    val rules: ElectricityRules
    val random: kotlin.random.Random         // seeded with 0
    val gameSeconds: Double
    val hourOfDay: Double
    val raining: Boolean
    fun enqueue(entity: IoEntity)            // the game's _processQueue.TryAdd
    fun invoke(entity: IoEntity, method: String, delaySeconds: Double)
    fun invokeRepeating(
        entity: IoEntity,
        method: String,
        delaySeconds: Double,
        repeatSeconds: Double,
    )
    fun cancelInvoke(entity: IoEntity, method: String)
    fun isInvoking(entity: IoEntity, method: String): Boolean
    fun emit(entity: IoEntity, type: SimulationEventType)
}
open class IoEntity(val spec: EntitySpec) {  // port of IOEntity; also the generic consumer
    val id: String                           // spec.element.id
    lateinit var host: IoHost
    val inputs: List<IoSlot>                 // from spec.component.inputs, in order
    val outputs: List<IoSlot>
    var currentEnergy: Int
    var lastPassthroughEnergy: Int
    var hasPower: Boolean                    // the game's power flag
    var isOn: Boolean                        // the game's On flag
    open val logsPower: Boolean              // true here; classes that are not consumers: false
    open val needsWater: Boolean             // false here
    open val isWaterSource: Boolean          // false here
    open fun mainPowerInput(): IoSlot?       // first ELECTRIC input here; classes override per §2
    open fun onStart()                       // ServerInit: read settings, start invokes
    open fun isRootEntity(): Boolean
    open fun consumptionAmount(): Int        // catalog consumption, else the doc §3 default
    open fun maximalPowerOutput(): Int
    open fun getPassthroughAmount(outputSlot: Int = 0): Int
    open fun updateHasPower(inputAmount: Int, inputSlot: Int)
    open fun updateFromInput(inputAmount: Int, inputSlot: Int)
    open fun ioStateChanged(inputAmount: Int, inputSlot: Int)
    open fun updateOutputs()
    open fun onInvoke(method: String)
    open fun onPlayerAction(action: PlayerAction)
    open fun levelPercent(): Int?            // null unless the entity stores something
    open fun stored(): Int?
    fun reading(): ElementReading
}
object IoEntityFactory {
    fun create(spec: EntitySpec): IoEntity?  // registered class, else generic, else null (hidden)
}
class Simulation : IoHost {
    companion object {
        fun create(
            plan: ElectricityPlan,
            catalog: Map<String, ElectricityComponent>,
            rules: ElectricityRules,
            factory: (EntitySpec) -> IoEntity? = IoEntityFactory::create,
        ): Simulation
    }
    val plan: ElectricityPlan
    val buildProblems: List<PlanProblem>
    val entities: List<IoEntity>             // plan order, built ones only
    fun entity(elementId: String): IoEntity?
    fun stepFrame()                          // one frame, in the order doc §3 gives
    fun snapshot(): SimulationSnapshot
}
```

- **`reading()`:** input is `currentEnergy`, output is the sum of the outputs' `lastSent`,
  needed is `consumptionAmount()`, powered is `hasPower`, on is `isOn`, and the level and
  stored values come from `levelPercent()` and `stored()`. A wire's reading is its source
  slot's `lastSent`.
- **Factory registration:** `IoEntityFactory` keeps
  `private val classes: Map<String, (EntitySpec) -> IoEntity>`. Component tasks add
  `"<short name>" to ::<Class>` for every short name doc §2 gives their class. A component
  without an entry becomes:
  - a `GenericSource`, if it is `ELECTRIC`-only and its `generation > 0`;
  - an `IoEntity`, if it is any other `ELECTRIC`-only component;
  - `null`, otherwise.
- **Network build rules:**
  - Elements are built in plan order. One whose short name is missing from the catalog, or
    for which the factory returns `null`, gives `UNKNOWN_ELEMENT`.
  - Wires are taken in plan order:
    - **`UNKNOWN_PORT`:** the wire names an element or port that does not exist.
    - **`INVALID_WIRE`:** the wire starts at an input or ends at an output, joins two kinds,
      joins an element to itself, or meets a slot that already has a wire.
  - Then `onStart()` runs for every entity in plan order, and the initial enqueue follows
    doc §3.

- [ ] **Step 1: Write the failing tests.**
  - `NetworkBuildTest`:
    - `wires connect slots by port name`: wire `genericSource` to `genericConsumer`.
      - The consumer's named input has `connectedTo` set to the source.
      - The source's named output has `wireId == "w1"`.
    - `unknown element and unknown port become problems`: build a plan with short name
      `does.not.exist` and a wire to port `Nope`.
      - `buildProblems` contains `PlanProblem(UNKNOWN_ELEMENT, elementId = …)` and
        `PlanProblem(UNKNOWN_PORT, wireId = …)`.
      - `entities` holds the rest.
    - `invalid wires are dropped and reported`: wire a second wire into an occupied input,
      an electric output into a fluid input, and an element to itself.
      - Expected: three `INVALID_WIRE` problems with those wire ids.
      - The first wire stays linked.
    - `hidden components are not built`: `industrialConveyor`, which is in the catalog,
      gives `UNKNOWN_ELEMENT`.
  - `ProcessQueueTest`: one test per row of doc §3's queue table, for example
    `a source powers a chain of consumers`. Each asserts `snapshot()` readings after the
    row's number of `stepFrame()` calls.
  - `GenericEntitiesTest`: one test per row of doc §3's golden tables for the generic
    consumer and source.
- [ ] **Step 2: Run the tests.**
  `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.data.electricity.*'`.
  Expected: FAIL, because nothing compiles.
- [ ] **Step 3: Implement the files above.** Follow doc §3 member by member; each member's
  KDoc names the C# member it ports.
- [ ] **Step 4: Run the tests again.** Use the same command. Expected: PASS.
- [ ] **Step 5: Commit.** `Feat: electricity engine core`

### Task 4: Clock, scheduler, events, samples and replay

**Files:**
- Create: `engine/GameClock.kt`
- Modify: `engine/Simulation.kt`
- Test: `engine/GameClockTest.kt`, `engine/SchedulerTest.kt`, `engine/SimulationTimeTest.kt`,
  `engine/ReplayTest.kt`
- Create in the test kit: `TestEntities.kt`, with test-only entities registered through the
  `factory` parameter:
  - `TestPulseSource`, a root source of 10 rW. Its output turns off and on every
    `PERIOD_SECONDS = 60.0`, through `invokeRepeating`, and `Toggle` pauses or resumes it.
  - `TestTank`, whose `levelPercent()` is `100 − whole game minutes since start`, at least 0.
  - An `ElectricityComponent` fixture for each, and
    `testFactory(spec): IoEntity?`, which builds them and otherwise calls
    `IoEntityFactory.create`.

**Interfaces:**
- Consumes: Task 3; doc §3 and §4.
- Produces:

```kotlin
class GameClock(rules: ElectricityRules, val startHour: Double) {
    val cycleSeconds: Double                 // one in-game day, in game seconds
    fun hourOfDay(gameSeconds: Double): Double                 // [0, 24)
    fun isNight(gameSeconds: Double): Boolean
    fun gameSecondsPerHourAt(gameSeconds: Double): Double      // drives the 1 h/s speed
}
// Simulation gains:
val clock: GameClock
fun advanceSeconds(seconds: Double)
fun settle()
fun act(action: PlayerAction)
val actions: List<TimedAction>
val events: List<SimulationEvent>            // in time order
val samples: List<LevelSample>               // from the start, every SAMPLE_GAME_MINUTES
fun replay(actions: List<TimedAction>, untilFrame: Long)
companion object { const val SAMPLE_GAME_MINUTES = 10 }
internal var framesStepped: Long             // frames actually processed, for tests
```

- **`advanceSeconds(seconds)`:**
  - The number of frames is `seconds × fps`, and fractions of a frame carry over between
    calls. The carry is a `Double`, and a frame counts once the carry reaches `1 − 1e-9`, so
    float residue never loses a frame.
  - A frame with an empty queue and no due invoke is skipped, by jumping to the next due
    invoke.
- **`settle()`:** steps until the queue is empty, for at most one game second.
- **`act(action)`:**
  - The action is handled at once and logged as `TimedAction(frame, action)`; its effects
    run in the next frame.
  - `Toggle` and `Press` go to `entity(id)?.onPlayerAction`.
  - `SetRain` sets `raining` and emits `RAIN_STARTED` or `RAIN_STOPPED`.
- **`replay(actions, untilFrame)`:** runs on a fresh simulation. It steps to `untilFrame`,
  applying each action when `frame` equals its frame.
- **Events:** after each frame:
  - an entity with `logsPower` emits `POWER_LOST` when `hasPower` turns false, and
    `POWER_RESTORED` when it turns true after a `POWER_LOST`. Powering up for the first
    time is not an event;
  - an entity with a `levelPercent()` emits `EMPTY` when it reaches 0 from above and `FULL`
    when it reaches 100 from below, so a start level of 0 or 100 emits nothing.

  Entities emit `TRIGGERED`, `RELEASED`, `SWITCHED_ON` and `SWITCHED_OFF` themselves, through
  `IoHost.emit`.

- [ ] **Step 1: Write the failing tests.**
  - `GameClockTest`: one test per doc §4 clock row. The rows include `start hour is the
    first hour`, `one cycle later the hour repeats` and `night hours last as doc §4 says`.
  - `SchedulerTest`: a test entity records the frame of each `onInvoke` call.
    - `invoke fires after its delay`;
    - `invoke repeating repeats every interval`;
    - `cancel invoke stops it`;
    - `invokes due in the same frame fire in scheduling order`.
  - `SimulationTimeTest`:
    - `a quiet day skips idle frames`: `genericSource` and `genericConsumer`, advanced
      `clock.cycleSeconds`, give `framesStepped < 100`.
    - `fractions of a frame carry over`: 1,000 calls of `advanceSeconds(1.0 / (fps * 10))`
      give `frame == 100`.
    - `settle returns on a quiet circuit`: the queue is empty afterwards.
    - `power loss and recovery are logged`: `TestPulseSource` feeds a consumer.
      - After 130 s, the consumer's events are exactly `POWER_LOST` at 60 s and
        `POWER_RESTORED` at 120 s, each at most 0.5 game seconds late.
    - `samples every ten in-game minutes`: `TestTank` over one in-game hour gives 7 samples,
      the first at 0.
  - `ReplayTest`:
    - `replay after ten days equals live run`.
      - Live: `TestPulseSource` and a consumer, with `Toggle` acted at days 1 and 3, advanced
        ten `cycleSeconds`.
      - Then `replay(live.actions, live.frame)` runs on a fresh simulation.
      - Expected: equal `snapshot()`, `events` and `samples`.
- [ ] **Step 2: Run the tests.** Use Task 3's command. Expected: FAIL.
- [ ] **Step 3: Implement `GameClock` and the `Simulation` additions** described above.
- [ ] **Step 4: Run the tests again.** Expected: PASS.
- [ ] **Step 5: Commit.** `Feat: electricity engine time, events and replay`

### Task 5: Power sources

**Files:**
- Create in `engine/entity/`: `SolarPanel.kt`, `ElectricWindmill.kt`, `FuelGenerator.kt`, and
  a file for any other class doc §2 assigns to Task 5
- Modify: `IoEntityFactory.kt`, `ElectricityRules.kt`, `GameClock.kt` (the sun position, if
  doc §4 places it there), `docs/electricity-planner.md` §7
- Test: `entity/SolarPanelTest.kt`, `entity/ElectricWindmillTest.kt`,
  `entity/FuelGeneratorTest.kt`

**Interfaces:**
- Consumes: Tasks 2–4.
- Produces: the classes, registered for their short names, and their rule keys.

**The golden tables cover:**
- **Solar panel:**
  - its output at noon, at sunrise, at sunset and at night;
  - whether the output changes only on the panel's update tick;
  - whether it is a root entity.
- **Wind turbine:**
  - output from `windPercent`, clamped to 0–100;
  - the default when `windPercent` is unset.
- **Fuel generator:** its generation while `switchedOn` (fuel is assumed), and nothing while
  off.

- [ ] **Step 1:** Write the §7 subsections.
- [ ] **Step 2:** Write one failing test per golden row.
- [ ] **Step 3:** Run them. Expected: FAIL.
- [ ] **Step 4:** Implement and register the classes, and add their keys.
- [ ] **Step 5:** Run the engine suite. Expected: PASS.
- [ ] **Step 6:** Commit. `Feat: electricity power sources`

### Task 6: Batteries

**Files:**
- Create: `engine/entity/ElectricBattery.kt`
- Modify: `IoEntityFactory.kt`, `ElectricityRules.kt`, doc §7
- Test: `entity/ElectricBatteryTest.kt`

**Interfaces:**
- Consumes: Tasks 2–5.
- Produces: `ElectricBattery` for all three batteries. It overrides `levelPercent()` and
  `stored()`, and has `logsPower = false`.

**The golden tables cover:**
- charging from what the input leaves after the battery's consumption, at the documented rate;
- supplying the outputs up to the maximum output;
- draining over time, stopping at empty, and emitting `EMPTY`;
- row `empties at night`: a solar panel, a battery and a consumer, sized so the battery
  charges by day and empties during the night, with the time it empties;
- stopping charging at full, and emitting `FULL`;
- charging and supplying at the same time;
- starting at `startLevelPercent`;
- whether a battery counts as a root source.

**Extra tests:**
- `clamps out of range start level`: 140 starts at 100, and −5 starts at 0.
- `battery stays in bounds over ten days`: a solar panel, a large battery and a consumer
  run ten `cycleSeconds`. Every sample's level is within 0–100, and `stored()` stays within
  0 and the capacity key.

- [ ] **Step 1:** Write the §7 subsection.
- [ ] **Step 2:** Write the failing tests.
- [ ] **Step 3:** Run them. Expected: FAIL.
- [ ] **Step 4:** Implement and register the class.
- [ ] **Step 5:** Run the engine suite. Expected: PASS.
- [ ] **Step 6:** Commit. `Feat: electricity batteries`

### Task 7: Routing

**Files:**
- Create in `engine/entity/`: `ElectricalBranch.kt`, `ElectricalBlocker.kt`, and one file each
  for the splitter and root combiner classes, under their game names from doc §2
- Modify: `IoEntityFactory.kt`, `ElectricityRules.kt`, doc §7
- Test: one test file per class

**Interfaces:**
- Consumes: Tasks 2–4.
- Produces: the classes. The root combiner's doc subsection states what it does with a
  non-root input; Task 13 reads that rule.

**The golden tables cover:**
- **Branch:**
  - `branchAmount` goes to the branch output and the rest to the main output, after the
    branch's own consumption;
  - the default amount.
- **Splitter:** how it divides power between outputs, including rounding and what an
  unconnected output gets.
- **Root combiner:** how it sums root inputs, and what it does with a non-root input.
- **Blocker:** a powered block input stops the passthrough.

**Extra test:** `clamps out of range branch amount`, with an amount of 0 and one above the
input.

- [ ] **Step 1:** Write the §7 subsections.
- [ ] **Step 2:** Write the failing tests.
- [ ] **Step 3:** Run them. Expected: FAIL.
- [ ] **Step 4:** Implement and register the classes.
- [ ] **Step 5:** Run the engine suite. Expected: PASS.
- [ ] **Step 6:** Commit. `Feat: electricity routing`

### Task 8: Logic gates

**Files:**
- Create in `engine/entity/`: `ANDSwitch.kt`, `ORSwitch.kt`, `XORSwitch.kt`, and any other gate
  doc §2 assigns to Task 8
- Modify: `IoEntityFactory.kt`, `ElectricityRules.kt`, doc §7
- Test: one test file per class

**Interfaces:**
- Consumes: Tasks 2–4 and 7.
- Produces: the gate classes, with `logsPower = false`.

**The golden tables cover:** every gate's output for every input combination, including the
amount it passes and its own consumption.

**Extra test:** `xor feedback loop oscillates and settle returns`.
- Setup: a source feeds XOR input A, the XOR output feeds an `ElectricalBranch`, and the
  branch's main output feeds XOR input B.
- Expected:
  - `settle()` returns;
  - over one game second, the XOR output changes state the number of times doc §3's guard
    gives.

- [ ] **Step 1:** Write the §7 subsections.
- [ ] **Step 2:** Write the failing tests.
- [ ] **Step 3:** Run them. Expected: FAIL.
- [ ] **Step 4:** Implement and register the classes.
- [ ] **Step 5:** Run the engine suite. Expected: PASS.
- [ ] **Step 6:** Commit. `Feat: electricity logic gates`

### Task 9: Stateful logic and time

**Files:**
- Create in `engine/entity/`: `ElectricalDFlipFlop.kt` (memory cell), `PowerCounter.kt`,
  `TimerSwitch.kt`, using the class names doc §2 confirms, and any other class it assigns to
  Task 9
- Modify: `IoEntityFactory.kt`, `ElectricityRules.kt`, doc §7
- Test: one test file per class

**Interfaces:**
- Consumes: Tasks 2–4.
- Produces: the classes, with `logsPower = false`.

**The golden tables cover:**
- **Memory cell:**
  - set, reset and toggle;
  - both outputs;
  - the state at start;
  - what it does without power.
- **Counter:**
  - counting rising edges;
  - the output at and after the target;
  - reset.
- **Timer:**
  - output for `timerSeconds` after a trigger;
  - a re-trigger;
  - the default length.

**Extra tests:**
- `clamps out of range counter target`, with 0;
- `clamps out of range timer length`, with 0.

- [ ] **Step 1:** Write the §7 subsections.
- [ ] **Step 2:** Write the failing tests.
- [ ] **Step 3:** Run them. Expected: FAIL.
- [ ] **Step 4:** Implement and register the classes.
- [ ] **Step 5:** Run the engine suite. Expected: PASS.
- [ ] **Step 6:** Commit. `Feat: electricity stateful logic`

### Task 10: Player input, sensors and RF

**Files:**
- Create in `engine/entity/`:
  - `ElectricSwitch.kt`, `SmartSwitch.kt`, `PressButton.kt`;
  - the detector classes doc §2 lists (for example `BaseDetector.kt`, `HBHFSensor.kt`,
    `LaserDetector.kt`, `PressurePad.kt`);
  - `RFBroadcaster.kt`, `RFReceiver.kt`.
- Create: `engine/RfRegistry.kt`
- Modify: `IoHost.kt` (gains `val rf: RfRegistry`), `Simulation.kt`, `IoEntityFactory.kt`,
  `ElectricityRules.kt`, doc §7
- Test: one test file per class, plus `engine/RfRegistryTest.kt`

**Interfaces:**
- Consumes: Tasks 2–4.
- Produces:

```kotlin
class RfRegistry {
    fun setBroadcasting(frequency: Int, broadcaster: IoEntity, on: Boolean)
    fun isActive(frequency: Int): Boolean
    fun listen(frequency: Int, receiver: IoEntity)   // enqueued whenever isActive changes
}
```

**The golden tables cover:**
- **Switch and smart switch:**
  - `Toggle` flips them, and `switchedOn` is their state at start;
  - what they pass when on and off;
  - they emit `SWITCHED_ON` and `SWITCHED_OFF`.
- **Button:** `Press` gives a pulse of the documented length, with `TRIGGERED` and `RELEASED`.
- **Presence sensors:**
  - `Toggle` starts detection, which lasts until the next `Toggle`;
  - the output while detecting;
  - `TRIGGERED` and `RELEASED`.
- **RF:** a powered broadcaster powers receivers on its frequency and no others.

**Extra test:** `clamps out of range frequency`, with a frequency below the game's range and
one above it.

- [ ] **Step 1:** Write the §7 subsections.
- [ ] **Step 2:** Write the failing tests.
- [ ] **Step 3:** Run them. Expected: FAIL.
- [ ] **Step 4:** Implement and register the classes, and add `RfRegistry`.
- [ ] **Step 5:** Run the engine suite. Expected: PASS.
- [ ] **Step 6:** Commit. `Feat: electricity switches, sensors and RF`

### Task 11: Water storage and routing

**Files:**
- Create in `engine/entity/`: `LiquidContainer.kt` (barrels and tanks), `FluidSplitter.kt`,
  `WaterCatcher.kt`, and any other class doc §2 assigns to Task 11
- Modify: `IoEntity.kt` and `IoSlot.kt` (the liquid type on fluid transfers, per doc §5),
  `Simulation.kt`, `IoEntityFactory.kt`, `ElectricityRules.kt`, doc §7
- Test: one test file per class

**Interfaces:**
- Consumes: Tasks 2–4.
- Produces:
  - the classes;
  - `LiquidContainer` and `WaterCatcher` override `levelPercent()` and `stored()`;
  - `isWaterSource` is always true for a catcher, and true for a container while it holds
    water.

**The golden tables cover:**
- **Container:**
  - it fills from its input and feeds its output at the documented rate, up to its capacity;
  - `EMPTY` and `FULL`;
  - `startLevelPercent` of `waterSource` water.
- **Liquid types:** salt stays salt and fresh stays fresh through containers and splitters,
  and mixing follows the doc.
- **Fluid splitter:** how it divides water between outputs.
- **Catcher:** the base rate while dry, and the rain rate while `raining`.

**Extra test:** `clamps out of range container start level`, with 140 and −5.

- [ ] **Step 1:** Write the §7 subsections.
- [ ] **Step 2:** Write the failing tests.
- [ ] **Step 3:** Run them. Expected: FAIL.
- [ ] **Step 4:** Implement and register the classes.
- [ ] **Step 5:** Run the engine suite. Expected: PASS.
- [ ] **Step 6:** Commit. `Feat: electricity water storage`

### Task 12: Water machines

**Files:**
- Create in `engine/entity/`: `WaterPump.kt`, `FluidSwitch.kt`, `WaterPurifier.kt`,
  `PoweredWaterPurifier.kt`, `Sprinkler.kt`, and any other class doc §2 assigns to Task 12
- Modify: `IoEntityFactory.kt`, `ElectricityRules.kt`, doc §7
- Test: one test file per class, plus `entity/WaterCircuitTest.kt`

**Interfaces:**
- Consumes: Tasks 2–5, 10 and 11.
- Produces:
  - **pump:** `logsPower = true`, `isWaterSource = true`;
  - **sprinkler:** `needsWater = true`;
  - **purifiers:** `needsWater = true`.

**The golden tables cover:**
- **Pump:**
  - it needs its power;
  - while powered, it produces the documented amount of its `waterSource` water per
    interval;
  - it stops without power.
- **Fluid switch & pump:** what it passes or pumps when powered and on.
- **Purifiers:**
  - salt water in, fresh water out, at the documented rate;
  - what the unpowered purifier needs, which the doc records, and what the planner assumes.
- **Sprinkler:**
  - it uses water per interval without power;
  - it stops when its supply stops.

**Extra test** (in `WaterCircuitTest`): `pump without power stops and sprinklers behind it
stop`.
- Setup: a fuel generator feeds an `ElectricSwitch`, which feeds the pump. The pump feeds a
  water barrel, which feeds two sprinklers.
- Expected:
  - after `Toggle` on the switch, the pump stops at once;
  - the sprinklers keep going until the barrel emits `EMPTY`, then stop.

- [ ] **Step 1:** Write the §7 subsections.
- [ ] **Step 2:** Write the failing tests.
- [ ] **Step 3:** Run them. Expected: FAIL.
- [ ] **Step 4:** Implement and register the classes.
- [ ] **Step 5:** Run the engine suite. Expected: PASS.
- [ ] **Step 6:** Commit. `Feat: electricity water machines`

### Task 13: Problems

**Files:**
- Create: `engine/ProblemFinder.kt`
- Test: `engine/ProblemFinderTest.kt`

**Interfaces:**
- Consumes: Tasks 3–12, and the §7 subsections that list states the game treats as not
  working.
- Produces `object ProblemFinder { fun find(simulation: Simulation): List<PlanProblem> }`.
  It returns `buildProblems`, then these, in plan order:
  - **`INPUT_UNCONNECTED`:** `consumptionAmount() > 0`, and `mainPowerInput()` is not null
    and has no wire.
  - **`UNDERPOWERED`:** `logsPower`, the main input is wired, and `hasPower == false`.
  - **`NON_ROOT_SOURCE`:** a root combiner input is fed by an entity that is not root, per
    Task 7's rule.
  - **`NO_FLUID_SOURCE`:** an entity with `needsWater` that has no `isWaterSource` entity
    upstream through fluid inputs.
  - **`NOT_WORKING`:** a state that a §7 subsection lists as not working.

- [ ] **Step 1: Write the failing tests.** Write one test per problem type, named
  `<type> is reported`, plus `a healthy circuit has no problems`.
- [ ] **Step 2: Run the tests.** Expected: FAIL.
- [ ] **Step 3: Implement `ProblemFinder`.**
- [ ] **Step 4: Run the engine suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `Feat: electricity plan problems`

### Task 14: Forecast

**Files:**
- Create: `engine/ForecastRunner.kt`
- Test: `engine/ForecastRunnerTest.kt`

**Interfaces:**
- Consumes: Tasks 3–12.
- Produces:

```kotlin
class ForecastRunner(
    private val rules: ElectricityRules,
    private val catalog: Map<String, ElectricityComponent>,
) {
    fun forecast(plan: ElectricityPlan, actions: List<TimedAction>, nowFrame: Long): ForecastResult
}
```

- `forecast(plan, actions, nowFrame)`:
  1. Replays into a fresh `Simulation` up to `nowFrame`.
  2. Runs one more `clock.cycleSeconds` with no further actions and the weather unchanged.
  3. Returns the samples after `nowFrame`, plus one `StorageForecast` per entity with a
     `levelPercent()`. Each gives the minimum and its time, and the first `EMPTY` and `FULL`
     times after now.

- [ ] **Step 1: Write the failing tests.**
  - `forecast matches running the live simulation forward`: a live simulation advances one
    more cycle; its samples after `nowFrame` equal the forecast's.
  - `battery that runs out at night reports when`: a solar panel, a battery and a consumer,
    sized per the doc §7 battery row `empties at night`. Expected: `emptyAtSeconds` equals
    that row's time.
  - `full battery reports its minimum and no empty time`.
  - `forecast leaves the live simulation untouched`: the live `snapshot()` is equal before
    and after.
- [ ] **Step 2: Run the tests.** Expected: FAIL.
- [ ] **Step 3: Implement `ForecastRunner`.**
- [ ] **Step 4: Run the engine suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `Feat: electricity forecast`

### Task 15: Reference circuits, performance and the iOS build

**Files:**
- Modify: `docs/electricity-planner.md` §8
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/data/electricity/ReferenceCircuitsTest.kt`,
  `engine/EnginePerformanceTest.kt`

**Interfaces:**
- Consumes: everything above.
- Produces doc §8, the checklist for the owner's in-game check (a release gate in the spec).
  - It holds the spec's circuits:
    - a branch and splitter chain;
    - a root combiner;
    - a battery through a night;
    - a memory cell latch;
    - an XOR loop;
    - a timer and a counter;
    - a pump losing power, with sprinklers and a barrel behind it;
    - a purifier fed salt water.
  - Each circuit lists:
    - its elements, wiring, settings and start time;
    - the actions to take in game, and when;
    - the readings expected at stated times.
  - Plan 3 adds board screenshots before the owner's check.

- [ ] **Step 1: Write §8, and `ReferenceCircuitsTest` with one test per circuit.** Each test
  asserts §8's readings. Name each test after its circuit, for example
  `battery through a night`.
- [ ] **Step 2: Write `EnginePerformanceTest`:**
  `forecast of a hundred elements over one day is fast`.
  - The generated plan has 10 solar panels into root combiners, 4 batteries, branches, 60
    consumers, and a pump feeding a barrel and 10 sprinklers.
  - After one warm-up run, `ForecastRunner.forecast` takes under 200 ms on the host,
    measured with `TimeSource.Monotonic`. The spec asks for well under a second on a
    mid-range phone, several times slower than the host; Plan 3 measures there.
  - Record the measured time in §8.
- [ ] **Step 3: Run the engine suite.** Expected: PASS. If a reference test fails, fix the
  engine or the cited rule, never the expected reading alone.
- [ ] **Step 4: Check the iOS build.** Run `./gradlew :shared:compileKotlinIosSimulatorArm64`.
  Expected: BUILD SUCCESSFUL.
- [ ] **Step 5: Check the engine stays pure.** Run
  `grep -rn "java\." shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/electricity shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/electricity`.
  Expected: no output.
- [ ] **Step 6: Commit.** `Feat: electricity reference circuits and performance check`
