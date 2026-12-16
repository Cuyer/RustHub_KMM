# Electricity planner, stage 3: handoff

2026-12-15. Stage 3 is the spec's Plan 3, the editor and Base tab. It is split in two: 3a is
built, 3b is not written. This note is for whoever picks stage 3 up next. It says what is done,
what is open and in what order, and lists every decision taken on the owner's behalf.

## Where it stands

- **3a is on main and pushed.** It is 13 commits after the plan's own commit `16ecca4c`,
  ending at `04fa241a`, from `2026-12-14-electricity-planner-3a-editor.md` in this folder.
  - It adds the Base tab, which holds Farming and Electricity as two segments, and the plans
    list.
  - It adds the board editor in edit mode:
    - live readings and problems;
    - autosave, undo and redo;
    - the palette and the sheets;
    - the tablet side panel and screen-reader support.
- **These checks passed on 2026-12-14:**
  - `./gradlew :shared:testAndroidHostTest`: 1054 tests, 0 failures, 1 skipped (the existing
    `RestoreCredentialsLocalE2ETest`);
  - `./gradlew :shared:compileKotlinIosSimulatorArm64`;
  - no added line is over 100 characters;
  - every new string key exists in all eight locales.
- **A fresh whole-branch review (Opus) found nothing critical.** Its findings that matter are
  not fixed yet: see section 1.
- **Nothing has run on a device:** see section 2.
- **3b is not written:** see section 3.
- **`ELECTRICITY_PLANNER_ENABLED` is on in debug builds and off in release.**
  - Keep it off in production Remote Config until sections 1 to 3 are done.
  - The reference circuits in `docs/electricity-planner.md` §8–§8.10 must also be checked in
    game first.

## Update, 2026-12-15 (second session)

- **All five findings in section 1 are fixed** in `2c61124b`, `42e2e5ef` and `57cc1031`.
  - Findings 4 and 5 have tests that failed first: `NumberStepTest` and `BoardPaletteTest`.
  - Findings 1 to 3 have no Compose UI tests; they were checked on a phone instead.
  - Finding 5's look still needs the owner's yes: a wire carrying nothing is dashed in its own
    colour pulled 45 % towards `#958A75`; the default colour keeps `#958A75`.
- **A sixth bug was found on the phone and fixed** in `57cc1031`. The hidden phone sheet waits
  just below the board, and the bottom bar has no background, so the sheet showed through it:
  its drag handle next to the strip, then the palette's search field after a palette drag.
  The sheet area is now clipped.
- **Checks:** `./gradlew :shared:testAndroidHostTest` gave 1061 tests, 0 failures, 1 skipped;
  `./gradlew :shared:compileKotlinIosSimulatorArm64` passed.
- **The Android part of the device pass ran** on the owner's Samsung S942B: `productionDebug`,
  384 × 832 dp, 120 Hz. The results are in section 2a.
  - Its App Check debug token is registered as "Samsung S942B debug". `firebase-tools`
    15.18.0 has no `appcheck` commands, so it was added through the App Check REST API with
    the owner's `gcloud` login.
- **Still open:** the iOS pass, TalkBack, the items marked "not checked" in section 2a, the
  owner's decisions listed there, and Plan 3b.

## Update, 2026-12-15 (third session): phone feedback

The owner used the editor on the Samsung and asked for seven changes. Design:
`docs/superpowers/specs/2026-12-15-electricity-editor-phone-feedback-design.md`; plan:
`docs/superpowers/plans/2026-12-15-electricity-editor-phone-feedback.md`. The owner picked the
floating-button layout (approach A). All seven are on `main`, not pushed:

- **Solar panels read in edit mode** (`ec8bfbb1`). A bug: a solar panel first reads the sun at
  9 game-seconds, and readings stopped at 2, so it always showed 0 rW. A plan with a solar
  panel now runs 10 s. Test first: `a solar panel reads its output at noon`.
- **Port names** (`d7e0d366`). Holding a port shows its name; while a wire is dragged the
  bubble names the lit port under the finger.
- **Floating buttons** (`9e096e76`). A small Wire toggle above a "+" that turns into "X"; on a
  phone they ride on the sheet. The "+ Element" and "Wire" buttons under the board are gone.
- **Sheets** (`2332d677`). Farming's connected stepper; Duplicate and Delete as header icons;
  "+ Label" before a label field; palette tiles and the sheet height animate.
- **Checks:** `./gradlew :shared:testAndroidHostTest` gave 1076 tests, 0 failures, 1 skipped;
  `./gradlew :shared:compileKotlinIosSimulatorArm64` passed.
- **On the phone:** every change above was seen working, upright and sideways.
- **A fresh review (Opus) found nothing critical.** Its fixes are in the follow-up commit:
  - the Wire-mode bubble no longer swallows taps (it is not a `Surface` any more);
  - in Wire mode a hold names the port a tap there would tap (test first);
  - the empty-board hint names the "+" button in all eight locales (Appendix A's Task 11
    note about `electricity_board_empty` no longer holds);
  - the floating buttons follow the sheet the whole way, and the whole stepper plate types.
  - Left for later: the X morph recomposes for its 300 ms; the buttons are not mirrored for
    right-to-left; the hold-then-release rule lives in gesture code with no host test; a
    sheet taller than the board would hide the X (Back still closes it).
- **The 10 s run for solar plans reads the whole plan at 10 s,** so a timer of 8 s or less
  has run out and a container's first push may show. The spec asked for this run length;
  the owner may want to confirm it.
- **Not checked:** TalkBack on the new controls, and iOS.

### Second round on the phone

The owner tried the new build and reported five more things. Four are fixed in one commit;
the fifth is a design question still open.

- **Holding a port showed nothing.** A finger always sends small moves, and the hold waited
  for the moves to stop. `BoardPress` now judges the hold by the time on each move (test
  first, `BoardPressTest`).
- **A sheet went blank before it closed after a delete.** It looked its element up in the
  plan, which no longer had it. It keeps the last one now (test first, `SheetSubjectTest`).
- **A part dragged off the palette brought the palette back, and no tap could close it.**
  Debug logs on the phone showed the palette grid sending the sheet a scroll and a fling of
  nothing, which Material 3 settles as a swipe up. The sheet takes no swipes while a part
  is lifted. No host test (no Compose UI tests); the owner checked it on the phone.
- **A tapped element could end up under its sheet.** It now moves up just above the sheet
  (test first, `revealTransform` in `BoardGeometryTest`).
- **A menu on a long press** (`4fe11016`, design
  `docs/superpowers/specs/2026-12-15-electricity-hold-menu-design.md`): a part offers
  Duplicate, Label or Edit label, and Delete; a wire Delete. Letting go keeps it open; moving
  on closes it and drags. A fresh review (Opus) found one Important issue, the menu reading
  the catalog the gestures started with, and six minor ones; all are fixed in the follow-up
  commit, the anchor change test first (`menuAnchor`).
- **Board marks** (`8e776033`, design
  `docs/superpowers/specs/2026-12-15-electricity-board-marks-design.md`): trigger and status
  sockets are violet diamonds with a role line in the bubble; a part with its own switch has
  a green or grey light; a lamp with power glows, warning lamps blink.
- **Checked on the Samsung:** the menu for a part (during and after the hold) and for a wire;
  a tap outside; Label opens the field with the keyboard up; hold then move drags the part;
  the diamonds, the "Status signal" bubble on Fully Charged, the switch light going grey and
  the lamp losing its glow when the switch is turned off. All test edits were undone.
- **Not checked:** TalkBack does not announce a socket's role; the menu on iOS, where a popup
  appears mid-touch; the keyboard after a label pick on Android 8–10.

## Update, 2026-12-16: Plan 3b done

Plan 3b, `2026-12-15-electricity-planner-3b-simulation.md` in this folder, is on `main`, not
pushed. `docs/electricity-planner.md` §4.4, §8.11, §10.9 and §10.10 describe what it built.

- **What it adds:**
  - simulation mode: ▶ in the top bar, the clock with speeds, pause, step and restart, taps
    that toggle or press parts, the rain switch, the chart, the verdict and the event log;
  - a forecast that runs an exact copy of the live run, so its cost no longer grows with the
    run;
  - the planner's interstitial on leaving the editor, paced like Farming's, with a cooldown
    shared between the two features.
- **Owner decisions (2026-12-15 and 2026-12-16):**
  - `ADS_ELECTRICITY_FREE_SESSIONS` defaults to 0;
  - interstitials default to on on both platforms for both features; Farming's Android
    default changed in `260019e5`;
  - "Forecasting" must never flash, and a restart must not blank the chart (`3d4dad02`);
  - the planner's composables take only stable types: kotlinx immutable collections and
    `@Immutable` models, checked with `-PcomposeReports` (`2321f450`).
- **Checks (2026-12-16):** `./gradlew :shared:testAndroidHostTest` gave 1213 tests, 0
  failures, 1 skipped; `./gradlew :shared:compileKotlinIosSimulatorArm64` passed.
- **Android device pass** (Samsung S942B, `productionDebug`):
  - ▶ runs at 10× with a chart and a verdict; 1 h/s through a night drains the battery and
    logs events; a switch tap cuts the lamp and a lamp tap does nothing;
  - pause, step, restart, collapse, expand and landscape work; restart does not flash;
  - a minute in the background at 1 h/s resumes about where it was, not 60 game hours on;
  - a move mid-run is kept after ✕; an empty plan shows no chart and no verdict;
  - leaving after a change showed the test interstitial; a delete two minutes later logged
    `cooldown`;
  - the 100-element forecast took 338 ms cold, then 124–185 ms.
  - Found and fixed on the phone: an empty plan in simulation mode still said "Tap + to place
    your first part" (`19be9a04`).
- **Not checked:** rain on a plan with a catcher and a sensor tap (no such plan on the
  phone), TalkBack's toggle and press actions, iOS on a device.
- **Final review (Opus, `5905cc21..dc66d330`):** "ready with fixes", nothing Critical. Both
  Important findings are fixed, each with a test that failed first:
  - a store at 0 % read "lasts the day" (`f54ab96d`);
  - a restart blanked the chart lines until the new forecast landed (`8ef3bab5`).
- **Also after the review:** level rings ease to a new level instead of jumping
  (`73c79dbe`). `./gradlew :shared:testAndroidHostTest` then gave 1223 tests, 0 failures, 1
  skipped; the iOS compile passed; on the phone a restart keeps a line drawn in every frame.
- **Minor findings left open:**
  - "Forecasting" label can stick if a forecast throws (no finally around the job; also keeps a
    held chart);
  - cancelled forecasts run to completion (ForecastJob.run has no cancellation check);
  - a tap can wait behind one slow tick at 1 h/s on large plans;
  - wide-screen side panel swaps to the edit sheet while sliding out at ✕;
  - session.hourOfDay() reads the simulation var from the main thread;
  - top bar takes the whole SimulationUiState; chart rebuilds paths each tick; listOf(0, 50,
    100) allocates in draw;
  - log rows have no keys, rows shift under a reader at 1 h/s;
  - docs §10.9 says coming back "never jumps"; it jumps at most 0.5 s of real time;
  - forecast copies the plan twice.
- **Rulings made while carrying out Plan 3b,** in order, each with its cost if wrong. They
  were kept in a scratch ledger that is gone now; this list is the record:
  - Ruling: commits on main, not a branch — owner's standing rule (handoff, CLAUDE.md session) —
    cost if wrong: history to move to a branch
  - Task 2: Ruling: fluid inputs in the copy rigs are fed by small water catchers, not TestTank
    — TestTank has no output — cost if wrong: none
  - Task 2: Ruling: first power input pulses every 3 s, not 37 s — 37 s left timers, buttons and
    boots idle at copy points — cost if wrong: slower test
  - Task 2: Ruling: added SimulationCopyFieldsTest (androidHostTest, reflection) comparing every
    field right after a copy — the behaviour test missed 4 of 9 seeded mutations (stale state a
    rig never shows); reflection caught all — cost if wrong: test-only, JVM-only
  - Task 2: Ruling: advanceFrames made internal for tests; hundredElements moved to
    PerformancePlan.kt; rigs shared in CopyRigs.kt — cost if wrong: none
  - Task 3: Ruling: ForecastRunner is an object (no rules/catalog): the copy carries them — cost
    if wrong: none
  - Task 3: Ruling: water percent counts every top-level LiquidContainer (barrels, catchers,
    pumps, purifiers' input), as levels do — cost if wrong: chart water line slightly off for
    pump-heavy plans
  - Task 4: Ruling: ForecastJob.run copies its copy again (ForecastRunner.forecast copies) —
    keeps one forecast entry point and run() repeatable; costs one plan build — cost if wrong:
    ~1 ms per forecast
  - Task 4: Ruling: HOUR_PER_SECOND uses the rate at the tick's start; a tick crossing dusk or
    dawn runs the old rate to its end — ticks are 0.1 s, so at most 0.1 h off once — cost if
    wrong: clock a little off at dusk
  - Task 5: Ruling: chart and schedule take elapsedHours: (Double) -> Double, not GameClock —
    presentation does not import the data engine (no presentation file does today); the session
    will expose elapsedHours (Task 6) — cost if wrong: none
  - Task 5: Ruling: no new gameTime(); the existing formatClock
    (ui/feature/electricity/editor/SummaryText.kt) already pads "06:00"/"23:59" — the plan's
    test passes on it unchanged (no RED: existing behaviour) — cost if wrong: none
  - Task 5: Ruling: event-text test compares by identity (assertNotSame), as
    ReferenceMechanicsMapperTest does — host R ids are placeholders, so StringResource equality
    sees one value — cost if wrong: none
  - Task 5: Ruling: event strings for de/es/fr/pt/ru/uk translated by me to match base/pl;
    Polish keeps the plan's masculine forms ("jest pusty") — element names vary in gender — cost
    if wrong: a few awkward agreements in the log
  - Task 6: Ruling: simulation logic lives in a new EditorSimulation class (same package) that
    the ViewModel delegates to, not inline in the 390-line ViewModel — same behaviour, smaller
    files — cost if wrong: none
  - Task 6: Ruling: the ViewModel takes elapsedMs: () -> Long (monotonic by default) so
    ForecastSchedule's debounce runs on virtual time in tests; a 300 ms delay job wakes the
    schedule when paused — cost if wrong: none
  - Task 6: Ruling: while simulating, Select and FocusProblem are also blocked (selection opens
    sheets); Rename, plan Duplicate and plan Delete stay allowed — cost if wrong: a sheet could
    not open mid-run, by design
  - Task 6: Ruling: a plan without a store never forecasts and has no chart, even if a pump
    makes samples carry a water total — matches Review Focus 2 — cost if wrong: pump-only plans
    show no water line
  - Task 6: Ruling: the slow-tick test uses a mockk spy whose first advance sends two ticks, not
    a latch — the test dispatcher is single-threaded, a latch would deadlock — cost if wrong:
    none
  - Task 7: Ruling: a board that is not connectable holds nothing but ports (no element or wire
    hold) — a slow tap on a switch then still acts instead of being swallowed by a menu that
    simulation mode does not offer — if wrong, a long press on a part does what a tap does.
  - Task 7: Ruling: the screen-reader action is the node's click label ("Toggle"/"Press"), not a
    separate custom action — TalkBack reads "double-tap to Toggle" and a second action would
    repeat it; parts with no action offer no click while simulating — if wrong, add a
    CustomAccessibilityAction beside the click.
  - Task 7: Ruling: added simulationAction(outcome, simulation) with SimulationActionTest
    (written after the function; it passed first run) — the screen's outcome mapping is pure and
    worth pinning — none.
  - Task 8: Ruling: capsuleSummary(totals, verdict, verdictHour) instead of taking GameClock —
    presentation never imports the data engine; the VM converts game seconds to the hour of day
    through the session's new hourOfDay(), so log entries became SimulationLogEntry(event,
    hourOfDay) and the state gained verdictHour; ForecastVerdict exposes
    elementId/kind/atSeconds on the interface — if wrong, a time could be shown off the run's
    clock (pinned by the session and VM tests).
  - Task 8: Ruling: speed labels ("1×", "10×", "60×", "1 h/s") are untranslated code literals,
    as units are on the board and strip — if wrong, "h" stays English in ru/uk.
  - Task 8: Ruling: in the capsule a tap on the speed moves to the next speed; the expanded
    panel is capped at 420 dp and scrolls; the chart draws on the board's dark ground so the
    board's yellow and blue hold in the light theme — cosmetic if wrong.
  - Task 9: Ruling: the controller takes an optional CoroutineScope (default its own
    SupervisorJob on Dispatchers.Default) so tests drive it — none.
  - Task 9: Ruling: Koin registers ElectricityInterstitialPacingStorage and
    ElectricityInterstitialController now, not in Task 10 — Farming's controller gained the
    planner storage as a constructor parameter, so Koin had to change in this commit to compile
    — none.
  - Task 9: Ruling: added FarmingInterstitialControllerTest (a planner show inside the interval
    is a cooldown for Farming) beside the brief's tests — pins the cross-feature cooldown from
    Farming's side — none.
  - Task 9: Ruling: the generated baseline profiles in androidApp/src/productionRelease still
    name FarmingInterstitialPolicy — generated output, not edited by hand; regenerated with the
    next profile run — a stale profile line costs nothing at runtime.
  - Owner fix: Ruling: after restart the old verdict stays until the new forecast lands — a
    stale-for-milliseconds verdict beats the text blinking out and the panel jumping — if a
    forecast is slow the old verdict shows beside the "forecasting" label for up to its run
    time.
  - Owner request: Ruling: domain electricity models get @Immutable but keep List/Map fields;
    screen state and composable params use kotlinx immutable collections — matches the project
    (RustItem: @Immutable + List; FarmingState: ImmutableList) and avoids a serializer and
    engine rewrite — if the owner wants ImmutableList in the domain too (like Raid),
    ElectricityPlan's elements/wires need ImmutableListSerializer and ~80 construction sites
    change.
  - Owner request: Ruling: shared/build.gradle.kts gains androidApp's opt-in -PcomposeReports
    flag; shared gets no stability config file (androidApp's stability_config.conf would change
    every shared feature's compile) — NumberSetting takes min/max instead of IntRange instead —
    none.
  - Task 10: Ruling: no ElectricityDependencyGraphTest case for the controller — its Koin
    bindings landed in Task 9 inside the Android platformModule, which needs the real database
    driver, Firebase and the ads SDK; both platforms compile them and the Samsung pass opens the
    path — a broken binding would crash NavigationRoot on first composition, which the device
    pass sees at once.
  - Task 10: Ruling: added the first key seen is never leaving beside the brief's five
    EditorLeave tests — pins the restore/recreation case — none.
  - Task 11: Ruling: forecast timing on the phone came from a temporary println around
    ForecastJob.run(), removed before commit — the plan named a debug log that did not exist; no
    permanent log ships — cost if wrong: the copy's own time is not in the figure (a few ms by
    the Task 4 ruling)
  - Task 11: Ruling: rain and sensor taps not checked on the phone — no plan there has a catcher
    or a sensor, and building one means editing the owner's plans; host tests cover both — cost
    if wrong: a device-only rain or sensor bug ships unseen until the next pass
  - Task 11: Ruling: found on the phone, fixed in 19be9a04: an empty plan in simulation mode
    showed "Tap + to place your first part"; the hint now shows in edit mode only — no Compose
    UI tests in the project, checked by reading the condition — cost if wrong: none
  - Owner request: Ruling: a store at 0 % counts as run empty at its first 0 % level
    (levelPercent is 0 only when truly empty), reusing "runs flat at HH:MM" rather than a new
    "flat now" text — a "now" text goes stale because the forecast is not re-run with time (plan
    ruling 3); no new strings — cost if wrong: "runs flat at 12:00" reads as future at 12:00 for
    a battery already flat.
  - Final: Ruling: edits disabled during a run (Ruling 4) — the player keeps their plan; spec's
    "ends and resets" is a lighter UI — cost if wrong: owner wants live edits mid-run
  - Final: Ruling: rename does not arm the interstitial — fewer ads, safe — cost: a few lost
    impressions
  - Final: Ruling: engagement counted once per editor entry — fewer ads, safe — cost: a few lost
    impressions
  - Final: Ruling: deep link out of the editor counts as leaving — spec calls deep links leaving
    — cost: an ad after a push tap
  - Final: Ruling: holding a port no longer closes an open hold menu — negligible — cost: one
    extra tap
- **Left for Plan 4:** sharing (spec §6) and its analytics. Before the flag goes on, check the
  reference circuits in game (`docs/electricity-planner.md` §8–§8.10).

## Read first

- **The spec, which is the binding authority:**
  `docs/superpowers/specs/2026-12-13-electricity-planner-design.md`.
  - Its mockups are in `docs/superpowers/specs/2026-12-13-electricity-planner/`:
    `editor-style.html` variant C, `water.html`, `nav-entry.html` and `sim-mode.html`.
- **Plan 3a,** including the 21 rulings made while writing it.
- **`docs/electricity-planner.md`:** the engine (§1–§8), catalog and storage (§9), and the
  editor (§10).
- **`CLAUDE.md`.**

## Next steps, in order

1. Fix the findings in section 1. Write a test for each that fails first.
2. Run the device pass in section 2.
3. Write Plan 3b with the writing-plans skill, then carry it out (section 3).
4. Check the reference circuits in game, then turn the flag on.

## 1. Open review findings

Line numbers are at `04fa241a`. Paths are under
`shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/`. Findings 1 to 3
are the reviewer's Important findings. Findings 4 and 5 were rated Minor; I raised them to
Important because of what a player hits. All five were checked against the code.

1. **The keyboard covers the sheet's text fields on Android phones.**
   - **Where:** `ElectricityEditorScreen.kt:328-343` (the sheet content) and
     `ElementSheet.kt:286-359` (the label and number fields).
   - **Why:**
     - The app runs edge-to-edge with `adjustResize`, so the window never shrinks for the
       keyboard.
     - Material 3's `BottomSheetScaffold` adds no keyboard padding.
     - Nothing in the feature applies `imePadding()` or `WindowInsets.ime`.
   - **What a player hits:** they tap a lamp's Label field, or a timer's number, and the
     keyboard covers the field, so they type without seeing it. iOS is probably fine: Compose
     scrolls the focused field into view there.
   - **Fix:** add `.imePadding()` to the sheet content's `Column`. Line 331 already applies
     `consumeWindowInsets(innerPadding)`, so the keyboard is only padded above the bottom bar.
2. **Closing the sheet doesn't save a typed label or number (phones).**
   - **Where:** `ElectricityEditorScreen.kt:162-164` and `175-180`; `ElementSheet.kt:290-293`,
     `306`, `315-319` and `346`.
   - **Why:**
     - `RetainedSheet` keeps the last element sheet composed after the selection clears.
     - `BottomSheetScaffold` keeps its content composed while hidden.
     - So closing the sheet (Back, a swipe down or a tap on the board) neither removes the
       field nor takes its focus away. The fields save only on Done, on losing focus, or when
       they are removed.
   - **What a player hits:**
     - They type "Kitchen" and close the sheet. The board keeps the old name until another
       part is selected or the editor is left.
     - After a swipe, the keyboard can stay up, typing into a hidden field.
     - This breaks a Task 11 ruling and docs §10.2. Tablets are fine, because the side panel
       removes its content when it closes.
   - **Fix:** call `LocalFocusManager.current.clearFocus()` whenever the shown sheet becomes
     NONE, in `closeSheet` and on a tap on the board. This also closes the palette search's
     keyboard after a drag.
3. **The side panel is unusable on a phone held sideways.**
   - **Where:** `ElectricityEditorScreen.kt:145` and `376-379`; `EditorSidePanel.kt:35-51`;
     `WireSheet.kt:63-116`; `PaletteSheet.kt:103-170`.
   - **Why:** plan ruling 19 sends every window from Medium width to the panel, at any
     height. At 360–412 dp of height, the top bar, bottom bar and gesture area leave about
     100–150 dp for the panel's content, after its 48 dp close row.
   - **What a player hits:**
     - The wire sheet needs about 260 dp and doesn't scroll, so its second row of colours and
       its Delete button are cut off. A wire can't be deleted.
     - The palette grid gets a sliver.
   - **Fix options:**
     - Make each panel body scroll. The wire sheet gets `verticalScroll`. The palette's search
       and tabs scroll away with the grid, for example as full-width header items.
     - Or let the panel run the full height beside a shorter bottom bar.
     - Switching to the phone bottom sheet at short heights gains nothing on its own: it sits
       between the same two bars (a Task 11 ruling).
4. **Tapping − or + throws away a typed number.** Rated Minor by the reviewer; raised to
   Important.
   - **Where:** `ElementSheet.kt:313` and `324-350`.
   - **What a player hits:** they type 30 into a timer and tap +. The step is applied to the
     old value, so it saves, say, 11. `rememberSaveable(value)` then resets the field, and
     the 30 they typed is gone.
   - **Fix:** save the typed value first (`commit()`), then step from it.
5. **A wire with nothing flowing doesn't show its chosen colour.** Rated Minor by the
   reviewer; raised to Important. The cause is in the plan, not the code.
   - **Where:** `BoardCanvas.kt:537-554`, which follows plan line 1288: "a wire carrying
     nothing is dashed `#958A75`".
   - **Why it matters:** the spec's Wires section says each wire takes an in-game colour and
     its sheet changes it. On a wire with nothing flowing, for example before any power
     source is placed, choosing a colour changes nothing on the board.
   - **Suggested fix:** draw such wires dashed in a muted version of their own colour. Confirm
     the look with the owner against `editor-style.html`.

**How to test these fixes.** The project has no Compose UI tests yet.
- The test libraries are already downloaded: `androidx.compose.ui:ui-test` and
  `ui-test-junit4` 1.13.0, which match Compose Multiplatform 1.13.0, are in the Gradle cache.
- The shared module's tests run on Robolectric without Android resources:
  - `withHostTest {}` doesn't include them, because merging them would need VKID's production
    manifest placeholders. A comment in `shared/build.gradle.kts` explains this.
  - Not yet checked: whether moko's `stringResource` works in such a test.
  - `ComponentActivity` can be registered with Robolectric's
    `ShadowPackageManager.addActivityIfNotPresent` instead of adding `ui-test-manifest`.
- If that setup costs too much:
  - Findings 2 and 4 can be pinned with tests on logic pulled out of the composables.
  - Findings 1 to 3 can be checked in the device pass.

The review's 6 other minor findings, and the rulings on what it set aside, are in section 4.

## 2. Device pass

It has never run. On the owner's Mac, as of 2026-12-14:
- **Android:**
  - Both emulators (`PT_Breeder_20261207` and `RustHub_QA_API36`) point at a system image that
    was deleted: `system-images;android-36.1;google_apis_playstore;arm64-v8a`.
  - Restoring it means downloading `arm64-v8a-36.1_r04.zip` (1.96 GB) from Google's Android
    SDK repository, which needs the owner's yes. A real phone works too.
  - Use the `productionDebug` build: App Check blocks the development flavour.
- **iOS:**
  - No simulators exist. The iOS 18.2 and 27.0 runtimes are installed, so one can be created
    without a download.
  - A new simulator makes its own App Check debug token. Only the owner can allow it, in the
    Firebase console: App Check, then the iOS app, then Manage debug tokens. Without it the
    app never gets past onboarding.

The checklist is Plan 3a, Task 13:
- Step 3 for Android, items 1–9.
- Step 4 for iOS: items 1, 3, 4 and 6 on an iPad.

Add these from the review:
- the keyboard over sheet fields, on an Android phone;
- closing the sheet after typing a label;
- on a phone held sideways, deleting a wire and using the palette;
- whether TalkBack reads out the message line and the problems chip when they first appear;
- the frame time with 100 elements and 150 wires while flow animates. Each step of the dash
  animation swaps the `PathEffect`, so all 150 dashed paths are rebuilt each time;
- a pan that starts at the edge of the screen, which may trigger system Back;
- stutter while the tablet side panel opens and closes.

Task 13 stays open in the execution ledger until this pass is done.

## 2a. Android device pass results (2026-12-15)

Samsung S942B, gesture navigation, `productionDebug`. Debug-build frame times overstate a
release build's.

Task 13, Step 3:
1. Base shows in Farming's place and opens on Electricity. Not checked: Farming's own content
   and the `farming_interstitial_opportunity` exit event.
2. The chosen segment survived a force stop.
3. Palette tap, palette drag and a Wire-mode connection work; undo becomes available. Not
   checked: connect by drag, a wrong drop's line, redo, rename, duplicate, delete, and an
   offline first open.
4. An edit made just before Home survived a kill after the activity stopped. A kill 0.3 s
   after Home, before `onStop`, lost it; the system does not normally kill a visible app.
5. The 100-element plan, panned for about 10 s (adb cannot pinch, so no zoom):
   - nothing flowing: 894 frames, 8.2 % janky, p50 13 ms, p90 18 ms, p99 40 ms;
   - 9 generators on, flow animating, no touch: 270 frames in 10 s (the designed 27 a second),
     each 20–25 ms;
   - the same while panning: 998 frames, 5.1 % janky, p50 12 ms, p90 15 ms, p99 21 ms.
6. No tablet was used. On the phone held sideways, the side panel's palette and wire sheet now
   work, but the board is only about 160 dp tall and the panel about 110 dp under its close
   row.
7. TalkBack: not checked. It needs the phone's accessibility settings changed.
8. Light and dark themes both look right; the board stays dark.
9. The baseline-profile journey: not run.

From the review's list:
- The keyboard no longer covers sheet fields, and closing the sheet after typing keeps the
  label and hides the keyboard. The palette search's keyboard also closes with the sheet.
- Sideways, a wire can be deleted and the palette used.
- **A pan that starts at the screen's left edge triggers system Back and leaves the editor.**
  Autosave keeps the plan.
- Not checked: TalkBack on the message line and problems chip, and stutter while the tablet
  side panel opens and closes.

Seen in passing, not fixed:
- The strip reads "+0 / -0 rW" with nothing placed: a minus sign on zero.
- Selecting a part that sits under the opening sheet doesn't move the board, so the selected
  part can be hidden by its own sheet.
- Wires are drawn over node labels.
- Outside the planner, some Polish onboarding strings lack diacritics ("Przegladaj serwery",
  "Konto mozesz zalozyc", "miedzy urzadzeniami").

Decisions for the owner:
- Finding 5's off-wire colour (see the update at the top).
- Whether the board excludes system gestures at its edges. Android allows at most 200 dp of
  exclusion per edge, so it can't cover a tall board.
- Whether a phone held sideways keeps the scrolling panel or gets a full-height panel beside a
  shorter bottom bar.

## 3. Plan 3b

Not written yet. Its scope, from Plan 3a's header:
- simulation mode, following `sim-mode.html`: the clock, speeds, pause and step;
- the forecast chart, verdicts, event log and rain switch;
- a copy of the engine's run that the forecast can work from;
- the planner's interstitial ad, its pacing (the Remote Config keys `ADS_ELECTRICITY_*`), and
  the simulation analytics.

Before or while writing it:
- **Replace the replay-only forecast first.** `docs/electricity-planner.md` §8.11 measures it
  at about 140 ms × (cycles run + 1).
- **How many free sessions before the ad is the owner's call.** The spec says the first
  simulation is free, but Farming's interstitial has defaulted to 0 free sessions since
  1.8.39.
- **3a leaves two things out on purpose:**
  - There is no "▶ Simulate" button (plan ruling 15).
  - There is no Share item; sharing is Plan 4.
- **Edit-mode readings run each plan for 2 game-seconds from its start time.** Water that
  needs longer to arrive stays at its start level until simulation mode.

## 4. Decisions to know about

### Deferred minor findings

From the review:
- **A repeated refusal is cut short.** The same refusal again within 3 s doesn't restart its
  timer and isn't read out again, because the timer is keyed on the refusal type
  (`ElectricityEditorScreen.kt:223-228`). Fix: give each refusal an id.
- **Opening or closing the tablet side panel rebuilds the whole board on every frame.**
  - The scene is built inside `drawWithCache` (`BoardCanvas.kt:125-131`), which runs again on
    every size change.
  - The viewport size is read in composition (`ElectricityEditorScreen.kt:539`), and three
    effects keyed on the size restart (lines 551-576).
  - A fit-to-view cut off by a resize stays half-done, because `handledFit` is set before the
    animation (line 560).
  - Fix: build the scene in `remember(plan, catalog, readings, painters, words)`.
- **Doc comments ended up on the wrong functions.**
  - New KDocs were inserted under existing ones in `data/electricity/engine/entity/`:
    `WaterPump.kt:39-40`, `WaterCatcher.kt:25-29` and `WaterPurifier.kt:60-64`. As a result,
    `getPassthroughAmount`, `onStart` and `cook` lost their docs.
  - `@Suppress("UNUSED_PARAMETER")` in `KoinInitializer.android.kt:100` now sits on
    `electricityViewModelModule`, so the unused-`passphrase` warning on `platformModule` is
    back.
- **A comment contradicts the code.** `BoardCanvas.kt:548` says a wire that is "not read yet"
  is dashed, but when it has no value the code draws it solid.
- **The unknown-element check (Review Focus 1) is pinned less firmly than the plan says.** No
  view-model test moves or deletes the unknown element itself;
  `ElectricityEditorViewModelTest.kt:360-377` moves only the known one. The behaviour itself
  is right.
- **Screen readers don't announce the palette's "needs power" bolt badge**
  (`PaletteSheet.kt:274-292`). Add it to the tile's description.

From the execution ledger:
- **Some items reuse a socket name.** The elevator has two "Call Elevator" inputs, so a wire's
  socket reference can't tell them apart. This comes from how Plans 1 and 2 store wires.
- **One test name has quotes in it,** which trips Kotlin's Windows file-name warning: Task 7's
  `new plan creates "New plan", logs it and opens it`.

### What the reviewer set aside

All 15 stand. The device pass measures items 3, 13 and 14 and decides on item 15.
1. Double-tapping the editor's back arrow can go back twice and leave Base. Every navigation
   entry has worked this way since before 3a.
2. A tap on Base before saved settings load opens Electricity. This is covered by a Task 5
   ruling.
3. The screen-reader targets are recomputed on every frame of a pan (a Task 12 ruling).
4. Some items reuse a socket name (see the deferred findings above).
5. Element and wire ids can overflow at `Int.MAX_VALUE`. Only a hand-crafted plan reaches
   that.
6. With an empty catalog, every element shows as unknown.
   - The catalog can't become empty after its first download, and no plan can be created
     without one.
   - Plan 4 must handle a shared link opened on a fresh install.
7. A database read error shows "This plan was deleted."
   - Plan 2's storage turns errors into safe defaults by design.
   - This is rare and doesn't crash.
8. If the flag is turned off remotely while the restored screen stack still holds the
   planner, the planner stays open for that session.
   - The flag is read once (docs §10.8).
   - Whether it should act as a kill switch is the owner's call.
9. A full battery that is still being charged shows ▲. That's how the trend is defined
   (docs §10.1).
10. "Just now" stays on screen until the list changes, as intended.
11. The debug test plans exist on Android only, because iOS doesn't pass `isDebug`.
12. Duplicating a plan opens the copy on top of the original, so Back returns to the
    original.
13. The flow animation redraws the whole board at about 27 fps while anything flows. This is
    the spec's animated flow.
14. Text and the 96 px icons may look soft at 3× zoom.
15. A pan that starts at the edge of the screen can trigger system Back. Autosave means
    nothing is lost; the device pass decides on `systemGestureExclusion`.

### Decisions made while carrying out 3a

Appendix A lists all 88 decisions, word for word from the ledger, grouped by task.

## Working rules

- Commits go on `main`, by the owner's rule. Push only when the owner says so, and don't
  deploy to Heroku without a yes.
- Stage files by explicit path. Other sessions edit the same working tree. Never stage:
  - `.DS_Store` or `*.xcuserstate` files;
  - `iosApp/iosApp/InfoPlist.xcstrings` or `local.properties`;
  - the untracked Room schema `34.json`.
- Strings go in all eight locales as literal UTF-8, never as `\u` escapes. Text with counts
  goes in `plurals.xml`.
- Commit messages start with `Feat:`, `Fix:`, `Refactor:`, `Docs:` or `Chore:`.
- The execution ledger, `.superpowers/sdd/2026-12-14-electricity-planner-3a-editor/progress.md`,
  is ignored by git and exists only on the owner's Mac. This note carries everything in it
  that matters.

## Appendix A: decisions made while carrying out Plan 3a

Word for word from the execution ledger. Each reads: the decision — why — what it costs if
it is wrong.

### Before Task 1 (pre-flight)

- T9 ↔ T10: BoardOverlay. Ruling: T9 declares the full data class exactly as T10's Produces block
  lists it (with `None`), so T10 only uses it — the plan's T9 text says "T10 fills it", which would
  mean changing a type twice.

### Task 1

- generated power sums the ELECTRIC outputs of root entities that are not batteries — the plan's
  "roots with hasPower" read 0 (a source never has hasPower), and batteries/water roots would count
  stored power and ml — cost if wrong: none known; doc §10.1 says so.
- start-time test bound 0.05 h, not 0.01 h — the game clock runs 24 h per 30 min, so 2 s is 0.0267 h
  — cost: none.
- small catcher in rain is 5003/60, not the plan's 5000/60 — ceil(10 × (0.25 + 500)) per the code
  and doc §7.36 — cost: none.
- pump and catcher report 0 when full (the game's code skips a full container); test name "8,5 ml"
  (Kotlin names cannot hold '.') — cost: none.

### Task 2

- duplicateElement returns Pair? (null for a missing id) instead of the plan's non-null Pair — a
  stale selection must not throw — cost: none.

### Task 3

- Logic is checked before the Power sources — the button carries generation 2 rW in the catalog and
  would land in Power otherwise — cost: none.
- digital clock, seismic sensor, RF receiver, OR switch and both reactive targets go under Logic
  (triggers; spec §3 groups OR and RF receiver there) — cost if wrong: a player looks in another
  tab; search still finds them.
- hidden = any port other than ELECTRIC/FLUID (GENERIC too, which the engine cannot build), no
  ports, or command.block — cost: none today (no GENERIC items).
- timer length has no range — the game takes any finite length and the engine does not clamp (doc
  §7.16) — cost: a player can set 0 s, which ends the timer at once, as in game.
- containers (barrel, trough, catchers, both purifiers) offer WATER_SOURCE as well as START_LEVEL,
  and the fuel generator offers SWITCHED_ON — the engine reads both there (LiquidContainer.onStart,
  FuelGenerator.onStart) — cost: none.
- the RF default is the rule (0) clamped to the frequency range (1), as the entities read it;
  ElementSettingsSpec reads rule keys only and re-states the Mathf-style clamp, so presentation does
  not import the data-layer engine — cost: a second copy of a one-line clamp.
- kinds() follow SettingKind order, label first; added tests for palette order and for defaults
  reading the same as empty settings across the fixture catalog — cost: none.

### Task 4

- outputs run left to right like the inputs (angle π − (j+1)π/(m+1) instead of the plan's
  (j+1)π/(m+1), which put output 1 on the right) — cost: none.
- added wireCurve(plan, catalog, wire): an end on an unknown element or a vanished port sits at the
  rim's top (input) or bottom (output), so the wire stays drawn (Review Focus 1 and 5); null only
  for an element missing from the plan — hitWire and the canvas use it.
- culling grows a node by LABEL_MARGIN sideways as well as below (labels are wider than the node),
  wires by 16 for stroke and pill; zoomed ignores a non-finite or non-positive factor; fitTransform
  returns the default for an empty or unspecified viewport; hitElement prefers the last-drawn node;
  wire hits measure to the 24 sampled segments, not the sample points — cost: none.

### Task 5

- Android's flag default reads the RemoteConfig's own `config?.isDebug == true` (the environment
  holder it already reads) instead of BuildType.isDebug, whose requireConfig() throws if the holder
  is unset — same value, no crash path — cost: none.
- added tests for the data source mapping (fake DataStore) and the two Base segment use cases
  (distinctUntilChanged) beyond the brief's three — cost: none.

### Task 6

- the autosaver never cancels a timer or a write: each timer writes only while its plan is still the
  id's newest (identity check under the Mutex), and flush/flushAsync run the write in the
  autosaver's own scope, so a caller cancelled mid-write (the editor cleared during a rename) cannot
  drop a plan it already took. Every write, timer or flush, reports on results — cost: a few
  sleeping coroutines after a burst of edits.
- undo and redo keep the plan's current name (history snapshots hold old names, and rename is no
  undo step), so the title never reverts while the stored name stays — added test "undo keeps a
  renamed plan's new name" — cost: none.
- added PlanEdits.checkPort (the one-port twin of check: UNKNOWN_PORT, PORT_TAKEN or null) for the
  first wire-mode tap, sharing isWired with connect; TapPort outside wire mode is ignored — cost:
  none.
- input guards — AddElement needs a catalog short name and finite x/y, MoveElement finite x/y,
  SetStartHour a finite 0 ≤ h < 24; an edit that changes nothing is no undo step and no save; new
  elements get ElementSettingsSpec.defaults — cost: a dropped action if a gesture ever sends NaN.
- after Delete the editor ignores every action and autosave result (no "plan was deleted" for your
  own delete); a GONE save shows electricity_plan_removed once and drops the pending save; a failed
  rename shows electricity_save_failed every time, a failed autosave once until the next SAVED —
  cost: none.
- readings run at once on open (no 150 ms wait), with the wait after a catalog change; an edit drops
  a pendingPort or selection whose element or wire vanished — cost: none.
- the tests use the real SnackbarController (collecting its events) rather than a relaxed mock,
  FakePlanDataSource records updateCalls, and four tests beyond the brief cover flushAsync, per-id
  holding, a wire problem's focus and re-tapping the pending port — cost: none.

### Task 7

- the plan and catalog fakes now emit on every write (StateFlow-backed), and the plan fake sorts
  newest change first like the DAO's ORDER BY updated_at DESC — rows following stored plans and
  Retry reaching READY need a flow that emits again — cost: none (test code).
- electricity_new_plan_name_numbered is "New plan %1$d", the codebase's positional int style, not
  the brief's "%d" — cost: none.
- the stress plan cycles electric.fuelgenerator.small, battery.rechargable.small, electrical.branch,
  electric.splitter, electrical.combiner, electric.switch and electric.simplelight (skipping any the
  catalog lacks); "nearest" is board distance, ties by order; elements take
  ElementSettingsSpec.defaults; its name "100-element test plan" is hard-coded and untranslated
  because only debug builds reach it — cost: English in a debug-only row.
- AddStressPlan needs a cached catalog and builds on the main thread (debug only); NewPlan and
  AddStressPlan share the creating flag against double taps; a failed create or save shows
  electricity_create_failed; a refresh that throws still clears refreshing (finally) — cost: a
  moment of main-thread work in debug.
- ElectricityPlanCreated keeps its source values as SOURCE_NEW and SOURCE_DUPLICATE in its
  companion; tests beyond the brief cover the debug stress plan, OpenPlan and the stress plan's
  determinism, and DemoPlansTest also rejects UNKNOWN_PORT and INVALID_WIRE — cost: none.

### Task 8

- the three new use cases are `single` like every use case in appModule, not `factory` as the brief
  says — stateless, and the module's convention — cost: none.
- Android registers the planner view models in `internal val electricityViewModelModule`, included
  by platformModule, so ElectricityDependencyGraphTest can load them without the platform graph; iOS
  registers them inline as factories next to FarmingViewModel — cost: one extra module val on
  Android.
- Android passes isDebug = AndroidEnvironmentConfigHolder.getConfigOrNull()?.isDebug == true (Task
  5's flag-default pattern) so host tests need no app config; iOS keeps the BuildType.isDebug
  default — cost: none in the app, where the config is set before Koin starts.
- ElectricityPlansState gains stressPlanAvailable (= the VM's isDebug), which shows the debug
  overflow, instead of the screen reading BuildType; the menu's content description "Debug tools" is
  English like its item — cost: one state field.
- topLevelNavKeys appends ElectricityPlans after Settings, so the stacks that existed keep their
  saved-state positions — cost: none.
- with the flag off both segments (and the editor) map to the Farming item, so a stack restored
  across a flag change still shows the bar; switchSegment removes the target from deeper in the
  stack before replacing the top (a repeated key crashes NavDisplay), with an extra test for it plus
  `every segment and tab root owns a stack` and `each segment opens its own root` — cost: none.
- the segment choice is written in NavigationRoot's coroutine scope, not the entry's, because the
  switch disposes the entry and a cancelled caller can drop a DataStore update; the last segment is
  collected with initial ELECTRICITY — cost: a Base tap in the first frames after launch could open
  Electricity for a Farming user.
- the Farming segment's label reuses the bar's existing `farming` string instead of a new
  base_segment_farming, so the two never drift — cost: none.
- rows read "N elements · <when>[ · from a link]" with an ElectricBolt icon; <when> is a new
  electricity_just_now under a minute, then the app's minutes/hours/days/weeks_ago plurals (no "0
  minutes ago"); element counts are a new plural, with fr/es/pt using one/other like their other
  plurals — cost: one extra string × 8 locales.
- "New plan" is an extended FAB (Medium, or the 56 dp one in short windows: the Raids tab's
  pattern), shown when the parts list is ready and plans exist; the empty state carries its own
  button; OFFLINE with plans shows a one-line notice with Try again above the rows; LOADING and
  not-yet-loaded plans show LoadingIndicator — cost: no "New plan" while the parts list is missing,
  when there is nothing to place anyway.
- both segments show BaseHeader as their list's first item inside Farming's 720 dp / 16 dp column,
  under identical "Base" top bars, so the switch stays put across segments — cost: the switch
  scrolls away with the list.
- the editor entry sends Stop on ON_STOP (autosave flushes when the app is backgrounded) and maps
  NavigateUp to navigator.goBack(); its top bar is a plain TopAppBar with the plan name and an up
  arrow; MISSING reuses electricity_plan_removed — cost: none.
- the baseline farming journey taps NAV_BASE and then the Farming segment (tag base_segment_farming)
  when Base is present, else NAV_FARMING, so it reaches FARMING_ROOT with the flag either way —
  cost: the journey leaves the stored segment on Farming.
- Step 5's Android smoke check is deferred to Task 13's device pass: the SDK has no system images
  (Pixel_9_Pro_imp is gone; both remaining AVDs need the missing android-36.1 image, a download that
  needs the owner's OK) and `simctl spawn` on the booted "RustHub QA" simulator hung — cost: a
  runtime-only fault in Base navigation surfaces later.

### Task 9

- nodeValue's order is water now → level of a store that uses no power → generation of a source that
  uses no power → a power consumer's demand → passing, where "uses power" is the engine's needed > 0
  plus an electric input, because a pump is a container with a catalog generation (its water) that
  also uses power, so the brief's order would show its tank level; extra tests pin the unpowered
  pump (Demand(0, 5)), the sprinkler (Water(−120)) and the barrel — cost: none found; a part type
  not covered by the tests may pick a less useful value.
- water stores read their level without a trend; only batteries say charging/draining — cost: a
  barrel never says it is filling.
- pipes, water ports and water pills use water.html's colours (#3FA7D6, pill
  #10202A/#1E5A73/#8FD3EE, flow #E6F7FD) instead of the brief's #4F8FE8, which is the blue wire's
  colour, so a blue power wire never reads as a pipe; spec "pipes are thicker and blue" holds —
  cost: none.
- pipes stay blue while they carry nothing (edit mode reads water only after 20 s, so every pipe
  would otherwise be grey dashes); only power wires carrying nothing are dashed grey; before the
  first readings wires keep their colour and show no pills — cost: an empty pipe looks like a full
  one apart from the flow dashes and its pill.
- a water pill reads amount × 60 ml/min (a fluid link moves its amount every game-second, doc §10.1;
  plan Ruling 17), and node water values carry a sign ("+510 ml/min" makes, "−120 ml/min" uses) —
  cost: none.
- from the mockup, a consumer getting no power draws at 50 % (the unlit ceiling light), and every
  store gets a level ring (blue for water); the canvas also draws the selection (node ring, wire
  highlight) and the pending wire-mode port, which the state already holds — cost: none.
- BoardOverlay is declared with Task 10's full interface and the canvas already draws it (dragged
  node with its wires, the connect line, lit and hover ports), so Task 10 only produces it — cost:
  none; Task 10 checks it on a device.
- board units are dp, so the canvas scales the transform by density; texts are measured at 1 px per
  sp with the user's font scale and drawn inside the board transform (they zoom with the board),
  cached by kind and string across rebuilds; the dot grid is drawn in screen space as 2 dp dots in
  one drawRawPoints call — cost: none.
- pills widen to fit their text (minimum 32) because "720 ml/min" does not fit 32; labels are at
  most 120 units wide, one line, ellipsized, with the value line under the name — cost: none.
- the flow animation redraws the whole board at each of its 16 phases (about 27 redraws a second
  while something flows) instead of caching static layers; if Task 13's 100-element check janks,
  record the layers below and above the flow — cost: battery while a plan with flowing wires sits
  open.
- electricity_board_empty names the "+ Element" button, so Task 11's electricity_add_element must
  use the same word per locale (de "+ Element", fr "+ Élément", es/pt "+ Elemento", pl "+ Element",
  ru "+ Элемент", uk "+ Елемент") — cost: none if Task 11 follows it.
- the editor holds a plain remembered BoardTransform until Task 10 adds rememberSaveable and
  fitting; Step 5's look on a device moves to Task 13's device pass (no emulator image, see Task 8)
  — cost: a drawing fault surfaces later.

### Task 10

- inside a node a press goes to the nearer of a port and the node's centre, because the spec's 48 dp
  port targets would otherwise cover almost all of a 56 dp node at scale 1 and leave nothing to
  grab; extra test `inside a node a press nearer a port than the centre connects`, and the grab test
  presses within a port's reach — cost: a press just inside the rim between two ports may move
  instead of connect.
- outside wire mode a tap on a port selects the element it sits on (rim points are a float away from
  the node radius), and releasing back on the starting port cancels quietly; hover marks only a lit
  port — cost: none.
- a drag refusal reaches the same rejection line as a tap refusal through a new
  ElectricityEditorAction.Refused(reason) that sets state.rejection (test `a connection the board
  refused shows why and changes nothing`) — cost: one action the plan did not list.
- BoardInteraction.overlay(gesture) builds the overlay (pure, tested), so the pointer code only
  forwards; a dropped element stays drawn at its drop until the plan changes (the screen clears the
  overlay on each new plan), so it never snaps back for a frame while the view model's state arrives
  — cost: a drop that leaves the plan unchanged keeps a harmless overlay until the next gesture.
- boardGestures stays a plain Modifier and the screen passes rememberUpdatedState-reading lambdas;
  the transform saver stores three floats (x, y, scale), not two; fit and focus animate over 300 ms
  with FastOutSlowIn, focus keeps the zoom; the first-fit flag is saved but the handled fit count is
  not (a surviving view model keeps its count, a new one restarts at zero) — cost: none.
- Step 5's try on Android moves to Task 13's device pass (no emulator image) — cost: a gesture fault
  surfaces later.

### Task 11

- palette categories are segmented tabs (water.html), not the brief's headed grids; a typed search
  spans all categories and hides the tabs — the mockup shows tabs, and four headed grids make a tall
  sheet — cost if wrong: one more tap to reach another category.
- ElectricityEditorState carries `rules` (VM test added) — the element sheet's steppers need the
  overridden ranges and the state had none — cost if wrong: none known.
- strings beyond the brief's list: ten wire-colour names (swatch screen-reader labels; GRAY is
  "Default" and saves no colour), decrease/increase (stepper labels), no_parts_found — screen
  readers need names and an empty search needs a line — cost if wrong: thirteen more strings to
  translate.
- the problem count's "!" is a warning icon, not part of the string — keeps the plural clean in
  eight locales — cost if wrong: none.
- clockParts/startHourOf helpers; minutes round down with a 1e-6 epsilon (23.999 shows 23:59, 7+6/60
  shows 07:06) — matches the tests and float drift — cost if wrong: a minute off at the edges.
- the timer stepper is limited to 1..86 400 s in the sheet — the spec gives no timer range (§7.16
  says any finite length) — cost if wrong: a plan needing a timer over a day can't be built.
- label and number fields save on Done, on leaving the field, or when the sheet goes — one undo step
  per edit, not per keystroke — cost if wrong: an edit typed and abandoned by Back is still saved.
- the sheet sits only over the board (a BottomSheetScaffold inside the editor's Scaffold) — the
  strip and buttons stay visible as in the mockup — cost if wrong: less board height while a sheet
  is open.
- tapping a problem row closes the problems sheet and FocusProblem selects that element or wire, so
  its own sheet opens with its problems — the brief says the row closes the sheet; the VM (Task 6)
  selects what it focuses — cost if wrong: going back to the list takes the strip again.
- a tap on empty board closes the palette and problems sheets too — one way to dismiss any sheet —
  cost if wrong: none known.
- the palette stays closed after a drop; tap-to-place targets the middle of the board above the
  sheet and repeated taps stack parts on one spot — simplest predictable placement — cost if wrong:
  parts placed twice overlap until moved.
- no drop-target ring or "drop on the board" hint; a long press released without moving drops the
  part where the finger is — the ghost already shows where it goes — cost if wrong: a first-time
  drag is less guided.
- French copy uses plain spaces before ? and :, like most existing fr strings — consistency with the
  app — cost if wrong: typographic nit.
- Back closes an open sheet, then leaves wire mode, before it leaves the editor (BackHandler, as the
  raid list's selection mode does) — not in the brief; Back leaving the editor with a sheet open
  felt wrong — cost if wrong: one more Back press.
- the element sheet header shows the part's catalog name and live value; its label is edited in the
  field just below rather than repeated in the header — the brief's "name and label" is met by the
  header plus the field — cost if wrong: a labelled part's sheet title isn't its label.
- Step 5 (building a plan on Android) is deferred to Task 13's device pass, like Tasks 8 and 10 — no
  emulator image is installed and downloading one needs the owner's yes — cost if wrong: sheet
  layout bugs surface later.

### Task 12

- electricity_a11y_port takes four values ("%1$s, %2$s, %3$s, %4$s": element, socket, direction,
  free/wired), not the brief's three — the brief names four facts for three slots, and joining two
  in code isn't localizable — cost if wrong: none.
- port targets carry no problems; the element's own target reads them — a socket has no problems of
  its own — cost if wrong: none known.
- every semantics node is at least 48 dp square, otherwise the node's or socket's size at the
  current zoom — a reachable target at any zoom — cost if wrong: neighbouring sockets' nodes overlap
  at low zoom.
- element and pending-socket nodes report `selected`; a node in wire mode on the element body
  selects it, as a tap on the body does — mirrors the board — cost if wrong: none.
- in the side panel a palette drag keeps the panel open, during and after the drop — the board is in
  view beside it, unlike the phone sheet that hides on lift — cost if wrong: none known.
- the side panel has a close button reusing the existing "Dismiss" string — a panel needs a visible
  way out on tablets without Back — cost if wrong: none.
- Back now uses NavigationBackHandler (navigationevent-compose) instead of the deprecated
  BackHandler from Task 11 — no new deprecation warning; the raid list keeps its own — cost if
  wrong: none.
- the semantic targets are recomputed on each pan frame (the layer recomposes only when the set
  changes) — simplest correct derived set — cost if wrong: small per-frame allocations during a pan;
  Task 13 measures on device.

### Task 13

- Step 1 doc §10.2–§10.8 written; three KDoc section pointers fixed in the same Docs commit
  (Autosaver §10.3, Palette §10.6, ElementSettingsSpec §10.2) — Ruling: the Docs commit carries
  those three comment fixes beyond "just the doc" — they point at the sections the doc now has —
  cost if wrong: none.
- the whole-plan review runs now, before the device pass — the device steps wait on the owner, and
  the review needs no device — cost if wrong: fixes from the device pass get no fresh review.
