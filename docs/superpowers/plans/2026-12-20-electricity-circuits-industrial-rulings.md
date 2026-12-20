# Electricity circuits and industrial 1: rulings and deferred minors

Branch `feat/electricity-circuits-industrial`, from main c46f1409. Plans:
`2026-12-20-electricity-circuits.md` and `2026-12-20-electricity-industrial-1-engine.md`.
Every decision taken without asking the owner during execution and the final review, as
recorded in the execution ledgers, in order, each with what it costs if wrong. The ledgers
were scratch files; this is their record.

## Rulings: Circuits

- Setup: Ruling: work on branch feat/electricity-circuits-industrial in worktree .claude/worktrees/electricity-circuits-industrial (base c46f1409), not on main — the skill forbids main without the owner's words this session, and the latest electricity work (plan sync) went through a feat branch and PR #765, so the memory's "commits on main" looks stale — cost if wrong: one fast-forward merge.
- Task 1: Ruling: generated moko strings are extension properties, so ElectricityCircuits imports each accessor (pl.cuyer.rusthub.electricity_circuit_*) — the plan did not say; it is how every other file reads strings — cost if wrong: none.
- Task 3: Ruling: plurals use %s, not the plan's %d — every plural in plurals.xml uses %s and StringProvider.plural passes the count as a Long — cost if wrong: none.
- Task 3: Ruling: an insert that inserts nothing (every part missing from the catalog) does nothing: no fit, no event, no snackbar — a snackbar Undo there would take back the player's previous edit — cost if wrong: a silent tap on a broken cache.
- Task 3: Ruling: the snackbar Undo guard compares the plan by identity (===), not equality — a later edit that happens to restore an equal plan (move away and back) must not be undone — cost if wrong: Undo in the snackbar is refused after a rename.
- Task 4: Ruling: the palette still opens on Power; Circuits is the first tab, one tap away — the spec places the tab first but never says it opens first, and parts stay the main flow — cost if wrong: one default to flip.
- Task 4: Ruling: preview drawing is 280 dp, not 200 — the tallest circuits (896 board units) only fit at the board's minimum scale 0.3 in 280 dp — cost if wrong: a taller sheet.
- Task 4: Ruling: added electricity_search_circuits and electricity_no_circuits_found (8 locales) — the Circuits tab's search matches circuits, so "Search parts"/"No parts match" would mislead — cost if wrong: two strings.
- Task 4: Ruling: ru/uk plurals use деталь/деталі (the app's word for parts), replacing часть/частина from task 3 — cost if wrong: none.
- Task 4: Ruling: the preview replaces the whole palette content (no search or tabs while open), per spec A3 — cost if wrong: layout only.
- Task 4: Ruling: palette tab and open preview reset when the palette moves between bottom sheet and side panel on rotation — pre-existing for the tab (two call sites), not fixed — costs one extra tap after a rotation.

## Rulings: Industrial 1 and the final review

- Setup: Ruling: app work continues on feat/electricity-circuits-industrial after the circuits plan; thedome on feat/items-storage in ~/Development/thedome/.worktrees/items-storage (base 1beed85) — same reasons as the circuits ledger — cost if wrong: fast-forward merges.
- Task 1: Ruling: getStorageItems runs the two aggregations in parallel (async in coroutineScope) and checks the cache before opening the scope — same caching contract as getIoItems — costs nothing if wrong.
- Task 2: Ruling: ElectricityPlan.schemaVersion defaults to BASE_SCHEMA (1), not CURRENT_SCHEMA — a plan never written holds nothing industrial, so its in-memory version matches how it is written and read back; CURRENT_SCHEMA = 2 only bounds decode. Keeps every equality test of a reloaded plan; with the CURRENT_SCHEMA default, 11 tests saw schemaVersion 2 in memory vs 1 read back — costs: an industrial plan built in memory reads 1 until saved; nothing reads the field but decode's refusal, which reads the JSON.
- Task 3: Ruling: the item DTO keeps categories as strings, not an enum — a category thedome adds later must not fail the whole list (coerceInputValues does not cover list elements) — costs nothing. Fake repository gained getStorageCatalog (default Error) for Task 4.
- Task 5: Ruling: an insert fills one slot (tops up the first partial stack, rest stays with the caller; else up to a stack into the first free accepted slot) — IndustrialConveyor.RunConveyor with Server.industrialAllowQuickMove = true (its default) and QuickIndustrialPreCheck do exactly this; the plan's "stacking, then the first free slot" read as a spill would move more per tick than the game — if wrong, a conveyor moves up to one stack more per move into a container with a partial stack.
- Task 5: Ruling: the partial stack to top up is picked by entry order (the game's itemList), tracked per slot and copied with the container — two tests pin it — costs nothing beyond which of two partial stacks fills first if wrong.
- Task 5: Ruling: EntitySpec stays a class (the brief's Interfaces block says data class) — nothing compares specs — costs nothing.
- Task 5: Ruling: large furnace split 2 fuel / 5 input / 10 output — code ranges (0,6) and (7,16) fix 7 and 10 (sum 17 = storage list); the 2/5 split is RustClash's (low), as the brief said; RustClash's "5 output slots" contradicts the code and was not used — if wrong, ore lands in a slot the game keeps for fuel; Remote Config keys correct it.
- Task 5: Ruling: fill rounds down (100 only when every slot is used); oven ranges are cut at the container's slot count — costs a percent of display if wrong.
- Task 6: Ruling: golden row renamed "a splitter divides the stack size by its industrial outputs" (plan said "connected outputs") — FindContainerSource counts every industrial output (num2), connected or not — if wrong, a splitter with fewer than three pipes moves more per tick than the planner shows.
- Task 6: Ruling: findContainerSource takes the game's ignoreList as `ignore` (the brief anticipated extra parameters) — without it a splitter loop recurses 3^32 times — costs nothing.
- Task 6: Ruling: an entity whose ioType is Industrial has no main power input (IoEntity.defaultMainPowerInput) — industrial slots never carry power (UpdateFromInput ignores them); without it the plain-IoEntity industrial splitter/combiner would show INPUT_UNCONNECTED/UNDERPOWERED — if wrong, nothing: they can never be powered.
- Task 6: Ruling: ProblemFinder skips containers — the game's adaptor needs power only for sorting (RequestSort checks IsPowered; RunConveyor never does) — if wrong, an unpowered box would not warn while the game refuses to move into it.
- Task 6: Ruling: the twice-per-storage rule is tested with a synthetic three-input storage — in stage 1 every storage has one industrial input and slots take one pipe, so no real plan reaches it — costs nothing.
- Task 6: Ruling: the found cap is checked per call as decompiled, so one call can overshoot 32 (test: 33) — follows the code.
- Task 6: Ruling: ItemContainer.slotEntry is an IntArray (SimulationCopyFieldsTest compares IntArray by content but LongArray by reference) — costs nothing.
- Owner request (audit, b93c2a18): Ruling: wires are cubic curves that leave an output straight down and enter an input from straight above (ends reach 0.4 of the length, 40–120 units; a wire up into an input within that reach loops out sideways) — the quadratic sag met an input from the side and crossed the port beside it, which read as two wires in one input — cost if wrong: every plan's wires change shape; drawing and hit testing only.
- Owner request (audit, b93c2a18): Ruling: UNDERPOWERED only when some power arrives but too little (0 < input < need) — ready circuits hold consumers off on purpose behind switches, blockers and sensors and showed problems — cost if wrong: a consumer starved to exactly 0 (dead source, splitter rounding, branch remainder) reads unpowered with no problem badge.
- Owner request (audit, b93c2a18): Ruling: button_toggle and timer_light take the button from splitter Power Out 3, not 2 — keeps the button wire clear of the part below — cost if wrong: none, splitter outputs are equal.
- Owner request (audit, b93c2a18): Ruling: night_lights uses Ceiling Light ×2 — the owner's call, players use it most — cost if wrong: none.
- Owner request (water, 45b950a0): Ruling: three water circuits (farm_sprinklers, sea_water, sprinkler_switch); CircuitPart gains startLevelPercent and waterSource — the owner asked for ready schemes with pipes and water — cost if wrong: three more cards in the palette.
- Owner request (spray, 66deeaaf): Ruling: a sprinkler the engine has On sprays six jets over its top and sides (none below, where its label sits), stepping with the flow phase; the board animates while one sprays — the owner asked for a water animation — cost if wrong: a little more drawing per sprinkler per frame.
- Owner request (emulator check): Ruling: the circuit preview fits below the board's 0.3 floor (to 0.05) — the re-laid tall circuits were cut at top and bottom in 280 dp — cost if wrong: very tall circuits draw small in the preview.
- Owner request (emulator check): Ruling: a part whose every output is a pipe shows what it passes on in ml/min (PassingWater) — the farm circuit's fluid splitter read "12 rW"; pre-existing since 2321f450 — cost if wrong: none.
- Task 7: Ruling: the move timer is InvokeRandomized(f, f, f*0.5) with each repeat moved by a draw from the seeded random, as InvokeHandlerBase.DoTick does — the game's moves are not every 5 s exactly — cost if wrong: transfer times drift from an exact 5 s; batteries, windmills and other repeats stay exact (possible follow-up).
- Task 7: Ruling: the industrial queue runs after the IO queues in the same frame, counts in isQuiet and is copied with the run — ServerMgr.Update runs IOEntity queues, then IndustrialEntity.Queue — cost if wrong: a move one frame off.
- Task 7: Ruling: ElementSettings.switchedOn starts the conveyor with wasOnWhenPowerLost set, so it turns on once Power In arrives — the plan has no "was on" field of its own — cost if wrong: a conveyor drawn on stays off until tapped.
- Task 7: Ruling: a tap turns a conveyor on only with power (the server RPC does not check) — the game's menu offers the switch only when powered — low confidence until the in-game check; cost if wrong: an unpowered tap that should arm it does nothing.
- Task 7: Ruling: Turn On / Turn Off set the energy to their own input (base UpdateFromInput), so an off switch on Turn On zeroes Passthrough — ported, not smoothed — cost if wrong: Passthrough reads 0 where players see power.
- Task 7: Ruling: filters read 60, keep 30, drop duplicates and ones with neither item nor category; both, or an item the lists do not know, stay and match nothing; no clamps; category from StorageItem.category — RPC_ChangeFilters plus a safe reading of damaged filters — cost if wrong: a damaged filter blocks where the game would drop it (category mapping low confidence).
- Task 7: Ruling: transfers merged per (from, to, item) per run — AddTransfer merges per item per run — cost if wrong: fewer ItemTransfer rows for the animation.
- Task 7: Ruling: Busy/Unbusy (0.5 s) not modelled — it only blocks the player's menu — cost if wrong: a tap within 0.5 s of a switch would act in the planner but not in the game.
- Task 7: Ruling: a pass-list stack is (storage, slot, entry); an emptied stack leaves at once (the game keeps it until DoRemoves) — only IsFull on a box that is both source and destination differs — cost if wrong: one extra move into a box that would read full for a moment.
- Task 7: Ruling: the source and destination walk runs every move instead of being cached — pipes never change during a run — cost if wrong: none for results; a little work per move.
- Task 7: Ruling: turning on or off logs SWITCHED_ON / SWITCHED_OFF, as a switch does — the event list shows what the conveyor did — cost if wrong: two more event kinds in the log.
- Task 7: Ruling: golden rows added beyond the brief (turn-on-ignored, copy) and two vacuous rows (full destination, furnace refusal) now assert Filter Pass lit, proving a run happened — they passed before the conveyor existed — cost if wrong: none.
- Task 7: Ruling: the turn-on-ignored row uses a switch on from the start — an off switch's 0 reaches Turn On first and zeroes the energy (the quirk above), which the brief's scenario missed — cost if wrong: none.
- Task 7: Ruling: the 12-stack cap is ported as decompiled (the count restarts per stack), so only a cap of 1 stops a destination — cost if wrong: if the real build counts per destination, 20 stacks would move 12 per run.
- Task 8: Ruling: filterIndex is the filter's first place in the plan's ConveyorSettings.filters, not in the kept list — the editor shows the plan's list — cost if wrong: Industrial 2 highlights another row when a dropped filter precedes the limiting one.
- Task 8: Ruling: DESTINATION_FULL also covers a destination that refuses the item (a furnace and Stones) — the enum has no refusal value — cost if wrong: the UI says full where the furnace refuses.
- Task 8: Ruling: idle is null before the first run since the conveyor turned on, and switching off clears the last run — the brief left the not-yet-run case open — cost if wrong: a fresh conveyor shows no reason for its first 5 s.
- Task 8: Ruling: NO_POWER and OFF are read live, the other reasons from the last run; a run that moved nothing only because its stacks were already in the destination or held by Keep/Buffer reads NOTHING_MATCHES — cost if wrong: a vague reason in rare setups.
- Task 8: Ruling: LIMIT_REACHED is reset only by a move under that filter to that destination, never by switching off and on — the brief's rule — cost if wrong: no new event after a restart at the limit.
- Task 8: Ruling: the conveyor tells the host both containers changed after a move (onWatchedChange), so FULL/EMPTY need no container code — cost if wrong: none.
- Task 8: Ruling: the event log gains electricity_event_limit_reached in 8 locales ("reached a filter limit") — SimulationText's exhaustive when needs a branch; the plan said no UI changes — cost if wrong: Industrial 2 rewords one string.
- Task 8: Ruling: shared industrial test helpers moved to IndustrialRigs.kt; the industrial copy rig also runs in SimulationCopyTest and SimulationCopyFieldsTest — the field test is the only check a missed copyStateFrom field fails — cost if wrong: a little more test time.
- Task 8: Ruling: `each move is one transfer record` and `a replay after a day equals the live run` passed before Task 8's code: they pin Task 7's transfers and the copy/replay, and the replay's contents check bites only now that readings carry contents — cost if wrong: none.
- Task 8: Ruling: IndustrialStorageAdaptor.ovenSlots re-wrapped (Task 5 left a 103-char line) — cost if wrong: none.
- Task 9: Ruling: §11.8 adds a seventh circuit, the category filter, as the brief lists; the spec's B6 names six — category matching is the lowest-confidence rule — cost if wrong: one more circuit for the owner to build.
- Task 9: Ruling: §11.8 counts follow numbered moves, not times, since each move after the first comes 2.5–7.5 s after the one before — cost if wrong: none.
- Task 9: Ruling: Filter Pass/Fail reach their wires one frame after the run that sets them (the conveyor marks itself dirty and the IO queue sends next frame); the reference tests step that frame — cost if wrong: none, a frame is 1/60 s.
- Task 9: Ruling: §9.7 documents the storage lists in a section of their own rather than inside §9.1–§9.3 — cost if wrong: none.
- Task 9: Ruling: the spec's B7 now records the Electric Furnace facts the owner asked about (power works; catalog lacks its pipe ports; cooks only while powered) — cost if wrong: none.
- Task 9: Ruling: wrapped three pre-existing doc lines over 100 chars from the circuits plan (§10.12) and one in the spec — cost if wrong: none.
- Final: Ruling: Important 1 fixed by switching ioType to Industrial now, not only by marking it low confidence — both classes handle Power In in IOStateChanged, the adaptor caches it and overrides GetCurrentEnergy, infinite power targets the main power slot of Industrial-queue entities, and a Passthrough that died after every Turn On press would be a known game bug; the conveyor's empty UpdateHasPower override is the one hint the other way — cost if wrong: the planner misses the Turn On energy quirk until §11.8.8's in-game check flips §11.2 and §11.4 back.
- Final: Ruling: Important 3 by freezing schema 2's shape (doc §9.4), not by opening schema-2 plans read-only — read-only would stop every user of an older build editing any plan with a container — cost if wrong: each later field costs a schema bump.
- Final: Ruling: the reviewer disagrees with "UNDERPOWERED only when 0 < input < need" (b93c2a18); kept — it came from the owner's audit so the ready circuits run clean, and a consumer at 0 already shows unpowered on the board — cost if wrong: a consumer starved by splitter rounding, a branch remainder or a dead source is no longer listed as a problem.
- Final: Ruling: the Large Furnace slot-split ruling relied on Remote Config overrides, gone with 898d5511 — re-rated, not changed — cost if wrong: a release instead of a console change; no §11.8 circuit uses a Large Furnace yet (deferred minor).
- Final: Ruling: declined "removing every Remote Config switch" — the owner's explicit decision; the reviewer checked each value matches what users had — cost if wrong: none from the code.
- Final: Ruling: declined "cubic wires on every plan" — owner-requested drawing — cost if wrong: none.
- Final: Ruling: declined "spray and flow animations ignore reduced motion" — the existing flow animation already does, and the spray reuses it; both get reduced motion together later — cost if wrong: players with reduced motion see the spray move.
- Final: Ruling: declined "Busy/Unbusy, the strict-mode budget and SortSettings not modelled" — stage 1 scope, per the Task 7 rulings — cost if wrong: none until Industrial 2.
- Final: Ruling: declined "furnace accept lists and slot splits" — prefab data outside the decompiled code; §11.8.2 checks furnaces in game — cost if wrong: a furnace takes or refuses the wrong items until fixed in a release.
- Final: Ruling: declined "first thedome category wins" — documented low confidence; §11.8.7 checks it in game — cost if wrong: a category filter matches the wrong items.
- Final: Ruling: declined "containers simulate as UNKNOWN_ELEMENT in the editor" — Industrial 2 passes the storage lists; no UI in this build creates containers — cost if wrong: none in this build.
- Final: Ruling: declined "a search on a parts tab does not find circuits" — the search follows the selected tab, as the spec says — cost if wrong: a player looks on the Circuits tab.
- Final: Ruling: declined "the Swift side of 898d5511 is unbuilt" — it only removes code, nothing references it, and swiftc -parse passes — cost if wrong: an Xcode error at the next iOS build.
- Final: Ruling: declined "thedome decodes categories into a closed enum" — the same pattern as /items and /items/io — cost if wrong: an unknown category fails that item's decode, as elsewhere.
- Final: Ruling: declined "the snackbar joins two translated sentences with a space" — style — cost if wrong: none.
- Final: Ruling: declined "stale androidApp/stability file and Remote Config talk in docs/farming-calculator.md" — the stability file predates the branch and stays; the farming doc got a note that the owner ruled Remote Config out — cost if wrong: none.

## Deferred minors (final review)

- Final: minor (deferred): the circuit snackbar's Undo outlives the editor and can restore the pre-insert plan from the plans list within ~10 s.
- Final: minor (deferred): a circuit wire whose port name left the catalog is dropped silently; the snackbar counts only missing parts.
- Final: minor (deferred): circuit card names come from StringProvider in a composable and keep the old language until the catalog changes.
- Final: minor (deferred): the storage lists download and rewrite on every plans-screen visit although nothing in this build reads them.
- Final: minor (deferred): the game deducts a filter's buffer even when the move then fails after QuickIndustrialPreCheck; the port deducts only on success (probably unreachable).
- Final: minor (deferred): no §11.8 circuit uses a Large Furnace, whose 2/5 slot split is low confidence and now fixable only by a release.
- Final: minor (deferred): baselineprofile still has a NAV_FARMING tag and a dead branch for the planner-off bar.
- Final: minor (deferred): the *_sign_in_disabled checks in the three sign-in view models are unreachable now.
- Final: minor (deferred): subscription_disabled is unused in all 8 locales.
- Final: minor (deferred): no unit test covers socialAuthProviders() per platform.
- Final: minor (deferred): CircuitLayoutTest.kt:52 is over 100 characters.

## Open after this branch

- Pre-existing test failures, also on main: `AuthDataSourceImplPlanTest > initializationError`,
  `ElectricityPlanAutosaverTest > reopening a plan waits for the closing editor and starts
  without its redirect`. `EnginePerformanceTest` can fail on timing under load.
- thedome `feat/items-storage` (914ab61, `GET /items/storage`) is unpushed; without it the
  storage lists stay empty and the planner still works.
- The owner's in-game check: doc §8 and §11.8, §11.8.8 settling the conveyor's `ioType`.
- The Electric Furnace's pipes and smelting: stage 2 (the catalog lacks its pipe ports).
- `InvokeRandomized`: the conveyor's move repeats 5 ± 2.5 s, the first after exactly 5 s (§11.4).
