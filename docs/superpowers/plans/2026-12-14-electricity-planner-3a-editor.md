# Electricity Planner, Plan 3a: Base Tab and Board Editor

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A player opens Base → Electricity, creates a plan and builds it on a board by drag and
drop. The board shows live numbers and problems, and the plan is still there next time. All of
it sits behind `ELECTRICITY_PLANNER_ENABLED`, and Farming is unchanged.

**Why "3a":** the spec's Plan 3 (editor and Base tab) is split in two by size.

- **3a (this plan)** holds everything a player needs to build a plan: edit mode.
- **3b** adds simulation mode:
  - the clock, speeds, pause and step;
  - the forecast chart, verdicts, event log and rain switch;
  - the copyable engine run the forecast needs (doc §8.11);
  - the planner's interstitial, its pacing, and the simulation analytics.
- **Plan 4** (sharing) is unchanged.

**Architecture:**
- **Engine (data):** edit-mode readings come from the plan run 2 game-seconds from its start
  time, then a snapshot and `ProblemFinder`. The snapshot gains `PlanTotals`: power generated
  and used, water in and out per second, battery level and trend.
- **Domain:** `ReadElectricityPlanUseCase` wraps that run.
- **Presentation, pure Kotlin:**
  - `PlanEdits`: edit operations and connect validation;
  - `EditHistory`: bounded undo and redo;
  - `Palette`: categories, search, hidden items, the power badge;
  - `ElementSettingsSpec`: which settings a type offers.
- **Presentation, ViewModels:**
  - `ElectricityPlansViewModel` and `ElectricityEditorViewModel`;
  - `ElectricityPlanAutosaver`, an app-scoped singleton, so a save outlives the editor.
- **UI (Compose Multiplatform, `.../ui/feature/electricity/`):**
  - the plans list and the Base header;
  - the editor with its board canvas, gestures, sheets and side panel;
  - pure helpers beside them, each tested in commonTest: `BoardGeometry` (transform, port
    layout, hit tests, wire curves, culling, fit to view), `BoardInteraction`,
    `NodeValues`, `SummaryText` and `BoardSemantics`.
- **Navigation:**
  - New keys: `ElectricityPlans` (top level) and `ElectricityEditor(planId)`.
  - With the flag on, the bar's Farming key becomes Base.
  - Base's two segments are the top-level keys `ElectricityPlans` and `FarmingCalculator`.
    They replace each other on the top-level stack, so Back never steps between segments.

**Tech Stack:**
- Kotlin 2.5 Multiplatform `:shared`, Compose Multiplatform 1.13 with Material 3 Expressive;
- Navigation 3 (`androidx.navigation3`), Koin 4.2, moko-resources, DataStore (proto);
- tests: kotlin.test and kotlinx-coroutines-test in commonTest; Robolectric and
  `Dispatchers.setMain` for ViewModels in androidHostTest, as `ServerViewModelTest` does.

**Spec:** `docs/superpowers/specs/2026-12-13-electricity-planner-design.md`. This plan covers:
- **§4 Editor:** everything except simulation mode.
- **§5 Plans list and Base tab:** all of it, including the flag.
- **§1:** refresh on open, and the offline empty state with retry.
- **§2:**
  - autosave and undo;
  - "update the app" for a newer plan;
  - "unknown element" on the board.
- **§7:** the banner stays on the list and is hidden in the editor.
- **§8:** plan created and plan opened.

Mockups: `docs/superpowers/specs/2026-12-13-electricity-planner/`. Read `editor-style.html`
(variant C, with variant A's numbers), `water.html` and `nav-entry.html` (variant B).

**Builds on:**
- **Plan 1:** the engine (`Simulation`, `ProblemFinder`), its snapshot types, and the test
  helpers `PlanBuilder` and `CatalogFixtures` in `commonTest/.../data/electricity/`.
- **Plan 2:** the use cases `Observe`/`RefreshElectricityCatalogUseCase`,
  `Observe`/`Get`/`Create`/`Save`/`Rename`/`Duplicate`/`DeleteElectricityPlanUseCase` and
  `GetElectricityRulesUseCase`, `PlanWriteResult`, and `ElectricityFakes.kt`.
  - A save keeps the stored name (rename is its one writer).
  - Create and duplicate return null when the row was not stored.

## Global Constraints

- **Paths:**
  - Paths are relative to `/Users/kchecinski/AndroidStudioProjects/RustHub`.
  - `.../` stands for `shared/src/commonMain/kotlin/pl/cuyer/rusthub/`.
  - Tests live in `shared/src/commonTest/kotlin/pl/cuyer/rusthub/` (pure) and
    `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/` (ViewModels, Robolectric).
- **Commits:**
  - On `main` (the owner's rule), staged by path, with the prefixes `Feat:`, `Fix:`,
    `Docs:`, `Refactor:` and `Chore:`.
  - Every message ends with the session's attribution line.
  - Gate each commit on the task's test run exiting 0.
- **Never stage:**
  - `.DS_Store`, `*.xcuserstate`, `iosApp/iosApp/InfoPlist.xcstrings` and
    `local.properties`;
  - the untracked `shared/schemas/pl.cuyer.rusthub.database.RustHubDatabase/34.json`.
- **Ask before pushing.** Nothing is pushed without the owner's yes, and the final checks
  end by asking.
- **Other sessions edit this tree at the same time.** Each edit asserts the text it
  replaces. Read `git diff` for your paths before each commit, and leave other changes alone.
- **Commands:**
  - Tests: `./gradlew :shared:testAndroidHostTest --tests '<pattern>'` runs commonTest and
    androidHostTest. Results land in `shared/build/test-results/testAndroidHostTest/`.
  - iOS compile: `./gradlew :shared:compileKotlinIosSimulatorArm64`. Run it after any task
    that touches `expect`/`actual`, Koin or Compose code.
  - Device builds:
    - Android: `productionDebug` only, never the development flavour.
    - iOS: the simulator, as the project's verification notes describe.
- **Code:** 4-space indent and lines of at most 100 characters. Mirror Farming's layering.
- **Strings:**
  - Every user-visible string comes from `SharedRes`: `StringProvider` in ViewModels,
    `stringResource` in UI.
  - Add each string to all eight locales in the same commit: `base`, `de`, `es`, `fr`,
    `pl`, `pt`, `ru` and `uk`.
  - Write literal UTF-8, never `\uXXXX`.
  - Counts go in `plurals.xml` (`StringProvider.plural` / `pluralStringResource`).
  - Copy follows PRODUCT.md's voice.
- **Performance (spec anti-goal and the Compose audit rule):**
  - State that changes every frame is read in layout or draw (`Modifier.layout`,
    `graphicsLayer`, `DrawScope`), never in composition. That covers pan, zoom, drag
    position and the flow dash phase.
  - Draw code allocates nothing per frame: cache paths, text layouts and painters.
- **Farming:**
  - With the flag off, Farming is exactly today's screen.
  - With it on, only Farming's top bar title and the Base switch above its content change.
  - Its tab content, clones, interstitial pacing and analytics names never change.

## Rulings made while writing this plan

The owner can veto any of these at review.

1. **Plan 3 is split into 3a and 3b** (above). *Cost:* two reviews instead of one.
2. **`ELECTRICITY_PLANNER_ENABLED` defaults to `BuildType.isDebug`.**
   - Release builds start with it off, as the spec says.
   - Debug builds start with it on, so device checks need no change to production Remote
     Config.
   - The shell reads it once per composition, so a fetch mid-session never swaps the bar.
   - *Cost if wrong:* a debug build on a tester's phone shows Base.
3. **Base's segments are two top-level keys that replace each other.**
   - `screen_view` keeps "FarmingCalculator" for Farming.
   - The existing farming-interstitial watcher sees a switch from the Farming segment as
     leaving Farming, as spec §7 wants.
   - *Cost:* `ElectricityPlans` exists as a stack even with the flag off; nothing can reach
     it then.
4. **"New plan" creates a plan named "New plan" and opens it at once.**
   - The name is numbered when taken ("New plan 2").
   - Renaming lives in the editor.
   - *Cost:* naming takes a tap in the editor.
5. **Element and wire ids are short per-plan sequences** (`e1`, `w1`), not UUIDs. Ids only
   need to be unique inside a plan, and Plan 4's share payload stays small. *Cost:* none
   known.
6. **Undo keeps 50 steps.** A whole drag is one step.
7. **Autosave waits 600 ms after the last change** and runs in an app-scoped autosaver.
   - It flushes when the app stops, when the editor closes, and before rename and
     duplicate.
   - *Cost if wrong:* a kill inside 600 ms of an edit, with no stop event first, loses that
     edit.
8. **Edit-mode numbers come from the plan run 2 game-seconds from its start time.**
   - Roots start at 1 s (doc §3.5), and the doc's healthy-circuit golden reads at 2 s.
   - Water that needs longer stays at its start level until simulation mode (3b): a pump's
     first pump comes at 20 s, a container's first push at 10 s.
   - Pumps and catchers always count as water sources, so edit mode raises no false
     `NO_FLUID_SOURCE`.
9. **The power balance is `+Σ output of root entities with power / −Σ consumption of
   consumers that receive any power`.** This matches the mockup's "+40 / −10 rW": a turret
   getting 8 of its 10 rW counts 10, and an unlit lamp counts 0.
10. **Palette categories, for items the spec does not place:**
    - routing (branch, splitter, root combiner, blocker, cable tunnel) goes under Power;
    - switches, buttons and sensors go under Logic.
11. **A wire may join an element to itself** (an output into its own input). Plan 1's goldens
    wire a memory cell into itself, so the editor does not reject it.
12. **The editor is always a single pane.** It carries no list/detail metadata, so tablets
    never put it beside the list. It hides the navigation suite, like the paywall, and that
    hides the banner with it.
13. **Debug builds get "Add a 100-element test plan"** in the plans list's overflow, for
    the device performance check. *Cost:* a debug-only code path in production code.
14. **Flow dashes animate in 3a.** The spec puts them on the board, not only in simulation
    mode, and edit-mode readings show what flows 2 s in.
15. **No "▶ Simulate" button until 3b, and no Share item until Plan 4.** A dead button would
    have no explanation.
16. **The board keeps its dark blueprint palette in both app themes.** The mockups define
    one dark palette, and the chrome around the board follows the theme. *Cost:*
    light-theme users get a dark board.
17. **Water reads in whole ml per minute**, not the mockup's ml/s.
    - The game's own item texts use ml/min (pump 510, sprinkler 120).
    - It also avoids decimals and their per-locale separators.
18. **Rename is not an undo step, and list rows only open plans.** Rename is the name's only
    writer (Plan 2). Rename, duplicate and delete live in the editor menu, where spec §4
    puts them. *Cost:* deleting several plans means opening each.
19. **The side panel starts at Medium width, at any height.** A bottom sheet on a phone on
    its side would cover the board.
20. **The strip's clock is the plan's start time in edit mode.** Tapping it opens a 24-hour
    picker. The spec names a start time but no place to set it.
21. **A move is committed once per drag.** The live drag position stays in the UI and is
    read in draw and layout, so a drag never recomposes the screen. The ViewModel gets one
    `MoveElement` at the drop.

## Review Focus

1. **An element whose item left the catalog** stays on the board as an "unknown element"
   node.
   - Its wires are kept and drawn.
   - It has no readings and is listed in problems.
   - Every other edit still works, including deleting it. Pinned in Task 2 and Task 6.
2. **The process is killed inside the 600 ms autosave window** after an edit. The app
   reaching ON_STOP flushes the pending save first, so reopening shows the edit. Pinned in
   Task 6 (stop flush) and checked on device in Task 13.
3. **A plan from a newer app, or an unreadable row**, opens to "update the app" or "can't
   open this plan" with Back. It never crashes and is never written to. Pinned in Task 6.
4. **About 100 elements and 150 wires** stay smooth while dragging, panning, zooming and
   animating flow. Readings recompute off the main thread, and a newer edit cancels the older
   run. Pinned in Task 6 (debounce and cancellation). Tasks 9, 10 and 12 keep pan, zoom and
   drag out of composition (Ruling 21). Measured in Task 13.
5. **Connection rules:**
   - A drop on an occupied port, output on output, power on water, or input on input is
     refused, and the refusal says why in one line.
   - Each port takes one wire at both ends.
   - A wire whose port vanished from the catalog stays drawn and shows `UNKNOWN_PORT`.
   - Pinned in Task 2.

---

## File map

Create, under `.../`:
- `domain/model/electricity/PlanReadings.kt`: `PlanReadings`.
- `domain/usecase/electricity/ReadElectricityPlanUseCase.kt`
- `presentation/features/electricity/editor/PlanEdits.kt`: edits, `ConnectResult`, ids.
- `presentation/features/electricity/editor/EditHistory.kt`
- `presentation/features/electricity/editor/Palette.kt`: `PaletteCategory`, `PaletteEntry`,
  `buildPalette`.
- `presentation/features/electricity/editor/ElementSettingsSpec.kt`
- `presentation/features/electricity/editor/ElectricityPlanAutosaver.kt`
- `presentation/features/electricity/editor/ElectricityEditorViewModel.kt`, `…State.kt`,
  `…Action.kt`
- `presentation/features/electricity/plans/ElectricityPlansViewModel.kt`, `…State.kt`,
  `…Action.kt`, `DemoPlans.kt`
- `ui/feature/electricity/ElectricityPlansScreen.kt`, `BaseHeader.kt`
- `ui/feature/electricity/editor/`:
  - pure: `BoardGeometry.kt`, `BoardInteraction.kt`, `NodeValues.kt`, `SummaryText.kt`,
    `BoardSemantics.kt`;
  - Compose: `ElectricityEditorScreen.kt`, `BoardCanvas.kt`, `BoardGestures.kt`,
    `BoardPalette.kt` (colours and sizes), `PaletteSheet.kt`, `ElementSheet.kt`,
    `WireSheet.kt`, `ProblemsSheet.kt`, `SummaryStrip.kt`, `EditorDialogs.kt`,
    `EditorSidePanel.kt`.

Modify: the engine files Task 1 names; `Destination.kt`, `AppDestinationSavedState.kt`,
`BottomNavItem.kt`, `NavigationState.kt` (`Navigator`), `NavigationRoot.kt`,
`NavigationEntries.kt`, `TestTags.kt`, `FarmingScreen.kt` (an optional header only),
`RemoteConfig.kt` and its two actuals, `user_preferences.proto` with its data source and
repository, `AnalyticsEvent.kt`, `KoinInitializer.kt` and its two platform modules,
`baselineprofile/.../Journeys.kt` and `MainJourneysBaselineProfile.kt`, the moko strings and
plurals in eight locales, and `docs/electricity-planner.md`.

---
### Task 1: Edit-mode readings

**Files:**
- Modify: `.../domain/model/electricity/SimulationResults.kt`
- Modify: `.../data/electricity/engine/IoEntity.kt` and `Simulation.kt`
- Modify: `.../data/electricity/engine/entity/WaterPump.kt`, `WaterCatcher.kt`, `Sprinkler.kt`,
  `WaterPurifier.kt` and `PoweredWaterPurifier.kt`
- Create: `.../domain/model/electricity/PlanReadings.kt`
- Create: `.../domain/usecase/electricity/ReadElectricityPlanUseCase.kt`
- Modify: `docs/electricity-planner.md` (new `## 10. Editor`, with `### 10.1 Readings`)
- Test: `commonTest/.../data/electricity/engine/PlanTotalsTest.kt` (new), the five water
  entities' existing tests, and `commonTest/.../domain/usecase/electricity/ReadElectricityPlanUseCaseTest.kt` (new)

**Interfaces:**
- Consumes: Plan 1's `Simulation.create`, `advanceSeconds`, `settle`, `snapshot` and
  `ProblemFinder.find`, and `RuleKeys.ROOT_START_DELAY_SECONDS`.
- Produces:
  - `ElementReading.waterPerSecond: Double`, defaulting to `0.0`. It is positive for water
    made and negative for water used, in ml per game-second.
  - `data class PlanTotals(val generatedRw: Int = 0, val usedRw: Int = 0, val waterInPerSecond: Double = 0.0, val waterOutPerSecond: Double = 0.0, val batteryPercent: Int? = null, val batteryTrend: Int = 0)`
  - `SimulationSnapshot.totals: PlanTotals`, defaulting to `PlanTotals()`.
  - `data class PlanReadings(val snapshot: SimulationSnapshot, val problems: List<PlanProblem>)`
  - `class ReadElectricityPlanUseCase { operator fun invoke(plan: ElectricityPlan, catalog: Map<String, ElectricityComponent>, rules: ElectricityRules): PlanReadings }`.
    It does no I/O; the caller picks the dispatcher.

- [ ] **Step 1: Write the failing tests**

In `PlanTotalsTest` (commonTest, using `PlanBuilder`, `simOf` and `CatalogFixtures`):

```kotlin
@Test
fun `totals count root output and the demand of consumers that get power`() {
    val sim = simOf(sourceToConsumer(CatalogFixtures.genericSource))
    sim.advanceSeconds(2.0)
    val totals = sim.snapshot().totals
    assertEquals(100, totals.generatedRw)
    assertEquals(5, totals.usedRw)
}

@Test
fun `an unwired consumer uses nothing`() {
    val plan = PlanBuilder().apply { add(CatalogFixtures.genericConsumer, "c") }.build()
    val sim = simOf(plan).apply { advanceSeconds(2.0) }
    assertEquals(0, sim.snapshot().totals.usedRw)
}

@Test
fun `battery level is the stored share of all batteries, with no trend when idle`() {
    val plan = PlanBuilder().apply {
        add(CatalogFixtures.electricBatteryRechargableLarge, "b",
            ElementSettings(startLevelPercent = 50))
    }.build()
    val totals = simOf(plan).apply { advanceSeconds(2.0) }.snapshot().totals
    assertEquals(50, totals.batteryPercent)
    assertEquals(0, totals.batteryTrend)
}

@Test
fun `a plan without batteries has no battery level`() {
    val sim = simOf(sourceToConsumer(CatalogFixtures.genericSource)).apply { advanceSeconds(2.0) }
    assertNull(sim.snapshot().totals.batteryPercent)
}

@Test
fun `a charging battery trends up`() { /* genericSource "Power Out A" into the large battery's
    power input: after 2 s, batteryTrend == 1 */ }

@Test
fun `water totals add the makers and the users separately`() {
    /* a powered waterpump (FRESH) into a water.barrel at 50 % start level, the barrel into
       electric.sprinkler: waterInPerSecond == 8.5 (170 ml per 20 s), and
       waterOutPerSecond == 2.0 (the sprinkler, doc §7.42) */
}
```

In each water entity's existing test class, add one row:
- **`WaterPumpTest`:** `a powered pump makes 8.5 ml a second, an unpowered one none`
  (`waterpump.AmountPerPump` 170 over `waterpump.PumpInterval` 20).
- **`WaterCatcherTest`:** `a catcher's water rate follows its collect rule`, in clear
  weather:
  - small: `3.0 / 60` (`CeilToInt(10 × 0.25)` every 60 s);
  - large: `8.0 / 60`;
  - small with `SetRain(true)`: `5000.0 / 60`.
- **`SprinklerTest`:** `an On sprinkler uses 2 ml a second, an Off one none`.
- **Both purifier tests:** `a processing purifier uses water at its processing rate`, with
  the value doc §7.40 and §7.41 give: `waterToProcessPerMinute / 60` while it processes,
  0 while idle.

In `ReadElectricityPlanUseCaseTest` (commonTest):

```kotlin
private val read = ReadElectricityPlanUseCase()
private val rules = ElectricityRules.Default

@Test
fun `a healthy circuit reads powered with no problems`() {
    val readings = read(sourceToConsumer(CatalogFixtures.genericSource), CatalogFixtures.all, rules)
    assertEquals(emptyList(), readings.problems)
    assertTrue(readings.snapshot.elements.getValue("c").powered)
}

@Test
fun `an unwired consumer reads INPUT_UNCONNECTED`() {
    val plan = PlanBuilder().apply { add(CatalogFixtures.genericConsumer, "c") }.build()
    val readings = read(plan, CatalogFixtures.all, rules)
    assertEquals(listOf(PlanProblem(PlanProblemType.INPUT_UNCONNECTED, elementId = "c")),
        readings.problems)
}

@Test
fun `the plan is read at its start time`() {
    val plan = sourceToConsumer(CatalogFixtures.electricSolarpanelLarge, startHour = 0.0)
    val readings = read(plan, CatalogFixtures.all, rules)
    assertTrue(readings.snapshot.hourOfDay < 0.01)
    assertEquals(PlanProblemType.UNDERPOWERED, readings.problems.single().type)
}

@Test
fun `an element missing from the catalog is UNKNOWN_ELEMENT and has no reading`() {
    val plan = PlanBuilder().apply { add(CatalogFixtures.genericConsumer, "c") }.build()
        .let { it.copy(elements = it.elements + PlacedElement("x", "gone.item", 0f, 0f)) }
    val readings = read(plan, CatalogFixtures.all, rules)
    assertTrue(PlanProblem(PlanProblemType.UNKNOWN_ELEMENT, elementId = "x") in readings.problems)
    assertNull(readings.snapshot.elements["x"])
}
```

Use the fixtures' real names: `electricSolarpanelLarge` if that is the fixture's property name.
Check `CatalogFixtures` and use what is there.

- [ ] **Step 2: Run the tests and watch them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.data.electricity.*' --tests 'pl.cuyer.rusthub.domain.usecase.electricity.ReadElectricityPlanUseCaseTest'`
Expected: compilation fails on `totals`, `waterPerSecond`, `PlanReadings` and
`ReadElectricityPlanUseCase`.

- [ ] **Step 3: Implement**

- **`IoEntity`:**
  - Add `open fun waterPerSecond(): Double = 0.0`, and have `reading()` fill
    `ElementReading.waterPerSecond`.
  - Lift `ProblemFinder`'s consumer test into `val isConsumer: Boolean get() = logsPower && consumptionAmount() > 0`,
    and have `ProblemFinder` use it.
- **The five water entities:** each overrides `waterPerSecond()` from its own rule fields,
  citing its §7 section in KDoc.
  - The pump counts only while it has power.
  - The catcher counts at the rate it would collect now: weather in, the random interval
    part out.
  - The sprinkler counts only while On.
  - A purifier counts only while it processes.
- **`Simulation.snapshot()` computes `totals`:**
  - `generatedRw`: Σ `reading.output` over entities with `isRootEntity()` and `hasPower`.
  - `usedRw`: Σ `consumptionAmount()` over `isConsumer` entities whose main power input
    receives more than 0.
  - Water: Σ of the positive and of the negative `waterPerSecond`, each as a positive
    number.
  - `batteryPercent`: `floor(Σ stored / Σ capacity × 100)` over `ElectricBattery` entities;
    null when the plan has none.
  - `batteryTrend`: the sign of Σ (battery input − battery output).
- **`ReadElectricityPlanUseCase`:** `Simulation.create(plan, catalog, rules)`, then
  `advanceSeconds(rules.param(RuleKeys.ROOT_START_DELAY_SECONDS) + 1.0)`, then `settle()`.
  Return `PlanReadings(sim.snapshot(), ProblemFinder.find(sim))`. Like Farming's
  `SolveBreedingPlanUseCase`, it imports the data engine directly.
- **`docs/electricity-planner.md` §10.1:**
  - what edit mode runs (2 s from the start time) and why;
  - the totals formulas;
  - each water rate with its source section;
  - Rulings 8 and 9.

- [ ] **Step 4: Run the tests and watch them pass**

Run: the Step 2 command, then `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.data.electricity.*'`.
Expected: BUILD SUCCESSFUL. The whole engine suite stays green: the golden readings must not
change.

- [ ] **Step 5: Commit**

```bash
git add -- .../domain/model/electricity/SimulationResults.kt .../domain/model/electricity/PlanReadings.kt \
  .../domain/usecase/electricity/ReadElectricityPlanUseCase.kt .../data/electricity/engine/ \
  shared/src/commonTest/kotlin/pl/cuyer/rusthub/data/electricity/ \
  shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/usecase/electricity/ReadElectricityPlanUseCaseTest.kt \
  docs/electricity-planner.md
git commit -m "Feat: electricity edit-mode readings and plan totals" -- <the same paths>
```
(Expand `.../` to the full path in the real command.)

---

### Task 2: Plan edits and undo history

**Files:**
- Create: `.../presentation/features/electricity/editor/PlanEdits.kt`
- Create: `.../presentation/features/electricity/editor/EditHistory.kt`
- Test: `commonTest/.../presentation/features/electricity/editor/PlanEditsTest.kt`, `EditHistoryTest.kt`

**Interfaces:**
- Consumes: `ElectricityPlan`, `PlacedElement`, `Wire`, `WireColor`, `ElementSettings`,
  `ElectricityComponent` and `IoPort` (Plan 1).
- Produces:
  - `data class PortRef(val elementId: String, val port: String)`
  - `enum class ConnectRejection { KIND_MISMATCH, NOT_OUTPUT_TO_INPUT, PORT_TAKEN, UNKNOWN_PORT }`
  - `sealed interface ConnectResult { data class Connected(val plan: ElectricityPlan, val wireId: String); data class Rejected(val reason: ConnectRejection) }`
  - `object PlanEdits`, with these members:
    - `nextElementId(plan): String`
    - `nextWireId(plan): String`
    - `addElement(plan, shortName: String, x: Float, y: Float, settings: ElementSettings): Pair<ElectricityPlan, String>`
    - `moveElement(plan, id, x, y): ElectricityPlan`
    - `deleteElement(plan, id): ElectricityPlan`
    - `duplicateElement(plan, id): Pair<ElectricityPlan, String>`
    - `updateSettings(plan, id, settings): ElectricityPlan`
    - `check(plan, catalog, a: PortRef, b: PortRef): ConnectRejection?`
    - `connect(plan, catalog, a: PortRef, b: PortRef): ConnectResult`
    - `deleteWire(plan, wireId): ElectricityPlan`
    - `setWireColor(plan, wireId, color: WireColor?): ElectricityPlan`
  - `data class EditHistory(val past: List<ElectricityPlan> = emptyList(), val future: List<ElectricityPlan> = emptyList(), val capacity: Int = 50)`,
    with these members:
    - `canUndo`, `canRedo`
    - `record(before): EditHistory`
    - `undo(current): Pair<EditHistory, ElectricityPlan>?`
    - `redo(current): Pair<EditHistory, ElectricityPlan>?`

- [ ] **Step 1: Write the failing tests**

`PlanEditsTest` builds its catalog from `CatalogFixtures` (`genericSource`,
`genericConsumer`, `waterpump`, `water.barrel`), with these cases:

```kotlin
@Test fun `new ids continue after the highest existing one`() {
    // elements e1, e2, e7 and "s" -> "e8"; no elements -> "e1"; wires w3 -> "w4"
}
@Test fun `adding an element places it with the given settings`()
@Test fun `deleting an element removes its wires`()
@Test fun `duplicating copies settings with an offset of 64 and no wires`()
@Test fun `connect stores the wire output first, whichever port the drag started on`() {
    // a = consumer "Power In", b = source "Power Out A" -> Connected; wire.fromElementId == source
}
@Test fun `a new wire takes the ports' kind and the default colour`() // kind ELECTRIC, color null
@Test fun `power to water is refused`()        // KIND_MISMATCH: pump "Power In" to barrel water input
@Test fun `output to output is refused`()      // NOT_OUTPUT_TO_INPUT
@Test fun `input to input is refused`()        // NOT_OUTPUT_TO_INPUT
@Test fun `a port with a wire is refused at either end`()  // PORT_TAKEN, from side and to side
@Test fun `a port the catalog does not list is refused`()  // UNKNOWN_PORT, element "gone.item"
@Test fun `an element may be wired into itself`()          // memory-cell style: Connected
@Test fun `check agrees with connect`()  // same cases: check(...) == (connect(...) as? Rejected)?.reason
```

`EditHistoryTest`:

```kotlin
@Test fun `undo returns the plan before the last edit and redo brings it back`()
@Test fun `a new edit clears redo`()
@Test fun `history keeps at most capacity steps, dropping the oldest`()  // capacity 3, 5 records
@Test fun `undo with no past is null`()
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.presentation.features.electricity.editor.*'`
Expected: compilation fails on the missing types.

- [ ] **Step 3: Implement**

- **Ids:** `e`/`w` plus one more than the highest numeric suffix among ids of that form
  (Ruling 5).
- **`duplicateElement`:** offsets by `DUPLICATE_OFFSET = 64f` on both axes.
- **`connect`/`check`:**
  - Resolve each `PortRef` through `catalog[element.shortName]?.ports`. A missing element,
    component or port gives `UNKNOWN_PORT`.
  - Order the pair so the OUTPUT comes first. Two outputs or two inputs give
    `NOT_OUTPUT_TO_INPUT`.
  - Then check `KIND_MISMATCH` (port kinds differ).
  - Then check `PORT_TAKEN`: any wire already on that output, or on that input.
  - The new wire is `Wire(nextWireId, from…, to…, kind = port kind, color = null)`.
- **Self-wiring is allowed** (Ruling 11).
- **`EditHistory.record`** appends `before` to `past` (keeping the last `capacity` entries)
  and clears `future`.

- [ ] **Step 4: Run the tests and watch them pass**

Run: the Step 2 command.
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

`Feat: electricity plan edits and undo history`, staging the four files.

---

### Task 3: Palette and element settings

**Files:**
- Create: `.../presentation/features/electricity/editor/Palette.kt`
- Create: `.../presentation/features/electricity/editor/ElementSettingsSpec.kt`
- Test: `commonTest/.../presentation/features/electricity/editor/PaletteTest.kt`, `ElementSettingsSpecTest.kt`

**Interfaces:**
- Consumes: `ElectricityComponent`, `IoKind`, `ElementSettings`, `ElectricityRules`.
- Produces:
  - `enum class PaletteCategory { POWER, LOGIC, CONSUMERS, WATER }`
  - `data class PaletteEntry(val shortName: String, val name: String, val iconUrl: String?, val category: PaletteCategory, val needsPower: Boolean)`
  - `fun buildPalette(catalog: Collection<ElectricityComponent>): List<PaletteEntry>`:
    visible items only, by category order, then name.
  - `fun List<PaletteEntry>.search(query: String): List<PaletteEntry>`
  - `enum class SettingKind { LABEL, BRANCH_AMOUNT, TIMER_SECONDS, COUNTER_TARGET, RF_FREQUENCY, SWITCHED_ON, WATER_SOURCE, WIND_PERCENT, START_LEVEL }`
  - `object ElementSettingsSpec`, with these members:
    - `kinds(shortName): List<SettingKind>`
    - `range(kind, shortName, rules): IntRange?`
    - `defaults(shortName, rules): ElementSettings`

- [ ] **Step 1: Write the failing tests**

`PaletteTest`, over the catalog short names that exist today (the 2026-12-13 export):

```kotlin
@Test fun `sources, batteries and routing are Power`() {
    // electric.solarpanel.large, electric.generator.small, generator.wind.scrap,
    // electric.battery.rechargable.large, electrical.branch, electric.splitter,
    // electrical.combiner, electric.blocker, electric.cabletunnel
}
@Test fun `gates, memory, timers, RF, switches, buttons and sensors are Logic`() {
    // electric.andswitch, electric.xorswitch, electrical.memorycell, electric.counter,
    // electric.timer, electric.random.switch, electric.rf.broadcaster, electric.switch,
    // smart.switch, electric.button, electric.pressurepad, electric.hbhfsensor,
    // electric.laserdetector, storage.monitor
}
@Test fun `anything with a water port is Water, the pump included`() {
    // waterpump, water.barrel, electric.sprinkler, fluid.splitter, fluid.switch,
    // powered.water.purifier
}
@Test fun `everything else that takes power is a Consumer`() // ceilinglight, autoturret
@Test fun `industrial items, items without ports and the command block are hidden`() {
    // industrial.conveyor, hopper, storageadaptor, abovegroundpool, command.block
}
@Test fun `needs power means an electric input and a consumption above zero`() {
    // ceilinglight and waterpump true; electric.sprinkler (water only) and electric.splitter false
}
@Test fun `search matches the name, ignoring case and surrounding spaces`()
```

`ElementSettingsSpecTest`:
- `the branch offers its amount, the timer its length, the counter its target`
- `RF parts offer a frequency, switches an on state, the pump a water source`
- `batteries and water containers offer a start level`
- `every element offers a label`
- `defaults are the engine's own defaults`:
  - compare with what the entity reads when a setting is null (doc §7.7, §7.15, §7.16 and
    §7.27);
  - for example, the branch's default amount equals the rule the branch entity falls back
    to.
- `ranges are the ones the engine clamps to`

- [ ] **Step 2: Run the tests and watch them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.presentation.features.electricity.editor.*'`
Expected: compilation fails.

- [ ] **Step 3: Implement**

- **Categories:**
  - WATER: any FLUID port. This is checked first.
  - POWER: `generation != null`, a battery, or a routing short name (Ruling 10).
  - LOGIC: the logic, switch, button and sensor short names listed in Step 1.
  - CONSUMERS: everything else.
  - Keep the short-name sets in `Palette.kt`, as named private sets.
- **Hidden:** any INDUSTRIAL or KINETIC port, no ports at all, or `command.block`.
- **`needsPower`:** an ELECTRIC input and `consumption ?: 0 > 0`.
- **`ElementSettingsSpec`:**
  - Read each default and range from the same rule keys and entity code the engine uses.
    Do not copy numbers.
  - Where the entity clamps (branch amount, timer length, RF frequency), the range is that
    clamp.

- [ ] **Step 4: Run the tests and watch them pass**

Run: the Step 2 command.
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

`Feat: electricity palette and element settings`, staging the four files.

---

### Task 4: Board geometry

**Files:**
- Create: `.../ui/feature/electricity/editor/BoardGeometry.kt`. It is pure math on Compose
  `Offset`, `Size` and `Rect`, and tested in commonTest.
- Test: `commonTest/.../ui/feature/electricity/editor/BoardGeometryTest.kt`

**Interfaces:**
- Consumes: `ElectricityPlan`, `PlacedElement`, `ElectricityComponent`, `IoPort`,
  `PortRef` (Task 2).
- Produces, all in board units (dp at scale 1):
  - Constants: `NODE_RADIUS = 28f`, `PORT_SIZE = 10f`, `PORT_TOUCH_RADIUS_DP = 24f`,
    `MIN_SCALE = 0.3f`, `MAX_SCALE = 3f`, `LABEL_MARGIN = 40f`.
  - `data class BoardTransform(val offset: Offset = Offset.Zero, val scale: Float = 1f)`,
    with these members:
    - `toScreen(board: Offset): Offset`
    - `toBoard(screen: Offset): Offset`
    - `panned(by: Offset): BoardTransform`
    - `zoomed(factor: Float, focus: Offset): BoardTransform`
  - `fun portPosition(element: PlacedElement, component: ElectricityComponent, port: IoPort): Offset`
  - `data class WireCurve(val start: Offset, val control: Offset, val end: Offset)`, with
    `fun point(t: Float): Offset`.
  - `fun wireCurve(from: Offset, to: Offset): WireCurve`
  - `fun hitPort(plan, catalog, board: Offset, scale: Float): PortRef?`
  - `fun hitElement(plan, board: Offset): String?`
  - `fun hitWire(plan, catalog, board: Offset, scale: Float): String?`
  - `fun visibleRect(transform, viewport: Size): Rect`
  - `fun isVisible(element: PlacedElement, rect: Rect): Boolean`
  - `fun isVisible(curve: WireCurve, rect: Rect): Boolean`
  - `fun fitTransform(plan, viewport: Size, padding: Float = 48f): BoardTransform`

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `toBoard undoes toScreen`()  // several transforms and points, within 1e-3
@Test fun `zoom keeps the focus point still and clamps the scale`() {
    val t = BoardTransform(Offset(10f, 20f), 1f).zoomed(2f, focus = Offset(100f, 100f))
    assertEquals(BoardTransform(Offset(10f, 20f), 1f).toBoard(Offset(100f, 100f)),
        t.toBoard(Offset(100f, 100f)))
    assertEquals(MAX_SCALE, BoardTransform(scale = 2f).zoomed(10f, Offset.Zero).scale)
    assertEquals(MIN_SCALE, BoardTransform(scale = 0.5f).zoomed(0.01f, Offset.Zero).scale)
}
@Test fun `inputs sit on the top half of the rim and outputs on the bottom half`()
@Test fun `ports spread evenly and stay on the rim`()  // distance from centre == NODE_RADIUS
@Test fun `a port is hit within 24 dp of screen distance at any zoom`() // scale 0.5, 1, 2
@Test fun `the nearest port wins where touch targets overlap`()
@Test fun `a wire is hit near its sagging curve, not near its straight chord`()
@Test fun `a wire sags downwards, more for longer wires, up to a limit`()
@Test fun `fit to view shows every element with the padding`()
@Test fun `an empty plan fits to the default transform`()
@Test fun `culling keeps an element whose label reaches into the view`()
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.ui.feature.electricity.editor.*'`
Expected: compilation fails.

- [ ] **Step 3: Implement**

- **Screen point:** `screen = board × scale + offset`.
- **Zoom:** clamp the scale, then solve the new offset so `focus` maps to the same board
  point.
- **Port angles** (y grows down):
  - input `i` of `n` sits at `π + (i + 1)·π/(n + 1)`;
  - output `j` of `m` sits at `(j + 1)·π/(m + 1)`;
  - the position is the element's centre `(x, y)` + `NODE_RADIUS · (cos, sin)`.
- **Curve:** a quadratic Bézier whose control point is the midpoint plus
  `(0, min(0.25 · distance, 80f))`.
- **Wire hit:** sample `point(t)` at 24 steps. The tolerance is `PORT_TOUCH_RADIUS_DP / scale`.
- **`visibleRect`:** the viewport mapped through `toBoard`. An element is visible when its
  circle, grown by `LABEL_MARGIN` below for its labels, meets the rect.
- **`fitTransform`:** the bounds of all elements grown by `NODE_RADIUS + LABEL_MARGIN`,
  scaled to fit, clamped, and centred.

- [ ] **Step 4: Run the tests and watch them pass**

Run: the Step 2 command.
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

`Feat: electricity board geometry`, staging the two files.

---
### Task 5: Destinations, rollout flag and the Base segment memory

**Files:**
- Modify: `.../presentation/navigation/Destination.kt` and `.../ui/navigation/AppDestinationSavedState.kt`
- Modify: `.../util/RemoteConfig.kt`, plus `RemoteConfig.android.kt` and `RemoteConfig.ios.kt`
  (their defaults maps)
- Modify: `shared/src/commonMain/proto/user_preferences.proto`, `.../UserPreferencesProto.kt`,
  `.../data/local/user/RustHubPreferencesDataSource.kt`, `UserPreferencesRepositoryImpl.kt`,
  `.../domain/repository/user/UserPreferencesRepository.kt`, `.../domain/model/UserPreferences.kt`
- Create: `.../domain/model/BaseSegment.kt`, and `.../domain/usecase/electricity/ObserveBaseSegmentUseCase.kt`
  and `SetBaseSegmentUseCase.kt`
- Test:
  - `androidHostTest/.../ui/navigation/AppDestinationSavedStateTest.kt` (extend);
  - `commonTest/.../presentation/navigation/ElectricityDestinationsTest.kt` (new);
  - `commonTest/.../UserPreferencesProtoTest.kt` (new).

**Interfaces:**
- Produces:
  - `@Serializable @SerialName("ElectricityPlans") data object ElectricityPlans : AppDestination`
  - `@Serializable @SerialName("ElectricityEditor") data class ElectricityEditor(val planId: String) : AppDestination`
  - `toAnalyticsScreenName()` maps them to `"ElectricityPlans"` and `"ElectricityEditor"`.
    Farming keeps `"FarmingCalculator"`.
  - `RemoteConfigKeys.ELECTRICITY_PLANNER_ENABLED = "ELECTRICITY_PLANNER_ENABLED"`. Its
    default is `BuildType.isDebug` on both platforms (Ruling 2).
  - `enum class BaseSegment { ELECTRICITY, FARMING }`
  - `UserPreferences.baseSegment: BaseSegment = BaseSegment.ELECTRICITY`
  - `UserPreferencesRepository.setBaseSegment(segment: BaseSegment)`
  - Proto field `bool base_segment_farming = 17;`, mirrored as
    `@ProtoNumber(17) @SerialName("base_segment_farming") val baseSegmentFarming: Boolean = false`.
    Like `console_recommended`, it stays out of the Android portable backup allow-list.
  - `class ObserveBaseSegmentUseCase(repository) { operator fun invoke(): Flow<BaseSegment> }`
    maps the repository's preferences flow (the one `GetConsoleTabsUseCase` reads) through
    `distinctUntilChanged()`.
  - `class SetBaseSegmentUseCase(repository) { suspend operator fun invoke(segment: BaseSegment) }`

- [ ] **Step 1: Write the failing tests**

- **`AppDestinationSavedStateTest`:** add `electricityEditorSurvivesABackStackRoundTrip`,
  mirroring `consoleDetailsSurvivesABackStackRoundTrip` with `ElectricityEditor("p1")`.
  - Declaring the destinations without registering them turns the existing
    `everyDeclaredDestinationIsRegisteredForBackStackSaving` red too.
  - Raise its `names.size >= 23` floor by 2.
- **`ElectricityDestinationsTest`:** `planner screens have their own analytics names`.
  - `ElectricityPlans` gives `"ElectricityPlans"` and `ElectricityEditor("x")` gives
    `"ElectricityEditor"`.
  - `FarmingCalculator` still gives `"FarmingCalculator"`.
- **`UserPreferencesProtoTest`:**
  - `the Base segment survives a proto round trip`:
    `ProtoBuf.decodeFromByteArray<UserPreferencesProto>(ProtoBuf.encodeToByteArray(UserPreferencesProto(baseSegmentFarming = true))).baseSegmentFarming`
    is `true`.
  - `preferences saved before the field existed open Electricity`: bytes encoded from
    `UserPreferencesProto(consoleRecommended = true)` decode with
    `baseSegmentFarming == false`.

- [ ] **Step 2: Run the tests and watch them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.ui.navigation.AppDestinationSavedStateTest' --tests 'pl.cuyer.rusthub.presentation.navigation.ElectricityDestinationsTest' --tests 'pl.cuyer.rusthub.UserPreferencesProtoTest'`
Expected: compilation fails on the new names.

- [ ] **Step 3: Implement**

Each piece goes where its sibling already lives: `ConsoleServerDetails` for the destination
and its registration, `CONSOLE_SERVERS_ENABLED` for the flag, and `consoleRecommended` for the
preference chain.

- [ ] **Step 4: Run the tests and watch them pass**

Run: the Step 2 command, then `./gradlew :shared:compileKotlinIosSimulatorArm64`.
Expected: BUILD SUCCESSFUL for both.

- [ ] **Step 5: Commit**

`Feat: electricity planner destinations, flag and Base segment memory`, staging the files
above by path.

---

### Task 6: Editor ViewModel and autosaver

**Files:**
- Create: `.../presentation/features/electricity/editor/ElectricityPlanAutosaver.kt`
- Create: `.../presentation/features/electricity/editor/ElectricityEditorState.kt`,
  `ElectricityEditorAction.kt` and `ElectricityEditorViewModel.kt`
- Modify: `.../domain/model/analytics/AnalyticsEvent.kt`
- Modify: `shared/src/commonMain/moko-resources/*/strings.xml` (eight locales)
- Test:
  - `commonTest/.../presentation/features/electricity/editor/ElectricityPlanAutosaverTest.kt`;
  - `androidHostTest/.../presentation/features/electricity/editor/ElectricityEditorViewModelTest.kt`,
    set up like `ServerViewModelTest`: `Dispatchers.setMain(StandardTestDispatcher())`,
    relaxed mockk for `AppAnalytics`, `StringProvider` and `SnackbarController`, and Plan 2's
    `FakePlanDataSource` behind the real use cases.

**Interfaces:**
- Consumes:
  - Task 1: `ReadElectricityPlanUseCase` and `PlanReadings`.
  - Task 2: `PlanEdits`, `EditHistory`, `PortRef`, `ConnectResult` and `ConnectRejection`.
  - Task 3: `buildPalette` and `PaletteEntry`.
  - Task 5: `ElectricityEditor`.
  - Plan 2: `GetElectricityPlanUseCase` (returns `PlanDecodeResult?`),
    `SaveElectricityPlanUseCase`, `RenameElectricityPlanUseCase`,
    `DuplicateElectricityPlanUseCase(id, name)`, `DeleteElectricityPlanUseCase`,
    `ObserveElectricityCatalogUseCase` and `GetElectricityRulesUseCase`.
- Produces:
  - `class ElectricityPlanAutosaver(private val save: SaveElectricityPlanUseCase, private val scope: CoroutineScope, private val debounceMs: Long = 600)`,
    with these members:
    - `fun schedule(plan: ElectricityPlan)`: holds the newest plan per id and restarts that
      id's quiet timer.
    - `suspend fun flush(planId: String): PlanWriteResult?`: writes that id's pending plan
      now; null when nothing is pending.
    - `fun flushAsync(planId: String)`: the same, launched in `scope`, so it outlives the
      caller.
    - `fun discard(planId: String)`: drops the pending plan and its timer.
    - `val results: SharedFlow<AutosaveResult>`, with
      `data class AutosaveResult(val planId: String, val result: PlanWriteResult)`.
    - Writes are serialised by a `Mutex`. A write always sends the newest pending plan.
  - `enum class EditorStatus { LOADING, READY, NEWER_SCHEMA, UNREADABLE, MISSING }`
  - `sealed interface EditorSelection { data object None; data class Element(val id: String); data class Wire(val id: String) }`
  - `@Immutable data class ElectricityEditorState(...)`:
    - `status: EditorStatus = LOADING`
    - `plan: ElectricityPlan? = null`
    - `catalog: Map<String, ElectricityComponent> = emptyMap()`
    - `palette: List<PaletteEntry> = emptyList()`
    - `readings: PlanReadings? = null`
    - `selection: EditorSelection = EditorSelection.None`
    - `wireMode: Boolean = false`
    - `pendingPort: PortRef? = null`
    - `rejection: ConnectRejection? = null`
    - `canUndo: Boolean = false`, `canRedo: Boolean = false`
    - `focusElementId: String? = null`
    - `fitRequest: Int = 0`
  - `sealed interface ElectricityEditorAction`. Every later task uses exactly these names:
    - Elements: `AddElement(shortName, x, y)`, `MoveElement(id, x, y)` (sent once, at the
      drop: Ruling 21), `DeleteElement(id)`, `DuplicateElement(id)`,
      `UpdateSettings(id, settings)`
    - Wires: `Connect(a: PortRef, b: PortRef)`, `TapPort(port: PortRef)`, `DeleteWire(id)`,
      `SetWireColor(id, color: WireColor?)`
    - Plan: `SetStartHour(hour: Double)`, `Undo`, `Redo`, `Rename(name)`, `Duplicate`, `Delete`
    - Board: `Select(selection)`, `ToggleWireMode`, `FitToView`, `FocusProblem(problem: PlanProblem)`,
      `FocusConsumed`, `RejectionShown`
    - Lifecycle: `Stop`, `NavigateUp`
  - `class ElectricityEditorViewModel(planId: String, getPlan, autosaver, renamePlan, duplicatePlan, deletePlan, observeCatalog, getRules, readPlan: ReadElectricityPlanUseCase, analytics: AppAnalytics, snackbarController, stringProvider, computeDispatcher: CoroutineDispatcher = Dispatchers.Default)`.
    Saves go through the autosaver only. It exposes `state` and `uiEvent` as in CLAUDE.md
    §7.
  - `AnalyticsEvent.ElectricityPlanOpened(elementCount: Int)`: name
    `electricity_plan_opened`, param `element_count`.
- Strings (eight locales):
  - `electricity_save_failed`: "Couldn't save the plan. Your changes are still here."
  - `electricity_plan_removed`: "This plan was deleted."
  - `electricity_duplicate_failed`: "Couldn't copy the plan."
  - `electricity_copy_name`: "%s (copy)"

- [ ] **Step 1: Write the failing tests**

`ElectricityPlanAutosaverTest` (`runTest`, the scheduler's scope as `scope`, a
`FakePlanDataSource` holding plan "p"):

```kotlin
@Test fun `a scheduled plan is written once after 600 ms of quiet`()   // 599 ms: 0 writes; 600: 1
@Test fun `a newer schedule restarts the quiet time and wins`()        // writes only the newer plan
@Test fun `flush writes at once and reports the result`()              // returns SAVED; no later write
@Test fun `flush with nothing pending is null`()
@Test fun `discard drops the pending plan`()                           // 1 s later: 0 writes
@Test fun `a plan deleted meanwhile reports GONE on results`()
```

`ElectricityEditorViewModelTest`:

```kotlin
@Test fun `a stored plan opens READY with readings and logs plan opened`()
@Test fun `a plan from a newer app opens NEWER_SCHEMA and is never written`() // after edits: 0 writes
@Test fun `an unreadable row opens UNREADABLE and a missing id opens MISSING`()
@Test fun `an edit is saved after 600 ms of quiet`()
@Test fun `Stop saves the pending edit at once`()
@Test fun `NavigateUp saves the pending edit and navigates up`()
@Test fun `a move is one undo step and one save, with no new readings run`()
@Test fun `undo and redo restore plans, save them and clear a vanished selection`()
@Test fun `a refused connection reports why and changes nothing`()  // rejection == KIND_MISMATCH
@Test fun `wire mode connects two tapped ports and leaves wire mode armed`()
@Test fun `tapping a taken port in wire mode reports PORT_TAKEN`()
@Test fun `two quick edits show readings for the second only`() // collect states: none reflects edit 1 alone
@Test fun `an unknown element keeps its wires, has no reading and is a problem`()
@Test fun `deleting the open plan drops its pending save and navigates up`() // no write after delete
@Test fun `rename saves the pending edit first and keeps both`()  // stored: the edit and the new name
@Test fun `a save that finds the plan gone shows MISSING`()
@Test fun `duplicate opens the copy`()  // uiEvent Navigate(ElectricityEditor(copy id)), copy name "%s (copy)"
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.presentation.features.electricity.editor.*'`
Expected: compilation fails on the missing types.

- [ ] **Step 3: Implement**

- **Loading:** `getPlan(planId)` maps `null`, `NewerSchema`, `Invalid` and `Decoded` to
  `MISSING`, `NEWER_SCHEMA`, `UNREADABLE` and `READY`.
  - The catalog comes from `observeCatalog()`, keyed by short name; the palette is
    `buildPalette(it)`.
  - The rules come from `getRules()`.
  - Log `ElectricityPlanOpened` once, on the first `READY`.
  - Outside `READY`, every action except `NavigateUp` is ignored.
- **An edit:**
  - `history = history.record(before)`;
  - the plan is replaced;
  - `autosaver.schedule(plan)`;
  - readings are recomputed (below);
  - `rejection` is cleared.
- **A move:** `MoveElement` is an edit like any other, except that it starts no readings
  run, because positions never change readings.
- **Readings:**
  - Cancel the previous job, wait `READINGS_DEBOUNCE_MS = 150`, then run `readPlan` inside
    `withContext(computeDispatcher)`.
  - Publish only if the job is still active.
- **Wire mode:**
  - The first `TapPort` sets `pendingPort`. A taken port sets `rejection = PORT_TAKEN`
    instead.
  - The second tap runs `Connect`. Tapping the same port again clears `pendingPort`.
  - Wire mode stays on until `ToggleWireMode`.
- **`Rename(name)`:**
  - `autosaver.flush(planId)` first, then `renamePlan`.
  - `SAVED` updates the name in state. Rename is not an undo step, because rename is the
    name's only writer (Plan 2).
  - `GONE` sets `MISSING`, `REFUSED` keeps the old name, and `FAILED` shows
    `electricity_save_failed`.
- **`Duplicate`:** flush first, then `duplicatePlan(planId, copyName)`.
  - Success sends `UiEvent.Navigate(ElectricityEditor(copy.id))`.
  - Null shows `electricity_duplicate_failed`.
- **`Delete`:** `autosaver.discard(planId)`, then `deletePlan(planId)`, then
  `UiEvent.NavigateUp`.
- **`Stop`, `NavigateUp` and `onCleared`:** each calls `autosaver.flushAsync(planId)`.
  `NavigateUp` also sends `UiEvent.NavigateUp`.
- **Autosave results for this plan:**
  - `GONE` sets `MISSING` and shows `electricity_plan_removed`.
  - `FAILED` shows `electricity_save_failed` once until the next `SAVED`.
- **`FocusProblem`:** sets `focusElementId` to the problem's element, or for a wire problem
  to the wire's source element. It also selects that element or wire.
- **`FitToView`:** increments `fitRequest`.

- [ ] **Step 4: Run the tests and watch them pass**

Run: the Step 2 command.
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

`Feat: electricity editor view model and autosave`, staging the files above.

---

### Task 7: Plans list ViewModel

**Files:**
- Create: `.../presentation/features/electricity/plans/ElectricityPlansState.kt`,
  `ElectricityPlansAction.kt`, `ElectricityPlansViewModel.kt` and `DemoPlans.kt`
- Modify: `.../domain/model/analytics/AnalyticsEvent.kt`, and the strings in eight locales
- Test:
  - `androidHostTest/.../presentation/features/electricity/plans/ElectricityPlansViewModelTest.kt`;
  - `commonTest/.../presentation/features/electricity/plans/DemoPlansTest.kt`.

**Interfaces:**
- Consumes:
  - Plan 2: `ObserveElectricityPlansUseCase` (`Flow<List<ElectricityPlanSummary>>`),
    `ObserveElectricityCatalogUseCase`, `RefreshElectricityCatalogUseCase(language): Result<Unit>`,
    `CreateElectricityPlanUseCase(name): ElectricityPlan?` and `SaveElectricityPlanUseCase`
    (for the stress plan only).
  - Task 2: `PlanEdits`. Task 5: `ElectricityEditor`.
- Produces:
  - `enum class CatalogStatus { LOADING, READY, OFFLINE }`
  - `@Immutable data class PlanRowUi(val id: String, val name: String, val elementCount: Int, val updatedAtMs: Long, val imported: Boolean)`
  - `@Immutable data class ElectricityPlansState(val catalog: CatalogStatus = LOADING, val refreshing: Boolean = false, val plans: List<PlanRowUi> = emptyList(), val plansLoaded: Boolean = false, val creating: Boolean = false)`
  - `sealed interface ElectricityPlansAction { data object Retry; data object NewPlan; data class OpenPlan(val id: String); data object AddStressPlan }`
  - `object DemoPlans { fun stressPlan(catalog: Map<String, ElectricityComponent>, id: String, nowMs: Long): ElectricityPlan }`
  - `AnalyticsEvent.ElectricityPlanCreated(source: String)`: name `electricity_plan_created`,
    param `source`, with the values `"new"` and `"duplicate"`.
    - Task 6 logs `"duplicate"` on a successful duplicate. Add it there now, with a test in
      `ElectricityEditorViewModelTest`: `duplicate logs plan created`.
  - The ViewModel takes `currentLanguage: () -> Language`, wired in Koin as
    `{ getCurrentAppLanguage() }`.
- Strings (eight locales):
  - `electricity_new_plan_name`: "New plan"
  - `electricity_new_plan_name_numbered`: "New plan %d"
  - `electricity_create_failed`: "Couldn't create a plan."
  - `electricity_catalog_offline`: "Can't load the parts list. Check your connection."

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `opening refreshes the catalog once`()
@Test fun `a cached catalog is READY even when the refresh fails`()
@Test fun `no cached catalog and a failed refresh is OFFLINE, and Retry refreshes again`()
@Test fun `rows follow the stored plans, newest change first`()
@Test fun `new plan creates "New plan", logs it and opens it`()
@Test fun `a taken name is numbered from 2`()  // "New plan", "New plan 2" exist -> "New plan 3"
@Test fun `a failed create says so and opens nothing`()
@Test fun `AddStressPlan is ignored outside debug builds`()  // pass isDebug = false
```

The ViewModel takes `isDebug: Boolean = BuildType.isDebug`, so the last test can pass
`false`.

`DemoPlansTest`:
- `the stress plan has 100 elements and about 150 wires`: the element count is exactly 100,
  and the wire count is in 140..160.
- `every stress wire passes the editor's connection check`: for each wire `w`,
  `PlanEdits.check(plan without w, catalog, PortRef(w.from…), PortRef(w.to…)) == null`.
- `the stress plan reads without unknown elements`.

- [ ] **Step 2: Run the tests and watch them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.presentation.features.electricity.plans.*'`
Expected: compilation fails.

- [ ] **Step 3: Implement**

- **Catalog status:**
  - `observeCatalog()` decides it: a non-empty list is `READY`.
  - An empty list is `LOADING` while a refresh runs, and `OFFLINE` after the refresh fails.
  - `init` refreshes once. `Retry` refreshes again, unless one is already running.
- **Rows:** `observePlans()` mapped to `PlanRowUi`, keeping the data source's order.
  `plansLoaded` turns true on the first emission, so the empty state never flashes.
- **`NewPlan`:**
  - The name is the first of `electricity_new_plan_name` and
    `electricity_new_plan_name_numbered` (2, 3, …) that no current row uses.
  - `createPlan(name)` returns a plan: log `ElectricityPlanCreated("new")` and send
    `UiEvent.Navigate(ElectricityEditor(plan.id))`.
  - It returns null: show `electricity_create_failed`.
- **`AddStressPlan` (debug only, Ruling 13):**
  - `DemoPlans.stressPlan` is deterministic.
  - It lays out 10 columns of 10 elements, cycling small generators, batteries, branches,
    splitters, root combiners, switches and lights from the catalog.
  - It wires each element from the nearest earlier free compatible output with
    `PlanEdits.connect`, until 150 wires or nothing fits.
  - Store it through `createPlan` and `SaveElectricityPlanUseCase`, then open it.

- [ ] **Step 4: Run the tests and watch them pass**

Run: the Step 2 command, plus `--tests 'pl.cuyer.rusthub.presentation.features.electricity.editor.*'`
for the duplicate event.
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

`Feat: electricity plans list view model`

---

### Task 8: Base tab, plans list screen and wiring

**Files:**
- Modify: `.../ui/navigation/BottomNavItem.kt`, `NavigationState.kt` (`Navigator`),
  `NavigationRoot.kt`, `NavigationEntries.kt`, and `.../ui/testing/TestTags.kt`
- Modify: `.../ui/feature/farming/FarmingScreen.kt`. It gains `title` and `header`
  parameters whose defaults keep today's screen.
- Create: `.../ui/feature/electricity/BaseHeader.kt` and `ElectricityPlansScreen.kt`
- Create: `.../ui/feature/electricity/editor/ElectricityEditorScreen.kt`. In this task it
  holds only the status screens (loading, update the app, can't open, deleted) and an empty
  board placeholder; Tasks 9–12 fill it.
- Modify: `.../presentation/di/KoinInitializer.kt`, `KoinInitializer.android.kt`, `KoinInitializer.ios.kt`
- Modify: `baselineprofile/src/main/java/.../Journeys.kt` and `MainJourneysBaselineProfile.kt`
- Modify: the strings in eight locales
- Test:
  - `androidHostTest/.../ui/navigation/BaseNavigationTest.kt` (new);
  - `androidHostTest/.../presentation/di/ElectricityDependencyGraphTest.kt` (extend).

**Interfaces:**
- Consumes: Tasks 5–7.
- Produces:
  - `BottomNavKey.Base` (icon `Icons.Filled.Home`, label `base_tab`, test tag
    `TestTags.NAV_BASE = "nav_base"`).
  - `fun bottomNavItems(plannerEnabled: Boolean): List<BottomNavKey>`: Base sits in
    Farming's place when enabled, and the list equals today's when disabled.
  - `val topLevelNavKeys` adds `ElectricityPlans` always (Ruling 3).
  - `fun NavKey.toBottomNavKey(plannerEnabled: Boolean): BottomNavKey?`: with the flag on,
    `ElectricityPlans` and `FarmingCalculator` map to `Base`.
  - `fun Navigator.switchSegment(to: NavKey)`: replaces the last top-level entry with `to`,
    so Back never walks segments. It does nothing when `to` is already current.
  - `fun BaseSegment.rootKey(): NavKey`.
  - `@Composable fun BaseHeader(selected: BaseSegment, onSelect: (BaseSegment) -> Unit, modifier: Modifier = Modifier)`:
    an `AppSegment` pair, Electricity | Farming.
  - `@Composable fun ElectricityPlansScreen(state, onAction, header: @Composable () -> Unit, modifier)`
- Strings (eight locales):
  - `base_tab`: "Base"
  - `base_segment_electricity`: "Electricity"
  - `base_segment_farming`: "Farming"
  - `electricity_your_plans`: "Your plans"
  - `electricity_new_plan`: "New plan"
  - `electricity_empty_title`: "Plan your first circuit"
  - `electricity_empty_body`: "Place generators, batteries and lights, wire them up, and
    see what stays powered."
  - `electricity_from_link`: "from a link"
  - `electricity_retry`: reuse the app's existing retry string if there is one
  - `electricity_update_app_title`: "This plan needs a newer app"
  - `electricity_update_app_body`: "Update RustHub to open it."
  - `electricity_cant_open`: "This plan can't be opened."
  - plurals `electricity_element_count`: "%d element" / "%d elements"

**Base navigation rules:**
- **Flag:** NavigationRoot reads `ELECTRICITY_PLANNER_ENABLED` once:
  `remember { remoteConfig.getBoolean(…) }`.
- **The bar:**
  - It shows `bottomNavItems(enabled)`.
  - Tapping Base navigates to the current segment's root when Base is already showing,
    otherwise to `observeBaseSegment()`'s last value.
  - It is selected when `currentTopLevelKey.toBottomNavKey(enabled) == Base`.
- **The segments:**
  - Picking a segment calls `navigator.switchSegment(segment.rootKey())`, then
    `setBaseSegment(segment)`.
  - Farming's leave watcher keeps its rule: a switch to Electricity is a move towards a
    tab, as spec §7 wants.
- **The editor:** `ElectricityEditor` joins `hidesNavigationBar()`, which hides the banner
  too, and carries no list/detail metadata (Ruling 12).
- **Entries:**
  - `ElectricityPlans` shows `ElectricityPlansScreen` with `BaseHeader`.
  - `FarmingCalculator` passes `title = base_tab` and `header = BaseHeader` only when
    enabled.
  - `ElectricityEditor` gets `koinViewModel { parametersOf(key.planId) }`.
- **Plans screen (nav-entry variant B):**
  - The top bar is titled "Base", with the existing `SettingsIconButton`, then the header,
    then "Your plans".
  - Rows use M3 `ListItem`, per the list-row memory note. Each shows the name, then
    "N elements · <relative time>" plus " · from a link" for imports, and opens the plan.
  - "New plan" is a bottom button.
  - `OFFLINE` with no plans shows the app's offline empty state with Retry; `LOADING`
    shows the app's loading indicator.
  - An empty `READY` list shows the empty title and body with "New plan".
  - In debug builds, an overflow item "Add a 100-element test plan" sends `AddStressPlan`.
    That copy is debug-only and is not translated.

- [ ] **Step 1: Write the failing tests**

`BaseNavigationTest` builds a `NavigationState` from `NavBackStack`s directly, with no
composition:

```kotlin
@Test fun `switching segments replaces the top-level entry`()  // [Servers, Electricity] -> [Servers, Farming]
@Test fun `Back from a segment skips the other segment`()      // after switch, goBack -> Servers
@Test fun `switching to the current segment changes nothing`()
@Test fun `the bar shows Base in Farming's place only when enabled`()
@Test fun `both segments select Base when enabled, and Farming when disabled`()
@Test fun `the editor hides the navigation bar`()   // hidesNavigationBar(ElectricityEditor("p")); make it internal
```

`ElectricityDependencyGraphTest`: add `planner view models resolve`, covering
`ElectricityPlansViewModel` and `ElectricityEditorViewModel` with `parametersOf("p")`.

- [ ] **Step 2: Run the tests and watch them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.ui.navigation.*' --tests 'pl.cuyer.rusthub.presentation.di.ElectricityDependencyGraphTest'`
Expected: compilation fails.

- [ ] **Step 3: Implement**

- **Navigation and screens:** the rules above.
- **Koin:**
  - `ReadElectricityPlanUseCase`, `ObserveBaseSegmentUseCase` and `SetBaseSegmentUseCase`
    are factories in `appModule`.
  - `ElectricityPlanAutosaver` is a `single` with
    `CoroutineScope(SupervisorJob() + Dispatchers.Default)`.
  - Both ViewModels are registered in both platform modules, next to `FarmingViewModel`.
- **Baseline profile:**
  - Add `NAV_BASE = "nav_base"` to `Journeys.kt`.
  - `MainJourneysBaselineProfile` taps `NAV_BASE` when it exists, else `NAV_FARMING`, so
    the journey passes with the flag either way.

- [ ] **Step 4: Run the tests and watch them pass**

Run:
- the Step 2 command;
- `./gradlew :shared:compileKotlinIosSimulatorArm64`;
- the baseline profile module's Kotlin compile. Find its variant with
  `./gradlew :baselineprofile:tasks --all | grep -i 'compile.*Kotlin'`.

Expected: BUILD SUCCESSFUL for all three.

- [ ] **Step 5: Smoke check on Android**

1. Install `productionDebug` on an emulator (see the emulator memory notes).
2. Open Base.
3. Switch the segments, create a plan, press Back, and reopen the plan.
4. Switch to Farming and leave Base with Back. Back must not step through segments.

Expected: Farming looks exactly as before, under the "Base" title and switch.

- [ ] **Step 6: Commit**

`Feat: Base tab with electricity plans list`

---
### Task 9: Board rendering

**Files:**
- Create: `.../ui/feature/electricity/editor/BoardPalette.kt`: colours and sizes, taken
  from `editor-style.html` and `water.html`.
- Create: `.../ui/feature/electricity/editor/NodeValues.kt` (pure)
- Create: `.../ui/feature/electricity/editor/BoardCanvas.kt`
- Modify: `ElectricityEditorScreen.kt`, so the READY state shows the board.
- Modify: the strings in eight locales
- Test: `commonTest/.../ui/feature/electricity/editor/NodeValuesTest.kt`

**Interfaces:**
- Consumes:
  - Task 4: `BoardTransform`, `portPosition`, `wireCurve`, `visibleRect` and `isVisible`.
  - Task 6: `ElectricityEditorState`.
  - Task 1: `ElementReading.waterPerSecond`.
- Produces:
  - `sealed interface NodeValue`, with these cases:
    - `Generating(rw: Int)`
    - `Demand(got: Int, needed: Int)`
    - `Level(percent: Int, trend: Int)`
    - `Water(mlPerMinute: Int)`
    - `Passing(rw: Int)`
    - `Unknown`
  - `fun nodeValue(component: ElectricityComponent?, reading: ElementReading?): NodeValue`
  - `enum class PillState { NORMAL, OFF, ERROR }`
  - `data class WirePill(val text: String, val state: PillState)`
  - `fun wirePill(wire: Wire, reading: WireReading?, problems: List<PlanProblem>): WirePill`
  - `@Composable fun BoardCanvas(state: ElectricityEditorState, transform: () -> BoardTransform, overlay: () -> BoardOverlay, modifier: Modifier = Modifier)`
    - `BoardOverlay` is Task 10's live gesture state: drag offset, connect line and lit
      ports.
    - Until Task 10 lands, pass `{ BoardOverlay.None }`. Declare
      `data class BoardOverlay(...)` with a `None` companion value here, and Task 10 fills
      it.
- Strings (eight locales):
  - `electricity_charging`: "charging"
  - `electricity_draining`: "draining"
  - `electricity_unknown_element`: "Unknown element"
  - `electricity_board_empty`: "Tap + Element to place your first part"

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `a source shows what it generates`()          // generation 100, output 100 -> Generating(100)
@Test fun `a consumer shows what it gets of what it needs`()  // input 8, needed 10 -> Demand(8, 10)
@Test fun `a battery shows its level and whether it charges`()  // 78 %, input > output -> Level(78, 1)
@Test fun `a water part shows ml per minute`()           // 8.5 ml/s -> Water(510)
@Test fun `a routing part shows what it passes on`()     // branch output 20 -> Passing(20)
@Test fun `no component or no reading is Unknown`()
@Test fun `a wire pill shows its amount, OFF at zero and ERROR with a wire problem`()
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.ui.feature.electricity.editor.*'`
Expected: compilation fails.

- [ ] **Step 3: Implement**

- **`nodeValue`:** checks in this order:
  1. `levelPercent != null` gives `Level`, with trend `sign(input − output)`.
  2. `generation != null` gives `Generating(output)`.
  3. An electric input with consumption above 0 gives `Demand(min(input, needed), needed)`.
  4. A non-zero `waterPerSecond` gives `Water(round(perSecond × 60))`.
  5. Anything else is `Passing(output)`.
- **`BoardCanvas`: one `Spacer` with `Modifier.drawWithCache`.**
  - The cache block reads the plan, catalog and readings. It builds, in board units:
    - one `Path` per wire, from `wireCurve`;
    - one `TextLayoutResult` per distinct label and value string, from a
      `rememberTextMeasurer()` held outside the block;
    - the strokes and dash effects: 16 precomputed `dashPathEffect` phases, so the flow
      animation allocates nothing.
  - `onDrawBehind` reads `transform()`, `overlay()` and the flow phase.
  - It draws inside one `withTransform { translate; scale }`.
  - It culls with `visibleRect` and `isVisible`.
- **Drawing order and style** (the mockups decide every value not listed here):
  1. The dot grid, every 24 board units, only inside the visible rect, and skipped below
     scale 0.4.
  2. Wires.
     - A dark outline (`#0A0908`, 6) goes under the colour stroke (3.2).
     - The colour comes from `WireColor`: red `#E5534B`, yellow `#E8C547`, blue `#4F8FE8`,
       green `#57A55A`, gray (also the null default) `#9E9E9E`, pink `#E87BB0`, purple
       `#9C6ADE`, orange `#E8893A`, white `#EDEDED` and light blue `#7CC4F0`.
     - A wire carrying nothing is dashed `#958A75` at 2.4.
     - Water pipes are always blue `#4F8FE8`: outline 9, stroke 5.
     - A wire carrying something gets a moving dash overlay.
  3. Value pills at `curve.point(0.5f)`: 32×14, rx 3, fill `#232014`, stroke `#4E463B`, or
     `#93000A` on ERROR. The text is `#F2C14B`, `#958A75` when OFF, or `#FFB4AB` on ERROR.
     They are hidden below scale 0.6.
  4. Nodes: radius `NODE_RADIUS`, fill `#232014`, stroke `#4E463B`.
     - A battery ring sits at radius + 5, width 4, on a `#2A2519` track with a `#C4C89C`
       sweep.
     - A problem draws a `#FFB4AB` ring and a "!" badge: an r 7 `#FFB4AB` circle with
       `#690005` text.
     - An unknown element is a dashed outline with "?".
  5. The icon inside the node.
     - One Coil painter per distinct icon URL:
       `rememberAsyncImagePainter(ImageRequest.Builder(LocalPlatformContext.current).data(url).size(96).build())`,
       collected into a map before the canvas.
     - It is drawn with `with(painter) { draw(size) }`.
  6. Ports: a power port is a yellow `#E8C547` square of `PORT_SIZE`; a water port is a
     blue `#4F8FE8` circle.
  7. Labels: the label or catalog name, and the value text, 9 sp `#C6BBA6`, under the node.
     They are hidden below scale 0.5.
- **The board palette is dark in both app themes**, like a blueprint (Ruling 16). The
  chrome around it follows the theme.
- **Flow animation:** a `rememberInfiniteTransition` phase over 600 ms. It runs only while
  some wire carries something; nothing animates otherwise.
- **Value text:** the UI builds it from `NodeValue` with the units "rW" and "ml/min", which
  are not translated. "8 / 10 rW" is a partly powered consumer; "78% · charging" is a
  battery.
- **Empty board:** shows `electricity_board_empty`, centred.

- [ ] **Step 4: Run the tests and watch them pass**

Run: the Step 2 command, then `./gradlew :shared:compileKotlinIosSimulatorArm64`.
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Look at it**

Install `productionDebug`, open a plan, add parts and compare with `editor-style.html` and
`water.html`. Save a screenshot for the final report.

- [ ] **Step 6: Commit**

`Feat: electricity board rendering`

---

### Task 10: Board gestures

**Files:**
- Create: `.../ui/feature/electricity/editor/BoardInteraction.kt` (pure) and `BoardGestures.kt`
- Modify: `BoardCanvas.kt` (`BoardOverlay`) and `ElectricityEditorScreen.kt`
- Test: `commonTest/.../ui/feature/electricity/editor/BoardInteractionTest.kt`

**Interfaces:**
- Consumes: Task 2 (`PlanEdits.check`, `PortRef`) and Task 4 (`hitPort`, `hitElement`,
  `hitWire`, `BoardTransform.panned` and `zoomed`).
- Produces:
  - `sealed interface BoardGesture`, with these cases:
    - `Idle`
    - `Panning`
    - `Moving(id: String, grab: Offset, at: Offset)`
    - `Connecting(from: PortRef, at: Offset, lit: Set<PortRef>, hover: PortRef?)`
  - `sealed interface BoardOutcome`, with these cases:
    - `None`
    - `Select(EditorSelection)`
    - `Act(ElectricityEditorAction)`: `MoveElement`, `Connect` or `TapPort`
    - `Refused(ConnectRejection)`
  - `class BoardInteraction(plan: ElectricityPlan, catalog: Map<String, ElectricityComponent>)`,
    with these members (all positions in board units):
    - `fun press(at: Offset, scale: Float): BoardGesture`
    - `fun drag(gesture: BoardGesture, at: Offset, scale: Float): BoardGesture`
    - `fun release(gesture: BoardGesture, at: Offset, scale: Float): BoardOutcome`
    - `fun tap(at: Offset, scale: Float, wireMode: Boolean): BoardOutcome`
  - `data class BoardOverlay(val moving: Pair<String, Offset>? = null, val connectFrom: Offset? = null, val connectTo: Offset? = null, val lit: Set<PortRef> = emptySet(), val hover: PortRef? = null) { companion object { val None = BoardOverlay() } }`
  - `fun Modifier.boardGestures(transform: MutableState<BoardTransform>, interaction: () -> BoardInteraction, wireMode: () -> Boolean, overlay: MutableState<BoardOverlay>, onOutcome: (BoardOutcome) -> Unit): Modifier`

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `a press on a port starts connecting with the compatible free ports lit`()
@Test fun `releasing on a lit port connects, output first`()
@Test fun `releasing on an unlit port is refused with the check's reason`()
@Test fun `releasing over empty board cancels without a message`()
@Test fun `a press on an element body moves it, and release is one MoveElement at the drop`()
@Test fun `the grab point is kept, so the element does not jump to the finger`()
@Test fun `a press on empty board pans`()
@Test fun `a tap selects an element, else a wire, else clears the selection`()
@Test fun `in wire mode a tap on a port is TapPort`()
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.ui.feature.electricity.editor.BoardInteractionTest'`
Expected: compilation fails.

- [ ] **Step 3: Implement**

- **`BoardInteraction`:** pure, built on Task 4's hit tests.
  - `lit` is every port `p` of the plan with `PlanEdits.check(plan, catalog, from, p) == null`.
- **`boardGestures`:** one `pointerInput(Unit) { awaitEachGesture { … } }`.
  - It converts screen to board with the current transform at each event, never captured
    at composition.
  - Under `viewConfiguration.touchSlop` it is a `tap`. Past it, it is a `press` then
    `drag`.
  - A second pointer cancels a move or connect and becomes a pinch, using
    `calculateZoom`, `calculatePan` and `calculateCentroid`, through
    `BoardTransform.zoomed` and `panned`.
  - `transform` and `overlay` are `MutableState`s that only draw and layout read (Global
    Constraints).
- **The editor screen:**
  - It holds `transform` (`rememberSaveable`, with a saver for the two floats) and
    `overlay`.
  - It maps `BoardOutcome` to actions: `Refused` becomes the rejection line (Task 11).
  - It consumes `focusElementId` by animating the transform to centre that element, then
    sending `FocusConsumed`.
  - It consumes `fitRequest` with `fitTransform`.
  - It fits once when a plan first opens.

- [ ] **Step 4: Run the tests and watch them pass**

Run: the Step 2 command, then `./gradlew :shared:compileKotlinIosSimulatorArm64`.
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Try it on Android**

Pan, pinch, move an element, connect by drag, and drop on a wrong port. The rejection
reaches the screen in Task 11; until then, check it in the log.

- [ ] **Step 6: Commit**

`Feat: electricity board gestures`

---

### Task 11: Editor chrome, palette and sheets

**Files:**
- Modify: `ElectricityEditorScreen.kt`
- Create: `.../ui/feature/electricity/editor/SummaryText.kt` (pure) and `SummaryStrip.kt`,
  `PaletteSheet.kt`, `ElementSheet.kt`, `WireSheet.kt`, `ProblemsSheet.kt` and
  `EditorDialogs.kt`
- Modify: the strings in eight locales
- Test: `commonTest/.../ui/feature/electricity/editor/SummaryTextTest.kt`

**Interfaces:**
- Consumes:
  - Task 1: `PlanTotals`.
  - Task 3: `PaletteCategory`, `search`, `ElementSettingsSpec` and `SettingKind`.
  - Task 6: actions and state.
  - Task 9: `NodeValue`.
- Produces:
  - `fun formatClock(hour: Double): String`
  - `fun formatPower(totals: PlanTotals): String`
  - `fun formatWater(totals: PlanTotals): String?`: null when the plan has no water.
  - `fun formatBattery(totals: PlanTotals): String?`: null without batteries.
  - The UI-only `enum class EditorSheet { NONE, PALETTE, ELEMENT, WIRE, PROBLEMS }`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `the clock shows hours and minutes`()    // 12.0 "12:00", 6.5 "06:30", 23.999 "23:59"
@Test fun `power shows generated and used`()       // (40, 10) "+40 / −10 rW", with U+2212
@Test fun `water shows ml per minute`()            // in 8.5/s, out 2/s: "+510 / −120 ml/min"
@Test fun `water is null when nothing makes or uses water`()
@Test fun `battery shows level with a trend arrow`()  // "▲ 78%", "▼ 78%", "78%"
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.ui.feature.electricity.editor.SummaryTextTest'`
Expected: compilation fails.

- [ ] **Step 3: Implement**

- **Layout:** a `BottomSheetScaffold` with a standard sheet, `sheetPeekHeight = 0`, holding
  whichever `EditorSheet` is open. A standard sheet keeps a palette tile's drag alive while
  the sheet hides, and leaves the board usable above an element sheet.
- **Top bar:**
  - back, sending `NavigateUp`;
  - the plan name, with "N elements" under it;
  - undo and redo, enabled by `canUndo` and `canRedo`;
  - an overflow menu with Rename, Duplicate, Delete and Fit to view. Share joins in
    Plan 4.
- **Summary strip:**
  - `formatClock(startHour)`: tapping it opens a 24-hour M3 `TimePicker` dialog that sends
    `SetStartHour` (Ruling 20);
  - then `formatPower`, `formatWater` and `formatBattery`;
  - then "! N problems", which opens the Problems sheet. It is hidden at zero.
- **Bottom row:**
  - "+ Element" opens the Palette.
  - "Wire" is a toggle button bound to `wireMode`.
  - There is no "▶ Simulate" until 3b (Ruling 15).
  - Above it sits a one-line message area:
    - the rejection line, cleared after 3 s with `RejectionShown`;
    - in wire mode, "Tap a socket to start a wire", then "Now tap where it goes".
- **Palette sheet:**
  - a search field, then the four categories as headed grids of tiles: icon, name, and a
    bolt badge for `needsPower`;
  - tapping a tile places it at the centre of the view;
  - a long-press drag hides the sheet and shows a ghost at the finger. Dropping it on the
    board sends `AddElement` at that board point; a drop elsewhere does nothing.
- **Element sheet:**
  - the name and label, then the live values;
  - one control per `ElementSettingsSpec.kinds`:
    - a label text field (max 32 characters);
    - steppers for numbers within `range`;
    - switches for on and off;
    - a segmented Fresh | Salt control for the water source;
    - a slider for wind and start level;
  - Duplicate and Delete.
  - An unknown element shows only the "Unknown element" explanation and Delete.
- **Wire sheet:** colour swatches for power wires only (water pipes have no colour, spec
  §2), the current value, and Delete.
- **Problems sheet:** one row per problem with its message. Tapping a row sends
  `FocusProblem` and closes the sheet.
- **Dialogs:**
  - Rename: prefilled, 60 characters at most.
  - Delete: confirms with the plan's name.
  - Start time: the picker described above.

**Strings (eight locales):**

| Group | Keys |
|---|---|
| Buttons and menu | `electricity_add_element`, `electricity_wire`, `electricity_undo`, `electricity_redo`, `electricity_rename`, `electricity_duplicate`, `electricity_delete`, `electricity_fit_to_view` |
| Strip and wire mode | `electricity_problems_count` (plurals), `electricity_wire_mode_start`, `electricity_wire_mode_end` |
| Palette | `electricity_search_parts`, `electricity_category_power`, `electricity_category_logic`, `electricity_category_consumers`, `electricity_category_water` |
| Element settings | `electricity_setting_label`, `…_branch_amount`, `…_timer_seconds`, `…_counter_target`, `…_rf_frequency`, `…_switched_on`, `…_water_source`, `…_water_fresh`, `…_water_salt`, `…_wind`, `…_start_level` |
| Wire sheet | `electricity_wire_colour` |
| Dialogs | `electricity_delete_title` ("Delete “%s”?"), `electricity_delete_body` ("This can't be undone."), `electricity_start_time` |
| Problems | `electricity_problem_unknown_element`, `…_unknown_port`, `…_invalid_wire`, `…_input_unconnected`, `…_underpowered`, `…_non_root_source`, `…_no_fluid_source`, `…_not_working` |
| Rejections | `electricity_reject_kind`, `…_direction`, `…_taken`, `…_unknown_port` |

The English copy, written in PRODUCT.md's voice:

| Key | English |
|---|---|
| `electricity_problem_unknown_element` | "This part is no longer in the game." |
| `electricity_problem_unknown_port` | "This wire's socket no longer exists." |
| `electricity_problem_invalid_wire` | "These sockets can't be wired together." |
| `electricity_problem_input_unconnected` | "Not connected to power." |
| `electricity_problem_underpowered` | "Not getting enough power." |
| `electricity_problem_non_root_source` | "A root combiner only takes power straight from a generator, battery or panel." |
| `electricity_problem_no_fluid_source` | "No water reaches this." |
| `electricity_problem_not_working` | "Stuck: check for a loop." |
| `electricity_reject_kind` | "Power and water don't connect." |
| `electricity_reject_direction` | "Connect an output to an input." |
| `electricity_reject_taken` | "That socket already has a wire." |
| `electricity_reject_unknown_port` | "That socket no longer exists." |

- [ ] **Step 4: Run the tests and watch them pass**

Run:
- the Step 2 command;
- `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.*electricity*'`;
- `./gradlew :shared:compileKotlinIosSimulatorArm64`.

Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Build a plan on Android**

Build a solar panel, battery and lights plan using only the palette, drags and Wire mode.
Undo it, redo it, rename, duplicate and delete. Each sheet must match the mockups.

- [ ] **Step 6: Commit**

`Feat: electricity editor chrome, palette and sheets`

---

### Task 12: Tablet side panel and accessibility

**Files:**
- Create: `.../ui/feature/electricity/editor/EditorSidePanel.kt` and `BoardSemantics.kt`
  (pure part plus the layer)
- Modify: `ElectricityEditorScreen.kt`, `SummaryStrip.kt` and the strings in eight locales
- Test: `commonTest/.../ui/feature/electricity/editor/BoardSemanticsTest.kt`

**Interfaces:**
- Consumes: Task 4 (`visibleRect`, `portPosition`), Task 6 state, Task 9 `nodeValue`.
- Produces:
  - `data class SemanticTarget(val key: String, val center: Offset, val radius: Float, val elementId: String, val port: PortRef?, val problems: List<PlanProblemType>)`
  - `fun semanticTargets(state: ElectricityEditorState, visible: Rect): List<SemanticTarget>`
- Strings (eight locales):
  - `electricity_a11y_element`: "%1$s, %2$s"
  - `electricity_a11y_port`: "%1$s, %2$s, %3$s"
  - `electricity_a11y_port_free`: "free"
  - `electricity_a11y_port_taken`: "wired"
  - `electricity_a11y_input` and `electricity_a11y_output`

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `every visible element gets one target and hidden ones none`()
@Test fun `wire mode adds a target for each port of a visible element`()
@Test fun `a target carries its element's problems`()
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests 'pl.cuyer.rusthub.ui.feature.electricity.editor.BoardSemanticsTest'`
Expected: compilation fails.

- [ ] **Step 3: Implement**

- **Side panel (Ruling 19):** at Medium width and up, at any height, the open
  `EditorSheet` shows in a 360 dp panel at the end, not in the bottom sheet. A palette drag
  works the same from the panel.
- **Semantics layer:** one invisible `Box` per `SemanticTarget` over the board, placed with
  `Modifier.layout` from `transform` (so pan and zoom never recompose it).
  - An element: `contentDescription` is the name, value and problems; `Role.Button`; a
    click selects it.
  - A port, in wire mode: the element, the port name and direction, and free or wired; a
    click sends `TapPort`.
  - The visible set is a `derivedStateOf`, so a pan recomposes only when targets enter or
    leave.
- **Announcements:** the problem count in the strip and the rejection line are
  `liveRegion = LiveRegionMode.Polite`.

- [ ] **Step 4: Run the tests and watch them pass**

Run: the Step 2 command, then `./gradlew :shared:compileKotlinIosSimulatorArm64`.
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

`Feat: electricity editor side panel and accessibility`

---

### Task 13: Docs, full checks and device verification

**Files:**
- Modify: `docs/electricity-planner.md`, filling `## 10. Editor` after §10.1:
  - §10.2 the plan edits and their rules (Rulings 5, 6, 11);
  - §10.3 autosave and its flush points (Ruling 7);
  - §10.4 board geometry, drawing and level of detail;
  - §10.5 gestures;
  - §10.6 palette categories (Ruling 10);
  - §10.7 accessibility;
  - §10.8 Base navigation and the flag (Rulings 2, 3).

- [ ] **Step 1: Write the doc sections.**

Cite the files each rule lives in.

- [ ] **Step 2: Run the full checks**

Run:
- `./gradlew :shared:testAndroidHostTest`
- `./gradlew :shared:compileKotlinIosSimulatorArm64`
- the line-length scan over every file this plan touched:
  `awk 'length > 100 { print FILENAME ":" FNR }'`
- a key check:
  `K=$(mktemp -d); for f in shared/src/commonMain/moko-resources/*/strings.xml; do grep -o 'name="electricity_[a-z_0-9]*"\|name="base_[a-z_]*"' "$f" | sort > "$K/$(basename $(dirname $f)).keys"; done`
  then `diff` each locale against `base`. Use the same check for `plurals.xml`.

Expected: every test passes, BUILD SUCCESSFUL, no long lines, and no missing keys in any
locale.

- [ ] **Step 3: Verify on Android**

Use `productionDebug` on the emulator and, per the memory notes, the tablet AVD.
1. Base shows in Farming's place. Farming's content, clones and screen name are
   unchanged.
   - Solve a Farming plan, then switch to Electricity.
   - With analytics debug on, `farming_interstitial_opportunity` must log as a tab exit,
     exactly as a tab change does.
2. The first open shows Electricity. The chosen segment survives an app restart.
3. Build a plan by drag and drop:
   - palette drag and palette tap;
   - connect by drag and in Wire mode;
   - a wrong drop shows its line;
   - undo, redo, rename, duplicate and delete;
   - an offline first open shows Retry.
4. Make an edit, press Home at once, then `adb shell am kill pl.cuyer.rusthub` and
   reopen. The edit is there (Review Focus 2).
5. Add the 100-element test plan (debug overflow).
   - Pan, zoom and drag for 10 s, then read `adb shell dumpsys gfxinfo pl.cuyer.rusthub`.
   - Report the janky-frame share. Judging a real mid-range phone is the owner's call.
6. On the tablet AVD the side panel holds the sheets.
7. With TalkBack, elements and ports are read, and Wire mode connects two ports with no
   drag.
8. Check light and dark app themes.
9. Run the main baseline-profile journey once on the emulator. The journey still reaches
   Farming through Base.

- [ ] **Step 4: Verify on iOS**

Run the simulator build, using the iOS memory notes for driving it. Repeat items 1, 3, 4
(swipe the app away instead of `am kill`) and 6 on an iPad simulator.

- [ ] **Step 5: Commit the docs**

`Docs: electricity editor` (just the doc).

- [ ] **Step 6: Final review and handover**

1. Run the whole-plan review (superpowers:executing-plans, Final Review).
2. Fix what it finds.
3. Send the screenshots from Steps 3–4.
4. Ask the owner before pushing.

The flag stays off in production Remote Config until 3b and the in-game check are done
(spec §5).
