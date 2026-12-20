# Electricity Ready-Made Circuits Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Circuits tab in the electricity palette offers eight ready, wired circuits; a
preview shows what each does, and Insert adds it next to the plan as one undo step.

**Architecture:** Circuits are bundled data (`ElectricityCircuits.all`) in
`presentation/features/electricity/circuits/`. One pure function, `CircuitInsert.insert`, builds
a circuit into a plan; the preview and the editor both use it. The editor gains one action,
`InsertCircuit`, applied through the ViewModel's existing `edit {}` (one undo step). The palette
gains `PaletteCategory.CIRCUITS`, cards and a preview that draws the circuit with `BoardCanvas`
read-only.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform 1.13 (Material 3 Expressive), Moko
resources, kotlin.test.

**Spec:** `docs/superpowers/specs/2026-12-20-electricity-circuits-and-industrial-design.md`
(part A).

## Global Constraints

- **Where commits go:**
  - branch `feat/electricity-circuits-industrial` in the worktree
    `.claude/worktrees/electricity-circuits-industrial`, cut from `main` at c46f1409. The
    industrial 1 plan continues on the same branch;
  - stage by explicit path; never push or merge without the owner's OK.
- **Never stage:**
  - `.DS_Store`, `*.xcuserstate`, `iosApp/iosApp/InfoPlist.xcstrings`, `local.properties`;
  - the untracked `shared/schemas/pl.cuyer.rusthub.database.RustHubDatabase/34.json`.
- **Code style:** lines ≤ 100 characters, 4-space indent.
- **Commits:** prefixes `Feat:` / `Fix:` / `Docs:`. Messages end with
  `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **Strings:**
  - in all eight locales (`base, de, es, fr, pl, pt, ru, uk`), as literal UTF-8, never `\u`
    escapes;
  - counts go in `plurals.xml` and are read with `StringProvider.getPlural` /
    `pluralStringResource`;
  - "rW" stays untranslated;
  - this plan gives English and Polish; write the other six in PRODUCT.md's voice.
- **Composables:** new composable parameters are stable types (`@Immutable` data classes,
  `ImmutableList`, primitives).
- **Builds and tests** are allowed (owner's standing rule, memory "build and verify manually"):
  - `./gradlew :shared:testAndroidHostTest --tests '<class>'`;
  - `./gradlew :shared:compileKotlinIosSimulatorArm64`;
  - `./gradlew :androidApp:assembleProductionDebug`.
- **Circuits use the catalog's English port names exactly.** A wire to a misspelt port is
  refused by `PlanEdits.connect` and fails the Task 1 test.

## Review Focus

1. **A circuit part the cached catalog lacks** (an old cache, a renamed item). Insert leaves the
   part out with its wires, says how many were left out, and never throws.
   - Test: `a missing part is left out with its wires` (Task 1).
2. **Inserting into a plan whose ids have gaps** (`e1`, `e7`, `w3`). New ids continue after the
   highest (`e8`, `w4`); nothing collides.
   - Test: `ids continue after the highest in use` (Task 1).
3. **The snackbar's Undo pressed after another edit.** It must not undo that later edit.
   - Undo acts only while the plan is still the one the insert produced.
   - Test: `the snackbar undo leaves a later edit alone` (Task 3).
4. **A search typed while the Circuits tab is selected.** It matches circuit names, not parts;
   clearing it brings the cards back.
   - Test: `circuit search matches names ignoring case and spaces` (Task 3).
5. **A plan with one element far away** (x = 10 000). The circuit lands right of it, and the
   view fits the inserted parts, not the whole plan.
   - Tests: `a circuit lands right of the plan, level with its top` (Task 1) and
     `fit to a subset centres only those elements` (Task 2).

---

### Task 1: Circuit data and insert

**Files:**
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/electricity/circuits/ElectricityCircuit.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/electricity/circuits/ElectricityCircuits.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/electricity/circuits/CircuitInsert.kt`
- Modify: `shared/src/commonMain/moko-resources/{base,de,es,fr,pl,pt,ru,uk}/strings.xml`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/presentation/features/electricity/circuits/CircuitInsertTest.kt`

**Interfaces:**
- Consumes:
  - `PlanEdits.addElement`, `PlanEdits.connect`;
  - `ElementSettingsSpec.defaults(shortName, rules)`;
  - `CatalogFixtures.all` (commonTest) as the catalog.
- Produces:

```kotlin
@Immutable
data class CircuitPart(
    val shortName: String,
    val x: Float,
    val y: Float,
    val switchedOn: Boolean? = null,
    val branchAmount: Int? = null,
    val timerSeconds: Int? = null,
)

@Immutable
data class CircuitWire(val from: Int, val output: String, val to: Int, val input: String)

@Immutable
data class ElectricityCircuit(
    val id: String,
    val name: StringResource,
    val description: StringResource,
    val parts: List<CircuitPart>,
    val wires: List<CircuitWire>,
)

object ElectricityCircuits {
    val all: List<ElectricityCircuit>
    fun byId(id: String): ElectricityCircuit?
}

data class CircuitInsertResult(
    val plan: ElectricityPlan,
    /** New element ids in the circuit's part order; null where a part was left out. */
    val elementIds: List<String?>,
    val wiresAdded: Int,
    val partsLeftOut: Int,
)

object CircuitInsert {
    /** Board units between the plan's right edge and the circuit. */
    const val GAP = 250f

    /** Where the circuit's top-left goes: (0, 0) on an empty plan. */
    fun origin(plan: ElectricityPlan): Pair<Float, Float>

    fun insert(
        plan: ElectricityPlan,
        circuit: ElectricityCircuit,
        catalog: Map<String, ElectricityComponent>,
        rules: ElectricityRules,
    ): CircuitInsertResult
}
```

**The eight circuits.** Part index, short name, position, overrides; then wires as
`from.output → to.input`.

- **`night_lights`:**
  - parts: 0 `electric.solarpanel.large` (0, 0); 1 `electrical.branch` (0, 190);
    2 `electric.battery.rechargable.small` (0, 380); 3 `electric.blocker` (250, 380);
    4 `electric.simplelight` (250, 570); 5 `electric.simplelight` (500, 570);
  - wires: 0.Electric Output → 1.Power In; 1.Branch Out → 3.Block Passthrough;
    1.Power Out → 2.Power In; 2.Power Output → 3.Power In; 3.Power Out → 4.Power In;
    4.Passthrough → 5.Power In.
- **`solar_battery`:**
  - parts: 0 `electric.solarpanel.large` (0, 0); 1 `electric.solarpanel.large` (250, 0);
    2 `electrical.combiner` (125, 190); 3 `electric.battery.rechargable.medium` (125, 380);
    4 `electric.splitter` (125, 570); 5 `ceilinglight` (0, 760); 6 `ceilinglight` (250, 760);
  - wires: 0.Electric Output → 2.Root Power 1; 1.Electric Output → 2.Root Power 2;
    2.Combined Power Out → 3.Power In; 3.Power Output → 4.Power In;
    4.Power Out 1 → 5.Power In; 4.Power Out 2 → 6.Power In.
- **`turret_defense`:**
  - parts: 0 `generator.wind.scrap` (0, 0); 1 `electric.battery.rechargable.large` (0, 190);
    2 `electrical.branch` (0, 380), branchAmount 25; 3 `samsite` (250, 380);
    4 `electric.splitter` (0, 570); 5 `autoturret` (0, 760); 6 `autoturret` (250, 760);
  - wires: 0.Power Out → 1.Power In; 1.Power Output → 2.Power In; 2.Branch Out → 3.Power In;
    2.Power Out → 4.Power In; 4.Power Out 1 → 5.Power In; 4.Power Out 2 → 6.Power In.
- **`hbhf_alarm`:**
  - parts: 0 `electric.solarpanel.large` (0, 0); 1 `electric.battery.rechargable.small`
    (0, 190); 2 `electric.hbhfsensor` (0, 380); 3 `electric.sirenlight` (250, 380);
  - wires: 0.Electric Output → 1.Power In; 1.Power Output → 2.Power In;
    2.Power Out → 3.Power In.
- **`pad_trap`:**
  - parts: 0 `electric.fuelgenerator.small` (0, 0), switchedOn; 1 `electric.pressurepad`
    (0, 190); 2 `electric.teslacoil` (250, 190);
  - wires: 0.Power Out → 1.Power In; 1.Power Out → 2.Power In.
- **`button_toggle`:**
  - parts: 0 `electric.fuelgenerator.small` (0, 0), switchedOn; 1 `electric.splitter`
    (0, 190); 2 `electric.button` (250, 190); 3 `electrical.memorycell` (0, 380);
    4 `ceilinglight` (0, 570);
  - wires: 0.Power Out → 1.Power In; 1.Power Out 1 → 3.Power In; 1.Power Out 2 → 2.Power In;
    2.Power Out → 3.Toggle; 3.Output → 4.Power In.
- **`timer_light`:**
  - parts: 0 `electric.fuelgenerator.small` (0, 0), switchedOn; 1 `electric.splitter`
    (0, 190); 2 `electric.button` (250, 190); 3 `electric.timer` (0, 380), timerSeconds 30;
    4 `ceilinglight` (0, 570);
  - wires: 0.Power Out → 1.Power In; 1.Power Out 1 → 3.Power In; 1.Power Out 2 → 2.Power In;
    2.Power Out → 3.Toggle On; 3.Power Out → 4.Power In.
- **`smart_lights`:**
  - parts: 0 `electric.solarpanel.large` (0, 0); 1 `electric.battery.rechargable.medium`
    (0, 190); 2 `smart.switch` (0, 380); 3 `electric.splitter` (0, 570); 4 `ceilinglight`
    (0, 760); 5 `ceilinglight` (250, 760); 6 `ceilinglight` (500, 760);
  - wires: 0.Electric Output → 1.Power In; 1.Power Output → 2.Power In;
    2.Power Out → 3.Power In; 3.Power Out 1 → 4.Power In; 3.Power Out 2 → 5.Power In;
    3.Power Out 3 → 6.Power In.

**Strings** (`electricity_circuit_<id>_name` / `_description`), English | Polish:

| id | name | description |
|---|---|---|
| night_lights | Night lights \| Światła na noc | The panel charges the battery by day and keeps the lights off; after dark they run on the battery. \| Panel ładuje baterię w dzień i trzyma światła zgaszone; po zmroku świecą z baterii. |
| solar_battery | Solar with a battery \| Solar z baterią | Two panels charge one battery, and the lights stay on through the night. \| Dwa panele ładują jedną baterię, a światła świecą całą noc. |
| turret_defense | Turrets on a battery \| Turrety na baterii | A wind turbine keeps a large battery charged for two turrets and a SAM site. \| Turbina wiatrowa ładuje dużą baterię dla dwóch turretów i SAM-a. |
| hbhf_alarm | HBHF alarm \| Alarm HBHF | The siren lights up when someone comes near. \| Syrena świeci, gdy ktoś podejdzie. |
| pad_trap | Pressure pad trap \| Pułapka z płytką | The tesla coil fires while someone stands on the pad. \| Cewka Tesli strzela, gdy ktoś stoi na płytce. |
| button_toggle | One button, on and off \| Jeden przycisk: włącz i wyłącz | Each press switches the light on or off. \| Każde naciśnięcie włącza albo wyłącza światło. |
| timer_light | Light on a timer \| Światło na czas | A press lights the lamp for 30 seconds. \| Naciśnięcie zapala lampę na 30 sekund. |
| smart_lights | Lights on a smart switch \| Światła na Smart Switch | Turn the lights on from the Rust+ app. \| Włączasz światła z aplikacji Rust+. |

- [ ] **Step 1: Write the failing tests** in `CircuitInsertTest`:

```kotlin
private val catalog = CatalogFixtures.all
private val rules = ElectricityRules.Default
private fun empty() = ElectricityPlan(id = "p", name = "p", createdAtMs = 0, updatedAtMs = 0)

@Test
fun `every circuit builds whole with the real catalog`() {
    for (circuit in ElectricityCircuits.all) {
        val result = CircuitInsert.insert(empty(), circuit, catalog, rules)
        assertEquals(0, result.partsLeftOut, circuit.id)
        assertEquals(circuit.parts.size, result.plan.elements.size, circuit.id)
        assertEquals(circuit.wires.size, result.wiresAdded, circuit.id)
    }
}

@Test
fun `there are eight circuits with unique ids`() {
    assertEquals(
        listOf("night_lights", "solar_battery", "turret_defense", "hbhf_alarm", "pad_trap",
            "button_toggle", "timer_light", "smart_lights"),
        ElectricityCircuits.all.map { it.id },
    )
}

@Test
fun `a circuit lands right of the plan, level with its top`() {
    val plan = PlanEdits.addElement(empty(), "ceilinglight", 10_000f, -40f).first
    val result = CircuitInsert.insert(plan, ElectricityCircuits.byId("hbhf_alarm")!!, catalog, rules)
    val solar = result.plan.elements.first { it.id == result.elementIds[0] }
    assertEquals(10_000f + CircuitInsert.GAP, solar.x)
    assertEquals(-40f, solar.y)
}

@Test
fun `an empty plan gets the circuit at the origin`() {
    assertEquals(0f to 0f, CircuitInsert.origin(empty()))
}

@Test
fun `ids continue after the highest in use`() {
    // A plan holding e1, e7 and w3 gets e8… and w4…
    val result = CircuitInsert.insert(planWithIds("e1", "e7", wire = "w3"),
        ElectricityCircuits.byId("pad_trap")!!, catalog, rules)
    assertEquals(listOf("e8", "e9", "e10"), result.elementIds)
    assertEquals(listOf("w3", "w4", "w5"), result.plan.wires.map { it.id })
}

@Test
fun `a missing part is left out with its wires`() {
    val trimmed = catalog - "electric.teslacoil"
    val result = CircuitInsert.insert(empty(), ElectricityCircuits.byId("pad_trap")!!,
        trimmed, rules)
    assertEquals(1, result.partsLeftOut)
    assertEquals(listOf("e1", "e2", null), result.elementIds)
    assertEquals(1, result.wiresAdded)
}

@Test
fun `overrides apply on top of the part defaults`() {
    val result = CircuitInsert.insert(empty(), ElectricityCircuits.byId("timer_light")!!,
        catalog, rules)
    val settings = result.plan.elements.associate { it.shortName to it.settings }
    assertEquals(30, settings.getValue("electric.timer").timerSeconds)
    assertTrue(settings.getValue("electric.fuelgenerator.small").switchedOn)
}
```

`planWithIds` is a local helper: two `ceilinglight` elements with ids `e1` and `e7` and one
wire `w3` between them (`Passthrough` → `Power In`), built directly as data.

- [ ] **Step 2: Run them.**
  - Run: `./gradlew :shared:testAndroidHostTest --tests '*CircuitInsertTest'`.
  - Expected: FAIL, `ElectricityCircuits` unresolved.
- [ ] **Step 3: Add the strings** (eight names, eight descriptions, all locales).
- [ ] **Step 4: Implement `ElectricityCircuit.kt`, `ElectricityCircuits.kt` (the eight
  circuits above, in that order) and `CircuitInsert.kt`.**
  - `origin` is `(maxX + GAP, minY)` over the plan's elements, else `(0f, 0f)`.
  - `insert` adds parts in order at `origin + (part.x, part.y)`. Each part skips when
    `shortName !in catalog`. Settings are `ElementSettingsSpec.defaults(shortName, rules)` with
    the three overrides copied in when non-null.
  - Wires run through `PlanEdits.connect`. A wire touching a skipped part is not attempted; a
    `Rejected` result is not counted.
- [ ] **Step 5: Run the tests.** Expected: PASS.
- [ ] **Step 6: Commit** with message `Feat: ready-made electricity circuits as plan data`:

```bash
git add -- shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/electricity/circuits \
  shared/src/commonTest/kotlin/pl/cuyer/rusthub/presentation/features/electricity/circuits \
  shared/src/commonMain/moko-resources
git commit -m "Feat: ready-made electricity circuits as plan data" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

### Task 2: Every circuit does what its card says

**Files:**
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/data/electricity/CircuitClaimsTest.kt`
- Modify, only if a claim fails: `ElectricityCircuits.kt` (the circuit, never the test), and
  the description strings with it.

**Interfaces:**
- Consumes:
  - `CircuitInsert.insert` (Task 1);
  - `simOf(plan)` and `CatalogFixtures.all`;
  - `Simulation.advanceSeconds`, `Simulation.act(PlayerAction)`, `Simulation.settle()`,
    `Simulation.entity(id)?.hasPower`, `sim.clock.gameSecondsAfterHours(hours)`.

Helpers in the test file:

```kotlin
private fun build(id: String): Pair<Simulation, List<String>> {
    val plan = ElectricityPlan(id = "p", name = "p", createdAtMs = 0, updatedAtMs = 0)
    val result = CircuitInsert.insert(plan, ElectricityCircuits.byId(id)!!,
        CatalogFixtures.all, ElectricityRules.Default)
    return simOf(result.plan) to result.elementIds.map { it!! }
}

/** Runs on to [hour] hours after the 12:00 start (14.0 is 14:00, 29.0 is 05:00 next day). */
private fun Simulation.runTo(hour: Double) =
    advanceSeconds(clock.gameSecondsAfterHours(hour - 12.0) - gameSeconds)

private fun Simulation.powered(id: String) = entity(id)!!.hasPower
```

- [ ] **Step 1: Write one test per circuit** (part indexes as in Task 1):
  - `night lights stay off by day and come on after dark`: `runTo(14.0)`, parts 4 and 5 not
    powered; `runTo(22.0)`, both powered.
  - `solar battery keeps the lights on through the night`: `runTo(23.0)` and `runTo(29.0)`,
    parts 5 and 6 powered at both.
  - `turret defense powers both turrets and the sam site`: `advanceSeconds(600.0)`, parts 3,
    5 and 6 powered.
  - `hbhf alarm lights the siren when triggered`: `advanceSeconds(600.0)`, part 3 not powered;
    `act(PlayerAction.Toggle(ids[2]))`, `settle()`, part 3 powered.
  - `pad trap fires the coil while the pad is pressed`: `advanceSeconds(10.0)`, part 2 not
    powered; `act(Toggle(ids[1]))`, `settle()`, part 2 powered.
  - `one button toggles the light on and off`: `advanceSeconds(10.0)`, part 4 off;
    `act(PlayerAction.Press(ids[2]))`, `advanceSeconds(2.0)`, on; `advanceSeconds(10.0)`,
    still on; `act(Press(ids[2]))`, `advanceSeconds(2.0)`, off.
  - `timer light stays on for thirty seconds`: `advanceSeconds(10.0)`, part 4 off;
    `act(Press(ids[2]))`, `advanceSeconds(2.0)`, on; `advanceSeconds(29.0)`, off (31 s after
    the press, as A1 says).
  - `smart lights come on when the switch is toggled`: `advanceSeconds(600.0)`, parts 4–6
    off; `act(Toggle(ids[2]))`, `settle()`, parts 4–6 powered.
- [ ] **Step 2: Run them.**
  - Run: `./gradlew :shared:testAndroidHostTest --tests '*CircuitClaimsTest'`.
  - Expected: PASS. Task 1 already exists, so these are characterisation tests of the
    circuits.
  - A failure means the circuit is wrong:
    1. Read the engine's reading of each part to find why.
    2. Fix the circuit's parts, wiring or overrides in `ElectricityCircuits.kt` (e.g. a branch
       amount).
    3. Update its description if the behaviour changed.
    4. Never loosen the assertion.
- [ ] **Step 3: Commit.** `Feat: test that every ready-made circuit does what it says`

### Task 3: Editor action, fit to the inserted parts, undo snackbar and analytics

**Files:**
- Modify: `presentation/features/electricity/editor/ElectricityEditorAction.kt`
- Modify: `presentation/features/electricity/editor/ElectricityEditorState.kt`
- Modify: `presentation/features/electricity/editor/ElectricityEditorViewModel.kt`
- Modify: `ui/feature/electricity/editor/BoardGeometry.kt`
- Modify: `ui/feature/electricity/editor/ElectricityEditorScreen.kt` (the fit `LaunchedEffect`)
- Modify: `domain/model/analytics/AnalyticsEvent.kt`
- Modify: `moko-resources/*/strings.xml` and `*/plurals.xml`
- Test: `ui/feature/electricity/editor/BoardGeometryTest.kt`
- Test: `presentation/features/electricity/editor/ElectricityEditorViewModelTest.kt`
- Test: `presentation/features/electricity/editor/ElectricityEditorSimulationTest.kt`

All paths above are under `shared/src/commonMain/kotlin/pl/cuyer/rusthub/` (strings under
`shared/src/commonMain/`). `BoardGeometryTest` is under
`shared/src/commonTest/kotlin/pl/cuyer/rusthub/`; the two ViewModel tests are under
`shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/`.

**Interfaces:**
- Consumes: `CircuitInsert`, `ElectricityCircuits.byId` (Task 1).
- Produces:
  - `ElectricityEditorAction.InsertCircuit(val circuitId: String)`, listed in `isEdit()`;
  - `ElectricityEditorState.fitElementIds: ImmutableSet<String> = persistentSetOf()`, where
    empty means the whole plan;
  - `fun fitTransform(elements: List<PlacedElement>, viewport: Size, padding: Float = 48f):
    BoardTransform`. The existing `fitTransform(plan, …)` delegates to it;
  - `AnalyticsEvent.ElectricityCircuitInserted(val circuit: String, val partsLeftOut: Int)`,
    name `electricity_circuit_inserted`, params `circuit` and `parts_left_out` (new
    `PARAM_CIRCUIT`, `PARAM_PARTS_LEFT_OUT`).

**Strings:**
- `electricity_circuit_inserted` = "Inserted “%1$s”: %2$s, %3$s." | "Wstawiono „%1$s”: %2$s,
  %3$s.";
- plurals:
  - `electricity_circuit_parts` = "%d part / %d parts" | "%d część / %d części / %d części";
  - `electricity_circuit_wires` = "%d wire / %d wires" | "%d kabel / %d kable / %d kabli";
  - `electricity_circuit_parts_left_out` = "%d part was not in the catalog / %d parts were not
    in the catalog" | "%d części nie było w katalogu" (all Polish forms);
- the snackbar's action reuses `electricity_undo`.

- [ ] **Step 1: Write the failing test** in `BoardGeometryTest`:

```kotlin
@Test
fun `fit to a subset centres only those elements`() {
    val near = PlacedElement("e1", "ceilinglight", 0f, 0f)
    val far = PlacedElement("e2", "ceilinglight", 10_000f, 0f)
    val viewport = Size(1000f, 800f)
    val t = fitTransform(listOf(far), viewport)
    assertEquals(Offset(500f, 400f), t.toScreen(Offset(far.x, far.y)))
    assertNotEquals(fitTransform(listOf(near, far), viewport), t)
}
```

Use the transform's existing board-to-screen mapping if it is not named `toScreen`.

Then the ViewModel tests, with the test class's existing fixtures (`plans`, `catalog`,
`analytics`, `strings`). Its `Editor` helper keeps only snackbar messages; make it keep each
whole `SnackbarEvent` too, so a test can run the event's action.

- `inserting a circuit is one undo step and fits the view to it` (in
  `ElectricityEditorViewModelTest`):
  - insert `hbhf_alarm`: four more elements, `fitElementIds` is their ids, `fitRequest` went
    up by one;
  - `Undo`: the plan from before.
- `insert circuit logs the circuit and shows the count`: the analytics fake got
  `ElectricityCircuitInserted("hbhf_alarm", 0)`; the snackbar names the circuit, 4 parts and
  3 wires.
- `the snackbar undo leaves a later edit alone`: insert, `MoveElement` one of the new parts,
  then run the collected snackbar's action. The move and the circuit both stay.
- `insert circuit is refused while simulating` (in `ElectricityEditorSimulationTest`): the
  plan does not change.

- [ ] **Step 2: Run them.**
  - Run: `./gradlew :shared:testAndroidHostTest --tests '*BoardGeometryTest' --tests
    '*ElectricityEditorViewModelTest' --tests '*ElectricityEditorSimulationTest'`.
  - Expected: FAIL (no overload, no action).
- [ ] **Step 3: Implement the overload.** Then wire the rest:
  - **Fit effect:** the screen's fit `LaunchedEffect` takes
    `plan.elements.filter { it.id in state.fitElementIds }.ifEmpty { plan.elements }`.
    Every other fit request (`FitToView`, opening a plan) sets `fitElementIds` back to
    empty.
  - **ViewModel, `insertCircuit(id)`:**
    1. Look up the circuit; return if it is unknown or the catalog is empty.
    2. Run `edit { plan -> CircuitInsert.insert(plan, circuit, catalog, rules).plan }`,
       keeping the result in a local so the rest can read it.
    3. Set `fitElementIds` to the inserted ids and bump `fitRequest`.
    4. Log the analytics event.
    5. Send `SnackbarEvent(message, SnackbarAction(undoLabel) { … }, Duration.LONG)`. The
       message is built from the circuit name and the plurals, and gains the left-out plural
       when `partsLeftOut > 0`. The action sends `Undo` only while `_state.value.plan` is
       still the plan the insert produced.
- [ ] **Step 4: Run** the three classes from Step 2 and `--tests '*CircuitInsertTest'`.
  Expected: PASS.
- [ ] **Step 5: Commit.** `Feat: insert a ready-made circuit as one undo step`

### Task 4: Circuits tab, cards and preview

**Files:**
- Modify: `presentation/features/electricity/editor/Palette.kt`
- Create: `presentation/features/electricity/circuits/CircuitCards.kt`
- Create: `ui/feature/electricity/editor/CircuitsPane.kt`
- Modify: `ui/feature/electricity/editor/PaletteSheet.kt`
- Modify: `ui/feature/electricity/editor/ElectricityEditorScreen.kt`
- Modify: `moko-resources/*/strings.xml`
- Test: `presentation/features/electricity/editor/PaletteTest.kt`
- Test: `presentation/features/electricity/circuits/CircuitCardsTest.kt`

**Interfaces:**
- Consumes: Tasks 1 and 3, `BoardCanvas(state, transform, overlay)`, `fitTransform`.
- Produces:
  - `PaletteCategory.CIRCUITS` as the first entry. No part ever gets it.
  - The card model and its builder and search:

```kotlin
@Immutable
data class CircuitCard(
    val id: String,
    val name: String,
    val description: String,
    /** Up to four distinct parts' icons, in part order. */
    val icons: ImmutableList<String?>,
    val partCount: Int,
    val missingCount: Int,
)

fun circuitCards(
    circuits: List<ElectricityCircuit>,
    catalog: Map<String, ElectricityComponent>,
    resolve: (StringResource) -> String,
): ImmutableList<CircuitCard>

/** Cards whose name holds [query], ignoring case and surrounding spaces; all when blank. */
fun List<CircuitCard>.search(query: String): List<CircuitCard>
```

**Strings:**
- `electricity_category_circuits` = "Circuits" | "Obwody";
- `electricity_circuits_note` = "Ready, wired circuits. Tap one to see what it does." |
  "Gotowe, połączone układy. Dotknij, by zobaczyć, co robi.";
- `electricity_circuit_what_it_does` = "What it does" | "Co robi";
- `electricity_circuit_parts_title` = "Parts" | "Części";
- `electricity_circuit_not_in_catalog` = "Not in the catalog" | "Nie ma w katalogu";
- `electricity_circuit_insert` = "Insert into the plan" | "Wstaw do planu";
- `electricity_circuit_insert_note` = "Lands next to your plan, wired. Undo takes it back in
  one step." | "Stanie obok planu, z kablami. Cofnij zabiera go jednym ruchem.";
- the plural `electricity_circuit_parts_missing` = "%d part missing / %d parts missing" |
  "Brakuje %d części" (all Polish forms).

- [ ] **Step 1: Write the failing tests:**
  - in `PaletteTest`: `palette never assigns a part to circuits`, which builds the palette from
    `CatalogFixtures.all` and asserts that no entry has `CIRCUITS`;
  - in `CircuitCardsTest`:
    - `card counts parts and missing parts`: `pad_trap` with the catalog minus
      `electric.teslacoil` gives `partCount` 3 and `missingCount` 1;
    - `card shows up to four distinct icons`: `smart_lights` has 5 distinct short names, so 4
      icons, first the solar panel's;
    - `circuit search matches names ignoring case and spaces`: `search("  NIGHT ")` returns
      only `night_lights` (with `resolve` returning the English names); a blank query
      returns all eight.
- [ ] **Step 2: Run them.**
  - Run: `--tests '*PaletteTest'` and `--tests '*CircuitCardsTest'`.
  - Expected: FAIL.
- [ ] **Step 3: Implement.**
  - **`PaletteSheet`:**
    - gains the parameters `catalog: ImmutableMap<String, ElectricityComponent>`,
      `rules: ElectricityRules` and `onInsertCircuit: (String) -> Unit`;
    - keeps `previewId` in `rememberSaveable`;
    - with `CIRCUITS` selected it shows `CircuitsPane`: the cards, or the preview while
      `previewId != null`;
    - its search filters the cards with `search`;
    - the tab label comes from `PaletteCategory.label()`;
    - the note shows under the search field like the Test note.
  - **Each card:** the icons row (`PaletteIcon` sizes), the name, the description in one
    line with an ellipsis, and `electricity_circuit_parts` with `…_parts_missing` when
    non-zero.
  - **The preview:**
    - a back row with the name;
    - a 200 dp `BoardCanvas` of `CircuitInsert.insert(emptyPlan, circuit, catalog,
      rules).plan` inside `ElectricityEditorState(status = READY, plan = …, catalog =
      catalog)`, with `fitTransform` of its size and `BoardOverlay()`, and no gestures;
    - "What it does" and the description;
    - the parts grouped by short name with ×count and the power pill; a missing part is
      greyed with "Not in the catalog";
    - the Insert button and its note.
  - **Screen wiring:** `onInsertCircuit = { id -> uiSheet = EditorSheet.NONE;
    onAction(ElectricityEditorAction.InsertCircuit(id)) }`.
- [ ] **Step 4: Run the tests and compile iOS.**
  - Run: `--tests '*PaletteTest'`, `--tests '*CircuitCardsTest'` and
    `./gradlew :shared:compileKotlinIosSimulatorArm64`.
  - Expected: PASS and BUILD SUCCESSFUL.
- [ ] **Step 5: Commit.** `Feat: Circuits tab with cards and a preview in the palette`
- [ ] **Step 6: Device check** on the QA AVD `RustHub_QA_API36`. Boot it headless on port
  5560, seeded with the App Check debug token and `rusthub_skip_consent` (memory notes).
  Install `assembleProductionDebug`, then:
  1. Open a plan; the palette shows Circuits first, with eight cards.
  2. Open "Night lights": the drawing, the text, the parts with ×2 lights.
  3. Insert. The sheet closes; the view fits six new parts right of the plan; the snackbar
     reads "Inserted "Night lights": 6 parts, 6 wires."
  4. Press Undo: the parts go.
  5. Insert again, move a part, then press the snackbar's Undo if it is still showing: the
     move must stay (Review Focus 3, checked by hand once).
  6. Repeat in Polish, and in landscape (the side panel).
  7. Save screenshots to the scratchpad and report.

### Task 5: Docs

**Files:**
- Modify: `docs/electricity-planner.md`: §10.6 (the Circuits tab first) and a new §10.12
  "Circuits" (the eight circuits, the insert rule, the test names).

- [ ] **Step 1: Write §10.12** with the table from Task 1 (id, parts, claim, test name) and
  the rules:
  - placement right of the plan, level with its top;
  - one undo step;
  - missing parts left out;
  - the fitted view;
  - the snackbar Undo guard;
  - the analytics event.
- [ ] **Step 2: Commit.** `Docs: ready-made electricity circuits`
