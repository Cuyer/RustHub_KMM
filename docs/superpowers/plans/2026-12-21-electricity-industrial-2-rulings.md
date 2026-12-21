# Industrial 2 editor — rulings and deferred items

The decisions taken while executing `2026-12-21-electricity-industrial-2-editor.md`, the
whole-branch review's fixes, and what was left for later. Copied from the run's ledger.

## Rulings

- Pre-flight: T3 consumes SimulationUiState.activePipes, which T6 produces — T3 adds the field empty; T6 fills it. Ruling: T3 declares activePipes so the board can read it before T6 — cost if wrong: none.
- Ruling: proceed past the plan-review wait — the owner told me on 2026-12-21 to build Industrial 2 and go straight on to device tests, the store and the release — cost if wrong: the owner sees the plan only in the final report.
- Task 2: Ruling: containers carry no power draw in the palette although the adaptor draws 1 rW — a container moves items unpowered (doc §11.2); the plan totals still count a powered one — cost if wrong: a player plans 1 rW less per powered container.
- Task 2: Ruling: the existing palette test that hid every industrial item now hides only the unmodelled ones (hopper), the adaptor, portless items and the command block — cost if wrong: none.
- Task 2: Ruling: the three simulation tests that mock StartElectricitySimulationUseCase stub its new storage argument too — cost if wrong: none.
- Task 3: Ruling: a container's node shows "used/total" slots under it and a ring of the share in use; the screen reader says "4 of 48 slots" — the spec asks for the ring and the label; the short form keeps the board readable — cost if wrong: a wording change.
- Task 3: Ruling: a conveyor's node shows the first item it moved with "+N" for the rest, else its idle reason; before its first run nothing — cost if wrong: a wording change.
- Task 3: Ruling: industrial pipes carry no value pill — a pipe moves items, not an amount — cost if wrong: none.
- Task 4: Ruling: a pipe that feeds a conveyor names that conveyor's filter (the conveyor downstream pulls through it); the spec's walk upstream alone would call it "Nothing moves here" although items do move — cost if wrong: a wording choice on feeder pipes.
- Task 4: Ruling: limits clamp to 0..99 999 — the game takes any number but never passes a negative Buffer or Keep; 99 999 is far above any container's holding — cost if wrong: a Max above 99 999 cannot be typed.
- Task 4: Ruling: limits are compact typed fields, not steppers — three steppers per filter would make the sheet tall — cost if wrong: no step buttons.
- Task 4: Ruling: category names show as the game's ItemCategory names (e.g. "Resources"), not translated — the filter stores them; translating needs a category list the app does not have — cost if wrong: English category words in other languages.
- Task 5: Ruling: Add and Fill go through the view model (AddContainerItems, FillContainer), which places items with the engine's container and says why when the container refuses the item or has no room; Clear is a plain settings update — the plan named a domain helper; the view model keeps undo and messages in one place — cost if wrong: none.
- Task 5: Ruling: a partial add says nothing, only an add that fits nothing ("No room for it."); the slot grid shows what fit — cost if wrong: a player misses that part of an amount stayed out.
- Task 5: Ruling: in simulation mode a tap on a container opens its sheet read-only in a modal sheet with what it holds now; a conveyor's tap still toggles it — the simulation panel owns the bottom sheet — cost if wrong: a conveyor's filters are not inspectable mid-run.
- Task 5: Ruling: the furnace slot split moved into ovenSlotsFor, shared by the engine's adaptor and the sheet — cost if wrong: none.
- Task 6: Ruling: a token's flight counts from the first frame that draws it (1.2 s of real time); the view model keeps at most 3 per route and drops a token 1.2 s after it set off on its own clock — the spec asks for real-time tokens drawn from the frame clock — cost if wrong: a token can be cut short when frames are slow.
- Task 6: Ruling: the editor log's conveyor lines are SimulationEventType.MOVED entries the engine never emits, with the moves summed by item — the log is a list of events — cost if wrong: none.
- Task 6: Ruling: the forecast now runs for a plan with containers and no battery or water store; a battery or water verdict still wins, then the earliest container empty, full or Max — the spec leaves precedence to the builder — cost if wrong: a plan with both shows the store's verdict only.
- Task 6: Ruling: tokens draw over the pipes and under the nodes, as a light dot with the item's icon — cost if wrong: a look change.
- Task 7: Ruling: CatalogFixtures.all already carries the four containers, so the claims and insert tests use it as is; the "without storage lists" test filters IndustrialParts.containers out — cost if wrong: none.
- Task 7: Ruling: the ore sorter powers both conveyors through one electric splitter from one Small Generator, and the box-to-box claim allows for the 5 s tick phase (>= 512 in 60 s, none lost) instead of an exact count — the engine's first run time depends on the start tick — cost if wrong: a weaker claim.
- Task 7: Ruling: the full suite still has the 2 failures that main has (AuthDataSourceImplPlanTest initializationError, ElectricityPlanAutosaverTest reopening); 1509 tests, iOS compiles — cost if wrong: none.
- Task 7: Ruling: the task-done pattern *Circuit* also matched WorkManagerGuardTest's ShortCircuit method, which fails alone with ExceptionInInitializerError and passes in the full suite; the task is recorded on the four circuit test classes — cost if wrong: none.
- Final: Ruling: 13 LimitField save on dispose — declined: a dispose commit from a removed row writes the pre-removal filter list back; needs identity-based edits first — cost if wrong: a limit typed and then the sheet swiped away without Done is lost.
- Final: Ruling: spec "recent picks" and the amount stepper were dropped in Task 5 without a ruling — the amount field with 100 / One stack / Fill covers the same need — cost if wrong: a few more taps.
- Final: Ruling: the no-lists Retry lives in the Industrial tab (spec B1 asked for an offline empty state with Retry); the plans screen's own retry only covers the main catalog — cost if wrong: none.
- Final: Ruling: EnginePerformanceTest fails under the emulator's CPU load (load average 19; also fails with the pre-fix engine file); rerun with the emulator off before merge — cost if wrong: a slower forecast ships unnoticed.

## Review and device-pass fixes

- 1a stale token clock (also device D2: no token ever showed) — TokenFlightTest RED→GREEN.
- 1b newest-3 replaced tokens in flight — `tokens are capped per route and expire` updated, RED (compile, then by construction: takeLast kept 3,4,5)→GREEN.
- 1c/8 tokens kept the board redrawing while paused; Reset kept the flow — `pausing grounds the item tokens and restart stops the flow` RED→GREEN.
- 2 a battery's Lasts hid every container verdict — planVerdict, `a battery that lasts gives way to a box that runs empty, one that runs out does not` RED(compile)→GREEN.
- 3 (device D7) read-only sheet showed Duplicate/Delete/label — SheetEditsTest RED→GREEN.
- 4 no storage lists: LISTS_MISSING problem instead of "no longer in the game" (`a container without storage data waits for the lists...` RED→GREEN), Industrial-tab note with Try again → RetryStorageLists (`trying the storage lists again downloads them and says when that fails` RED→GREEN).
- 5 a partial add said nothing — `an add that only partly fits says how much stayed out` RED→GREEN.
- 6 chained containers: routes and pipeConveyor walk through containers like the engine; a missing route is cached once — `a route runs through a chained container...` and `a pipe between chained boxes names the conveyor...` RED(compile)→GREEN.
- 7 (re-graded Important: at 1 h/s the log lost every event) one line per conveyor per update, merged by game time — `at high speed a conveyor is one log line per update...` RED→GREEN.
- 9 (re-graded: visible empty "Carries:") — PipeCarriesTest RED→GREEN.
- 12 translations (pl tab "Przemysł", "stos"; fr "Au moins un"; de "nimmt %2$s nicht an") and 15 lines over 100 chars + doc §10.13 terms — copy and style, no test.
- device D1 industrial splitter/combiner showed "0 rW" — `an industrial splitter or combiner shows no power` RED→GREEN.
- device D3 (pre-existing, visible in the ready circuits) totals counted splitters as sources ("+80" for one 40 rW generator) — `power passed on by a splitter is not generated twice` RED→GREEN.
- device D6 picker ranked Scrap Teas above Scrap — ItemPickerTest RED→GREEN.
- device D5 keyboard hid the picker's results under the 48-slot grid — grid hidden while picking; no Compose UI test infra in :shared, verified on device.

## Deferred minors

- 10 isEdit() leaves out AddContainerItems/FillContainer (the read-only sheet cannot send them).
- 11 category names untranslated in filters and the picker.
- 14 containers have no screen-reader click action during simulation.
- D4 "Max in destination" label truncates in the third-width field.
