# Industrial 3: smelting, electric furnaces and useful ready circuits

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this
> plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** furnaces smelt as in the game; electric furnaces join the containers; the ready
industrial circuits become the setups players build (ore box → furnaces → output boxes,
electric furnaces, sorted outputs, a loot box sorted into boxes). The owner's "drop box" is a
plain wood box where loot goes after a run, not the game's Drop Box (owner, 2026-12-21).

**Why (owner, 2026-12-21):** "furnaces should smelt … normal ones are pretty useless as now";
"you more often have setup to output from furnace to boxes … one box have ores, transfers it to
furnaces, especially electrical and from these they go to one box with all melted ores or few
distinct. Often you also have drop boxes that distribute loot across boxes."

**Architecture:** a port of `BaseOven.Cook`, `IncreaseCookTime`, `ConsumeFuel` and
`ItemModCookable.CycleCooking` (decompiled server build 258552) into the container node
(`IndustrialStorageAdaptor`), driven every 0.5 s of game time while the oven is on. Prefab and
item values the code does not carry are rule data, calibrated against the Rust wiki and listed
for the in-game check (§11.8).

**Spec:** `docs/superpowers/specs/2026-12-20-electricity-circuits-and-industrial-design.md`
(stage 2 items: smelting, the electric furnace) and the owner's request above.

## Global Constraints

- Game rules (decompiled): the oven's speed is shared by every cooking stack
  (`delta = amount / cookingCount`); a stack cooks `1 + floor(over / cookTime)` units per
  completion; a product stacks onto the first same item with `amount + n < stackable`, else
  takes an allowed slot, else the oven is full: it stops (goes out) and the product is lost.
- Fuel: the first burnable item burns `cookingTemperature / 200 = 5` fuel per second; wood
  holds 10 (one wood per 2 s); a burnt wood leaves charcoal with chance 0.75 (byproductChance
  0.25). Fractions (charcoal 0.75) accumulate deterministically: the simulator draws no random.
- A wood furnace runs while lit and fuelled; out of fuel or full it goes out and stays out (the
  game needs a player to relight it). An electric furnace runs while its input has 3 rW.
- Rule values (calibrated, to verify in game): smeltSpeed furnace 1, large furnace 5, electric
  furnace 1; cookTime metal ore 10 s, sulfur ore 5 s, high quality metal ore 20 s, each 1:1.
- No new plan field: a wood furnace's "lit" is `switchedOn`, on by default.
- Strings in 8 locales, literal UTF-8; lines ≤ 100 characters.

## Review Focus

1. A furnace whose output fills: it goes out, says so, and stays out until Reset.
2. Two stacks of ore: together they smelt no faster than one.
3. An electric furnace on a splitter with too little power: it does not smelt.
4. A conveyor pulling from furnace outputs never takes ore or wood back out.
5. A loot sorter with a category nothing matches: that conveyor idles, the rest move.

---

### Task 1: Furnaces smelt in the engine

**Files:** `data/electricity/engine/industrial/Oven.kt` (new), `IndustrialStorageAdaptor.kt`,
`ElectricityRules.kt` (rule keys), `SimulationResults.kt` (events `OUT_OF_FUEL`, `OVEN_FULL`),
tests `data/electricity/industrial/OvenTest.kt`.

- [ ] Tests: `a lit furnace smelts metal ore at one per ten seconds, burning a wood every two`;
  `two ore stacks share the furnace's speed`; `a large furnace smelts five times as fast`;
  `a furnace out of wood goes out and stays out`; `a full furnace goes out and loses the
  product`; `an unlit furnace does nothing`; `charcoal comes out at three per four wood`;
  `an electric furnace smelts while it has 3 rW and needs no wood`.
- [ ] Implement; run; commit `Feat: furnaces smelt`.

### Task 2: Electric furnaces in the editor

**Files:** `IndustrialParts.kt` (containers + rules + component power), `ElementSettingsSpec.kt`
(lit for wood furnaces), `ElementSheet.kt` (label "Lit"), `ContainerSheet.kt` (furnace note),
`SimulationText.kt`/strings (events), tests.

- [ ] Tests: palette lists the Electric Furnace; an electric furnace part draws 3 rW
  with a Power In; a wood furnace offers "lit", on by default; the log names the new events.
- [ ] Implement; run; commit `Feat: electric furnaces`.

### Task 3: Ready circuits players build

Replace the four industrial circuits with `smelt_furnaces` (ore box → conveyor → splitter → two
furnaces → combiner → conveyor → output box), `smelt_electric` (the same with two electric
furnaces on a generator), `smelt_sorted` (furnaces' products into a box per product through
filtered conveyors), `loot_sorter` (a large wood box of loot sorted into boxes by category). Claims tests in
`CircuitClaimsTest`, layout in `CircuitLayoutTest`, names and descriptions in 8 locales, doc
§10.12/§11.9.

- [ ] Tests, implement, run the whole suite and the iOS compile; commit
  `Feat: ready smelting and sorting circuits`.
