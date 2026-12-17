# Electricity Guided Tour Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Reveal tour of the editor on the first visit, a short one on the first simulation,
each once per install, replayable from the plan menu.

**Architecture:** Two "seen" booleans in the user preferences reach the editor view model
through two use cases. The view model puts the tour to run in `ElectricityEditorState.tour`,
marks it seen on `TourShown` and clears it on `TourFinished`. A UI host wraps the editor in Reveal's `Reveal`, hands its
`RevealState` down through a composition local, and walks the tour's steps; pure functions
pick the next step from the keys on screen.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform 1.13, Reveal 5.2.3
(`com.svenjacobs.reveal:reveal-core`), kotlinx.serialization protobuf DataStore, Koin,
kotlin.test, MockK.

**Spec:** `docs/superpowers/specs/2026-12-17-electricity-tour-design.md`

## Global Constraints

- Branch `feat/electricity-feedback` in `.worktrees/electricity-feedback`; stage by path;
  never push without the owner's OK.
- Lines ≤ 100 characters, 4-space indent; prefixes `Feat:` / `Fix:` / `Docs:` / `Chore:`.
- Strings in all eight locales as literal UTF-8. Words as the app already uses them:
  socket / gniazdo / Buchse / enchufe / prise / soquete / разъём / роз’єм; wire / kabel /
  Kabel / cable / câble / fio / провод / дріт; "plan" for the board.
- Proto numbers 18 and 19 for the two new preferences; never reuse 6 or 11.
- Tests: `./gradlew :shared:testAndroidHostTest`; iOS: `./gradlew :shared:compileKotlinIosSimulatorArm64`
  (run with `ANDROID_HOME=/Users/krystianchecinski/Library/Android/sdk`; the worktree has no
  `local.properties`).

## Review Focus

1. A tour requested while a sheet is open waits until the sheet closes. (device check)
2. Ending a simulation while its tour shows ends the tour too.
   Test: `ending the simulation ends its tour`.
3. Simulation tour on a wide screen: the panel has no chevron, so the tour has two steps and
   the second says "Done". Test: `the last available step is the last one on screen`.
4. A plan without batteries or water has no chart: the simulation tour skips it.
   Same test file: `a step whose control is not on screen is skipped`.
5. Automated runs (store screenshots) never show the overlay. (device check with
   `rusthub_skip_consent`)

---

### Task 1: Seen flags in preferences, and their use cases

**Files:**
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/electricity/ElectricityTour.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/usecase/electricity/ElectricityTourUseCases.kt`
- Modify: `shared/src/commonMain/proto/user_preferences.proto`,
  `shared/src/commonMain/kotlin/pl/cuyer/rusthub/UserPreferencesProto.kt`,
  `.../domain/model/UserPreferences.kt`, `.../domain/repository/user/UserPreferencesRepository.kt`,
  `.../data/local/user/RustHubPreferencesDataSource.kt`,
  `.../data/local/user/UserPreferencesRepositoryImpl.kt`,
  `.../presentation/di/KoinInitializer.kt` (next to `ObserveBaseSegmentUseCase`)
- Test: `shared/src/commonTest/.../data/local/user/RustHubPreferencesDataSourceTest.kt`,
  `shared/src/commonTest/.../domain/usecase/FakeUserPreferencesRepository.kt`,
  `shared/src/commonTest/.../domain/usecase/electricity/ElectricityTourUseCasesTest.kt`

**Interfaces:**
- Produces: `enum class ElectricityTour { EDITOR, SIMULATION }`;
  `UserPreferences.electricityToursSeen: Set<ElectricityTour>` (default empty);
  `UserPreferencesRepository.setElectricityTourSeen(tour: ElectricityTour)`;
  `class ObserveElectricityToursSeenUseCase(repo) { operator fun invoke(): Flow<Set<ElectricityTour>> }`
  (distinct); `class SetElectricityTourSeenUseCase(repo) { suspend operator fun invoke(tour) }`.

- [ ] **Step 1: Failing tests**
  - DataSource: `electricity tours are unseen until set, each on its own` — fresh source
    reads `emptySet()`; after `setElectricityTourSeen(EDITOR)` reads `setOf(EDITOR)`; after
    `SIMULATION` too, `setOf(EDITOR, SIMULATION)`.
  - Use cases: `observing tours seen reflects what was set` with
    `FakeUserPreferencesRepository`.
- [ ] **Step 2: Run, expect compile failure.**
- [ ] **Step 3: Implement.** Proto: `bool electricity_editor_tour_seen = 18;`,
  `bool electricity_simulation_tour_seen = 19;` and matching `@ProtoNumber` fields
  (`electricityEditorTourSeen`, `electricitySimulationTourSeen`, default false). The data
  source maps both into the set and sets one by tour. Koin: `factory` for both use cases.
- [ ] **Step 4: Run, expect PASS.**
- [ ] **Step 5: Commit** — `Feat: remember which electricity tours a player has seen`.

### Task 2: The editor view model requests and ends tours

**Files:**
- Modify: `.../presentation/features/electricity/editor/ElectricityEditorState.kt`
  (`val tour: ElectricityTour? = null`), `ElectricityEditorAction.kt`
  (`data object ShowTour`, `data object TourShown`,
  `data class TourFinished(val skipped: Boolean)`),
  `ElectricityEditorViewModel.kt`, `.../domain/model/analytics/AnalyticsEvent.kt`,
  `shared/src/{android,ios}Main/.../presentation/di/KoinInitializer.{android,ios}.kt`
- Test: `shared/src/androidHostTest/.../editor/ElectricityEditorViewModelTest.kt`
  (and the second constructor site in `ElectricityEditorSimulationTest.kt`)

**Interfaces:**
- Consumes: Task 1's use cases (constructor params `observeToursSeen`, `setTourSeen`, after
  `startSimulation`).
- Produces: `ElectricityEditorState.tour`; actions `ShowTour`, `TourShown`, `TourFinished(skipped)`;
  `AnalyticsEvent.ElectricityTourFinished(tour: String, skipped: Boolean)` named
  `electricity_tour_finished`, params `tour` (`editor` / `simulation`) and `skipped`.

- [ ] **Step 1: Failing tests** (the harness gets a `FakeUserPreferencesRepository`):
  - `the editor tour is requested on the first open and marked seen once shown` — after
    load, `state.tour == EDITOR` and the repo holds nothing; after `TourShown` it holds
    `EDITOR`.
  - `a seen editor tour is not requested again` — repo starts with `EDITOR`; `tour == null`.
  - `the editor tour waits for the catalog` — empty catalog: `null`; catalog arrives: `EDITOR`.
  - `the simulation tour is requested on the first simulation` — `StartSimulation` gives
    `SIMULATION`; after `TourShown`, `EndSimulation` and a second `StartSimulation`, `null`.
  - `ending the simulation ends its tour` — `EndSimulation` while `tour == SIMULATION` gives
    `null`, no analytics event, and an unshown tour stays unseen.
  - `starting a simulation drops an editor tour` — `tour == EDITOR`, `SIMULATION` seen:
    `StartSimulation` gives `null`.
  - `Show guide requests the editor tour even when seen` — repo has `EDITOR`; `ShowTour`
    gives `EDITOR`; ignored while simulating.
  - `finishing a tour clears it and logs whether it was skipped` — `TourFinished(true)` gives
    `null` and logs `ElectricityTourFinished("editor", true)`.
- [ ] **Step 2: Run, expect compile failure.**
- [ ] **Step 3: Implement.** On opening (status turns READY), launch: wait for
  `_state.first { it.catalog.isNotEmpty() }`, read `observeToursSeen().first()`, and if
  `EDITOR` is unseen, no tour is up and no simulation runs, set `tour = EDITOR`.
  `beginSimulation` sets `SIMULATION` when unseen, else `null` (an editor tour has nothing to
  point at in simulation mode). `EndSimulation` clears a `SIMULATION` tour. `TourShown` calls
  `setTourSeen(tour)`: a tour the player never saw comes back. No new action is an edit
  (`isEdit()` false). Register both use cases in both platform Koin modules.
- [ ] **Step 4: Run, expect PASS** (whole `ElectricityEditor*Test`).
- [ ] **Step 5: Commit** — `Feat: the editor asks for its tours once per install`.

### Task 3: Reveal host, step picking, targets, card, strings

**Files:**
- Modify: `gradle/libs.versions.toml` (`reveal = "5.2.3"`, `reveal-core` library),
  `shared/build.gradle.kts` (`commonMain` `implementation(libs.reveal.core)`)
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/tour/EditorTour.kt`
  (pure: `TourStep`, `ElectricityTour.steps`, `nextTourStep`, `isLastTourStep`,
  `LocalEditorTour`, `Modifier.tourTarget`)
- Create: `.../editor/tour/EditorTourHost.kt` (`EditorTourHost`, `TourCard`)
- Modify: `ElectricityEditorScreen.kt` (wrap in host; "enabled" = no sheet shown and not
  `isAutomatedRun()`), `EditorFabs.kt` (ADD, WIRE), `SummaryStrip.kt` (SUMMARY),
  `EditorBars.kt` (SIMULATE on ▶; menu item "Show guide" → `ShowTour`),
  `simulation/SimulationPanel.kt` (SPEED, CHART, COLLAPSE)
- Modify: `moko-resources/*/strings.xml`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/tour/EditorTourTest.kt`

**Interfaces:**
- `enum class TourStep { ADD, WIRE, SUMMARY, SIMULATE, SPEED, CHART, COLLAPSE }`
- `val ElectricityTour.steps: List<TourStep>`: EDITOR → ADD, WIRE, SUMMARY, SIMULATE;
  SIMULATION → SPEED, CHART, COLLAPSE.
- `fun nextTourStep(steps: List<TourStep>, current: TourStep?, onScreen: Set<Any>): TourStep?`
  — the first step after `current` (from the start when null) whose key is on screen.
- `fun isLastTourStep(steps, current: TourStep, onScreen: Set<Any>): Boolean`
  — `nextTourStep(steps, current, onScreen) == null`.
- `val LocalEditorTour = staticCompositionLocalOf<RevealState?> { null }`;
  `fun Modifier.tourTarget(state: RevealState?, step: TourStep): Modifier` (no-op on null).
- `@Composable fun EditorTourHost(tour: ElectricityTour?, enabled: Boolean, wide: Boolean,
  onShown: () -> Unit, onFinished: (skipped: Boolean) -> Unit, modifier,
  content: @Composable () -> Unit)`.

- [ ] **Step 1: Failing tests** in `EditorTourTest`:
  - `the editor tour walks add, wire, summary and simulate`
  - `a step whose control is not on screen is skipped` (SIMULATION without CHART: SPEED → COLLAPSE)
  - `the last available step is the last one on screen` (SIMULATION without COLLAPSE:
    `isLastTourStep(…, CHART, …)` true)
  - `no step on screen means no tour` (`nextTourStep(steps, null, emptySet()) == null`)
- [ ] **Step 2: Run, expect compile failure.**
- [ ] **Step 3: Implement.**
  - Host: `remember { RevealState() }` (not saveable: the view model keeps the tour, and a
    recreated screen starts it over); `CompositionLocalProvider(LocalEditorTour provides state)`;
    `Reveal(revealState, onRevealableClick = advance, onOverlayClick = advance,
    overlayContent = { key -> TourCard(...) })`. `LaunchedEffect(tour, enabled)`: when both,
    `delay(500)`, wait (snapshotFlow) for `nextTourStep(steps, null, state.revealableKeys)`,
    reveal it and call `onShown()`. Advance: next step or `state.hide()` + `onFinished(false)`;
    Skip and Back: `hide()` + `onFinished(true)`. A tour turning null hides the overlay.
  - Card: `Surface` (`surfaceContainerHigh`, `shapes.large`, 16 dp padding) with the step's
    text and a row: `TextButton` Skip, `Button` Next / Done. Placed with
    `Modifier.align(verticalArrangement = Bottom for SIMULATE else Top, confineWidth = false)`,
    or beside the side panel (`Start`) for simulation steps when `wide`; 16 dp padding.
  - Targets read `LocalEditorTour.current` in the composable that owns the control.
- [ ] **Step 4: Strings** (11 keys × 8 locales): `electricity_tour_add`, `_wire`, `_summary`,
  `_simulate`, `_speed`, `_chart`, `_collapse`, `electricity_tour_skip`, `_next`, `_done`,
  `electricity_show_tour`. English copy is the spec's; "board" reads "plan".
- [ ] **Step 5: Run tests and the iOS compile, expect PASS.**
- [ ] **Step 6: Commit** — `Feat: guided tour of the electricity editor with Reveal`.

### Task 4: Docs and verification

- [ ] **Step 1:** `docs/electricity-planner.md` gets §10.11 "Tour" (what, when, once per
  install, replay, automated runs, analytics).
- [ ] **Step 2:** Full `./gradlew :shared:testAndroidHostTest` and iOS compile pass.
- [ ] **Step 3: Commit** — `Docs: the electricity planner's guided tour`.
