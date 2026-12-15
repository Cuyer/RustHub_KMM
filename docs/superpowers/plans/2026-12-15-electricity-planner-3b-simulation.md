# Electricity Planner, Plan 3b: Simulation Mode and the Planner's Interstitial

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** In the editor the player taps ▶ and watches the plan run: a game clock with speeds,
pause, step and restart, switches and sensors that react to a tap, a rain switch, a chart of
the batteries and water over the last and next 12 game hours, a verdict ("the battery lasts
the day, lowest 12 % at 06:00") and an event log. Leaving the editor after a session that
changed the plan or ran a simulation is an interstitial opportunity, paced like Farming's.

**Architecture:**
- **Engine (data):** a live `Simulation` can be copied exactly, so a forecast runs a copy one
  day-night cycle ahead instead of replaying the run from frame 0 (doc §8.11). The random
  generator becomes copyable without changing a single draw. Logs drain, samples carry the
  battery and water totals, and each part says which player action it takes.
- **Domain:** `ElectricitySimulationSession` owns one live run: speeds, step, restart, rain,
  player actions, drained frames and forecast jobs. `StartElectricitySimulationUseCase`
  makes one.
- **Presentation, pure Kotlin:** the verdict, the chart model, event and clock text, and the
  forecast schedule.
- **Presentation, ViewModel:** `ElectricityEditorViewModel` gains a simulation mode. The UI
  drives the clock with frame ticks, so a backgrounded app stops ticking by itself.
- **UI:** a ▶ action in the top bar, the simulation panel (expanded, collapsible to a
  capsule, or in the side panel on wide screens), the chart canvas and the event log sheet.
  The board acts on taps instead of selecting, and offers no add, delete or rewire.
- **Ads:** Farming's pacing policy is generalised with a cross-feature cooldown. A new
  `ElectricityInterstitialController` with its own stored counters is armed when the editor
  session engages and fires when the player leaves the editor.

**Tech Stack:**
- Kotlin Multiplatform `:shared`, Compose Multiplatform with Material 3 Expressive;
- Navigation 3, Koin, moko-resources, DataStore Preferences (Android) and NSUserDefaults (iOS);
- tests: kotlin.test and kotlinx-coroutines-test in commonTest; Robolectric, mockk and
  `Dispatchers.setMain` for ViewModels and controllers in androidHostTest.

**Spec:** `docs/superpowers/specs/2026-12-13-electricity-planner-design.md`, with the mockup
`docs/superpowers/specs/2026-12-13-electricity-planner/sim-mode.html`. This plan covers:
- **§3 Simulation engine:** time and speeds, rain, player input, forecast, verdicts, event
  log, determinism and the budget;
- **§4 Editor:** simulation mode, the ▶ entry, tablets and landscape, accessibility;
- **§7 Ads and Pro:** all of it;
- **§8 Analytics:** simulation started (with the speed) and the interstitial opportunity.

Sharing (§6, with its analytics) stays in Plan 4. The handoff note,
`docs/superpowers/plans/2026-12-15-electricity-planner-3-handoff.md` §3, lists this scope.

## Global Constraints

- **Paths:**
  - Paths are relative to `/Users/krystianchecinski/RustHub_KMM`.
  - `.../` stands for `shared/src/commonMain/kotlin/pl/cuyer/rusthub/`; `engine/` for
    `.../data/electricity/engine/`.
  - Tests live in `shared/src/commonTest/kotlin/pl/cuyer/rusthub/` (pure) and
    `shared/src/androidHostTest/kotlin/pl/cuyer/rusthub/` (ViewModels, controllers).
- **Commits:**
  - On `main` (the owner's rule), staged by explicit path, with the prefixes `Feat:`, `Fix:`,
    `Docs:`, `Refactor:` and `Chore:`.
  - Every message ends with the session's attribution line.
  - Gate each commit on the task's test run exiting 0.
- **Never stage:** `.DS_Store`, `*.xcuserstate`, `iosApp/iosApp/InfoPlist.xcstrings`,
  `local.properties`, and the untracked Room schema `34.json`.
- **Ask before pushing.** Nothing is pushed without the owner's yes.
- **Other sessions edit this tree at the same time.** Each edit asserts the text it replaces.
  Read `git diff` for your paths before each commit, and leave other changes alone.
- **Commands:**
  - Tests: `./gradlew :shared:testAndroidHostTest --tests '<pattern>'` (commonTest and
    androidHostTest). Results land in `shared/build/test-results/testAndroidHostTest/`.
  - iOS compile: `./gradlew :shared:compileKotlinIosSimulatorArm64`, after any task that
    touches `expect`/`actual`, Koin or Compose code.
  - Device: `./gradlew :androidApp:installProductionDebug` on the owner's Samsung (adb), never
    the development flavour.
- **Code:** 4-space indent, lines of at most 100 characters, data → domain → presentation.
- **Strings:** every user-visible string comes from `SharedRes`, in all eight locales (`base`,
  `de`, `es`, `fr`, `pl`, `pt`, `ru`, `uk`) in the same commit, as literal UTF-8, never
  `\uXXXX`. Counts go in `plurals.xml`. Copy follows PRODUCT.md's voice. This plan gives the
  English and Polish copy; the other six are translated to match.
- **Performance:**
  - State that changes every frame is read in layout or draw, never in composition.
  - Draw code allocates nothing per frame.
  - The engine runs off the main thread; a live run is touched by one thread at a time.
- **Determinism (spec §3):** the same plan and the same inputs give the same result. Every
  golden row in `docs/electricity-planner.md` keeps its value.
- **Farming:** its tab content, clones, analytics names, Remote Config keys and stored pacing
  keys (`farming_interstitial_pacing` with `completed_solves` and `recent_shows`; iOS
  `farming_interstitial_completed_solves` and `farming_interstitial_recent_shows`) never
  change. The one change Farming sees: its cooldown also counts the planner's last
  interstitial (spec §7).
- **Owner decisions (2026-12-15):**
  - `ADS_ELECTRICITY_FREE_SESSIONS` defaults to 0, as Farming's free solves do today.
  - Interstitials are on by default on both platforms for both features
    (`ADS_ELECTRICITY_ENABLED` and `ADS_FARMING_RESULT_ENABLED` default to true; Farming's
    Android default changed in `260019e5`).

## Rulings made while writing this plan

1. **The copy is exact, by construction.** `Simulation.copy()` builds the same structure from
   the plan without `onStart`/`init`, then copies every mutable field through an identity map
   of parts. A forecast from a copy equals running the live simulation on, which is what the
   replay-equality harness proved for replays.
2. **The random generator is a copy of Kotlin's own.** `CopyableRandom` reproduces
   `kotlin.random.Random(seed)` (XorWow, seeded as `Random(Int)` seeds it) and adds `copy()`,
   so every draw, and every golden row, stays the same.
3. **The forecast is exact without inputs, so it is not re-run with time.** It runs after the
   simulation starts, restarts or takes a player action or rain change (debounced 300 ms),
   and when the live run has gone 12 game hours past the forecast's start, because the
   chart then needs data the old forecast does not cover.
4. **"Adding, deleting or rewiring ends the simulation" becomes: simulation mode offers no
   add, delete, rewire, settings, undo or redo.** The palette, hold menu, sheets and port
   drags are off, so nothing can end the run by an edit; ✕ and Back end it. Moving elements
   stays allowed and changes nothing in the run.
5. **A tap acts.** On a part that takes a player action, a tap toggles it (switch, sensor,
   generator) or presses it (button, timer, target, storage monitor), as the engine says. A
   tap anywhere else does nothing. A hold on a port still names it.
6. **The UI drives the clock.** A frame loop in the editor sends `SimulationTick(realSeconds)`
   about every 100 ms. Frames stop when the app is in the background, so the run pauses by
   itself, and a tick never advances more than 0.5 real seconds, so coming back never jumps.
7. **Ticks never queue.** While one is being run, later ticks add their real seconds to the
   next (still capped at 0.5 s).
8. **The default speed is 10×**, as in the mockup's capsule. The run starts playing.
9. **Logs drain.** The live run hands over new events and samples each frame; the ViewModel
   keeps the newest 200 events and the last 12 game hours of samples. A long run at 1 h/s
   never grows memory.
10. **The verdict names the most urgent store:** the first to run empty within the forecast,
    else the one with the lowest minimum (earliest on a tie). Batteries "run flat", water
    stores "run dry"; one that never empties "lasts the day". The forecast covers one
    day-night cycle, so "the day" is honest where the mockup's "until morning" is not.
11. **The chart shows totals:** all batteries' charge over their capacity (as the strip's
    battery figure) and all water containers' content over their capacity, each a line;
    the past solid, the forecast dashed, now in the middle. Without either kind of store
    there is no chart and no verdict.
12. **Day and night show as a sun or moon icon** next to "day 2", because Polish "dzień" would
    read twice.
13. **▶ sits in the top bar,** between redo and the menu, labelled "Simulate". The bottom
    holds the FABs and the strip in edit mode and the panel in simulation mode.
14. **No new mark for tappable parts.** The switch light already marks switches; tappable
    parts gain a screen-reader action ("Toggle" or "Press") instead.
15. **The planner's pacing has its own counters and the same policy.** Farming's
    `FarmingInterstitialPolicy` becomes `InterstitialPacingPolicy` with an `otherShowsMs`
    list that counts toward the cooldown only, so neither feature's daily cap changes.
16. **The planner's interstitial defaults (owner, 2026-12-15):** enabled on both platforms,
    10 minutes, 3 per day, and 0 free sessions. Farming's Android default was turned on to
    match in `260019e5`, so both features default to on everywhere.
17. **Leaving is the editor key going away.** The watcher reads `navigationState.currentKey`:
    an `ElectricityEditor` replaced by anything that is not an `ElectricityEditor` (a
    duplicate opens editor over editor, which is not leaving). A change while the app is not
    resumed (a notification opened from the background) consumes the arm without showing,
    as Farming does. Unlike Farming, an in-app deep link does not disarm first: the watcher
    sees it as leaving.
18. **Engagement is state, not a call.** The editor's state gains `engaged`, set by the first
    edit or simulation start; the navigation entry arms the controller once per entry, as
    Farming's entry arms on a new solve. The ViewModel knows nothing about ads.

## Review Focus

1. **Coming back from the background mid-run.** A player who switches apps at 1 h/s and
   returns a minute later expects the run where they left it, not an hour on. (Task 6 test:
   a tick of 60 real seconds advances at most 0.5 s of real time.)
2. **A plan with no battery and no water container.** The panel shows the clock and
   controls only, with no chart, no verdict and no "forecasting" text stuck on screen.
   (Task 5 and Task 6 tests.)
3. **An engine that cannot keep up.** At 1 h/s a 100-element plan with a flicker loop costs
   more than real time; the panel must stay responsive and ticks must not pile up. (Task 6
   test: ticks during a slow tick merge.)
4. **Duplicating a plan from the editor is not leaving it.** Editor → editor must not show
   an interstitial or consume the arm; deleting the plan, which returns to the list, does
   leave. (Task 10 test.)
5. **Moving an element mid-run.** The run, its clock and its readings carry on; edit-mode
   readings must not overwrite them, and the move is saved. (Task 6 test.)

---

## File map

| File | Task |
|---|---|
| `engine/CopyableRandom.kt` (new) | 1 |
| `engine/Simulation.kt`, `engine/IoEntity.kt`, `engine/IoSlot.kt`, `engine/RfRegistry.kt`, every `engine/entity/*.kt` with mutable state | 2 |
| `engine/ForecastRunner.kt`, `engine/Simulation.kt` (logs, samples, action kinds), `.../domain/model/electricity/SimulationResults.kt` | 3 |
| `.../domain/model/electricity/SimulationSpeed.kt`, `SimulationClock.kt` (new), `.../domain/usecase/electricity/ElectricitySimulationSession.kt`, `StartElectricitySimulationUseCase.kt` (new) | 4 |
| `.../presentation/features/electricity/editor/simulation/` (new: `ForecastVerdict.kt`, `SimulationChart.kt`, `SimulationText.kt`, `ForecastSchedule.kt`) | 5 |
| `ElectricityEditorViewModel.kt`, `ElectricityEditorState.kt`, `ElectricityEditorAction.kt` | 6 |
| `.../ui/feature/electricity/editor/BoardInteraction.kt`, `BoardGestures.kt`, `BoardSemantics.kt`, `ElectricityEditorScreen.kt` | 7 |
| `.../ui/feature/electricity/editor/simulation/` (new: `SimulationPanel.kt`, `SimulationCapsule.kt`, `SimulationChartCanvas.kt`, `SimulationLogSheet.kt`), `EditorBars.kt`, `EditorSidePanel.kt` | 8 |
| `.../util/InterstitialPacingPolicy.kt` (renamed), `FarmingInterstitialController.kt`, `ElectricityInterstitialController.kt` and `ElectricityInterstitialPacingStorage.kt` (+ actuals, new), `RemoteConfig.kt` (+ actuals), `AdPlacement.kt`, `AdPlacementViewModel.kt`, `AdBannerUnitIds.kt`, `AnalyticsEvent.kt` | 9 |
| `NavigationRoot.kt`, `NavigationEntries.kt`, `KoinInitializer.{android,ios}.kt` | 10 |
| `docs/electricity-planner.md`, the handoff note | 11 |

---

### Task 1: Copyable random generator

**Files:**
- Create: `engine/CopyableRandom.kt`
- Modify: `engine/Simulation.kt` (`random = Random(0)` at :75)
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/data/electricity/engine/`
  `CopyableRandomTest.kt`

**Interfaces:**
- Produces: `class CopyableRandom(seed: Int) : kotlin.random.Random` with
  `fun copy(): CopyableRandom`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `draws match kotlin's Random with the same seed`() {
    val ours = CopyableRandom(0); val theirs = Random(0)
    repeat(10_000) { i ->
        when (i % 4) {
            0 -> assertEquals(theirs.nextInt(), ours.nextInt())
            1 -> assertEquals(theirs.nextInt(0, 2000), ours.nextInt(0, 2000))
            2 -> assertEquals(theirs.nextDouble(), ours.nextDouble())
            else -> assertEquals(theirs.nextFloat(), ours.nextFloat())
        }
    }
}
@Test fun `a copy draws what the original draws next`() {
    val original = CopyableRandom(0).apply { repeat(37) { nextInt() } }
    val copy = original.copy()
    assertEquals(List(100) { original.nextDouble() }, List(100) { copy.nextDouble() })
}
@Test fun `drawing from a copy leaves the original alone`()   // original's next 50 draws equal
                                                              // a fresh twin's after the copy draws 50
```

- [ ] **Step 2: Run** `./gradlew :shared:testAndroidHostTest --tests '*CopyableRandomTest'`.
  Expected: FAIL, `CopyableRandom` unresolved.

- [ ] **Step 3: Implement `CopyableRandom`.** XorWow exactly as `kotlin.random.XorWowRandom`:
  state `x, y, z, w, v, addend`; `Random(seed: Int)` seeds `(seed, seed shr 31)`; the
  constructor checks the state is not all zero and discards 64 `nextInt()`; override
  `nextInt()` and `nextBits(bitCount)` only, so the base class's `nextDouble`, `nextFloat`
  and ranges stay Kotlin's. `copy()` returns a twin with the same six fields. Switch
  `Simulation.random` to `CopyableRandom(0)`.

- [ ] **Step 4: Run** the test, then `--tests '*electricity*'`. Expected: PASS, and every
  engine golden row unchanged.

- [ ] **Step 5: Commit** `Refactor: electricity engine random generator that can be copied`.

---

### Task 2: Copy of a live simulation

**Files:**
- Modify: `engine/Simulation.kt` (split `create` into `build` and start; add `copy()`),
  `engine/IoEntity.kt`, `engine/IoSlot.kt`, `engine/RfRegistry.kt`, and every class in
  `engine/entity/` that holds mutable state (the list in "What to copy" below)
- Test: `.../commonTest/.../data/electricity/engine/SimulationCopyTest.kt`

**Interfaces:**
- Consumes: `CopyableRandom.copy()` (Task 1).
- Produces:
  - `fun Simulation.copy(): Simulation` — same plan, rules and catalog; the same frame,
    state, queues, schedule, watches, rain and random state; **empty** event, sample and
    action logs.
  - `open fun IoEntity.copyStateFrom(source: IoEntity, parts: PartMap)`, each override
    calling `super` first;
  - `class PartMap { operator fun get(source: IoEntity): IoEntity }`, the identity map from
    source parts to copied parts, used for every field that refers to a part.

What to copy (the engine map from the research, all file:line in `engine/`):
- `Simulation`: `queues`, `scheduled`, `pending`, `rootWalks`, `queuedTotal`,
  `invokeSequence`, `watchOf` and `changedWatches` (with `Watch.changed`, `powered`,
  `lostPower`, `level`), `frameCarry`, `nextSample`, `nextSampleFrame`, `frame`,
  `framesStepped`, `random`, `rf`, `raining`. `ScheduledInvoke` keeps `dueAt`, `cancelled`
  and its sequence; its target maps through `PartMap`.
- `IoEntity`: `currentEnergy`, `lastPassthroughEnergy`, `hasPower`, `isOn`,
  `ensureOutputsUpdated`, `lastEnergy`, `cachedOutputsUsed`, `lastUpdateFrame`,
  `lastUpdateBlockedFrame`, `changedCount`, `lastChangeFrame`, `rootWalk`; every
  `IoSlot.lastSent`.
- `RfRegistry`: `listeners`, `broadcasters`, `broadcasting`, through `PartMap`.
- Per part: BaseDetector, HBHFSensor, LaserDetector, PressurePad, SeismicSensor, AutoTurret,
  SamSite, Telephone, BiofuelGenerator, PressButton, ElectricBattery (with `inputHistory`),
  ElectricalBlocker, ElectricalCombiner, ElectricalDFlipFlop, TwoInputGate, XORSwitch,
  RANDSwitch, TimerSwitch, PowerCounter, CableTunnel, FluidSwitch, ReactiveTarget,
  LiquidContainer (with `connectedList`, `pushTargets`, `consideredConnectedTo` through
  `PartMap`), Sprinkler (`currentFuelSource` through `PartMap`), WaterPurifier (its child
  store is a part; `dirtyWaterProcssed`, `pendingFreshWater`), and any other `var` the
  implementer finds in `engine/entity/`. `grep -n "var " engine/entity/*.kt` is the
  checklist: every hit is copied or noted structural in a comment.

- [ ] **Step 1: Write the failing tests**

```kotlin
// One rig per catalog item with Electric or Fluid ports (CatalogFixtures.all):
// TestPulseSource (37 s period) into the item's first electric input, a second one (53 s)
// into every other electric input, a TestTank into each fluid input, a ceiling light on
// each electric output, a TestTap on each fluid output. Toggle and Press the item every
// 120 s; SetRain(true) at 1800 s and false at 2400 s. Plan start 18:00.
@Test fun `a copy runs on exactly as the live run, for every part`() {
    for (item in rigItems) for (copyAt in listOf(1L, 997L, 60_011L, 216_013L)) {
        val live = rigRun(item); live.step(copyAt)        // PlanBuilder's step(frames)
        val copy = live.copy()
        live.advanceSeconds(3600.0); copy.advanceSeconds(3600.0)
        assertEquals(live.snapshot(), copy.snapshot(), "${item.shortName} at $copyAt")
        assertEquals(eventsAfter(live, copyAt), copy.events, "${item.shortName} at $copyAt")
        assertEquals(samplesAfter(live, copyAt), copy.samples, "${item.shortName} at $copyAt")
    }
}
@Test fun `the performance plan's copy five cycles in runs on as the live run`()
@Test fun `running a copy leaves the live run untouched`()   // snapshot, events, samples and
                                                             // frame equal before and after
@Test fun `a copy has empty logs and the live run's frame`()
```

  The actions are applied with `act` at their frames on both runs only before the copy;
  after it both run on without input.

- [ ] **Step 2: Run** `--tests '*SimulationCopyTest'`. Expected: FAIL, `copy` unresolved.

- [ ] **Step 3: Implement.** Split `create` into `build(...)` (entities, wires, problems,
  `parts`, `watchOf` structure) and the start (`onStart`, `init`, watches' first `observe`).
  `copy()` calls `build` with the same plan, catalog, rules and factory, pairs `parts` by
  index into a `PartMap`, then copies the `Simulation` fields and calls `copyStateFrom` on
  every part. Containers of parts (`ArrayDeque`, maps, sets) are rebuilt through the map, in
  the same order. Keep `factory` on the `Simulation` so a copy of a test rig uses
  `testFactory`.

- [ ] **Step 4: Run** the test, then `--tests '*electricity*'`. Expected: PASS. A failing
  rig names the part whose state is missed; add it, never loosen the test.

- [ ] **Step 5: Commit** `Feat: electricity engine copies a live simulation`.

---

### Task 3: Forecast from the live run, drained logs, totals in samples, action kinds

**Files:**
- Modify: `engine/ForecastRunner.kt`, `engine/Simulation.kt`, `engine/IoEntity.kt`, the
  14 entities that override `onPlayerAction`, `.../domain/model/electricity/SimulationResults.kt`
- Test: `ForecastRunnerTest.kt` (migrated), `EnginePerformanceTest.kt`,
  `SimulationLogsTest.kt` (new), `PlayerActionKindTest.kt` (new)

**Interfaces:**
- Consumes: `Simulation.copy()` (Task 2).
- Produces:
  - `ForecastRunner.forecast(live: Simulation): ForecastResult` (the replay overload goes;
    `Simulation.replay` stays for `ReplayTest`);
  - `Simulation.takeEvents(): List<SimulationEvent>` and `takeSamples(): List<LevelSample>`,
    which return what was logged since the last take and drop it;
  - `LevelSample(gameSeconds, levels, batteryPercent: Int? = null, waterPercent: Int? = null)`;
  - `enum class PlayerActionKind { TOGGLE, PRESS }` in the domain model;
    `open val IoEntity.playerAction: PlayerActionKind? = null`;
    `Simulation.actionKinds(): Map<String, PlayerActionKind>` (top-level parts only).

- [ ] **Step 1: Write the failing tests**
  - `ForecastRunnerTest`: the four existing tests, rewritten to forecast from a live run
    advanced to "now" (same expectations), plus
    `forecast five cycles into a run costs what one at the start does` (performance plan:
    the forecast at 5 cycles is within 1.5× the forecast at 0, after warm-up).
  - `EnginePerformanceTest`: `a forecast five cycles in finishes under 200 ms` (same plan,
    same warm-up, after `advanceSeconds(5 × cycleSeconds)`).
  - `SimulationLogsTest`:
    - `taking events returns each event once`;
    - `samples carry the battery and water totals` — at each sample, `batteryPercent` equals
      the snapshot's `totals.batteryPercent` at that second, and `waterPercent` is the sum of
      container amounts over the sum of their capacities, floored, or null without one.
  - `PlayerActionKindTest`: switch, smart switch, fluid switch, HBHF, laser, pressure pad,
    seismic, turret, SAM site, telephone, both generators → `TOGGLE`; button, timer,
    reactive target, storage monitor → `PRESS`; a ceiling light and a battery → absent.

- [ ] **Step 2: Run** `--tests '*ForecastRunnerTest' --tests '*EnginePerformanceTest'
  --tests '*SimulationLogsTest' --tests '*PlayerActionKindTest'`. Expected: FAIL on the
  unresolved APIs.

- [ ] **Step 3: Implement.** `forecast(live)` copies, records the copy's levels now, then
  `advanceSeconds(clock.cycleSeconds)` and builds the same `ForecastResult` as before from
  the copy's logs. The totals helper that builds `PlanTotals.batteryPercent` also fills each
  sample. Each `onPlayerAction` override declares its `playerAction`.

- [ ] **Step 4: Run** the tests, then `--tests '*electricity*'`. Expected: PASS.

- [ ] **Step 5: Commit** `Feat: electricity forecast runs a copy of the live simulation`.

---

### Task 4: Simulation session and speeds

**Files:**
- Create: `.../domain/model/electricity/SimulationSpeed.kt`, `SimulationClock.kt`,
  `.../domain/usecase/electricity/ElectricitySimulationSession.kt`,
  `StartElectricitySimulationUseCase.kt`
- Modify: `.../presentation/di/KoinInitializer.kt` (bind the use case as `ReadElectricityPlanUseCase` is)
- Test: `.../commonTest/.../domain/usecase/electricity/ElectricitySimulationSessionTest.kt`

**Interfaces:**
- Consumes: Task 3's engine APIs, `ProblemFinder.find(sim)`, `PlanReadings`.
- Produces:

```kotlin
enum class SimulationSpeed(val analyticsName: String) {
    X1("1x"), X10("10x"), X60("60x"), HOUR_PER_SECOND("1h_per_s")
}
data class SimulationClock(val gameSeconds: Double, val hourOfDay: Double, val day: Int,
                           val night: Boolean)
data class SimulationFrame(val readings: PlanReadings, val clock: SimulationClock,
                           val raining: Boolean, val events: List<SimulationEvent>,
                           val samples: List<LevelSample>)
class ElectricitySimulationSession(plan, catalog, rules) {   // not thread-safe: one thread
    val actionKinds: Map<String, PlayerActionKind>
    fun advance(realSeconds: Double, speed: SimulationSpeed)  // real time capped at 0.5 s
    fun step()                                                // one game-second
    fun act(action: PlayerAction)
    fun restart()                                             // a new run from the start time
    fun frame(): SimulationFrame                              // drains events and samples
    fun forecastJob(): ForecastJob                            // copies now
}
class ForecastJob { val fromGameSeconds: Double; fun run(): ForecastResult } // any thread
class StartElectricitySimulationUseCase {
    operator fun invoke(plan, catalog, rules): ElectricitySimulationSession
}
```

- [ ] **Step 1: Write the failing tests**
  - `one real second is one, ten or sixty game seconds` (X1, X10, X60 from 12:00);
  - `at one hour per second a day hour takes a second, a night hour too` (from 12:00 one real
    second is 225 game seconds; from 00:00, 75);
  - `a long tick advances at most half a second of real time` (60 real seconds at X10 is
    5 game seconds);
  - `step advances one game second`;
  - `the day counts from the start` (start 12:00: day 1 until 24:00, then day 2);
  - `restart returns to the start time with the start levels and no events`;
  - `a frame hands over each event once`;
  - `a forecast job does not move the live run` (frame before and after `run()` equal);
  - `readings carry the problems` (an unconnected consumer's problem is in the frame).

- [ ] **Step 2: Run** `--tests '*ElectricitySimulationSessionTest'`. Expected: FAIL.

- [ ] **Step 3: Implement** on `Simulation`. Game seconds per real second: 1, 10, 60, or
  `clock.gameSecondsPerHourAt(now)` for `HOUR_PER_SECOND`. `day` is
  `floor((startHour + clock.elapsedHours(gameSeconds)) / 24) + 1`; `night` is
  `clock.isNight`. `restart` makes a new `Simulation` from the same inputs.

- [ ] **Step 4: Run** the test. Expected: PASS.

- [ ] **Step 5: Commit** `Feat: electricity simulation session with speeds`.

---

### Task 5: Verdict, chart, event and clock text, forecast schedule

**Files:**
- Create: `.../presentation/features/electricity/editor/simulation/ForecastVerdict.kt`,
  `SimulationChart.kt`, `SimulationText.kt`, `ForecastSchedule.kt`
- Modify: the eight `strings.xml` (event text)
- Test: matching `*Test.kt` files under `.../commonTest/.../presentation/features/electricity/editor/simulation/`

**Interfaces:**
- Consumes: `ForecastResult`, `LevelSample`, `SimulationEvent`, `SimulationClock`, the
  engine's `GameClock` (for game seconds ↔ hours).
- Produces:

```kotlin
enum class StoreKind { BATTERY, WATER }
sealed interface ForecastVerdict {
    data class RunsOut(val elementId: String, val kind: StoreKind, val atSeconds: Double) : ForecastVerdict
    data class Lasts(val elementId: String, val kind: StoreKind, val minPercent: Int,
                     val atSeconds: Double) : ForecastVerdict
}
fun forecastVerdict(forecast: ForecastResult, kinds: Map<String, StoreKind>): ForecastVerdict?
fun storeKinds(plan: ElectricityPlan, catalog: Map<String, ElectricityComponent>): Map<String, StoreKind>

data class ChartPoint(val hoursFromNow: Float, val percent: Int)
data class ChartLine(val past: List<ChartPoint>, val forecast: List<ChartPoint>)
data class SimulationChart(val battery: ChartLine?, val water: ChartLine?)
fun simulationChart(past: List<LevelSample>, forecast: List<LevelSample>, nowSeconds: Double,
                    clock: GameClock): SimulationChart?          // null without either line

fun eventText(event: SimulationEvent): StringResource            // one string per type
fun gameTime(hourOfDay: Double): String                          // "06:00", 24-hour
class ForecastSchedule(debounceMs: Long = 300) {
    fun due(lastFromSeconds: Double?, nowSeconds: Double, dirtySinceMs: Long?, nowMs: Long,
            clock: GameClock): Boolean
}
```

- [ ] **Step 1: Write the failing tests**
  - Verdict: `the first store to run out is the verdict`; `without an empty store the
    lowest minimum is the verdict, earliest on a tie`; `no store gives no verdict`;
    `a container with fluid ports is water, anything else with a level a battery`.
  - Chart: `a sample one day hour back sits at minus one` (225 game seconds before now by
    day); `a night hour is 75 game seconds`; `past keeps the last 12 hours, forecast the
    next 12`; `the forecast line starts where the past ends`; `no battery and no water gives
    no chart`; `a plan with water only has a water line only`.
  - Text: `every event type has text` (all ten `SimulationEventType`s map to distinct
    strings); `game time pads hours and minutes` (6.0 → "06:00", 23.99 → "23:59").
  - Schedule: `a start is due`; `an action is due after the debounce, not before`;
    `twelve game hours past the last forecast is due`; `eleven is not`.

- [ ] **Step 2: Run** `--tests '*simulation*'`. Expected: FAIL.

- [ ] **Step 3: Implement.** The verdict uses `StorageForecast`'s `emptyAtSeconds`,
  `minPercent` and `minAtSeconds`. The chart maps game seconds to hours with `GameClock`
  (`elapsedHours` difference from now). Strings (base / pl):
  - `electricity_event_power_lost` "lost power" / "stracił zasilanie";
    `_power_restored` "has power again" / "znów ma zasilanie"; `_empty` "is empty" /
    "jest pusty"; `_full` "is full" / "jest pełny"; `_triggered` "triggered" /
    "wykrył gracza"; `_released` "released" / "zwolniony"; `_switched_on` "switched on" /
    "włączony"; `_switched_off` "switched off" / "wyłączony"; `_rain_started` "Rain
    started" / "Zaczęło padać"; `_rain_stopped` "Rain stopped" / "Przestało padać".

- [ ] **Step 4: Run** the tests. Expected: PASS.

- [ ] **Step 5: Commit** `Feat: electricity simulation verdict, chart and schedule`.

---

### Task 6: Editor ViewModel simulation mode

**Files:**
- Modify: `ElectricityEditorViewModel.kt`, `ElectricityEditorState.kt`,
  `ElectricityEditorAction.kt`, `.../domain/model/analytics/AnalyticsEvent.kt`, the Koin
  bindings for the ViewModel on both platforms (new constructor argument)
- Test: `shared/src/androidHostTest/.../presentation/features/electricity/editor/ElectricityEditorSimulationTest.kt`

**Interfaces:**
- Consumes: Tasks 4 and 5.
- Produces:

```kotlin
data class SimulationUiState(
    val speed: SimulationSpeed = SimulationSpeed.X10,
    val paused: Boolean = false,
    val raining: Boolean = false,
    val clock: SimulationClock,
    val panelExpanded: Boolean = true,
    val actionKinds: Map<String, PlayerActionKind>,
    val chart: SimulationChart? = null,
    val verdict: ForecastVerdict? = null,
    val forecasting: Boolean = false,
    val log: List<SimulationEvent> = emptyList(),      // newest first, at most 200
)
// ElectricityEditorState gains: simulation: SimulationUiState? = null, engaged: Boolean = false
// ElectricityEditorAction gains: StartSimulation, EndSimulation, SimulationTick(realSeconds),
//   SetSpeed(speed), TogglePause, StepSimulation, RestartSimulation, SetRain(raining),
//   PlayerTap(elementId), ToggleSimulationPanel
// AnalyticsEvent gains: ElectricitySimulationStarted(speed: String, elementCount: Int),
//   name "electricity_simulation_started", params "speed", "element_count"
```

- [ ] **Step 1: Write the failing tests** (Robolectric, `Dispatchers.setMain`, the real
  session and engine with `CatalogFixtures`)
  - `starting shows the clock at the start time, playing at 10x, and logs the event`;
  - `a tick advances the clock by the speed`;
  - `a tick of a minute advances at most half a second of real time` (Review Focus 1);
  - `ticks during a slow tick merge into the next` (Review Focus 3: a session whose
    `advance` blocks on a latch; three ticks of 0.1 s run as one of 0.2 s after the first);
  - `pause stops ticks; step advances one game second only while paused`;
  - `a tap on a switch toggles it and the readings follow; a tap on a lamp does nothing`;
  - `rain is logged and shown`;
  - `restart returns the clock to the start and empties the log`;
  - `a forecast fills the verdict and the chart for a battery plan`;
  - `a plan with no store has no chart, no verdict and is not forecasting` (Review Focus 2);
  - `adding, deleting, wiring, settings, undo and redo do nothing while simulating`;
  - `a move while simulating keeps the run and saves the move` (Review Focus 5: clock and
    readings unchanged by the move; the autosaver gets the moved plan);
  - `ending returns to edit readings`;
  - `the first edit or simulation start sets engaged`.

- [ ] **Step 2: Run** `--tests '*ElectricityEditorSimulationTest'`. Expected: FAIL.

- [ ] **Step 3: Implement.** The session lives on `computeDispatcher.limitedParallelism(1)`.
  A tick adds its real seconds to a pending total (capped at 0.5 s); if no tick job runs,
  one starts, drains the total, advances, takes a frame, and updates the state (readings,
  clock, log, past samples kept for 12 game hours). After each frame `ForecastSchedule`
  decides; a due forecast takes a `forecastJob()` on the session's dispatcher and runs it
  on `computeDispatcher`, newest wins. Blocked edit actions return before `edit()`.
  `MoveElement` while simulating saves the plan without refreshing readings. Start logs
  `ElectricitySimulationStarted(speed.analyticsName, plan.elements.size)`.

- [ ] **Step 4: Run** the test, then `--tests '*ElectricityEditor*'`. Expected: PASS.

- [ ] **Step 5: Commit** `Feat: electricity editor simulation mode`.

---

### Task 7: Board in simulation mode

**Files:**
- Modify: `.../ui/feature/electricity/editor/BoardInteraction.kt`, `BoardGestures.kt`,
  `BoardSemantics.kt`, `ElectricityEditorScreen.kt`, the eight `strings.xml`
- Test: `BoardInteractionTest.kt`, `BoardSemanticsTest.kt`

**Interfaces:**
- Consumes: `SimulationUiState.actionKinds`, `ElectricityEditorAction.PlayerTap`.
- Produces: `BoardInteraction` takes `connectable: Boolean` (false while simulating): ports
  then neither start a wire on a press nor take a tap, and a press on a port pans or moves
  as the body under it would. `hold` still names ports. `BoardSemantics` gives an element
  with an action kind a custom action labelled "Toggle" / "Przełącz" or "Press" /
  "Naciśnij" that sends `PlayerTap`.

- [ ] **Step 1: Write the failing tests**
  - `a press on a port does not connect when the board is not connectable`;
  - `a tap on a port selects nothing when not connectable`;
  - `a hold on a port still names it when not connectable`;
  - `a tappable part offers its action to screen readers while simulating`;
  - `no part offers an action in edit mode`.

- [ ] **Step 2: Run** `--tests '*BoardInteractionTest' --tests '*BoardSemanticsTest'`.
  Expected: FAIL.

- [ ] **Step 3: Implement**, then wire the screen: while `state.simulation != null`, an
  element tap sends `PlayerTap` when it has an action kind and nothing otherwise; the hold
  menu, sheets, palette, wire mode and FABs are off; Back ends the simulation.

- [ ] **Step 4: Run** the tests. Expected: PASS.

- [ ] **Step 5: Commit** `Feat: electricity board acts on taps while simulating`.

---

### Task 8: Simulation panel, capsule, chart, log and the ▶ entry

**Files:**
- Create: `.../ui/feature/electricity/editor/simulation/SimulationPanel.kt`,
  `SimulationCapsule.kt`, `SimulationChartCanvas.kt`, `SimulationLogSheet.kt`
- Modify: `EditorBars.kt` (▶ action; simulation title and ✕), `EditorSidePanel.kt`,
  `ElectricityEditorScreen.kt`, the eight `strings.xml`
- Test: `SimulationPanelTextTest.kt` (pure helpers only)

**Interfaces:**
- Consumes: Task 6's state and actions, Task 5's text helpers.
- Produces: the composables, and a pure `fun capsuleSummary(totals: PlanTotals,
  verdict: ForecastVerdict?, clock: GameClock): CapsuleSummary` (balance, battery percent
  and trend, short verdict) tested in commonTest.

Layout (follow `sim-mode.html` variant 1, collapsing to variant 2's capsule):
- **Top bar in simulation:** the plan name, the subtitle "Simulation · running" /
  "Symulacja · trwa" (or "paused" / "pauza"), and ✕ "End" / "Zakończ". No undo, redo or menu.
- **Panel (phone, expanded):** the clock large ("22:15", sun or moon icon, "day 2" /
  "dzień 2"); ↺, play/pause and step (step enabled only while paused); a connected button
  group 1× / 10× / 60× / 1 h/s; the rain switch "Rain" / "Deszcz"; the chart; the verdict;
  the last event with "Log ›" / "Dziennik ›"; a chevron that collapses.
- **Capsule (collapsed):** clock, play/pause, speed, "−13 rW", "▼ 64%", the short verdict
  ("runs out 03:10" / "pusto o 03:10", "lasts the day" / "starczy na dobę"), and a chevron.
- **Wide screens:** the expanded panel sits in the side panel and does not collapse.
- **Chart canvas:** −12 h to +12 h around a "now" line, 0–100 %; battery in the board's
  power yellow, water in its water blue; past solid, forecast dashed; while
  `forecasting`, the forecast half shows "Working out the forecast…" /
  "Liczę prognozę…". Paths are cached per chart; nothing allocates per frame.
- **Log sheet:** the newest 200 events, "06:10 · Large Battery · is empty", with the label
  or catalog name; empty state "Nothing has happened yet." / "Nic się jeszcze nie
  wydarzyło.".
- **Clock driver:** while simulating and not paused, a `LaunchedEffect` loop of
  `withFrameNanos` sends `SimulationTick` with the real seconds since the last tick, about
  every 100 ms.
- **Accessibility:** every control has a label; the speed group reads as a selection; the
  verdict is a polite live region; the clock is not announced each tick.
- **Verdict copy** (`%1$s` the store's label or name, `%2$s` a game time, `%3$d` a percent):
  "%1$s runs flat at %2$s" / "%1$s rozładuje się o %2$s"; "%1$s runs dry at %2$s" /
  "%1$s opróżni się o %2$s"; "%1$s lasts the day, lowest %3$d%% at %2$s" /
  "%1$s wytrzyma dobę, najmniej %3$d%% o %2$s".

- [ ] **Step 1: Write the failing test** `SimulationPanelTextTest`: `the capsule shows the
  balance, battery and short verdict`; `without a verdict the capsule shows no verdict`.
- [ ] **Step 2: Run** `--tests '*SimulationPanelTextTest'`. Expected: FAIL.
- [ ] **Step 3: Implement** the helper and the composables; add the strings in all locales.
- [ ] **Step 4: Run** the test and the iOS compile. Expected: PASS, exit 0.
- [ ] **Step 5: Commit** `Feat: electricity simulation panel, chart and log`.

---

### Task 9: Shared pacing policy and the planner's interstitial controller

**Files:**
- Rename: `.../util/FarmingInterstitialPolicy.kt` → `InterstitialPacingPolicy.kt` and its
  test → `InterstitialPacingPolicyTest.kt`
- Modify: `FarmingInterstitialController.kt`, `RemoteConfig.kt`, `RemoteConfig.android.kt`,
  `RemoteConfig.ios.kt`, `.../domain/model/ads/AdPlacement.kt`, `AdPlacementViewModel.kt`,
  `androidMain/.../ads/AdBannerUnitIds.kt`, `AnalyticsEvent.kt`
- Create: `ElectricityInterstitialController.kt`, `ElectricityInterstitialPacingStorage.kt`
  (`expect`) with Android and iOS actuals
- Test: `InterstitialPacingPolicyTest.kt`; androidHostTest
  `ElectricityInterstitialControllerTest.kt` (mockk for the ad manager, storage, Remote
  Config and analytics)

**Interfaces:**
- Produces:
  - `InterstitialPacingPolicy.decide(nowMs, completedSessions, recentShowsMs, otherShowsMs:
    List<Long> = emptyList(), pacing, adReady): Outcome` — `otherShowsMs` counts toward the
    cooldown only. Outcome analytics names stay `shown`, `first_plans`, `cooldown`,
    `daily_cap`, `not_ready`.
  - Remote Config keys `ADS_ELECTRICITY_ENABLED`, `ADS_ELECTRICITY_MIN_INTERVAL_MINUTES`,
    `ADS_ELECTRICITY_MAX_PER_DAY`, `ADS_ELECTRICITY_FREE_SESSIONS`; defaults true on both
    platforms, 10, 3, 0, in both default maps.
  - `AdPlacement.ELECTRICITY_PLAN("electricity_plan")`, reading `ADS_ELECTRICITY_ENABLED`.
  - Storage: Android DataStore Preferences file `electricity_interstitial_pacing`, keys
    `completed_sessions` and `recent_shows` (CSV of epoch ms); iOS NSUserDefaults
    `electricity_interstitial_completed_sessions` and
    `electricity_interstitial_recent_shows`.
  - `class ElectricityInterstitialController(adManager, storage, farmingStorage,
    remoteConfig, analytics)`: `updateEligibility(canShowAds: Boolean)`,
    `onSessionEngaged()` (arms, counts a session, preloads when a show would be allowed),
    `suspend fun onLeftEditor(activity: Any)` (consumes the arm, logs, shows),
    `onExternalNavigation()` (consumes the arm without showing).
  - Farming's controller passes the planner's recent shows as `otherShowsMs`.
  - `AnalyticsEvent.ElectricityInterstitialOpportunity(outcome)`, name
    `electricity_interstitial_opportunity`, param `outcome`.

- [ ] **Step 1: Write the failing tests**
  - Policy: the 13 existing tests renamed and unchanged, plus `another feature's show inside
    the interval is a cooldown` and `another feature's shows never count toward the daily
    cap`.
  - Controller: `a leave after an engaged session logs the opportunity and shows`;
    `a leave without engagement does nothing`; `one engagement covers one leave`;
    `external navigation consumes the arm without showing`; `no ads eligibility logs
    nothing and shows nothing`; `a Farming show inside the interval is a cooldown`;
    `zero free sessions can show on the first leave`.
- [ ] **Step 2: Run** `--tests '*InterstitialPacingPolicyTest'
  --tests '*ElectricityInterstitialControllerTest'`. Expected: FAIL.
- [ ] **Step 3: Implement**, mirroring `FarmingInterstitialController` line for line
  (write the shows list before showing, restore it on failure). Farming's stored keys and
  Remote Config names stay byte-identical.
- [ ] **Step 4: Run** the tests, `--tests '*Farming*'` and the iOS compile. Expected: PASS.
- [ ] **Step 5: Commit** `Feat: electricity planner interstitial pacing`.

---

### Task 10: Wiring the interstitial

**Files:**
- Modify: `.../ui/navigation/NavigationRoot.kt`, `NavigationEntries.kt`, `KoinInitializer.android.kt`, `KoinInitializer.ios.kt`
- Create: `.../ui/navigation/EditorLeave.kt` (pure)
- Test: `.../commonTest/.../ui/navigation/EditorLeaveTest.kt`, `ElectricityDependencyGraphTest.kt`

**Interfaces:**
- Consumes: Task 9's controller, Task 6's `engaged`.
- Produces: `fun leftElectricityEditor(previous: NavKey?, current: NavKey?): Boolean`.

- [ ] **Step 1: Write the failing tests**
  - `editor to the plans list is leaving`; `editor to another tab's key is leaving`;
    `editor to editor (a duplicate) is not leaving` (Review Focus 4); `list to editor is not
    leaving`; `farming to farming is not leaving`;
  - `ElectricityDependencyGraphTest`: the controller and its storage resolve on Android.
- [ ] **Step 2: Run** `--tests '*EditorLeaveTest' --tests '*ElectricityDependencyGraphTest'`.
  Expected: FAIL.
- [ ] **Step 3: Implement.**
  - `NavigationRoot`: an `AdPlacementViewModel(ELECTRICITY_PLAN)` feeds
    `updateEligibility`; a watcher on `navigationState.currentKey` calls
    `onExternalNavigation()` when the app is not resumed, else waits a frame and calls
    `onLeftEditor(activity)`, whenever `leftElectricityEditor(previous, current)`.
    The deep-link path keeps disarming Farming only.
  - `NavigationEntries`: the editor entry arms the controller once when `state.engaged`
    turns true, guarded by `rememberSaveable` per entry.
  - Koin on both platforms: storage and controller as singletons; Farming's controller
    gets the planner's storage.
- [ ] **Step 4: Run** the tests, `--tests '*Navigation*'` and the iOS compile.
  Expected: PASS, exit 0.
- [ ] **Step 5: Commit** `Feat: electricity planner interstitial on leaving the editor`.

---

### Task 11: Docs, full checks and the device pass

**Files:**
- Modify: `docs/electricity-planner.md` (§4.4 forecast from a copy; §8.11 with the copy's
  timing and the phone's; new §10.9 Simulation mode and §10.10 Interstitial), the handoff
  note (3b done, what is left for Plan 4)

- [ ] **Step 1:** Run the full suite `./gradlew :shared:testAndroidHostTest` and the iOS
  compile. Expected: exit 0, no failures.
- [ ] **Step 2:** Install on the Samsung and check, undoing every test edit:
  1. ▶ on a battery plan: the clock runs at 10×, the chart and verdict appear.
  2. 1 h/s through a night: the battery falls, the verdict holds, events log.
  3. Tap a switch and a sensor: the board and log follow; a lamp tap does nothing.
  4. Rain on and off on a plan with a catcher.
  5. Pause, step, restart; collapse and expand the panel; rotate.
  6. Background the app for a minute mid-run: it resumes where it was.
  7. Move an element mid-run: the run goes on; after ✕ the move is still there.
  8. A plan with no stores: no chart, no verdict.
  9. Leave the editor after a change: the opportunity logs, and the ad shows when pacing
     allows.
  10. Time the forecast for the 100-element debug plan (debug log of its duration).
      Expected: well under a second (spec budget).
- [ ] **Step 3:** Update the docs with what the device pass measured.
- [ ] **Step 4: Commit** `Docs: electricity simulation mode and interstitial`.
