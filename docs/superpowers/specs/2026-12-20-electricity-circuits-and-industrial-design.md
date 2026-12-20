# Electricity planner: ready-made circuits and industrial item pipes — design

Status: approved by the owner · 2026-12-20 ("Go": write the plan as the mocks show it, circuits
in the palette, industrial starting with transport).

## Why

Two asks reached the owner:

1. **Ready-made circuits.** A player asked for basic, popular circuits they can drop into a plan
   instead of wiring them part by part.
2. **Industrial.** The owner wants conveyors and pipes that carry items, a way to choose what a
   pipe carries, test items in boxes to see a setup work, and items visibly flowing from one
   place to another.

The 2026-12-13 design listed industrial as a non-goal. This design replaces that line.

**Mockups** (the owner reviewed them before saying "Go"): the design canvas
https://claude.ai/artifact/2Sw8SM85gxTd6m6KqHNM31.

- Row A/B, circuits: A1 the palette's Circuits tab, A2 a circuit's preview, A3 the board after
  inserting, B a "new plan from a circuit" sheet (not chosen; see Approaches).
- Row I, industrial: I1 a board with pipes ("Przetapialnia": a box, a conveyor, a splitter and
  two furnaces), I2 the conveyor's filter, I3 test items in a box, I4 items flowing in the
  simulation.

Their copy is Polish placeholder text. Where this design and a mock differ, this design wins
(see "Mock corrections").

## Owner rulings

- **Mock first**, then plan. Mocks were made on 2026-12-20; the owner approved going ahead as
  they show, with these proposals:
  - circuits live in a palette tab (variant A);
  - industrial comes in two stages:
    - **stage 1, transport:** the Industrial Conveyor, Splitter, Combiner and Storage Adaptor,
      with boxes and furnaces as containers;
    - **stage 2:** smelting in furnaces, the Industrial Crafter and the Hopper.
- The engine stays faithful to the game (the 2026-12-13 ruling, approach A). It covers
  industrial too.

## Goals

**Circuits**

- **C1** A Circuits tab in the palette lists ready-made circuits: each card shows the name, one
  line on what it does and the part count.
- **C2** Tapping a circuit opens its preview: the circuit drawn, what it does, its parts with
  counts, and an Insert button.
- **C3** Insert adds all parts and wires as one undo step, next to the plan, and moves the view
  there.
- **C4** Every bundled circuit does in the engine what its description says, pinned by a test
  per circuit.

**Industrial, stage 1**

- **I1** The player places conveyors, industrial splitters and combiners, and containers fitted
  with a storage adaptor (boxes, furnaces), and joins them with pipes.
- **I2** The player chooses what a conveyor moves, as in the game:
  - a mode: Any, All or Except;
  - up to 30 items or categories;
  - for each, Max in destination, Buffer and Keep in source.
- **I3** The player puts test items into containers: any item, any amount, by stack. The
  contents are the simulation's start state and are saved with the plan.
- **I4** The simulation moves items as the game does: timing, amounts, splitting between
  destinations, filters and slot ranges. Power, Turn On and Turn Off, and the Filter Pass and
  Filter Fail outputs work with the rest of the circuit.
- **I5** The player sees items move:
  - item tokens travel along the pipes when a transfer happens;
  - containers show how full they are;
  - the log lists each conveyor run;
  - the forecast says when a source runs empty, a destination fills, or a filter limit stops
    a flow.
- **I6** An older app never damages an industrial plan. It refuses the plan with "update the
  app" instead of saving it without its industrial data.

## Non-goals

- **Stage 2 work:**
  - smelting and cooking, burning fuel and furnace output;
  - the Industrial Crafter and the Hopper;
  - the Electric Furnace (it needs power and smelting together).
- **Industrial details left out of stage 1:**
  - blueprint filters;
  - storage adaptor sorting;
  - more than one storage adaptor on a container;
  - containers with their own slot rules: lockers, drop boxes, vending machines and anything
    else not on the allow-list (B1).
- **Circuit features left out:**
  - circuits made, saved or shared by players;
  - a "new plan from a circuit" entry (mock B);
  - dragging a circuit from the palette onto the board (circuits insert by button);
  - moving a group of parts as one.
- **Unchanged from 2026-12-13:** base building, distances and pipe length.

## Anti-goals (failure even if it works)

- **A transfer disagrees with the game in a case players test**: the amounts per run behind a
  splitter, Max in destination, Buffer, Keep in source, All mode, a full destination. A wrong
  answer is worse than none.
- **A bundled circuit does not do what its card says.**
- **An older app (another device, through sync) silently drops filters or contents.**
- **Item tokens stutter the board**, or play when the player asked for reduced motion.
- **Plans without industrial parts change behaviour:** palette, wires or simulation.

## Constraints

- **The 2026-12-13 design still governs:**
  - data → domain → presentation;
  - shared Compose UI for Android and iOS;
  - strings in all eight locales;
  - state that changes every frame is read in layout or draw, never in composition;
  - game numbers in one place (`ElectricityRules`); Remote Config overrides were removed on
    2026-12-20 with every other parameter.
- **Engine conventions** are Plan 1's Global Constraints:
  - each rule key lives in `ElectricityRules.Default` with its doc section;
  - determinism: no randomness except `IoHost.random`;
  - game files stay out of the repo.
- **Sync passes plan JSON through untouched** (2026-12-18 design). New plan fields need no
  backend change. Older apps open a newer schema read-only (`NewerSchema`).
- **Room** is at version 38.
- **Sync caps a plan at 256 KiB.** A plan with 30 full large boxes stays far below that, but
  contents must be stored compactly (no default values written).
- **Catalog:**
  - `/items/io` already carries the industrial parts, hidden today. It has no containers.
  - thedome's items carry `storage` (`slots`, `storage_adaptor`, `adaptor_sockets`) and
    `stack_size`.
  - Nothing carries burnable or cookable data.
- **Game code** (`~/Development/rust-decompiled/258552-…/src`):
  - `IndustrialConveyor.cs` (`RunConveyor`, filters, `ConveyorMode`, `MaxStackSizePerMove`
    128, `MAX_FILTER_SIZE` 30);
  - `IOEntity.FindContainerSource`, the walk through pipes;
  - `IndustrialStorageAdaptor.cs` (slot ranges by parent, 1 rW, passthrough);
  - `BaseOven.cs` (`InputSlotRange`, `OutputSlotRange`, `ItemFilter`, `GetAllowedSlots`);
  - `IndustrialEntity.cs` (the job queue);
  - `ConVar/Server.cs` (`conveyorMoveFrequency` 5 s, `maxItemStacksMovedPerTickIndustrial`
    12, `industrialFrameBudgetMs`).

## Approaches

**Where circuits are offered**

1. **A palette tab (picked, the owner's choice).** It works in every plan, new or old, and it
   reuses the palette's sheet and side panel.
2. **The "New plan" sheet (mock B).** It helps only when starting a plan. It stays possible
   later, cheaply, from the same circuit list.
3. **A circuit library from the backend.** It adds an endpoint, moderation and translations on
   the server. Bundled circuits cannot break offline and are checked by tests. Rejected.

**How a circuit is defined:** one sensible way. Circuits are data bundled in shared code
(parts, positions, settings, wires by port name), with their names and descriptions in
`SharedRes`, like `DemoPlans.showcasePlan`.

**How a container sits on the board**

1. **The container and its adaptor are one node (picked).** The node shows the container's
   icon and carries the adaptor's ports. Players think of it as "a box with an adaptor", and the
   board stays small.
2. **Container and adaptor as two nodes** joined by a new kind of link. Closer to the game's
   parent and child, but it adds a link kind and a rule that an adaptor must sit on a
   container.
3. **An adaptor count setting on the container,** with the ports repeated per adaptor. It
   covers several adaptors but crowds the node. Deferred.

**Where container and item data come from**

1. **A new thedome endpoint (picked)**: containers with slots and sockets, and every item with
   stack size and categories, cached in Room like `/items/io`.
2. **Hand-kept tables in the app.** About 1450 items, and every patch would need an app
   release (anti-goal of 2026-12-13). Rejected.
3. **The Items tab's cached list.** It lacks stack sizes and is paged per query. Rejected.

**What a furnace accepts in stage 1**

1. **A short accept table per oven type in code (picked)**: fuel items, input items and output
   items. The catalog has no burnable or cookable data, and the lists are short. The slot
   ranges are rule keys; the lists change only when the game
   adds an ore, and stage 2 replaces them with catalog data.
2. **Burnable and cookable data scraped into the catalog.** That is right for stage 2, which
   needs it for smelting anyway; stage 2 decides.

**How items are shown moving**

1. **One token per transfer along the pipe, drawn in the board's draw phase and capped at high
   speeds (picked).**
2. **Flow dashes only,** as on wires. They do not show which items move.
3. **A separate animated view.** Scope creep. Rejected.

## Design

### A. Ready-made circuits

**A1. Definition.** `ElectricityCircuit`:

- a stable `id`;
- name and description as string resources;
- `parts`: short name, position relative to the circuit's top-left, settings;
- `wires`: from part index and output port name, to part index and input port name.

Version 1 bundles eleven circuits, eight for power and three for water (the water ones added
at the owner's request during execution):

| id | Name (en / pl) | Parts | What it does, as tested |
|---|---|---|---|
| `night_lights` | Night lights / Światła na noc | Large Solar Panel, Electrical Branch, Small Rechargeable Battery, Blocker, Ceiling Light ×2 (the owner's call: players use it most) | By day the panel charges the battery and the branch holds the blocker shut; after dark the lights run on the battery. Off at 14:00, on at 22:00. |
| `solar_battery` | Solar with a battery / Solar z baterią | Large Solar Panel ×2, Root Combiner, Medium Rechargeable Battery, Splitter, Ceiling Light ×2 | Two panels charge one battery; the lights stay on through the night. On at 23:00 and at 05:00. |
| `turret_defense` | Turrets on a battery / Turrety na baterii | Wind Turbine, Large Rechargeable Battery, Electrical Branch (25), SAM Site, Splitter, Auto Turret ×2 | A wind turbine keeps a large battery charged; the branch feeds the SAM site its 25 rW and the splitter the two turrets. All three powered after ten minutes. |
| `hbhf_alarm` | HBHF alarm / Alarm HBHF | Large Solar Panel, Small Rechargeable Battery, HBHF Sensor, Siren Light | The siren lights when someone comes near. Off; on once the sensor is triggered. |
| `pad_trap` | Pressure pad trap / Pułapka z płytką | Small Generator (on), Pressure Pad, Tesla Coil | The tesla coil fires while someone stands on the pad. Off; on while the pad is pressed. |
| `button_toggle` | One button, on and off / Jeden przycisk: włącz i wyłącz | Small Generator (on), Splitter, Button, Memory Cell, Ceiling Light | Each press switches the light on or off. A press turns it on, the next turns it off. |
| `timer_light` | Light on a timer / Światło na czas | Small Generator (on), Splitter, Button, Timer (30 s), Ceiling Light | A press lights the lamp for 30 seconds. On after a press, off 31 s later. |
| `smart_lights` | Lights on a smart switch / Światła na Smart Switch | Large Solar Panel, Medium Rechargeable Battery, Smart Switch, Splitter, Ceiling Light ×3 | Turn the lights on from the Rust+ app. Off; on once the switch is toggled. |
| `farm_sprinklers` | Farm sprinklers / Zraszacze na farmę | Large Water Catcher (half full), Fluid Splitter, Sprinkler ×3 | A water catcher feeds three sprinklers, no power needed. All three spray after 10 s. |
| `sea_water` | Fresh water from the sea / Słodka woda z morza | Small Generator (on), Splitter, Water Pump (salt water), Powered Water Purifier, Water Barrel | The pump draws salt water, the purifier makes it fresh, the barrel stores it. Fresh water in the barrel after 5 min. |
| `sprinkler_switch` | Sprinklers on a switch / Zraszacze na przełącznik | Small Generator (on), Switch, Water Barrel (full), Fluid Switch, Sprinkler ×2 | The switch opens the fluid switch. Dry before the switch, both spray 3 s after. |

- The plan fixes positions, wire lists and settings.
- If the engine contradicts a claim, the circuit is fixed, not the test.

**A2. Circuits tab.**

- **Placement:** the first tab, before Power (as A1), shown only in edit mode, as the palette
  is today.
- **Cards:**
  - up to four distinct part icons;
  - the name;
  - one line on what it does;
  - "N parts".
- **Hint under the search field:** "Ready, wired circuits. Tap one to see what it does." The
  mock's "hold to drag" goes: dragging is a non-goal.
- **Search:** while the Circuits tab is open, search matches circuit names. The part tabs keep
  today's part search.
- **Missing parts:** a circuit whose parts are not all in the cached catalog shows "1 part
  missing" on its card.

**A3. Preview.** It replaces the palette's content: the bottom sheet on phones, the side panel
on wide screens. It holds:

- a back arrow and the circuit's name;
- the circuit drawn read-only with the board's own drawing, fitted;
- "What it does";
- the parts with counts and power draw. Parts missing from the catalog are greyed with "not in
  the catalog";
- the "Insert into the plan" button, with the line "Lands next to your plan, wired. Undo takes
  it back in one step."

**A4. Insert.**

- **Placement:** the circuit's top-left goes one node gap to the right of the plan's right edge,
  level with the plan's top. On an empty plan it goes at the origin.
- **Ids and wiring:**
  - new ids continue the plan's `e` and `w` sequences;
  - wires go through `PlanEdits.connect`;
  - settings come from the circuit, else from `ElementSettingsSpec` defaults.
- **Missing parts:** a part not in the catalog is left out with its wires, as
  `showcasePlan` does.
- **Undo and simulation:**
  - the insert is one undo step;
  - simulation mode does not offer it, as it does not offer adding a part (3b ruling 4).
- **Afterwards:**
  - the palette closes;
  - the view fits the inserted parts;
  - a snackbar says "Inserted "Night lights": 6 parts, 6 wires", with Undo. With parts left
    out, it says how many.
- **No group selection:** the inserted parts are not selected as a group. Group moves are a
  non-goal; the fitted view shows what was added.

**A5. Analytics.** One event per insert, carrying the circuit id. The name is the builder's.

**A6. Strings** in eight locales:

- the tab label and the hint;
- the preview's labels and button;
- the snackbar;
- "N parts" and "N parts missing", as plurals;
- each circuit's name and description.

### B. Industrial, stage 1: transport

**B1. Catalog**

- **Parts unhidden:** `industrial.conveyor`, `industrial.splitter` and `industrial.combiner`,
  with their ports from `/items/io`. `storageadaptor` stays out of the palette: it is part of a
  container node.
- **thedome** adds `GET /items/storage` *(my call on the name)*, unpaged, with the same
  language fallback and cache headers as `/items/io`:
  - `containers`: every item whose `storage.storage_adaptor` is true. Each has `id`,
    `short_name`, the localized `name`, `image`, `slots` and `adaptor_sockets`.
  - `items`: every item, with `id`, `short_name`, the localized `name`, `image`, `stack_size`
    and `categories`.
- **App cache:**
  - both lists go into Room, migration 38 → 39, and refresh with the io catalog when the
    planner opens online;
  - until both have downloaded once, the Industrial tab shows the offline empty state with
    retry, as the planner does today.
- **Allow-list:** the containers offered in stage 1 are hand-kept in the app. Each entry is a
  container whose rules the engine models, documented with the game rule behind it:
  - plain storage, which takes any item in any slot (wood storage box, large wood box, and
    others the builder verifies);
  - furnace and large furnace, by `BaseOven`'s slot ranges and the accept table (B3).
  - Every other adaptor container stays hidden.

**B2. Plan model**

- **Pipes:** wires of kind `INDUSTRIAL`. `PlanEdits.connect` already wires by kind.
- **New `ElementSettings` fields,** each optional and omitted when empty:
  - **`conveyor`:**
    - `mode`: `ANY`, `ALL` or `EXCEPT`;
    - `filters`: at most 30. Each holds exactly one of `item` (a short name) or `category`
      (the game's `ItemCategory` name), plus `maxInDestination`, `buffer` and `keepInSource`.
      Each is 0 by default, meaning no limit, and is clamped as the game clamps it.
  - **`contents`:** a list of `{slot, item, amount}`, the container's start contents. Slots
    lie within the container's slot count, and amounts within the item's stack size.
- **Schema:** `CURRENT_SCHEMA` becomes 2.
  - A plan is written as schema 2 when it holds an industrial part, a pipe or industrial
    settings, decided from the plan alone. Industrial parts are the conveyor, the splitter,
    the combiner and the allow-listed containers. Every other plan is still written as 1, so
    older apps keep opening it.
  - Older apps open schema 2 read-only with "update the app" and never save it without its
    industrial data.

**B3. Engine** (`data/electricity/engine`), ported member by member and documented in a new
doc §11 "Industrial", with the protocol of Plan 1's component tasks:

- **`IndustrialConveyor`:**
  - 1 rW from Power In; the On flag from power, Turn On and Turn Off, as the game sets it;
    Passthrough;
  - while on, a move scheduled every `conveyorMoveFrequency` (`InvokeRandomized(…, 5, 5,
    2.5)`). Its random spread comes from `FacepunchBehaviour`, which is not decompiled yet. If
    the builder finds it, the spread is drawn from `IoHost.random`. If not, moves run every 5 s
    exactly, as the engine already treats the battery's and the windmill's `InvokeRandomized`,
    marked medium confidence in doc §11;
  - `RunConveyor`:
    - sources and destinations found through pipes;
    - the filter pass list by mode;
    - per destination, each passing stack moves `Min(MaxStackSizePerMove, stack size) /
      destination count`, limited by Max in destination, Buffer and Keep in source;
    - All mode and the active buffers;
    - slot ranges, stacking and refusals;
  - the Filter Pass and Filter Fail outputs (`UpdateFilterPassthroughs`).
- **`FindContainerSource`:** the walk through splitters, combiners and adaptors, stopping at
  conveyors; depth 32, at most 32 storages, each storage at most twice.
- **Industrial Splitter and Combiner:** plain IO entities with industrial slots, as in the
  game. Their only behaviour is being walked through.
- **The container node:**
  - an `IndustrialStorageAdaptor` part: 1 rW, Passthrough, slot ranges by the parent's type;
  - over an item container: slots, stacking by stack size, and acceptance. Plain storage takes
    anything. Ovens follow `GetAllowedSlots` with the accept table:
    - furnaces: Wood as fuel, Metal Ore, Sulfur Ore and High Quality Metal Ore as input;
      Metal Fragments, Sulfur, High Quality Metal and Charcoal as output;
    - slot ranges as rule keys, the lists in code (Approaches).
- **The industrial job queue** (`IndustrialEntity.Queue`) runs every queued conveyor once per
  frame, in the order the game runs it relative to the IO queues (the builder confirms the
  order and documents it).
  - The game splits a long transfer across frames when it exceeds `industrialFrameBudgetMs`.
    That is server load, not a rule, so the planner never splits. This is a documented planner
    choice.
- **The 12-stack cap:** as decompiled, the counter checked against
  `maxItemStacksMovedPerTickIndustrial` resets for each item, so the cap never binds. The port
  keeps that and pins it with a test; doc §11 says so.
- **Item facts** (stack size, categories) come from the cached item list, handed to the
  simulation with the catalog.
- **Events:**
  - one per item moved (item, amount, from, to, conveyor);
  - a container became full or empty;
  - a filter's Max in destination was reached.
- **Readings:** each container's contents and fill (slots used of slots).
- **Forecast:** the 24-hour run also records the first time each container empties or fills
  and each Max is reached.
- **Rules:** these go into `ElectricityRules` under `RuleKeys`:
  - `MaxStackSizePerMove`, `MAX_FILTER_SIZE`, `conveyorMoveFrequency` and
    `maxItemStacksMovedPerTickIndustrial`;
  - the oven slot ranges (the accept lists stay in code).
  - The adaptor's 1 rW is `IOEntity`'s default consumption, which the catalog already carries
    as it does every part's, so it needs no key (corrected while planning).
- **Budget:** a 100-element plan with ten conveyors and full boxes forecasts 24 hours within
  the existing forecast budget. The forecast-speed test grows that case.

**B4. Editor**

- **Palette:** a new category, Industrial, after Water and before Test. It holds the conveyor,
  the splitter, the combiner and the allow-listed containers. Its tab ships once the in-game
  check passes (B6).
- **Board:**
  - industrial ports are orange hexagons. Their shape and colour differ from power squares,
    water circles and signal diamonds;
  - pipes are thick copper lines, like water pipes, with flow dashes while the last run moved
    something.
- **Container node:**
  - the container's icon and name;
  - a fill ring (slots used of slots) where batteries show charge;
  - the adaptor's ports.
- **Conveyor sheet ("What goes down the pipe"):**
  - the mode as a segmented control, with one line explaining it;
  - one row per filter: icon, item or category, the three limits ("0 means no limit"), and
    remove;
  - "Add item or category": a search over the item list plus the categories;
  - a "2 of 30" counter.
- **Tapping a pipe:**
  - a chip on the pipe names what flows: the filter of the nearest conveyor upstream, found by
    walking back through splitters and combiners;
  - its "Change" opens that conveyor's sheet;
  - with no conveyor upstream: "Nothing moves here without a conveyor."
- **Container sheet:**
  - a slot grid with item icons and amounts;
  - "Add items": a search over the item list, recent picks, an amount stepper and the chips
    100, One stack and Fill;
  - items go stack by stack into the first free slots the container accepts. A furnace refuses
    Stones with a one-line reason;
  - Clear;
  - the line "This is the simulation's start state. Reset goes back to it.";
  - edits are plan edits, with undo and autosave;
  - furnaces add: "Furnaces do not smelt in this version."
- **Problems** (edit mode): a conveyor with nothing to pull from, or with nowhere to put, plus
  any other state the game code treats as not working. The builder lists them.
- **Accessibility:**
  - ports, pipes and containers have labels, e.g. "Large Wood Box, 4 of 48 slots";
  - no state is shown only by tokens.

**B5. Simulation**

- **Container sheet:** live contents, read-only.
- **Item tokens:**
  - each transfer sends one token (the item's icon) along the pipe path: from the source
    container through the conveyor and any splitters to the destination;
  - at speeds where transfers outpace the tokens, only a few per pipe are in flight; the rest
    are counted, not drawn;
  - with reduced motion, no tokens: counts and the log only;
  - tokens are drawn in the draw phase from the frame clock.
- **Node readings:**
  - containers show their fill;
  - conveyors show what they moved last run, or why they are idle: no power, off, nothing
    matches, destination full, Max reached.
- **Log:** one entry per conveyor run, e.g. "12:01 · Conveyor: 256 × Metal Ore, 128 × Sulfur
  Ore".
- **Verdict:** when the plan has no battery or water verdict, the panel names the earliest
  industrial event, e.g. "The furnaces reach their 1000 Metal Ore limit at 12:03" or "The box
  runs empty at 12:20". The builder sets the precedence when both kinds exist.

**B6. Rollout**

- **No flag** (owner, 2026-12-20: every Remote Config parameter was removed, none is needed).
  Industrial 1 added `ELECTRICITY_INDUSTRIAL_ENABLED`, default off; it went with the rest.
  Plans that hold industrial parts open and simulate in every build.
- **The in-game check (release gate),** as for electricity:
  - doc §11 gets reference industrial circuits with expected counts: box to box; a splitter to
    two furnaces; Max in destination; Buffer; All mode; Filter Pass and Fail;
  - the owner builds them in game before Industrial 2's tab ships.
- **Circuits** need no gate: they only insert parts the planner already has.

**B7. Stage 2, an outline only** (its own design once stage 1 ships):

- smelting, which needs burnable and cookable data in the catalog;
- the Industrial Crafter, the Hopper and the Electric Furnace. The Electric Furnace (the
  owner asked, 2026-12-20) already takes power (3 rW). The catalog lists only its Power In,
  so its pipe ports need catalog data first: the game's furnace takes pipes into its input
  slots and out of its output slots, and cooks only while powered;
- several adaptors on one container;
- lockers and drop boxes.

## Plans

1. **Circuits:** `docs/superpowers/plans/2026-12-20-electricity-circuits.md`. Independent; it
   can run now.
2. **Industrial 1, data and engine:**
   `docs/superpowers/plans/2026-12-20-electricity-industrial-1-engine.md`. It covers:
   - the thedome endpoint;
   - the catalog cache;
   - the plan model and the schema rule;
   - the engine and doc §11;
   - the reference circuits;
   - the flag key (removed on 2026-12-20, see B6).
3. **Industrial 2, editor and simulation:** written once Industrial 1 lands, from its real
   API, as 3b followed 3a.

## Mock corrections

- **I2's "at most 12 stacks at once"** goes: in this build the cap never binds (B3).
- **I4's "every 5 s, up to 12 stacks"** becomes "every 5 s".
- **I2's "Partia" (Buffer)** means the conveyor waits until the source holds Buffer (plus Keep
  in source) of the item, then moves exactly that much over the next runs.
- **A1's "hold to drag"** goes, and **A3's group box** becomes a fitted view (A4).
- **A1's card list** becomes the table in A1 above.

## Left to the builder

- **Game rules:** every rule, the update and queue order, and the oven slot counts, from the
  game code and cited in doc §11.
- **Clamps:** the limit clamps, from the filter RPC.
- **Data shapes:** the exact endpoint, the Room tables and the JSON field names.
- **Lists:** the allow-list of plain containers, each checked against the game.
- **Item facts:**
  - an item without a stack size counts as stack size 1;
  - a category filter matches the game's single `ItemDefinition.category`. The builder checks
    that thedome's `categories` give that category. Where they cannot, category filters wait
    and filters take items only, and doc §11 says so.
- **Board details:** token speed and size, pipe width, and the hexagon's size, within the
  board's existing port and wire rules.
- **Events:** names and parameters for the analytics event and the engine events.
- **Copy:** in PRODUCT.md's voice, in all locales.

## Verification

- **Circuits:**
  - a test per circuit runs its claim in the engine;
  - a test inserts each circuit into an empty plan and into a plan with parts, and checks the
    ids, the wires, the placement, one undo step, and a missing part left out with its wires.
- **Engine:** golden tests per Plan 1's protocol. The composite cases are:
  - box to box with Any;
  - a splitter to two furnaces (the per-destination amounts);
  - Max in destination stopping a flow;
  - Buffer and Keep in source;
  - All mode;
  - Except mode;
  - a full destination;
  - a furnace refusing Stones;
  - Turn On and Turn Off;
  - Filter Pass and Fail;
  - a replay after a day equal to the live run.
- **Schema:**
  - a plan with industrial parts encodes as 2, one without as 1;
  - a schema 2 plan decodes in this app;
  - the 1-schema app's decoder refuses schema 2 (the existing `NewerSchema` path).
- **Backend:** endpoint tests: language, the storage filter, stack sizes, cache headers.
- **On devices** (Industrial 2):
  1. Build the I1 board, set the filter and fill the box.
  2. Simulate and watch the tokens.
  3. Check the verdict.
  4. Check reduced motion.
- **In game:** the reference circuits of B6, before the Industrial tab ships.

## Calls I made (for the owner to check)

- **Circuits:**
  - the tab comes first;
  - circuits insert by button only, next to the plan, with the view fitted and no group
    selection;
  - the eight circuits and their parts.
- **Containers:**
  - one node per container with its adaptor;
  - one adaptor per container;
  - containers on an allow-list;
  - the Electric Furnace waits for stage 2.
- **Furnaces in stage 1** hold items but do not smelt, and say so.
- **The endpoint:** `GET /items/storage` with containers and items.
- **The schema:** schema 2 only for plans that hold industrial parts.
- **No flag:** the Industrial tab ships only after the in-game check (the owner removed every
  Remote Config parameter on 2026-12-20).
- **Item tokens** are capped at high speeds and off with reduced motion.
