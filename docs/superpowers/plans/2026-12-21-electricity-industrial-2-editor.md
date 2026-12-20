# Electricity Industrial 2 (Editor and Simulation) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Players build, fill, filter and simulate industrial pipes in the planner, and insert
ready-made industrial circuits.

**Architecture:** Industrial 1 left the engine, the data and the schema done
(`docs/electricity-planner.md` §11). This plan feeds the storage lists into the editor and the
engine, draws industrial ports and pipes, adds the conveyor and container sheets, shows
transfers as item tokens, readings, log lines and a verdict, and bundles four industrial
circuits. It also keeps wires from running through node labels (owner, 2026-12-21).

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform, Koin, Moko resources.

**Spec:** `docs/superpowers/specs/2026-12-20-electricity-circuits-and-industrial-design.md`
(B4 Editor, B5 Simulation; A for circuits).

## Global Constraints

- No Remote Config parameters, no flags: the Industrial tab ships with this plan (owner,
  2026-12-20 and 2026-12-21).
- Copy in all 8 locales (base, de, es, fr, pl, pt, ru, uk), literal UTF-8, no `\u` escapes;
  counts through `plurals.xml`.
- Data → domain → presentation; the editor reads the storage lists through
  `ObserveElectricityStorageCatalogUseCase`.
- Lines ≤ 100 characters, 4-space indent; commit prefixes Feat:/Fix:/Docs:/Refactor:.
- The engine stays as Industrial 1 left it; the editor only reads its output.
- Tokens: drawn in the draw phase from the frame clock; none with reduced motion; a capped
  number per pipe.

## Review Focus

1. **No storage lists yet** (first launch offline): the Industrial tab lists the conveyor,
   splitter and combiner but no containers; an industrial circuit inserts without its
   containers and says how many parts are missing. Test:
   `industrial circuits leave containers out without storage lists` (Task 7).
2. **A furnace given Stones, or a box given more than it holds:** the sheet adds what fits,
   in the slots the container accepts, and says why the rest stayed out. Test:
   `adding to a furnace refuses stones and a full box takes what fits` (Task 5).
3. **The 31st filter or a limit above the game's clamp:** adding stops at 30; limits clamp as
   the filter RPC clamps them. Test: `filters stop at thirty and limits clamp` (Task 4).
4. **1 h/s with ten conveyors:** tokens stay capped per pipe and the log stays bounded.
   Test: `tokens are capped per route and expire` (Task 6).
5. **A pipe that leads nowhere or loops:** route finding ends and draws no token.
   Test: `a looped or open route yields no token path` (Task 6).

---

### Task 1: Labels above wires

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/BoardGeometry.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/BoardCanvas.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/BoardGeometryTest.kt`

**Interfaces:**
- Produces: `fun labelBackdrop(center: Offset, top: Float, label: IntSize, value: IntSize?): Rect`
  in `BoardGeometry.kt`: the rect behind a node's label and value, padded by
  `BoardPalette.LABEL_BACKDROP_PAD` (3 board units).

- [ ] **Step 1:** test `a label backdrop covers the label and the value, padded` —
  label 60×12 and value 40×10 at center (100, 50), top 80: rect left 67, top 77, right 133,
  bottom 105.
- [ ] **Step 2:** run, expect FAIL (function missing).
- [ ] **Step 3:** implement; in `drawLabels`, draw a rounded rect (`BoardPalette.Board`,
  alpha 0.85, corner 3) at the backdrop before the texts.
- [ ] **Step 4:** run `--tests '*BoardGeometryTest'`, expect PASS.
- [ ] **Step 5:** commit `Fix: wires no longer run through node labels`.

### Task 2: The editor's catalog, palette and engine input

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/electricity/IndustrialParts.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/electricity/editor/Palette.kt`
- Modify: `.../presentation/features/electricity/editor/ElectricityEditorViewModel.kt`,
  `ElectricityEditorState.kt`, `EditorSimulation.kt`
- Modify: `.../domain/usecase/electricity/ReadElectricityPlanUseCase.kt`
- Modify: Koin `KoinInitializer.android.kt`, `KoinInitializer.ios.kt`
- Test: `PaletteTest.kt`, `ElectricityEditorViewModelTest.kt`

**Interfaces:**
- Produces: `IndustrialParts.withContainers(io: List<ElectricityComponent>, storage: StorageCatalog): List<ElectricityComponent>`;
  `PaletteCategory.INDUSTRIAL` (between WATER and TEST);
  `ElectricityEditorState.storage: StorageCatalog`;
  `ReadElectricityPlanUseCase(plan, catalog, rules, storage = StorageCatalog.Empty)`.

- [ ] **Step 1:** tests `the industrial tab holds the conveyor, splitter, combiner and the
  containers, never the adaptor` (palette) and `a plan with a box, a conveyor and a box moves
  items in simulation` (view model, with a fake storage catalog: the destination holds 128
  Metal Ore after the first move, and readings list no unknown element).
- [ ] **Step 2:** run, expect FAIL.
- [ ] **Step 3:** implement: the view model combines `observeCatalog()` with
  `observeStorage()`, keeps `storage` in state, and passes it to `readPlan` and
  `startSimulation`.
- [ ] **Step 4:** run the two tests, expect PASS; compile iOS.
- [ ] **Step 5:** commit `Feat: industrial parts in the palette and the engine`.

### Task 3: Industrial ports, pipes and node readings

**Files:**
- Modify: `.../ui/feature/electricity/editor/BoardMarks.kt` (`PortRole.INDUSTRIAL`),
  `BoardCanvas.kt`, `BoardPalette.kt`, `NodeValues.kt`, `BoardSemantics.kt`
- Test: `NodeValuesTest.kt`, `BoardMarksTest.kt`

**Interfaces:**
- Produces: `NodeValue.Slots(used: Int, total: Int)`,
  `NodeValue.Conveyor(moved: List<ItemAmount>, idle: ConveyorIdle?)`;
  `nodeValue(component, reading, storage: StorageCatalog = StorageCatalog.Empty)`.

- [ ] **Step 1:** tests: `an industrial port is a hexagon role`; `a container reads its slots
  used of total`; `a conveyor reads what it moved, else why it is idle`.
- [ ] **Step 2:** run, expect FAIL.
- [ ] **Step 3:** implement: orange hexagon ports (`BoardPalette.IndustrialPort`), copper pipes
  as wide as water pipes (`BoardPalette.Pipe`), flow dashes on pipes in
  `SimulationUiState.activePipes` (Task 6 fills it); container label "Large Wood Box, 4 of 48
  slots". `ProblemFinder` adds `PlanProblemType.CONVEYOR_NO_SOURCE` and
  `CONVEYOR_NO_DESTINATION` for a conveyor with nothing to pull from or nowhere to put (test
  `a conveyor without a source or a destination is a problem`).
- [ ] **Step 4:** run, expect PASS.
- [ ] **Step 5:** commit `Feat: industrial ports, pipes and readings on the board`.

### Task 4: The conveyor sheet

**Files:**
- Create: `.../presentation/features/electricity/editor/ConveyorEdits.kt`
- Create: `.../ui/feature/electricity/editor/ConveyorSheet.kt`, `ItemPicker.kt`
- Modify: `ElementSheet.kt`
- Test: `ConveyorEditsTest.kt`

**Interfaces:**
- Produces: `object ConveyorEdits` with `setMode`, `addItem`, `addCategory`, `remove`,
  `setLimits(settings, index, maxInDestination, buffer, keepInSource, rules)`;
  `@Composable fun ItemPicker(storage: StorageCatalog, includeCategories: Boolean, onItem: (String) -> Unit, onCategory: (String) -> Unit)`.

- [ ] **Step 1:** tests `filters stop at thirty and limits clamp`, `the same item is added
  once`, `removing a filter keeps the order of the rest`.
- [ ] **Step 2:** run, expect FAIL.
- [ ] **Step 3:** implement; the sheet: Any / All / Except as a segmented control with one
  explaining line, one row per filter (icon, name, Max in destination, Buffer, Keep in
  source, remove), "Add item or category", "2 of 30". Tapping a pipe: the wire sheet names
  what flows (the nearest conveyor upstream, through splitters and combiners) with "Change",
  which selects that conveyor; with none, "Nothing moves here without a conveyor." (test
  `a pipe names the filter of the nearest conveyor upstream`).
- [ ] **Step 4:** run, expect PASS.
- [ ] **Step 5:** commit `Feat: the conveyor's filter sheet`.

### Task 5: The container sheet

**Files:**
- Create: `.../domain/usecase/electricity/ContainerContents.kt`
- Create: `.../ui/feature/electricity/editor/ContainerSheet.kt`
- Modify: `ElementSheet.kt`
- Test: `ContainerContentsTest.kt`

**Interfaces:**
- Produces: `data class ContainerAdd(val contents: List<SlotStack>, val added: Int, val refused: Boolean)`;
  `object ContainerContents { fun add(shortName, contents, item, amount, storage, rules): ContainerAdd; fun fill(...): ContainerAdd }`,
  built on the engine's `ItemContainer` (domain drives the data-layer engine, as
  `ReadElectricityPlanUseCase` does).

- [ ] **Step 1:** test `adding to a furnace refuses stones and a full box takes what fits`;
  `fill adds whole stacks to every free slot that takes the item`.
- [ ] **Step 2:** run, expect FAIL.
- [ ] **Step 3:** implement; the sheet: slot grid, Add items (picker, stepper, chips 100 /
  One stack / Fill), Clear, "This is the simulation's start state. Reset goes back to it.",
  and for furnaces "Furnaces do not smelt in this version."; read-only live contents in
  simulation.
- [ ] **Step 4:** run, expect PASS.
- [ ] **Step 5:** commit `Feat: the container sheet`.

### Task 6: Tokens, active pipes, the log and the verdict

**Files:**
- Modify: `SimulationClock.kt` (`SimulationFrame.transfers`), `ElectricitySimulationSession.kt`
- Create: `.../editor/simulation/IndustrialRoutes.kt`
- Modify: `EditorSimulation.kt`, `ElectricityEditorState.kt`, `ForecastVerdict.kt`,
  `SimulationText.kt`, `SimulationPanelText.kt`, `BoardCanvas.kt`
- Test: `IndustrialRoutesTest.kt`, `ForecastVerdictTest.kt`, `ElectricityEditorSimulationTest.kt`

**Interfaces:**
- Produces: `fun industrialRoute(plan: ElectricityPlan, transfer: ItemTransfer): List<String>?`
  (wire ids source → conveyor → destination; null when none);
  `data class ItemToken(val route: List<String>, val item: String, val startSeconds: Double)`;
  `SimulationUiState.tokens`, `.activePipes`; `SimulationEventType.MOVED` (the editor's log
  only); `ForecastVerdict.ContainerEmpties`, `.ContainerFills`, `.LimitReached`.

- [ ] **Step 1:** tests `a route runs from the source box through the splitter to its
  furnace`, `a looped or open route yields no token path`, `tokens are capped per route and
  expire`, `a conveyor run is one log line with its items`, `the industrial verdict names the
  earliest container or limit when no store has one`.
- [ ] **Step 2:** run, expect FAIL.
- [ ] **Step 3:** implement; at most 3 tokens in flight per route, 1.2 real seconds each.
- [ ] **Step 4:** run, expect PASS.
- [ ] **Step 5:** commit `Feat: item tokens, the industrial log and verdict`.

### Task 7: Ready-made industrial circuits, copy and docs

**Files:**
- Modify: `.../circuits/ElectricityCircuit.kt` (`CircuitPart.contents`, `.conveyor`),
  `CircuitInsert.kt`, `ElectricityCircuits.kt`
- Modify: the 8 `strings.xml` (+ `plurals.xml`), `docs/electricity-planner.md` (§10.13)
- Test: `CircuitClaimsTest.kt`, `CircuitInsertTest.kt`

**Interfaces:**
- Produces: circuits `industrial_box_to_box`, `industrial_two_furnaces`,
  `industrial_ore_sorter`, `industrial_furnace_topup`.

- [ ] **Step 1:** tests: one claim per circuit (box to box empties the source into the
  destination; two furnaces split each move; the sorter sends ores one way and the rest the
  other; the top-up stops at 1 000), and `industrial circuits leave containers out without
  storage lists`.
- [ ] **Step 2:** run, expect FAIL.
- [ ] **Step 3:** implement the circuits and the copy; doc §10.13 describes the editor.
- [ ] **Step 4:** run the whole shared suite and the iOS compile.
- [ ] **Step 5:** commit `Feat: ready-made industrial circuits`.
