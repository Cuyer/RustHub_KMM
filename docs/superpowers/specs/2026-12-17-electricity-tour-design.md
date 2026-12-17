# Electricity planner: a guided tour

Approved by the owner on 2026-12-17 ("Rób przewodnik Reveal"), on the design given in the
first answer of that session: a Reveal tour on the first editor visit, a short second one on
the first simulation, once per install, replayable from the plan menu, in eight languages.
Details marked *(my call)* are mine.

## Why

The owner asked for a proper onboarding for the planner: what is where and how it works.
The editor's controls (the palette and wire buttons, the summary strip, ▶) say little on
their own, and simulation mode adds a panel of its own.

## Approaches

1. **Reveal** (`com.svenjacobs.reveal:reveal-core` 5.2.3, MIT, picked by the owner). Compose
   Multiplatform 1.12.2 and Kotlin 2.4.21, as this app; Android and iOS; it dims the screen
   around the highlighted control and draws our own card next to it, in a popup over the
   window.
2. Material 3 rich tooltips with our own sequencing. No dependency, but no dimmed spotlight,
   and the owner asked for a library.
3. Lumen or compose-waypoint. Younger (90 and 59 stars, beta and 0.1.0); Reveal has 631 stars
   and releases monthly.

## What the player gets

**Editor tour**, the first time any plan opens in the editor, once the catalog is there,
with no sheet open and no simulation running:

1. **Add parts** (the palette button): "Add parts here. Tap one to place it in the middle, or
   hold it and drag it onto the board."
2. **Wires** (the wire button): "Wire mode: tap an output, then an input, to connect them."
3. **Summary** (the strip under the board): "Power made and used, and any problems. Tap the
   clock to set the start time."
4. **Simulate** (▶ in the top bar): "Run the circuit through the day and night."

**Simulation tour**, the first time a simulation starts:

1. **Speed** (the speed buttons): "How fast game time runs."
2. **Chart** (the chart), only when the plan has a battery or a water store: "Batteries and
   water: the last 12 hours, and a forecast of the next 12."
3. **Collapse** (the chevron), only on phones: "Fold the panel to see more of the board."

**Each step** dims everything but its control and shows a card beside it: the text, "Skip"
and "Next" ("Done" on the last step). A tap on the dimmed area or on the control itself is
"Next". A step whose control is not on screen is left out. *(my call)*

**Once per install:** each tour is marked seen in the user preferences when it starts, so a
tour cut short by leaving the screen does not come back. *(my call: marking at the end would
replay a tour the player already sat through half of.)*

**Replay:** the plan menu gets "Show guide", which runs the editor tour again.

**Never during automated runs** (`isAutomatedRun()`), so store screenshots and benchmark
journeys see no overlay. *(my call)*

**Analytics:** `electricity_tour_finished` with `tour` (`editor` / `simulation`) and
`skipped` (true / false). *(my call)*

## How

- **Dependency:** `reveal-core` 5.2.3 in `gradle/libs.versions.toml`, `commonMain` of
  `:shared`. It is Kotlin, so the iOS framework carries it; no Swift package.
- **Preferences:** two booleans in `UserPreferencesProto` (`electricity_editor_tour_seen`,
  `electricity_simulation_tour_seen`, proto numbers 18 and 19), surfaced through
  `UserPreferencesRepository` with use cases to observe and set them, as `BaseSegment` is.
- **View model:** `ElectricityEditorState.tour: TourRequest?` says which tour to run now; the
  view model raises it when its conditions hold and the flag is unset, marks the flag, and
  clears it on `TourFinished(skipped)`. "Show guide" raises the editor tour regardless.
- **Screen:** one `Reveal` around the editor; its `RevealState` reaches the controls through
  a composition local, and each control adds `Modifier.revealable(step, state)`. The screen
  walks the tour's steps with `tryReveal`, so a missing control is skipped.
- **Strings:** every step text, "Skip", "Next", "Done" and "Show guide" in all eight locales.

## Non-goals

- No tour on the plans list or in the palette sheet.
- No per-step analytics.
- No server-side flag; the tours are per install.

## Constraints

- Shared Compose code only; strings from `SharedRes`; stable composable parameters.
- Reveal says its non-Android targets are less tested, so the tour is checked on the iOS
  simulator before release.
- `docs/electricity-planner.md` gets a section for the tour.

## Left to the builder

- The card's exact look (a `Surface` in the app's shapes and colours) and its placement
  (above or below the control, whichever has room).
- The short delay before the editor tour starts, so it does not run during the screen's
  enter animation.
