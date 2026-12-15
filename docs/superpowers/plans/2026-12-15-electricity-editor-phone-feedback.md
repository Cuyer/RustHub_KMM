# Electricity editor phone feedback Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`)
> syntax for tracking.

**Goal:** Carry out the seven phone changes the owner asked for after the first device pass.

**Architecture:** All changes are in the shared Compose editor
(`shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/`) plus one
use case. Pure decisions (run length, which port a hold or hover names, FAB lift, label
visibility) live in plain functions with commonTest tests; composables only wire them.

**Tech Stack:** Kotlin 2.4, Compose Multiplatform 1.13 with Material 3 Expressive
(`ToggleFloatingActionButton`, `ButtonGroupDefaults`), moko-resources, kotlin.test on the
Android host (`./gradlew :shared:testAndroidHostTest`).

**Spec:** `docs/superpowers/specs/2026-12-15-electricity-editor-phone-feedback-design.md`

## Global Constraints

- Lines ≤ 100 characters, 4-space indent; commits start with `Fix:`, `Feat:` or `Docs:`.
- Every new string key goes in all eight locales (`base, de, es, fr, pl, pt, ru, uk`) as
  literal UTF-8.
- Socket names are shown as the catalog has them, untranslated.
- Stage files by explicit path; commits go on `main`; no push.
- Keep the existing test tags (`ELECTRICITY_ADD_ELEMENT`, `ELECTRICITY_WIRE_MODE`) on the
  controls that replace those buttons.

## Review Focus

1. A long press on a port in Wire mode: shows the name and doesn't tap the port. Pinned in
   Task 2 (`a hold in wire mode names the port and releases to nothing`).
2. A long press on a node's body, away from its ports: no bubble, and release still selects
   the part as a tap does. Pinned in Task 2 (`a hold on a node's body names nothing`).
3. A second finger after a hold: the pinch wins and the bubble goes. Checked on the device
   (Task 5), as gesture code has no host test.
4. A label of spaces only: saved as no label, and "+ Label" comes back. Pinned in Task 4
   (`a blank label shows the add button`).
5. A plan whose solar panel sits at night: still reads 0 after the longer run. Pinned in
   Task 1 (the existing midnight test keeps its UNDERPOWERED problem).

---

### Task 1: Solar panels read in edit mode

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/usecase/electricity/ReadElectricityPlanUseCase.kt`
- Modify: `docs/electricity-planner.md` §10.1 ("What runs")
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/domain/usecase/electricity/ReadElectricityPlanUseCaseTest.kt`

**Interfaces:**
- Produces: `ReadElectricityPlanUseCase.runSeconds(plan, simulation, rules): Double`
  (internal, companion or top-level), used only by `invoke`.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test
fun `a solar panel reads its output at noon`() {
    val plan = sourceToConsumer(CatalogFixtures.electricSolarpanelLarge, startHour = 12.0)

    val readings = read(plan, CatalogFixtures.all, rules)

    assertEquals(20, readings.snapshot.elements.getValue("s").output)
    assertTrue(readings.snapshot.elements.getValue("c").powered)
}
```

In `the plan is read at its start time`, change the bound to `< 0.2` with the comment
"10 game-seconds (a solar panel's first sun reading) is 8 game-minutes: midnight, not noon."

- [ ] **Step 2: Run it and watch it fail**

Run: `./gradlew :shared:testAndroidHostTest --tests '*ReadElectricityPlanUseCaseTest'`
Expected: the new test fails, expected 20 but was 0.

- [ ] **Step 3: Implement**

Run for `max(ROOT_START_DELAY_SECONDS + 1, SOLAR_FIRST_SUN_UPDATE_SECONDS + 1)` when any
element's entity (`simulation.entity(id)`) is a `SolarPanel`, else
`ROOT_START_DELAY_SECONDS + 1`. Update the KDoc and doc §10.1 to say so.

- [ ] **Step 4: Run the class's tests: all pass.**

- [ ] **Step 5: Commit** `Fix: solar panels read their output in the electricity editor`

### Task 2: Port names on hold and while wiring

**Files:**
- Modify: `.../editor/BoardInteraction.kt`, `.../editor/BoardCanvas.kt` (`BoardOverlay`),
  `.../editor/BoardGestures.kt`, `.../editor/ElectricityEditorScreen.kt` (`EditorBoard`)
- Create: `.../editor/PortBubble.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/BoardInteractionTest.kt`

**Interfaces:**
- Produces:
  - `BoardOverlay.named: PortRef? = null`: the port whose name the bubble shows.
  - `BoardInteraction.hold(at: Offset, scale: Float): PortRef?`: the port a long press
    names, by `press`'s rule (a port wins only when nearer than the node's centre); null on
    a body or empty board.
  - `BoardInteraction.position(ref: PortRef): Offset?` made public (board units).
  - `BoardInteraction.overlay(Connecting)` sets `named = hover`.
  - `@Composable internal fun PortBubble(name: String, anchor: Offset, modifier: Modifier)`:
    `anchor` is the port's screen position in dp; the bubble sits above it.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test
fun `a hold on a port names it`() {
    assertEquals(outA, interaction.hold(at(outA), scale = 1f))
}

@Test
fun `a hold on a node's body names nothing`() {
    assertNull(interaction.hold(Offset(source.x, source.y), scale = 1f))
}

@Test
fun `a hold on empty board names nothing`() {
    assertNull(interaction.hold(Offset(-500f, -500f), scale = 1f))
}

@Test
fun `while wiring, the lit port under the finger is named`() {
    val dragged = interaction.drag(interaction.press(at(outA), 1f), at(consumerIn), 1f)
    assertEquals(consumerIn, interaction.overlay(dragged).named)
}

@Test
fun `a hold in wire mode names the port and releases to nothing`() {
    assertEquals(outA, interaction.hold(at(outA), scale = 1f))
    assertEquals(BoardOutcome.None, interaction.release(BoardGesture.Idle, at(outA), 1f))
}
```

- [ ] **Step 2: Run `--tests '*BoardInteractionTest'`: the new tests fail to compile or fail.**

- [ ] **Step 3: Implement**
  - `boardGestures`: while still under the slop, wait for the next event with
    `withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis)`. On timeout, if
    `hold(...)` names a port: set `overlay = BoardOverlay(named = port)`, call a new
    `onHold()` parameter (the screen plays `HapticFeedbackType.LongPress`) and remember it.
    A release after a hold ends with `BoardOutcome.None` and clears the overlay; a move
    past the slop carries on through `press` as today; a second finger clears it.
  - `EditorBoard`: draw `PortBubble` for `overlay.named ?: state.pendingPort`, at
    `transform.toScreen(position(ref))`, with `ref.port` as text. Colours: inverse surface
    and inverse on-surface, `labelLarge`, 4 dp corner, kept inside the board.

- [ ] **Step 4: Run the class's tests: all pass.**

- [ ] **Step 5: Commit** `Feat: electricity ports show their names on hold and while wiring`

### Task 3: Floating buttons for the palette and Wire mode

**Files:**
- Create: `.../editor/EditorFabs.kt`
- Modify: `.../editor/EditorBars.kt` (`EditorBottomBar` loses its button row and the
  `wireMode`/`onAddElement`/`onAction` parameters it then no longer needs),
  `.../editor/ElectricityEditorScreen.kt` (`EditorReady`)
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/EditorFabsTest.kt`

**Interfaces:**
- Produces:
  - `internal fun fabLift(containerHeight: Float, sheetTop: Float?): Float`: how far the
    FAB column rises above the board's bottom: `containerHeight - sheetTop` clamped to
    `0..containerHeight`, 0 when `sheetTop` is null (hidden sheet or side panel).
  - `@Composable internal fun EditorFabs(paletteOpen: Boolean, wireMode: Boolean,
    onPalette: () -> Unit, onWire: () -> Unit, modifier: Modifier)`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `a hidden sheet lifts nothing`() = assertEquals(0f, fabLift(600f, null))
@Test fun `an open sheet lifts the buttons to its top`() =
    assertEquals(250f, fabLift(600f, 350f))
@Test fun `a sheet past the board's bottom lifts nothing`() = assertEquals(0f, fabLift(600f, 700f))
```

- [ ] **Step 2: Run `--tests '*EditorFabsTest'`: fails to compile.**

- [ ] **Step 3: Implement**
  - `EditorFabs`: a `Column(horizontalAlignment = End)`. On top, a small toggle FAB with
    `Icons.Filled.Cable`, tagged `ELECTRICITY_WIRE_MODE`, primary container colours when
    on, described by `electricity_wire`, `selected` semantics. Below,
    `ToggleFloatingActionButton(checked = paletteOpen)` whose icon rotates "+" into "X"
    with `checkedProgress`, tagged `ELECTRICITY_ADD_ELEMENT`, described by
    `electricity_add_element`, or `dismiss` when open.
  - `EditorReady`: put `EditorFabs` in the board `Box`, aligned bottom end with
    `spacing.medium` padding, raised in the layout phase by
    `fabLift(boardHeight, sheetTop)` where `sheetTop` is `sheetState.requireOffset()` while
    the phone sheet is visible (in `runCatching`), else null. `paletteOpen` is
    `shown == EditorSheet.PALETTE`; `onPalette` is `openSheet(EditorSheet.PALETTE)`;
    `onWire` sends `ToggleWireMode`.

- [ ] **Step 4: Run the tests: pass. Build `:androidApp:installProductionDebug`; on the phone
  the buttons ride the sheet's edge and "+" turns into "X".**

- [ ] **Step 5: Commit** `Feat: electricity editor floating buttons`

### Task 4: Sheet controls: stepper, header icons, opt-in label, palette motion

**Files:**
- Modify: `.../editor/ElementSheet.kt`, `.../editor/WireSheet.kt`,
  `.../editor/PaletteSheet.kt`, `.../editor/ElectricityEditorScreen.kt` (sheet `Column`)
- Modify: `shared/src/commonMain/moko-resources/{base,de,es,fr,pl,pt,ru,uk}/strings.xml`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/LabelSettingTest.kt`

**Interfaces:**
- Produces: `internal fun showsLabelField(label: String?, editing: Boolean): Boolean`.
- Consumes: `stepNumber` (already in `ElementSheet.kt`).

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `a part without a label shows the add button`() =
    assertFalse(showsLabelField(label = null, editing = false))
@Test fun `a blank label shows the add button`() =
    assertFalse(showsLabelField(label = "  ", editing = false))
@Test fun `a labelled part shows the field`() =
    assertTrue(showsLabelField(label = "Kitchen", editing = false))
@Test fun `tapping add shows the field`() = assertTrue(showsLabelField(label = null, editing = true))
```

- [ ] **Step 2: Run `--tests '*LabelSettingTest'`: fails to compile.**

- [ ] **Step 3: Implement**
  - Label: `editing` in `rememberSaveable`; the button is a `TextButton` with
    `electricity_add_label`; a tap sets `editing` and focuses the field (`FocusRequester`).
    A commit clears `editing`. New key `electricity_add_label`: base "+ Label", pl
    "+ Etykieta", de "+ Beschriftung", fr "+ Étiquette", es "+ Etiqueta", pt "+ Rótulo",
    ru "+ Подпись", uk "+ Підпис".
  - Stepper: `NumberSetting` becomes Farming's `CountStepper` layout (`FilledTonalIconButton`
    with `ButtonGroupDefaults.connectedLeading/TrailingButtonShapes()`, a middle plate
    `Surface(secondaryContainer)` of `48.dp` height holding a `BasicTextField`), label text
    above. Typing, Done and focus loss behave as today.
  - Header: `ElementHeader` gains trailing `IconButton`s, `Icons.Filled.ContentCopy`
    (`electricity_duplicate`, only for a known part) and `Icons.Filled.Delete`
    (`electricity_delete`, error tint). `WireSheet`'s title row gains the bin. The bottom
    `AppOutlinedButton` rows go.
  - Motion: `Modifier.animateItem()` on each palette tile; `animateContentSize()` on the
    phone sheet's content `Column`.

- [ ] **Step 4: Run the tests: pass. Check each new key exists in all eight files.**

- [ ] **Step 5: Commit** `Feat: electricity sheets get compact controls and opt-in labels`

### Task 5: Verify and record

- [ ] **Step 1:** `./gradlew :shared:testAndroidHostTest` (expect 0 failures, 1 skipped) and
  `./gradlew :shared:compileKotlinIosSimulatorArm64`.
- [ ] **Step 2:** On the Samsung (`productionDebug`): hold a switch's ports (names show,
  release selects nothing, a second finger pans); drag a wire and read the target's name;
  solar panel reads 20 rW at 12:00; the FABs ride the sheet and morph; Wire FAB toggles;
  stepper types and steps; bin and copy work, undo restores; "+ Label" opens the field;
  palette search animates. Sideways: the FABs sit in the board's corner.
- [ ] **Step 3:** Update the handoff note's update section and doc §10 lines that name the
  "+ Element" and Wire buttons; commit `Docs: electricity editor phone feedback`.
