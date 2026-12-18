# Electricity and water planner (Base tab): design

Status: approved by the owner · 2026-12-13

## Why

Rust players wire turrets, lights, sensors, batteries, solar panels and water pumps in their
bases. Mistakes show up in game, usually at night, when a battery runs dry or a turret gets
too little power. Fixing them costs components and time. The owner wants players to plan the
layout in RustHub first. Players should connect elements interactively by drag and drop, see
clean wiring, and watch consumption recalculate as they build, water included.

The only comparable tool found is Rustrician.io, a desktop-first web simulator. No mobile
Rust app does this. RustHub already has two things to build on:

- **The item catalog.** Its backend copy holds each item's power and fluid ports (`io`).
- **Farming.** It is an offline calculator whose rules come from the game's own code.

**Owner rulings in this conversation:**

- **The simulation runs in time.** It has:
  - a game clock with day and night;
  - timers counting and memory cells holding state;
  - batteries charging and draining;
  - solar output following the time of day;
  - sensors the player triggers;
  - switches toggled live.
- **The engine is faithful to the game** (approach A below), even where that costs more
  work.
- **The board looks like the game.** Elements are round item icons, joined by coloured,
  slightly sagging wires like the in-game wire tool. Every wire also shows its power value.
- **The simulation controls sit in a collapsible panel.**
  - **Expanded:** a bottom sheet holding:
    - the clock;
    - pause and step;
    - speeds 1×, 10×, 60× and 1 h/s;
    - a 24-hour battery chart, past solid and forecast dashed;
    - a verdict such as "the battery lasts until morning";
    - the last log entry.
  - **Collapsed:** a floating capsule.
- **Sharing is a link plus an image.**
- **The planner is free with ads**, like Farming. Pro removes the ads.
- **A Base tab ("Baza") replaces Farming in the bottom bar.** It has an Electricity |
  Farming switch.
- **Water is in the first version.**
- **A sprinkler needs only water, no power.** When the pump feeding it loses power, the pump
  stops and the sprinklers behind it stop with it.
- **The owner checks reference circuits in game before release.** The release waits for that
  check (see Verification).
- **One interstitial ad unit serves the whole app.** The planner uses it too.
- **No privacy policy or store declaration update** for shared plans.
- **Downloading the game file for decompiling is approved** (§3).

**Mockups the owner chose from** are in `docs/superpowers/specs/2026-12-13-electricity-planner/`.
They are HTML fragments; open them in a browser.

- `editor-style.html`: variant C, with the numbers from variant A.
- `sim-mode.html`: variant 1 shows the expanded panel, variant 2 the collapsed capsule.
- `nav-entry.html`: variant B, the Base tab with the switch.
- `water.html`: a plan with water, and the element palette.

Their copy is Polish placeholder text. Real copy comes from string resources in all locales.

## Goals

- **G1 Board editor.** Place elements from a palette, move them by dragging, and connect
  ports by dragging a wire between them. The board pans and zooms, with undo and redo. Power
  wires take the in-game wire colours; water pipes are thicker and blue.
- **G2 Live numbers while editing.**
  - Every wire shows what flows through it (power in rW, water as a rate).
  - Every element shows what it gets.
  - Problems, such as an underpowered consumer or an unconnected input, are marked on the
    element.
  - A strip under the board sums up time, power balance, water balance, battery level and
    the problem count.
- **G3 Time simulation faithful to the game.** It covers every component with its own
  behaviour in the game (§3) and uses the collapsible panel above. Sensors and switches are
  triggered by tap.
- **G4 Water** on the same board and in the same clock: pumps, catchers, containers, fluid
  splitters, the fluid switch, purifiers and sprinklers.
- **G5 Plans are saved on the phone**, as many as the player wants, and work offline.
- **G6 Sharing.** An image shows the plan with its list of elements. A link gives the
  recipient their own copy.
- **G7 A Base tab** with the Electricity | Farming switch replaces the Farming tab.
- **G8 Ads like Farming.** An interstitial shows when the player leaves the planner after
  real work, paced by Remote Config. Pro shows no ads.
- **G9 Number changes in game patches need no app release.** Component numbers come from the
  catalog; the remaining parameters can be overridden from Remote Config.
- **G10 Phones and tablets, Android and iOS,** from the same Compose code. Tablets get a
  larger board with a side panel.

## Non-goals

- **Industrial:** conveyors, storage adaptors and the like.
- **Plants.** Water stops at the sprinkler. The planner does not model planters, growth or
  Farming genetics.
- **Accounts and sync.** Plans live on the phone; a link is the only way to move one.
  (Superseded on 2026-12-18: plans now sync with the account; see
  `docs/superpowers/specs/2026-12-18-electricity-plan-sync-design.md`.)
- **Live collaboration.** A shared link is a snapshot copy, not a shared document.
- **Revoking a shared link** in v1.
- **Base building.** There are no walls, foundations, distances or wire length limits; the
  board is a schematic.
- **Server-specific settings** such as a custom day length. The planner uses the default
  cycle.
- **Rust+ pairing** with real smart devices.
- **Links that open the app directly** (App Links, Universal Links). The link opens
  rusthub.me, and a button there opens the app.
- **A web editor.**

## Anti-goals (failure even if it works)

- **The simulation disagrees with the game in a case players test.** Examples:
  - branch and splitter rounding;
  - root combiner rules;
  - batteries overnight;
  - memory cell and logic loops;
  - a pump losing power.

  A wrong answer is worse than none. This is why the owner chose approach A.
- **The board stutters on a mid-range phone** with a plan of about 100 elements, whether
  dragging, panning or with the flow animation running.
- **Farming changes behaviour**: its tab content, clones, interstitial pacing or analytics
  names.
- **The share endpoint becomes free hosting** for arbitrary images or text.
- **Ads interrupt the work**: an interstitial while editing or simulating, or when the
  player opens the planner.
- **A number change in a game patch needs an app release.**

## Constraints

- **Project rules** (CLAUDE.md):
  - data → domain → presentation layering;
  - a ViewModel + State + Action per screen, on `BaseViewModel`;
  - strings only from `SharedRes` through `StringProvider`, in all eight locales, with
    literal UTF-8 and plurals in `plurals.xml`;
  - commit prefixes.
- **The UI is Compose Multiplatform** in `shared/.../ui/`, shared by Android and iOS.
  `iosApp` holds Swift bridges only. The versions are Kotlin 2.5.0 and Compose
  Multiplatform 1.13.0.
- **Farming is the pattern to mirror:**
  - rules in `domain/model/farming/GeneticsRules.kt`;
  - the solver in `data/farming/`;
  - use cases in `domain/usecase/farming/`;
  - local data in `data/local/farming/`;
  - the ViewModel in `presentation/features/farming/`;
  - the screen in `ui/feature/farming/FarmingScreen.kt`;
  - mechanics documented with sources in `docs/farming-calculator.md`.
- **Room** is at version 36. This work adds version 37 with a hand-written migration.
- **The bottom bar** holds five keys: Servers, Items, Monuments, Raids and Farming. The
  baseline profile journeys also use `TestTags.NAV_FARMING`
  (`baselineprofile/.../Journeys.kt`, `MainJourneysBaselineProfile.kt`).
- **Deep links** are `rusthub://open/...`.
  - `NotificationDeepLink` parses them; `IosDeepLinkBridge` and `NotificationIntentHandler`
    feed them in.
  - There are no App Links (the Android manifest has only the custom scheme) and no iOS
    associated domains.
- **Sharing** is `ShareHandler.share(text)` today: text only, on both platforms.
- **Ads:**
  - One global banner sits above the bottom bar (`AdPlacement.BANNER`).
  - Farming's interstitial is `AdPlacement.FARMING_RESULT`. It is run by
    `FarmingInterstitialController` with `FarmingInterstitialPolicy` and
    `FarmingInterstitialPacingStorage`, uses the Remote Config keys `ADS_FARMING_*`, and is
    triggered from `NavigationRoot` when the user leaves Farming.
- **Backend (thedome):** Ktor and Mongo, with the App Check plugin and an origin guard.
  - Items carry `io` = `{types, consumption {type, value, unit}, generation {…},
    connections [{type, direction, name}]}`.
  - `io` is scraped from rusthelp and is not translated per locale.
  - `io` is missing from `ItemSummary` and from the app's DTOs.
  - Item images live in the Mongo `images` collection, optionally redirected to an R2 CDN
    (`IMAGE_CDN_BASE_URL`).
- **Website:** React Router 7 with server rendering on Cloudflare Workers (`ssr: true`).
  Routes are in `app/routes.ts`.
- **Game code:**
  - The catalog has ports and power numbers only.
  - Everything else comes from the game's decompiled `Assembly-CSharp`: component
    behaviour, battery capacity and maximum output, timer defaults, pump rate, container
    capacity, the solar curve and update intervals.
  - Farming cited Ailtop/RustDocuments, last updated 2023-11-25. That is too old to trust
    for electricity and water.
- **Performance rule** from the Compose audit: state that changes every frame is read in
  layout or draw, never in composition.

## Approaches

**A. Faithful to the game (chosen by the owner).**

- A pure Kotlin engine in shared code replays the game's own update model.
- A change at an input is queued and spreads in the game's order, through per-type rules
  taken from the decompiled code.
- Timed behaviour (batteries, solar, timers, pumps, containers) advances on the game's own
  intervals.
- Fast-forward and the forecast run the same engine ahead in the background.
- **Cost:** the most work, both in the engine and in a test corpus checked against the
  game code.
- **Gain:** it gets the hard cases right (loops, latches, rounding, update order). Those are
  what players use a time simulation to check.

**B. Simplified model.**

- After every change, power and water are solved as a flow balance.
- Time then jumps from event to event (a timer fires, dawn, a battery runs empty), with
  battery and container levels changing linearly in between.
- **Gain:** quicker to build and to fast-forward.
- **Cost:** it diverges from the game exactly in loops, latched memory cells, splitter and
  branch rounding, and update order.
- **Rejected:** it breaks the first anti-goal.

**Dropped early:** embedding an existing web simulator in a WebView. It is not ours, does
not work offline and cannot match the board style.

## Design

### 1. Component catalog

- **Backend:** a new endpoint returns every item with non-empty `io`: id, short name,
  localized name, image, categories and `io`.
  - Language works as on the items endpoints, with English fallback.
  - It is one response of a few hundred items at most, with no paging. *(my call)*
- **App:** the response is cached in Room, in a new table added by the same migration, and
  refreshed when the planner opens online. *(my call)*
  - The planner needs one successful download.
  - Until then, the Electricity list shows an offline empty state with a retry button, as
    other tabs do.
- **Behaviour per type** is coded in the app (§3), keyed by the item's short name.
  - A catalog item with `io` but no coded behaviour acts as a generic consumer or source,
    using the catalog's numbers.
  - Items whose behaviour the planner cannot honour (industrial) are hidden from the
    palette.
- **Parameters the catalog lacks** live in one `ElectricityRules` object, like
  `GeneticsRules`. Its defaults come from the game code, and an optional Remote Config JSON
  (`ELECTRICITY_RULES`) can override them. *(my call)*

### 2. Plan model and storage

- **A plan** has:
  - an id (UUID) and a name;
  - timestamps and a schema version;
  - elements and wires;
  - the simulation's start time.
- **An element** has:
  - an id, the item's short name and a board position;
  - its type's settings: branch amount, timer length, counter target, RF frequency, switch
    or button state, the pump's water source (fresh or salt), wind level and label.
- **A wire** has:
  - a source (element and output port) and a target (element and input port);
  - a kind (power or water);
  - a colour (power only).

  Ports are referenced by the catalog's port name, which is English and not localized, so
  a reordered catalog does not rewire plans. Each port takes one wire, as in the game.
  Wires are drawn as automatic sagging curves, with no manual bend points in v1. *(my call)*
- **Storage:** a Room table with one row per plan.
  - The plan is stored as versioned JSON (kotlinx.serialization), plus columns for the list
    (name, last change, element count, imported flag).
  - Migration 36 → 37 adds this table and the catalog table.
  - The same JSON is the share payload.
- **Autosave** runs, debounced, after every change. Undo and redo are kept in memory for
  the editor session, with a bounded history. *(my call)*
- **Missing pieces:**
  - An element whose item disappears from the catalog is shown as "unknown element", left
    out of the simulation and marked as a problem.
  - A plan with a newer schema version than the app knows is refused with "update the app".

### 3. Simulation engine

- **Where it lives:** pure Kotlin with no Compose.
  - The engine sits in `data/electricity/`, next to Farming's solver.
  - Model and rules sit in `domain/model/electricity/`.
  - Use cases wrap it for the ViewModel.
- **Where the rules come from:**
  1. Decompile the current Rust Dedicated Server (Steam app 258550, anonymous SteamCMD)
     with ILSpy.
  2. Record the game build.
  3. Document each rule in `docs/electricity-planner.md` with file and method citations, as
     `docs/farming-calculator.md` does.

  RustDocuments serves only as a cross-check.
- **Getting the game file** (owner ruling):
  - The owner approved the download.
  - Fetch only `RustDedicated_Data/Managed/Assembly-CSharp.dll`, for example with
    DepotDownloader and a file list, logged in anonymously. Never fetch the whole server.
  - The disk had about 30 GB free on 2026-12-13.
  - If only a full download works and space runs short, the owner named Dota 2 as what may
    be removed to make room. Confirm with the owner before deleting it.
  - The Rust install in the owner's Steam library has no `Assembly-CSharp.dll`, and a
    client build would lack the server logic anyway.
- **Update model:** reproduce how `IOEntity` spreads changes. An input change triggers that
  component's update, which queues its outputs, all in the game's order. This includes how
  the game delays or limits repeated updates, so loops behave as they do in game. Each
  component's rule is its own class behind one shared interface.
- **Components with their own behaviour.** The minimum is everything the mockups use. The
  full set is every catalog item with Electric or Fluid ports whose game class has its own
  logic; the mechanics doc lists them. Expected groups:
  - **Sources and storage:** solar panel, wind turbine, fuel generator, rechargeable
    batteries.
  - **Routing:** branch, splitter, root combiner, blocker.
  - **Logic:** AND, OR, XOR, memory cell, counter, timer, RF broadcaster and receiver.
  - **Player input and sensors:** switch, smart switch, button, pressure pad, laser
    detector, HBHF sensor and similar triggers.
  - **Water:** water pump, small and large water catcher, water barrel and other liquid
    containers, fluid splitter, fluid switch & pump, water purifier, powered water purifier,
    sprinkler.

  Any element whose game behaviour is random runs from a fixed seed, so runs repeat.
- **Time:**
  - The engine runs on game-server seconds.
  - The clock shows in-game time of day, based on the default day and night cycle read from
    the game code.
  - Speeds:
    - 1× is real time;
    - 10× and 60×;
    - 1 h/s is one in-game hour per second.
- **Sun and wind:**
  - Solar output follows the sun through the day, assuming an unshaded panel facing the best
    direction.
  - A wind turbine uses a per-element wind setting, defaulting to the game's average.
    *(my call)*
- **Rain:** catchers collect at the game's base rate. A rain switch in the simulation panel
  moves them to the rain rate, and the forecast keeps the weather as it is. *(The water
  discussion proposed an average rate; the base rate replaced it because the average depends
  on each server's weather settings. Added with Plan 1.)*
- **Start state:**
  - Every plan simulates from its start time, 12:00 by default.
  - Batteries and containers start empty, as when built in game. Each one has a "level at
    start" setting. *(my call)*
- **Player input:**
  - Presence sensors (HBHF, laser, pressure pad) switch on with a tap and stay on until the
    next tap.
  - Buttons pulse as long as they do in game.
  - Switches toggle. *(my call)*
- **Forecast:**
  - From the current state, the engine runs 24 in-game hours ahead on a background
    dispatcher, assuming no further input.
  - It records battery and container levels for the chart.
  - It finds the verdicts, for example "lasts until morning, lowest 12% at 06:00" or "the
    barrel runs empty at 03:10".
  - It re-runs, debounced, after any change.
- **Event log:** the engine emits timestamped events, for example:
  - a sensor triggered or a switch toggled;
  - a battery empty or full;
  - a consumer losing or regaining power;
  - a pump stopping;
  - a container empty or full.

  The panel shows the last one and opens the full log.
- **Problems** are shown in edit mode too:
  - a consumer below its need;
  - a required input left unconnected;
  - a root combiner fed from a non-root source;
  - a fluid element with no source;
  - any other state the game code treats as not working.
- **Determinism:** the same plan and the same inputs give the same result.
- **Budget:** the forecast for a 100-element plan finishes well under a second on a
  mid-range phone. The builder picks the step size to meet that without losing fidelity.

### 4. Editor (board)

The editor follows `editor-style.html` (C with A's numbers) and `water.html`.

- **Top bar:** back, plan name and summary, undo, redo, and an overflow menu (rename,
  duplicate, share, delete, fit to view).
- **Board:**
  - a dot grid;
  - pan with one finger on empty space, pinch to zoom;
  - round element nodes with the catalog icon, name and live value, and battery charge as a
    ring;
  - ports drawn by kind: power as a yellow square, water as a blue circle. Each port has a
    touch target of at least 48 dp.
- **Wires:**
  - Each wire takes an in-game colour. New wires use the default colour; the wire's sheet
    changes it.
  - Each wire carries a value pill.
  - Flow dashes animate while something flows.
  - Water pipes are thicker and blue.
- **Connecting:**
  - Drag from a port. Compatible ports light up, and releasing on one connects.
  - Only power to power, water to water, and output to input. A rejected drop says why in
    one line.
  - The Wire button does the same by tapping two ports, for accessibility and precision.
- **Summary strip:** time, power balance (+generated / −used), water balance, battery level
  and problem count. Tapping the count opens a list; tapping an item centres the board on
  it.
- **Bottom buttons:** "+ Element", "Wire", "▶ Simulate".
- **Palette:**
  - a bottom sheet with search and four categories: Power, Logic, Consumers, Water;
  - drag a tile onto the board, or tap it to place it in the centre of the view;
  - a small bolt badge marks elements that need power.
- **Element sheet** (tap an element): name, live values, settings, duplicate, delete.
- **Simulation mode** follows `sim-mode.html`.
  - The panel starts expanded and collapses to the capsule. *(my call)*
  - Step advances one game-server second, so loops can be followed update by update.
    *(my call)*
  - The board shows flow and live values, and the player taps sensors and switches. The
    panel holds the rain switch (§3).
  - Moving elements stays allowed. Adding, deleting or rewiring ends the simulation and
    resets it.
  - ↺ restarts from the start time. *(my call)*
- **Tablets and landscape:** on medium and expanded widths, a side panel holds the palette,
  the element sheet or the simulation panel instead of bottom sheets. The editor follows
  the app's existing window-size rules.
- **Accessibility:** elements and ports have screen-reader labels, problems are announced,
  and the tap-to-wire mode means no drag is ever required.
- **Ads:** no banner in the editor.

### 5. Plans list and Base tab

The list and tab follow `nav-entry.html` variant B.

- **Bottom bar:** the Farming key becomes Base, in the same position, with a house or base
  icon and the label "Baza". It gets a new test tag, and the baseline profile journeys are
  updated.
- **Base screen:** a segmented switch, Electricity | Farming, sits at the top.
  - Farming is today's screen, unchanged.
  - Electricity is "Your plans". Each row shows the name, a summary, the last change and
    "from a link" for imports. A "New plan" button sits at the bottom, and an empty state
    invites the first plan.
- **The switch remembers the last choice.** The first visit after the update opens
  Electricity. *(my call)*
- **The editor** is a pushed destination carrying the plan id.
- **Analytics screen names:** Farming keeps "farming". The plans list and the editor get
  new names.
- **Rollout:** Remote Config `ELECTRICITY_PLANNER_ENABLED`, default off. *(my call)*
  - Off: the bar shows Farming exactly as today.
  - On: the bar shows Base.
  - The flag lets the work land on main while releases continue, and doubles as a kill
    switch, like `CONSOLE_SERVERS_ENABLED`.
  - Deploy order: backend, then website, then the app. The flag is turned on only after the
    owner's in-game check passes.

### 6. Sharing

- **Share sheet:** "Send image" and "Send link". The link option says in one line that
  anyone with the link can see the plan.
- **Image:**
  - It is rendered from the board in shared code, with the whole plan fitted rather than
    the current view.
  - It carries the plan name, the list of elements with counts, and the RustHub mark.
  - PNG encoding and image sharing need new platform actuals. `ShareHandler` gains an
    image method: on Android a FileProvider with `ACTION_SEND`, on iOS the share sheet.
- **Link:** the app uploads the plan JSON and the image, the backend returns a short id, and
  the app shares `https://rusthub.me/p/{id}`.
- **Backend endpoints:**
  - **`POST /plans`:**
    - requires App Check and a signed-in user, guests included;
    - has a per-user daily limit;
    - caps the JSON size, the image size and dimensions, and the plan name length;
    - parses the plan JSON and re-serializes it, so only known fields are stored;
    - decodes and re-encodes the image, so only a real picture is kept;
    - stores the plan and the image in Mongo, the image as item images are stored.
  - **`GET /plans/{id}`:** returns the plan JSON, for the app and for the website.
  - **`GET /plans/{id}/image`:** returns the image, with the same cache headers as item
    images.
  - **Access:** both reads are public, with no App Check, because the website's server
    reads them too. Ids are random and unguessable, never sequential; the id is the secret,
    as with any share link. The write sits behind `authenticate("auth-jwt")`, like Raids.
- **Retention:** shared plans are kept indefinitely and do not store who shared them. The
  per-user limit uses a separate daily counter. Nothing ties a plan to an account, so
  account deletion does not need to touch it. *(my call)*
- **Website:** `/p/:id` renders on the server.
  - The page shows the image, the plan name, the element count, an "Open in RustHub" button
    (`rusthub://open/plan/{id}`) and App Store and Google Play badges.
  - `og:` tags carry the image, so Discord and Messenger show a preview.
  - Unknown ids get a not-found page.
  - The plan name is escaped plain text.
- **App import:**
  1. `NotificationDeepLink` gains a `Plan(id)` case.
  2. Opening the link switches to Base → Electricity and downloads the plan.
  3. The app asks "Add plan X (N elements)?".
  4. The plan is saved as the player's own, marked "from a link", and opened.
  5. Offline or with an unknown id, a snackbar explains, with retry where it helps.
- **Privacy:** the owner decided not to update the privacy policy or the store data
  declarations for shared plans.
- **Abuse:** the owner removes an abusive shared plan by deleting its document by id.
  There is no reporting UI in v1.

### 7. Ads and Pro

- **Trigger:** the player leaves the editor after a session in which they changed the plan,
  ran a simulation or shared it. Leaving means going back to the list, to another tab, or
  following a deep link. No interstitial shows on entering, while simulating or
  mid-edit.
- **Pacing** works like Farming's, with its own keys:
  - `ADS_ELECTRICITY_ENABLED`;
  - `ADS_ELECTRICITY_MIN_INTERVAL_MINUTES`;
  - `ADS_ELECTRICITY_MAX_PER_DAY`;
  - `ADS_ELECTRICITY_FREE_SESSIONS`.

  Defaults equal Farming's: the first one free, 10 minutes apart, 3 per 24 hours. The
  minimum interval counts the last interstitial from either feature, so the two never come
  back to back. *(my call)*
- **Farming is unchanged,** except that switching from the Farming segment to Electricity
  counts as leaving Farming, like a tab change. *(my call)*
- **Same ad unit:** the app has one interstitial ad unit per platform
  (`INTERSTITIAL_AD_UNIT` on Android, `IOS_INTERSTITIAL_AD_UNIT_ID` on iOS), and the
  planner shows it too (owner ruling). A new `AdPlacement.ELECTRICITY_PLAN` value only
  names the placement in analytics and pacing.
- **Pro and other no-ads states** use the existing eligibility. Farming's interstitial
  classes may be generalised only if Farming's behaviour and stored pacing keys stay
  identical.
- **Global banner:** it stays on the plans list, as on other tabs, and is hidden in the
  editor.

### 8. Analytics

The planner mirrors Farming's events:

- plan created;
- plan opened;
- simulation started, with the speed;
- plan shared, by link or image;
- plan imported;
- interstitial opportunity, with the outcome.

There are no per-drag or per-wire events. Exact names and parameters are the builder's.

## Left to the builder

- **Game rules:** the exact rule for each component, the update order and the step size,
  all from the game code and documented with citations.
- **Data shapes:** the catalog endpoint, the plan JSON and the shared-plan documents, the
  short id format, and the concrete caps and limits.
- **Board mechanics:** gesture handling, hit testing, culling, and rendering the image off
  screen.
- **Farming's interstitial classes:** whether to generalise them or mirror them.
- **Copy and the page:** copy in PRODUCT.md's voice in all locales, and the website page
  layout in the site's existing style.
- **List thumbnails,** if cheap.

## Verification

- **Engine tests** in commonTest. Each component gets at least one golden circuit, with
  values derived from the cited game code. Composite cases:
  - branch and splitter chains;
  - a battery through a night;
  - a memory cell latch;
  - an XOR loop;
  - a pump losing power with sprinklers and a barrel behind it;
  - a purifier fed salt water.
- **Forecast speed:** a 100-element plan run for 24 in-game hours, measured in a JVM test
  and on a mid-range device.
- **On devices** (an Android emulator and the iOS simulator, per the project's verification
  notes):
  1. Build a plan by drag and drop and connect it.
  2. Simulate a night and trigger a sensor.
  3. Share an image and a link.
  4. Open the link on another device and import it.
- **Farming regression:** tab content, clones, interstitial pacing and analytics names. The
  baseline profile journeys pass.
- **Backend tests** for `/plans`: validation, caps, limits and App Check.
- **Website:** the page and its `og:` tags render for a real id, and unknown ids get the
  not-found page.
- **In-game check (release gate):**
  - The builder writes about ten reference circuits into `docs/electricity-planner.md`. Each
    has a board screenshot and the readings the game should show.
  - They cover at least:
    - a branch and splitter chain;
    - a root combiner;
    - a battery through a night;
    - a memory cell latch;
    - an XOR loop;
    - a timer and a counter;
    - a pump losing power, with sprinklers and a barrel behind it;
    - a purifier fed salt water.
  - The owner builds them in game and reports what they see.
  - Every mismatch is fixed in the engine and in the rule's citation before the flag is
    turned on.
