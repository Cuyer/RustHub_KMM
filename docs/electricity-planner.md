# Electricity planner: game mechanics

The rules the planner's engine ports, each cited to the decompiled game code (`File.cs`
and member). Values that live in prefabs or scene data rather than code cite their source
and a confidence: **high** (read from code), **medium** (one reliable outside source or a
catalog field), **low** (an assumption the owner's in-game check must confirm, §8).

Every number the engine uses is a rule key in `ElectricityRules.Default`
(`shared/.../domain/model/electricity/ElectricityRules.kt`). Remote Config's
`ELECTRICITY_RULES` can correct any of them without an app release.

## 1. Sources

- **Game build:**
  - Rust Dedicated Server, Steam app 258550.
  - Depot 258552 (Linux), manifest `6773091159195243897`, dated 12/08/2026 20:44:03.
  - Fetched 2026-12-13.
- **Files:** only the code, `RustDedicated_Data/Managed/Assembly-CSharp.dll` (10,466,632
  bytes) and `Assembly-CSharp-firstpass.dll` (1,108,304 bytes, which holds the
  Time of Day sky, `TOD_*`).
- **Tools:**
  - DepotDownloader 3.4.0 (SteamRE, GitHub release `DepotDownloader-macos-arm64.zip`);
  - .NET SDK 11.0.101 (Homebrew formula `dotnet`);
  - ilspycmd 11.3.0.10298 (NuGet, ICSharpCode).
- **To repeat:**

  ```bash
  R=~/Development/rust-decompiled
  printf 'regex:^RustDedicated_Data/Managed/Assembly-CSharp(-firstpass)?\\.dll$\n' > $R/files.txt
  $R/tools/depotdownloader/DepotDownloader -app 258550 -os linux \
      -filelist $R/files.txt -dir $R/dl
  export DOTNET_ROOT=/opt/homebrew/opt/dotnet/libexec DOTNET_ROLL_FORWARD=Major
  ilspycmd -p -o $R/<depot>-<manifest>/src -r $R/dl/RustDedicated_Data/Managed \
      $R/dl/RustDedicated_Data/Managed/Assembly-CSharp.dll
  ilspycmd -p -o $R/<depot>-<manifest>/src-firstpass \
      $R/dl/RustDedicated_Data/Managed/Assembly-CSharp-firstpass.dll
  ```

  The DLLs and the decompiled sources stay outside the repository.
- **Catalog:** the items behind §2 come from thedome's `items` collection (`io` field),
  which thedome's scraper fills from rusthelp's `ioInfo`.

## 2. Inventory

*Pending: the catalog export.* One row per catalog item with Electric or Fluid ports:
short name, English name, kinds, consumption, generation, ports in catalog order (name,
direction, kind, game slot index, main power input), game class, handling and confidence.

## 3. Core: `IOEntity`

### 3.1 Slots and wires

- An entity has `inputs` and `outputs`, arrays of `IOSlot` (`IOEntity.cs`, class `IOSlot`).
  A slot has a `niceName` (the port name the catalog shows), a `type` (`IOType`: Electric,
  Fluidic, Kinetic, Generic, Industrial) and `mainPowerSlot` (true on the input that powers
  the entity).
- A wire joins one output slot to one input slot (`ConnectTo`). `Init` copies each output's
  link into the target input (`connectedTo`, `connectedToSlot`).
- The entity's own `ioType` decides which queue it runs in (`GetQueueType`): Electric
  entities with no source item go to `ElectricHighPriority`, other Electric ones to
  `ElectricLowPriority`; Fluidic, Kinetic, Generic and Industrial each have their own.

### 3.2 Receiving: `UpdateFromInput(inputAmount, inputSlot)`

1. If the input's type differs from the entity's `ioType`, or is Industrial, it only calls
   `IOStateChanged` and stops. *(So a pump's water output never reaches an electric
   input's logic.)*
2. `UpdateHasPower`: the power flag (`Flags.Reserved8`) is `GetHasPower`, which is
   `inputAmount >= ConsumptionAmount() && inputAmount > 0`.
3. `currentEnergy = CalculateCurrentEnergy(inputAmount, inputSlot)`, by default the amount.
4. It recomputes `GetPassthroughAmount()`. If the energy or the passthrough changed, it
   calls `IOStateChanged` and sets `ensureOutputsUpdated`.
5. It always enqueues itself.

### 3.3 Passing on

- `ConsumptionAmount()` is 1 in `IOEntity`; classes override it, most with a prefab field
  (for example `CeilingLight.consumptionAmount`). **The catalog's consumption is the prefab
  value** and wins over a class default (medium).
- `GetCurrentEnergy() = Clamp(currentEnergy - ConsumptionAmount(), 0, currentEnergy)`.
- `GetPassthroughAmount(slot) = GetCurrentEnergy() / max(1, cachedOutputsUsed)`, integer
  division, and 0 for a slot out of range. `cachedOutputsUsed` counts outputs with a wire
  (`UpdateUsedOutputs`), so what is left after consumption splits evenly between connected
  outputs only, and the remainder of the division is lost.

### 3.4 The process queue

- `ServerMgr.Update` calls `IOEntity.ProcessQueue()` once per server frame.
- For each queue in turn it dequeues entities and calls `UpdateOutputs()` while the queue is
  not empty, its frame budget (`frameBudgetElectricHighPriorityMs` 1, `…LowPriorityMs`
  0.5, `frameBudgetFluidMs` 0.25 ms of real time) is not spent, and the entity at the head
  did not already block this frame (`HasBlockedUpdatedOutputsThisFrame`).
- Entities enqueued while the queue runs are processed in the same frame, so a fresh chain
  powers up end to end in one frame.
- **`UpdateOutputs()`** first asks `ShouldUpdateOutputs()`:
  - Less than `responsetime` (0.1 s) since this entity's last update: it re-enqueues
    itself, marks the frame as blocked, and does nothing now.
  - Otherwise it records the time as its last update, even when nothing will be sent, and
    an entity with no outputs stops there.
- Then, only if `ensureOutputsUpdated` is set, it clears the flag and calls
  `UpdateFromInput(GetPassthroughAmount(i), connectedToSlot)` on every connected output in
  slot order. A fluid output sends 0 when the target refuses the liquid
  (`AllowLiquidPassthrough`, §5).
- **The throttle is what shapes loops:** an entity can push at most once per 0.1 s, so a
  self-feeding XOR or a memory cell wired to itself changes state about ten times a second,
  plus frame rounding.

### 3.5 Root entities and start-up

- `IsRootEntity()` is true for `ElectricBattery`, `SolarPanel`, `ElectricWindmill`,
  `FuelGenerator`, `ElectricGenerator`, `ElectricalCombiner`, `Splitter`, `PressurePad`,
  `LiquidContainer`, `ElectricWaterWheel`, `ReactiveTarget`, `MicrophoneStandIOEntity` and
  `PowergridIOAccessPoint`.
- `Init()` runs when an entity spawns or loads. A root entity schedules
  `MarkDirtyForceUpdateOutputs` one second later (`Invoke(…, Random.Range(1f, 1f))`).
- `MarkDirty()` → `TouchInternal()`: recompute the passthrough; if it changed, call
  `IOStateChanged` and set `ensureOutputsUpdated`; enqueue.
- Nothing else pushes at start, so **nothing has power during the first second** and
  everything downstream of a root powers up when the root pushes.
- When wiring changes, `SendChangedToRoot` walks the main power inputs up to the roots and
  calls `OnCircuitChanged`. The planner builds the network once per run, so this applies
  only to classes that call it themselves.

### 3.6 Flicker

`IOStateChanged` counts changes: more than 5 within 1 s makes `IsFlickering()` true, and
`DesiredPower()` then reports the full consumption even when the input is short.
`DesiredPower()` is what batteries and water containers use to work out their drain.
Otherwise it is the consumption once `currentEnergy` covers it, 0 before that, and 0 for any input
but the main power input. Tests: `FlickerTest`.

### 3.7 Planner choices

| Key | Value | Source | Confidence |
|---|---|---|---|
| `Engine.framesPerSecond` | 60 | `ConVar.FPS.limit` caps a server at 240 by default; populated servers run lower. The 0.1 s throttle dominates, so 30–240 change readings by one frame at most. | medium |
| `Engine.responseTimeSeconds` | 0.1 | `IOEntity.responsetime` | high |
| `Engine.rootStartDelaySeconds` | 1.0 | `IOEntity.Init`, `Random.Range(1f, 1f)` | high |
| `Engine.flickerChanges` | 5 | `IOEntity.IsFlickering` | high |
| `Engine.flickerWindowSeconds` | 1.0 | `IOEntity.IsFlickering` | high |

- **No frame budget:** the planner processes each queue until it is empty or its head
  blocked. A plan of about 100 elements stays inside the real budget on a healthy server.
- **Invokes before the queue:** within one frame, due invokes run first, then the queues in
  the order ElectricHighPriority, ElectricLowPriority, Fluidic, Kinetic, Generic,
  Industrial. Unity does not fix the order of different components' updates; this order
  lets an invoke's change go out in the same frame. *(low)*
- The generic fallback for an Electric-only item with a generation and no class of its own
  is `ElectricGenerator`: a root that consumes 0, holds its generation as energy
  (`GetCurrentEnergy`) and splits it between connected outputs.

### 3.8 Golden rows

Synthetic test fixtures: `genericSource` (`test.source`, generation 100, two outputs) and
`genericConsumer` (`test.consumer`, consumption 5, one input, one output). At 60 frames per
second the roots push in frame 60, at 1.0 s.

| Test | Setup | After | Expected |
|---|---|---|---|
| `nothing flows before the first second` | source → consumer | 59 frames | consumer input 0, not powered |
| `a source powers a consumer at one second` | source → consumer | 60 frames | consumer input 100, powered; wire 100 |
| `a consumer below its need stays unpowered` | source → consumer needing 150 | 60 frames | input 100, not powered, passes 0 |
| `a source splits between connected outputs` | source → two consumers | 60 frames | each wire 50 |
| `a source powers a chain of consumers in one frame` | source → A → B → C | 60 frames | inputs 100, 95, 90; wires 100, 95, 90 |
| `an unconnected output sends nothing` | source → A | 60 frames | A powered, A's output reading 0 |


### 3.9 Settled in the port

- `currentEnergy` and `GetCurrentEnergy()` keep the game's names; on the JVM the field's
  getter is renamed so the two do not clash.
- Network build: elements in plan order; `UNKNOWN_PORT` for a wire naming a missing element
  or port; `INVALID_WIRE` for a wire starting at an input, ending at an output, joining two
  kinds, joining an element to itself, or meeting an occupied slot. The first valid wire
  wins. A wire on an element that was placed but not built is not reported again: that
  element's `UNKNOWN_ELEMENT` covers it.
- Invokes due in one frame fire in time order, ties in scheduling order; one scheduled while
  they run waits for a later frame.

## 4. Time

### 4.1 Game clock

- `TOD_Time.Update` (firstpass) advances the sky by `Time.deltaTime × 1440 /
  DayLengthInMinutes` in-game minutes per real second, in 1/30 s steps. With
  `UseTimeCurve`, `AddHours` maps the step through `TimeCurve`, which makes some hours
  pass faster than others. `TOD_Sky` computes `SunriseTime` and `SunsetTime` from the
  scene's latitude and date and sets `IsDay` and `IsNight`.
- `DayLengthInMinutes` (default 30 in code, settable through `env.daylength`), the curve,
  the latitude and the date are **scene data**, not code.
- The planner's model: **day hours and night hours each pass at a constant rate**.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `Clock.daySeconds` | 2700 | Community guides: a vanilla cycle is about an hour, 45 minutes of day | medium |
| `Clock.nightSeconds` | 900 | Same guides: 15 minutes of night | medium |
| `Clock.sunriseHour` | 6.0 | `TOD_WorldParameters.Latitude` defaults to 0, which gives a 12-hour day; Rust's scene value is unknown | low |
| `Clock.sunsetHour` | 18.0 | As above | low |

Golden rows:

| Test | Expected |
|---|---|
| `start hour is the first hour` | `hourOfDay(0) == startHour` |
| `one cycle later the hour repeats` | `cycleSeconds == 3600`; `hourOfDay(3600) == startHour` |
| `a day hour lasts 225 seconds` | from 12:00, `hourOfDay(225) == 13.0` |
| `a night hour lasts 75 seconds` | from 0:00, `hourOfDay(75) == 1.0` |
| `night hours last as doc §4 says` | from 18:00, `hourOfDay(900) == 6.0` |
| `the 1 h per second speed follows the hour` | `gameSecondsPerHourAt` is 225 by day and 75 by night |

### 4.2 Sun

`SolarPanel.SunUpdate`, run from a work queue at least 5 s apart with a random 0–2 s
extra delay:

- at night the output is 0;
- by day it is `FloorToInt(maximalPowerOutput × InverseLerp(dot_minimum,
  dot_maximum, Dot(sunSampler.forward, SunDirection)) × healthFraction)`, with
  `dot_minimum` 0.1 and `dot_maximum` 0.6 (code defaults), and 0 when the sun is hidden.

The planner's panel is unshaded, at full health, and faces the noon sun. The sun crosses a
half circle from sunrise to sunset, so the angle from noon is
`θ = 180° × |hour − noon| / (sunset − sunrise)` and the dot product is `cos θ`. The panel
gives its full output while `θ ≤ 53.1°` and nothing once `θ ≥ 84.3°` (low: the real path
depends on the scene's latitude).

### 4.3 Wind

Task 5 records `ElectricWindmill`'s rule.

## 5. Fluids

- **Same graph:** water uses the same slots and queue (`IOType.Fluidic`). The amount on a
  water link is a **signal of available water**, not a flow:
  - a container passes `Clamp(liquid, 0, maxOutputFlow)` (`LiquidContainer.GetCurrentEnergy`);
  - a water consumer counts as supplied when that signal reaches its consumption (§3.2).
- **Drains:**
  - `LiquidContainer.UpdateDrainAmount` walks downstream from the container's water
    outputs, through entities that pass liquid, to depth 16 (`backtracking × 2`). It sums
    the `DesiredPower()` of every entity that is On and does not block draining
    (containers block).
  - It clamps the sum to `maxOutputFlow` (6 in code; prefabs may differ) and, while the sum
    is above 0, `DeductFuel` removes that much water every second.
  - It re-runs at most every 0.2 s when the container updates its outputs, and 0.1 s after
    that.
- **Pushing between containers:**
  - A container with `autofillOutputs` pushes `autofillTickAmount` (2) every
    `autofillTickRate` (2 s, randomised by ±20 %) to the containers downstream, to depth
    32, split evenly between them (`PushLiquidThroughOutputs`).
  - It starts 10 s after water was last added (`waterTransferStartTime`).
  - `server.waterContainersLeaveWaterBehind` keeps the last unit back.
- **Fresh and salt:** water moves as an item, `water` or `water.salt`. A drain is told which
  liquid it draws (`SetFuelType`); a container holds one liquid, and a target that cannot
  accept the liquid is skipped.
- **Height:** `AllowLiquidPassthrough` checks handle heights against gravity sources. The
  planner assumes a correctly built base, so every water link passes (spec non-goal "Base
  building").
- **Unit:** amounts are counts of the liquid item, in millilitres.
- Tasks 11 and 12 add rain, catchers and the water machines.

## 6. Wire colours

`WireTool.WireColour`, in order: Gray, Red, Green, Blue, Yellow, Pink, Purple, Orange, White,
LightBlue. The enum also has `Invisible` and `Count`; the planner leaves them out, since it
draws every wire.

## 7. Components

The sources (§7.1–§7.4) are root entities (`IsRootEntity`), consume nothing and send all of
their output through slot 0 (`GetPassthroughAmount` returns `currentEnergy` for slot 0, 0 for any
other), so they never split between outputs. None logs power events. `electric.generator.small`
(Test Generator, 100 rW, three outputs) is the generic source (§3.7) and splits between its
connected outputs.

### 7.1 `SolarPanel`

`electric.solarpanel.large` (20 rW).

- **Rule:** `ServerInit` adds the panel to `SunUpdateWorkQueue` with `lastSunUpdate` set to
  −4 s; `RunJob` runs `SunUpdate` once `lastSunUpdate` reaches 5 s and then sets it to a random
  −2…0 s. So the first update comes 9 s in, and each next one 5–7 s later. `SunUpdate` gives 0
  at night (`TOD_Sky.IsNight`); by day it gives `FloorToInt(maximalPowerOutput ×
  InverseLerp(dot_minimum, dot_maximum, dot) × healthFraction)`, 0 when the sun is hidden, and
  calls `MarkDirty` only when the value changed.
- **Planner:** full health, never hidden, `dot` from §4.2's sun model (`GameClock.sunDot`).
  The output changes only on an update.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `SolarPanel.dot_minimum` | 0.1 | field default | high |
| `SolarPanel.dot_maximum` | 0.6 | field default | high |
| `SolarPanel.firstSunUpdateSeconds` | 9.0 | `ServerInit` −4 s, `RunJob` 5 s | high |
| `SolarPanel.sunUpdateSeconds` | 5.0 | `RunJob` | high |
| `SolarPanel.sunUpdateJitterSeconds` | 2.0 | `RunJob`'s `Random.Range(-2, 0)` | high |

Slots: output 0 `Electric Output`.

| Test | Expected |
|---|---|
| `a solar panel gives full output at noon` | from 12:00, after 10 s: 20 |
| `a solar panel gives nothing at sunrise` | from 6:00: 0 (the sun is 89° off) |
| `a solar panel gives part of its output in the late afternoon` | from 17:00: 5 (17:02, 75.6°) |
| `a solar panel gives nothing at sunset` | from 18:00: 0 (night) |
| `a solar panel gives nothing at night` | from 0:00: 0 |
| `a solar panel changes only on its update tick` | frame 539: 0; frame 540: 20 |
| `a solar panel is a root entity` | root, consumption 0 |

### 7.2 `ElectricWindmill`

`generator.wind.scrap` (150 rW).

- **Rule:** `ServerInit` calls `InvokeRandomized(WindUpdate, 1, 20, 2)`. `WindUpdate` sets
  `currentEnergy = FloorToInt(maxPowerGeneration × WindSpeedScale)` and marks dirty on a change.
  `GetWindSpeedScale` is `Clamp01(InverseLerp(0, 50, cachedHeight) × 0.5 + PerlinNoise(…))`,
  the noise drifting with position and time; 0 when the turbine is blocked (`AmIVisible`).
- **Planner:** the scale is the plan's `windPercent` / 100, clamped to 0–100 %, defaulting to
  the noise's average of about 0.5 with the height term left out (low confidence: a turbine
  high on a base gets up to 0.25 more). With a fixed wind only the first update matters.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `ElectricWindmill.firstWindUpdateSeconds` | 1.0 | `InvokeRandomized` delay | medium (its random spread is not modelled) |
| `ElectricWindmill.defaultWindPercent` | 50 | Perlin noise average | low |

Slots: output 0 `Power Out`.

| Test | Expected |
|---|---|
| `a wind turbine follows its wind setting` | 40 %: 60 |
| `a wind turbine uses the average wind by default` | unset: 75 |
| `a wind turbine clamps out of range wind` | 140 %: 150; −20 %: 0 |
| `a wind turbine starts at one second` | frame 59: 0; frame 60: 150 |
| `a wind turbine is a root entity` | root, consumption 0 |

### 7.3 `FuelGenerator`

`electric.fuelgenerator.small` (40 rW).

- **Rule:** `CalculateCurrentEnergy` is `outputEnergy` while On, else 0. `UpdateFromInput`
  turns it on for power into slot 0 and off for power into slot 1, then runs the base.
  `TurnOn` and `TurnOff` set the flag, recompute the energy and mark dirty; `RPC_EngineSwitch`
  is the player's switch. `FuelConsumption` turns it off once the fuel runs out.
- **Planner:** fuel never runs out (spec); `switchedOn` starts it running; `Toggle` is the
  switch; switching logs `SWITCHED_ON` / `SWITCHED_OFF`.

Slots: input 0 `Force Start`, input 1 `Force Stop`, output 0 `Power Out`. No keys.

| Test | Expected |
|---|---|
| `a generator switched on generates` | at 1 s: 40, on |
| `a generator switched off gives nothing` | 0, off |
| `toggling a generator switches it` | Toggle: 40 next frame; Toggle: 0; events on, off |
| `force start and force stop switch a generator` | power into Force Start: 40; into Force Stop: 0 |

### 7.4 `ElectricWaterWheel`

`generator.water` (30 rW).

- **Rule:** `ServerInit` adds the wheel to `WaterWheelUpdateWorkQueue`, which runs
  `PowerUpdate` at most once a second, the first time on its next run. In open river water the
  output is `CeilToInt(|waterFlowAlignment| × maxPowerGenerationFromWater)`; the ocean scales it
  by a noise speed, other water gives 0, closed water a tenth, and a player on the wheel drives
  it by hand. `ConsumptionAmount` is not overridden (1), but the passthrough ignores it.
- **Planner:** in a river, aligned with the flow, nobody on it: the full output from the
  first frame. No keys.

Slots: output 0 `Power Out`.

| Test | Expected |
|---|---|
| `a water wheel gives its full output from the first frame` | frame 1: 30 |

### 7.5 `ElectricBattery`

`electric.battery.rechargable.small` (15 rW, 400 rWm), `.medium` (50 rW, 9 000 rWm) and `.large`
(100 rW, 24 000 rWm). The charge is `rustWattSeconds`, up to `maxCapactiySeconds` (rWm × 60).

- **Rule:**
  - *Root:* `IsRootEntity`, consumes nothing, `WantsPower` until full.
  - *Charging:* power into input 0 starts `AddCharge` once a second (`IOStateChanged`,
    `InvokeRandomized(…, 1, 1, 0.1)`); losing it stops `AddCharge`. `AddCharge` adds
    `Min(currentEnergy, DesiredPower()) × chargeRatio`. `DesiredPower` is 0 once full, otherwise
    `Min(currentEnergy, FloorToInt(maxOutput × maximumInboundEnergyRatio))`, so at most four
    times the output counts.
  - *Discharging:* `DischargeQueue` runs `CheckDischarge` once a second. Under 5 rW·s it turns
    the battery off; otherwise it stores `GetDrain()` as `activeDrain` and turns it on when an
    output is wired. While on, `TickUsage` takes `activeDrain` once a second (only from 1 rW·s
    up), and Power Output carries the full `maxOutput` while the charge is at least 1 rW·s.
  - *Drain:* `GetDrain` sums `DesiredPower` over everything reachable from Power Output through
    entities that pass power on (`WantsPassthroughPower`, `AllowDrainFrom`, which the fuel
    generator, the branch and the D flip-flop override), of the battery's `ioType`
    (`ShouldDrainBattery`), capped at `maxOutput`; plus 1 for Fully Charged while full. A
    consumer counts only once powered (§3.6).
  - *Full:* `ChargeChanged` sets the full flag when `RoundToInt(charge / 60) ≥ capacity / 60`,
    and clears it below that only while the drain beats the last charge. Fully Charged carries
    1 rW while it is set.
  - *Flicker:* while the input flickers, the highest of the last 5 inputs replaces
    `currentEnergy` (§3.6).
- **Planner:** `startLevelPercent`, clamped to 0–100, sets the start charge. `levelPercent()` is
  100 while the full flag is set, 0 below the 5 rW·s discharge floor, and otherwise the share of
  the capacity held, kept within 1–99, so `FULL` and `EMPTY` fall where the game's flags do.
  `stored()` is the charge in rW·s. The 0.1 s jitter of the one-second invokes is not modelled.
  `chargeRatio` is 0.25 in code, but the prefab sets it: the item description promises "a
  maximum of 80% efficiency". Capacities and outputs are prefab values, taken from item pages.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `ElectricBattery.maximumInboundEnergyRatio` | 4 | field default | high |
| `ElectricBattery.chargeRatio` | 0.8 | item description (code default 0.25) | medium |
| `ElectricBattery.tickRateSeconds` | 1 | `tickRateSeconds`, `InvokeRandomized` | high |
| `ElectricBattery.dischargeCheckSeconds` | 1 | `DischargeWorkQueue.RunJob` | high |
| `ElectricBattery.dischargeMinimumCharge` | 5 | `CheckDischarge`, item description | high |
| `ElectricBattery.outputMinimumCharge` | 1 | `GetPassthroughAmount`, `TickUsage` | high |
| `ElectricBattery.fullChargeOutput` | 1 | `GetPassthroughAmount` slot 1, `GetDrain` | high |
| `ElectricBattery.fullChargeRoundingSeconds` | 60 | `RefreshFullChargeFlag` | high |
| `ElectricBattery.inputHistorySize` | 5 | `inputHistorySize` | high |
| `<short name>.maxOutput` | 15 / 50 / 100 | rusthelp, Rust Clash, Facepunch wiki | medium |
| `<short name>.maxCapactiySeconds` | 24 000 / 540 000 / 1 440 000 | the same, rWm × 60 | medium |

Slots: input 0 `Power In`, output 0 `Power Output`, output 1 `Fully Charged`.

| Test | Expected |
|---|---|
| `a battery stores 80 percent of its input` | small, 50 rW in, at 11 s: 400 |
| `a battery takes at most four times its output` | small, 100 rW in (60 counts), at 11 s: 480 |
| `a battery supplies up to its maximum output` | a full small battery into a large one: 15 |
| `a battery drains what its consumers need and empties` | small at 1 %, 5 rW load: 5 left at 48.5 s; `EMPTY` and the load's `POWER_LOST` at 49 s; off at 50 s |
| `a battery stops charging at full and reports it` | small at 99 %, 100 rW in: 99 % at 5.5 s; `FULL` at 6 s, Fully Charged 1 rW; then 24 000 |
| `a battery charges and supplies at the same time` | small at 50 %, 100 rW in, 5 rW load: 12 430 at 11 s; the load gets 15 |
| `a battery starts at its start level` | large at 50 %: 720 000, 50 % |
| `clamps out of range start level` | 140: 24 000, 100 %; −5: 0, 0 % |
| `a battery is a root source` | root, consumption 0, no power events |
| `empties at night` | large solar panel, small battery, 5 rW load from 15:00: over 100 at dusk; one `EMPTY`, at night, at dusk + (charge − 5) / 5 s ± 3 s |
| `battery stays in bounds over ten days` | large solar panel, large battery, 5 rW load: within 0–capacity and 0–100 % for ten days |

## 8. Reference circuits
