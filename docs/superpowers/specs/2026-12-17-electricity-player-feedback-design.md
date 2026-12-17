# Electricity planner: player feedback, batch 1

Approved by the owner on 2026-12-17 ("Tak, ruszaj"). Covers items 1, 4 and 2 of the owner's
list. Onboarding (item 3) and plan sync with the backend (item 5) get their own designs.

## Why

Players reported three things:

1. **The simulation panel scrolls as a whole.** On a phone the expanded panel is capped at
   420 dp and scrolls in one piece (`SimulationBottomBar` in `ElectricityEditorScreen.kt`), so
   the clock and the collapse chevron scroll away with the chart. With a chart the content is
   about 460 dp, so it scrolls on almost every phone. Players read the panel's moving header
   as the screen's top bar coming loose.
2. **Items that do not exist in the game clutter real electricity.** The Test Generator
   (`electric.generator.small`, admin only) and the Cable Tunnel (`electric.cabletunnel`,
   not obtainable) sit in Power next to real generators and routing.
3. **Power draw is hidden until a part is on the board.** The palette's bolt badge says a
   part needs power, not how much. Players want to see the draw before placing it.

## Goals

- The panel's clock, run controls and chevron never scroll. On a typical phone nothing in
  the panel scrolls.
- The two unobtainable items have their own palette category, last.
- Every palette tile that needs power shows its draw in rW next to the bolt.

## Non-goals

- Decorations (disco ball, neon signs, jukebox, Christmas lights) stay where they are: they
  exist in the game. The owner chose "only unobtainable items".
- No generation label for sources (a "+20" on generators). Possible later.
- No change to the engine, to saved plans or to search.

## Approaches

**Panel scroll**

1. **Pinned header, compact body** (picked). The clock row with the chevron and the controls
   row stay put; the rest scrolls only when it must. Rain moves into the controls row, which
   saves a row (~56 dp), so the panel fits in 420 dp on a typical phone.
2. No scroll, smaller chart. Still does not fit in landscape, so content would be cut.
3. The panel as a draggable bottom sheet. A large rewrite, and its drag competes with the
   board's gestures.

**Where the unobtainable items go**

1. **A fifth category, "Test", last** (picked). The segments take their natural width in a
   row that scrolls sideways: five equal segments do not fit a phone ("Consommateurs" and
   "Потребители" barely fit four).
2. A "Test, not in the game" section at the bottom of Power. Lighter, but not the separate
   category the player asked for.

**Power draw:** one sensible way, a pill "⚡ 5" in place of the bolt badge. A text line under
the name would take a third line in every tile.

## Design

### 1. Simulation panel

- `SimulationPanel` lays itself out as a pinned header over a body that scrolls on its own
  (`weight(1f, fill = false)` + `verticalScroll`). Callers stop scrolling it.
- **Header:**
  - row 1: the clock (time, sun or moon, day) and, on phones, the collapse chevron;
  - row 2: ↺, play or pause, step, then the rain label and switch at the end. The rain
    label and switch toggle together, as the whole row does today.
- **Body:** the speeds, the chart, the verdict, the last event with "Log".
- Same on the wide side panel, which loses its outer `verticalScroll`.

### 2. Test category

- `PaletteCategory.TEST`, after `WATER`. `Palette.kt` puts `electric.generator.small` and
  `electric.cabletunnel` there, checked before every other rule. The list is hand-kept: the
  catalog has no "obtainable" flag, and deriving one from `crafting` / `looting` would also
  catch real DLC and event items.
- The category row scrolls sideways when it does not fit; segments take their natural width.
- Under the Test tab's search field: one line, "Not obtainable in the game. For testing
  circuits."
- Strings in all eight locales: the category label and the line.
- The engine, saved plans and search are unchanged: an old plan with a Test Generator opens
  as before, and searching "test" finds it from any tab.

### 3. Power draw pill

- `PaletteEntry` gains `powerDraw: Int?`, the consumption in rW when the part needs power
  (`needsPower` becomes `powerDraw != null`).
- The badge becomes a pill at the icon's top end: bolt + number, `labelSmall`, on
  `tertiaryContainer`, as the badge is now. The lifted ghost tile shows it too.
- Screen readers hear "uses 5 rW" with the tile's name (a new string in eight locales;
  "rW" stays untranslated, as in `NodeValues.kt`).

## Constraints

- Shared Compose code: one change covers Android and iOS.
- Strings come from `SharedRes`, all eight locales.
- Composable parameters stay stable (memory: stable composable params).
- `docs/electricity-planner.md` §10.6 (palette) and §10.9 (panel) are updated with the change.

## Left to the builder

- Exact pill padding and size; it must not cover more of the icon than today's badge.
- Whether the category row scrolls the selected segment into view when it is restored.
