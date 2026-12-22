# Electricity planner: game mechanics

The rules the planner's engine ports, each cited to the decompiled game code (`File.cs`
and member). Values that live in prefabs or scene data rather than code cite their source
and a confidence: **high** (read from code), **medium** (one reliable outside source or a
catalog field), **low** (an assumption the owner's in-game check must confirm, §8).

Every number the engine uses is a rule key in `ElectricityRules.Default`
(`shared/.../domain/model/electricity/ElectricityRules.kt`). A wrong number is fixed in a
release: the app reads no Remote Config parameters (§9.5).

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

Source: the thedome catalog, `GET api.rusthub.me/items/details?id=…`, field `io` (MongoDB `items`),
exported 2026-12-13: 113 of 1453 items carry `io`. One row per item: 56 generic, 1 generic source,
47 with their own class (Task 5: 4, Task 6: 3, Task 7: 5, Task 8: 3, Task 9: 5, Task 10: 16, Task
11: 7, Task 12: 4) and 9 hidden.

- **Ports:** catalog order; `inN` / `outN` is the game slot (the index among inputs or outputs).
  A bracketed letter marks a port of another kind than the item's first port. ★ marks the main
  power input of each kind: the prefab's `IOSlot.mainPowerSlot` is not in the code, so the
  planner takes the first input of the kind whose name contains “Power”, else the first input
  of the kind (medium); the Root Combiner counts both inputs (§7.8). Plans reference ports by
  name, so a repeated name (⚠) reaches only its first slot.
- **Class:** the game class by name and behaviour, from the `IOEntity` subclasses in the
  decompiled code (§1); “—” where no IO class matches (the IO part may be a child entity).
- **Handling:**
  - *own → Task N:* the class's IO behaviour differs from a generic consumer or source
    (routing, logic, state, time, sensing, storage).
  - *generic:* the catalog's numbers on the base `IOEntity` (§3). Overrides that only fix the
    consumption, drive visuals or act outside the planner (notes) are approximated, as the spec
    allows for items without coded behaviour.
  - *generic source:* `GenericSource` (§3.7).
  - *hidden:* industrial machines (a spec non-goal), items without ports and admin items.
- **Units:** electric amounts in rW, fluid amounts in ml/min, as the catalog gives them.

| Short name | Name | Kinds | Use | Make | Ports | Class | Handling | Conf. | Notes |
|---|---|---|---|---|---|---|---|---|---|
| `abovegroundpool` | Above Ground Pool | F |  |  |  | `PaddlingPool` | hidden | medium | no ports in the catalog |
| `autoturret` | Auto Turret | E | 10 rW |  | in0 Power In★; out0 Has Target; out1 Low Ammo; out2 No Ammo | `AutoTurret` | own → Task 10 | high | status outputs |
| `boombox` | Boom Box | E | 10 rW |  | in0 Power In★; in1 Toggle Play; out0 Audio Out | `DeployableBoomBox` | generic | low | Audio Out passes the rest on |
| `cctv.camera` | CCTV Camera | E | 3 rW |  | in0 Power In★ | `CCTV_RC` | generic | high |  |
| `ceilinglight` | Ceiling Light | E | 2 rW |  | in0 Power In★; out0 Passthrough | `CeilingLight` | generic | high |  |
| `command.block` | Command Block | E |  |  | in0 Power In★; out0 Passthrough | `CommandBlock` | hidden | high | admin only |
| `connected.speaker` | Connected Speaker | E | 1 rW |  | in0 Power/Audio In★; out0 Audio Passthrough | `ConnectedSpeaker` | generic | high |  |
| `discoball` | Disco Ball | E | 1 rW |  | in0 Power★; out0 Passthrough | — | generic | low | no IO class found |
| `discofloor` | Disco Floor | E | 1 rW |  | in0 Audio In★; out0 Audio Passthrough | `DiscoFloor` | generic | high |  |
| `electric.andswitch` | AND Switch | E |  |  | in0 Input A★; in1 Input B; out0 Power Out | `ANDSwitch` | own → Task 8 | high |  |
| `electric.audioalarm` | Audio Alarm | E | 1 rW |  | in0 Power In★ | `AudioAlarm` | generic | high |  |
| `electric.battery.rechargable.large` | Large Rechargeable Battery | E |  |  | in0 Power In★; out0 Power Output; out1 Fully Charged | `ElectricBattery` | own → Task 6 | high |  |
| `electric.battery.rechargable.medium` | Medium Rechargeable Battery | E |  |  | in0 Power In★; out0 Power Output; out1 Fully Charged | `ElectricBattery` | own → Task 6 | high |  |
| `electric.battery.rechargable.small` | Small Rechargeable Battery | E |  |  | in0 Power In★; out0 Power Output; out1 Fully Charged | `ElectricBattery` | own → Task 6 | high |  |
| `electric.blocker` | Blocker | E |  |  | in0 Power In★; in1 Block Passthrough; out0 Power Out | `ElectricalBlocker` | own → Task 7 | high |  |
| `electric.bulbstringlights` | Bulb String Lights | E | 5 rW |  | in0 Power In★; out0 Passthrough | `StringLights` | generic | high |  |
| `electric.button` | Button | E |  | 2 rW | in0 Power In★; out0 Power Out | `PressButton` | own → Task 10 | high |  |
| `electric.cabletunnel` | Cable Tunnel | E | 1 rW |  | in0 Tunnel 1 In★; in1 Tunnel 2 In; in2 Tunnel 3 In; in3 Tunnel 4 In; out0 Tunnel 1 Out; out1 Tunnel 2 Out; out2 Tunnel 3 Out; out3 Tunnel 4 Out | `CableTunnel` | own → Task 7 | high | four separate channels |
| `electric.chandelier` | Chandelier | E | 4 rW |  | in0 Power In★; out0 Passthrough | `Chandelier` | generic | high |  |
| `electric.counter` | Counter | E |  |  | in0 Power In★; in1 Increment Counter; in2 Decrement Counter; in3 Reset Counter; out0 Passthrough | `PowerCounter` | own → Task 9 | high |  |
| `electric.digitalclock` | Digital Clock | E | 1 rW |  | in0 Power In★; out0 Power Out | `DigitalClock` | own → Task 9 | high |  |
| `electric.doorcontroller` | Door Controller | E | 1 rW |  | in0 Power In★; in1 Open; in2 Close; out0 Passthrough | `DoorManipulator` | generic | high | Open/Close only move the door |
| `electric.fairylights` | Fairy Lights | E | 5 rW |  | in0 Power In★; out0 Passthrough | `StringLights` | generic | high |  |
| `electric.flasherlight` | Flasher Light | E | 1 rW |  | in0 Power In★; out0 Passthrough | `FlasherLight` | generic | high |  |
| `electric.fluorescentlight` | Fluorescent Light | E | 1 rW |  | in0 Power In★; out0 Passthrough | `SimpleLight` | generic | medium |  |
| `electric.fluorescentlight.ceiling` | Ceiling Fluorescent Light | E | 2 rW |  | in0 Power In★; out0 Passthrough | `SimpleLight` | generic | medium |  |
| `electric.fuelgenerator.small` | Small Generator | E |  | 40 rW | in0 Force Start★; in1 Force Stop; out0 Power Out | `FuelGenerator` | own → Task 5 | high |  |
| `electric.furnace` | Electric Furnace | E | 3 rW |  | in0 Power In★ | `ElectricFurnaceIO` | generic | high |  |
| `electric.generator.small` | Test Generator | E |  | 100 rW | out0 Power Output 1; out1 Power Output 2; out2 Power Output 3 | `ElectricGenerator` | generic source | high | §3.7 |
| `electric.hbhfsensor` | HBHF Sensor | E | 1 rW |  | in0 Power In★; out0 Power Out | `HBHFSensor` | own → Task 10 | high |  |
| `electric.heater` | Electric Heater | E | 3 rW |  | in0 Power In★; out0 Passthrough | `ElectricalHeater` | generic | high |  |
| `electric.igniter` | Igniter | E | 2 rW |  | in0 Power In★ | `Igniter` | generic | high |  |
| `electric.laserdetector` | Laser Detector | E | 1 rW |  | in0 Power In★; out0 Power Out | `LaserDetector` | own → Task 10 | high |  |
| `electric.orswitch` | OR Switch | E |  |  | in0 Input A★; in1 Input B; out0 Power Out | `ORSwitch` | own → Task 8 | high |  |
| `electric.pressurepad` | Pressure Pad | E |  |  | in0 Power In★; out0 Power Out | `PressurePad` | own → Task 10 | high |  |
| `electric.random.switch` | RAND Switch | E |  |  | in0 Power In★; in1 Set; in2 Reset; out0 Power Out | `RANDSwitch` | own → Task 9 | high | a blocker with a random state |
| `electric.rf.broadcaster` | RF Broadcaster | E | 1 rW |  | in0 Power In★ | `RFBroadcaster` | own → Task 10 | high |  |
| `electric.rf.receiver` | RF Receiver | E | 1 rW |  | in0 Power In★; out0 Power Out | `RFReceiver` | own → Task 10 | high |  |
| `electric.seismicsensor` | Seismic Sensor | E | 1 rW |  | in0 Power In★; out0 Power Out | `SeismicSensor` | own → Task 10 | high |  |
| `electric.simplelight` | Simple Light | E | 1 rW |  | in0 Power In★; out0 Passthrough | `SimpleLight` | generic | high |  |
| `electric.sirenlight` | Siren Light | E | 1 rW |  | in0 Power In★; out0 Passthrough | `SirenLight` | generic | high |  |
| `electric.solarpanel.large` | Large Solar Panel | E |  | 20 rW | out0 Electric Output | `SolarPanel` | own → Task 5 | high |  |
| `electric.splitter` | Splitter | E |  |  | in0 Power In★; out0 Power Out 1; out1 Power Out 2; out2 Power Out 3 | `Splitter` | own → Task 7 | high |  |
| `electric.spotlight` | Spot Light | E | 5 rW |  | in0 Power In★; out0 Passthrough | `OrientableLight` | generic | medium |  |
| `electric.spotlight.tripod` | Tripod Spot Light | E | 5 rW |  | in0 Power In★; out0 Passthrough | `OrientableLight` | generic | medium |  |
| `electric.sprinkler` | Sprinkler | F | 120 ml/min |  | in0 Water In★; out0 Passthrough | `Sprinkler` | own → Task 12 | high |  |
| `electric.switch` | Switch | E |  |  | in0 Power In★; in1 Switch On; in2 Switch Off; out0 Power Out | `ElectricSwitch` | own → Task 10 | high |  |
| `electric.tablelight` | Electric Table Lamp | E | 1 rW |  | in0 Power In★; out0 Passthrough | `SimpleLight` | generic | medium |  |
| `electric.teslacoil` | Tesla Coil | E | 25 rW |  | in0 Power In★ | `TeslaCoil` | generic | high | draws up to its consumption when short |
| `electric.timer` | Timer | E |  |  | in0 Power In★; in1 Toggle On; out0 Power Out | `CustomTimerSwitch` | own → Task 9 | high | a `TimerSwitch` whose length the player sets |
| `electric.wallcabinet` | Wall Cabinet | E | 1 rW |  | in0 Power In★; out0 Passthrough | — | generic | low | no IO class found |
| `electric.xorswitch` | XOR Switch | E |  |  | in0 Input A★; in1 Input B; out0 Power Out | `XORSwitch` | own → Task 8 | high |  |
| `electrical.branch` | Electrical Branch | E |  |  | in0 Power In★; out0 Power Out; out1 Branch Out | `ElectricalBranch` | own → Task 7 | high |  |
| `electrical.combiner` | Root Combiner | E |  |  | in0 Root Power 1★; in1 Root Power 2★; out0 Combined Power Out | `ElectricalCombiner` | own → Task 7 | high | root sources only |
| `electrical.memorycell` | Memory Cell | E |  |  | in0 Power In★; in1 Set; in2 Reset; in3 Toggle; out0 Output; out1 Inverted Output | `ElectricalDFlipFlop` | own → Task 9 | high | the D flip-flop |
| `elevator` | Elevator | E | 5 rW |  | in0 Call Elevator; in1 Call Elevator; in2 Power In★ | `Elevator` | generic | high | Call Elevator inputs only call it; ⚠ repeated port name: Call Elevator |
| `fluid.combiner` | Fluid Combiner | F |  |  | in0 Water In 1★; in1 Water In 2★; in2 Water In 3★; out0 Water Out | `ElectricalCombiner` (fluid) | own → Task 11 | medium | the Root Combiner's class on fluid (§7.37) |
| `fluid.splitter` | Fluid Splitter | F |  |  | in0 Water In★; out0 Water Out 1; out1 Water Out 2; out2 Water Out 3 | `Splitter` (fluid) | own → Task 11 | medium | the Splitter's class on fluid (§7.37) |
| `fluid.switch` | Fluid Switch & Pump | FE |  |  | in0 Fluid Input★; in1 Toggle (E); in2 Pump Power★ (E); out0 Fluid Output | `FluidSwitch` | own → Task 11 | high | an ElectricSwitch on fluid |
| `fogmachine` | Fogger-3000 | E |  |  | in0 Toggle★; in1 Turn On; in2 Turn Off | `FogMachine` | generic | high | inputs are triggers |
| `fridge` | Fridge | E | 5 rW |  | in0 Power In★ | `Fridge` | generic | high |  |
| `gamesroom.minifridge` | Bar Games Minifridge | E | 2 rW |  | in0 Power In★ | `Fridge` | generic | medium |  |
| `generator.biofuel` | Biofuel Generator | E | 5 rW |  | in0 Power In★; out0 Needs Stirring | `BiofuelGenerator` | own → Task 10 | high | a consumer; Needs Stirring is a status output |
| `generator.water` | Water Wheel | E |  | 30 rW | out0 Power Out | `ElectricWaterWheel` | own → Task 5 | high |  |
| `generator.wind.scrap` | Wind Turbine | E |  | 150 rW | out0 Power Out | `ElectricWindmill` | own → Task 5 | high |  |
| `gunrack.horizontal` | Horizontal Weapon Rack | E | 1 rW |  | in0 Power In★; out0 Passthrough | — | generic | low | no IO class found |
| `gunrack_tall.horizontal` | Tall Weapon Rack | E | 1 rW |  | in0 Power In★; out0 Passthrough | — | generic | low | no IO class found |
| `gunrack_wide.horizontal` | Wide Weapon Rack | E | 1 rW |  | in0 Power In★; out0 Passthrough | — | generic | low | no IO class found |
| `hitchtroughcombo` | Hitch & Trough | F |  |  | in0 Water In★ | `LiquidContainer` (child) | own → Task 11 | low | the trough's child water store; §7.35 |
| `hopper` | Hopper | EI | 8 rW |  | in0 Power In★; in1 Industrial In★ (I); out0 Industrial Out (I) | `Hopper` | hidden | high | industrial |
| `industrial.combiner` | Industrial Combiner | I |  |  | in0 Industrial In 1★; in1 Industrial In 2; in2 Industrial In 3; out0 Industrial Out | IOEntity (industrial) | hidden | high | industrial |
| `industrial.conveyor` | Industrial Conveyor | IE | 1 rW |  | in0 Industrial Input★; in1 Power In★ (E); in2 Turn On (E); in3 Turn Off (E); out0 Industrial Output; out1 Passthrough (E); out2 Filter Fail (E); out3 Filter Pass (E) | `IndustrialConveyor` | hidden | high | industrial |
| `industrial.crafter` | Industrial Crafter | IE | 1 rW |  | in0 Industrial In★; in1 Power In★ (E); in2 Toggle (E); in3 Blueprints In; in4 Turn On (E); in5 Turn Off (E); out0 Industrial Out; out1 Blueprint Out | `IndustrialCrafter` | hidden | high | industrial |
| `industrial.electric.furnace` | Industrial Electric Furnace | E | 3 rW |  | in0 Power In★ | `ElectricFurnaceIO` | generic | medium |  |
| `industrial.splitter` | Industrial Splitter | I |  |  | in0 Industrial In★; out0 Industrial Out 1; out1 Industrial Out 2; out2 Industrial Out 3 | IOEntity (industrial) | hidden | high | industrial |
| `industrial.wall.light` | Industrial Wall Light | E | 1 rW |  | in0 Power In★; out0 Passthrough | `SimpleLight` | generic | medium |  |
| `industrial.wall.light.blue` | Blue Industrial Wall Light | E | 1 rW |  | in0 Power In★; out0 Passthrough | `SimpleLight` | generic | medium |  |
| `industrial.wall.light.green` | Green Industrial Wall Light | E | 1 rW |  | in0 Power In★; out0 Passthrough | `SimpleLight` | generic | medium |  |
| `industrial.wall.light.red` | Red Industrial Wall Light | E | 1 rW |  | in0 Power In★; out0 Passthrough | `SimpleLight` | generic | medium |  |
| `jukebox` | Jukebox | E | 10 rW |  | in0 Power In★; in1 Toggle Play; out0 Audio Out | `DeployableBoomBox` | generic | medium | Audio Out passes the rest on |
| `laserlight` | Laser Light | E | 1 rW |  | in0 Power/Audio In★; out0 Audio Passthrough | `LaserLight` | generic | high |  |
| `microphonestand` | Microphone Stand | E | 5 rW |  | in0 Power In★; out0 Audio Out | `MicrophoneStandIOEntity` | generic | low | an audio root in the game |
| `mini fridge` | Mini Fridge | E | 2 rW |  | in0 Power In★ | `Fridge` | generic | medium |  |
| `modularcarlift` | Modular Car Lift | E | 5 rW |  | in0 Power In★ | `ModularCarGarage` | generic | high |  |
| `neonsigntr` | Twitch Rivals Neon Sign | E | 1 rW |  | in0 Power In★; out0 Passthrough | `NeonSign` | generic | medium |  |
| `paddlingpool` | Paddling Pool | F |  |  |  | `PaddlingPool` | hidden | high | no ports in the catalog |
| `paintabletarget.reactive` | Paintable Reactive Target | E | 1 rW |  | in0 Power In★; in1 Reset; in2 Lower; out0 Power Out | `PaintableReactiveTarget` | own → Task 10 | high | adds nothing to `ReactiveTarget` (§7.29) |
| `powered.water.purifier` | Powered Water Purifier | FE | 5 rW |  | in0 Water In★; in1 Power In★ (E); out0 Water Out | `PoweredWaterPurifier` | own → Task 12 | high |  |
| `ptz.cctv.camera` | PTZ CCTV Camera | E | 3 rW |  | in0 Power In★ | `CCTV_RC` | generic | medium |  |
| `samsite` | SAM Site | E | 25 rW |  | in0 Power In★; in1 Invert Mode; out0 Has Target; out1 Low Ammo; out2 No Ammo; out3 Passthrough | `SamSite` | own → Task 10 | high | status outputs |
| `searchlight` | Search Light | E | 10 rW |  | in0 Power In★; out0 Passthrough | `SearchLight` | generic | high |  |
| `sign.neon.125x125` | Small Neon Sign | E | 2 rW |  | in0 Power In★; out0 Passthrough | `NeonSign` | generic | high |  |
| `sign.neon.125x215` | Medium Neon Sign | E | 4 rW |  | in0 Power In★; out0 Passthrough | `NeonSign` | generic | high |  |
| `sign.neon.125x215.animated` | Medium Animated Neon Sign | E | 5 rW |  | in0 Power In★; in1 Frame 1; in2 Frame 2; in3 Frame 3; out0 Passthrough | `NeonSign` | generic | high | Frame inputs pick frames |
| `sign.neon.xl` | Large Neon Sign | E | 6 rW |  | in0 Electric Input★; out0 Passthrough | `NeonSign` | generic | high |  |
| `sign.neon.xl.animated` | Large Animated Neon Sign | E | 7 rW |  | in0 Power In★; in1 Frame 1; in2 Frame 2; in3 Frame 3; in4 Frame 4; in5 Frame 5; out0 Passthrough | `NeonSign` | generic | high | Frame inputs pick frames |
| `smart.alarm` | Smart Alarm | E | 1 rW |  | in0 Power In★; out0 Power Out | `SmartAlarm` | generic | high | the alarm is an app push |
| `smart.switch` | Smart Switch | E |  |  | in0 Power In★; in1 Switch On; in2 Switch Off; out0 Power Out | `SmartSwitch` | own → Task 10 | high |  |
| `snowmachine` | Snow Machine | E |  |  | in0 Toggle★; in1 Turn On; in2 Turn Off | `SnowMachine` | generic | high | inputs are triggers |
| `soundlight` | Sound Light | E | 1 rW |  | in0 Power/Audio In★; out0 Audio Passthrough | `AudioVisualisationEntityLight` | generic | medium |  |
| `spookyspeaker` | Spooky Speaker | E |  |  | in0 Turn On★; in1 Turn Off | `SpookySpeaker` | generic | high | inputs are triggers |
| `storage.monitor` | Storage Monitor | E | 1 rW |  | in0 Power In★; out0 Power Out; out1 Passthrough | `StorageMonitor` | own → Task 10 | high | status output |
| `storageadaptor` | Storage Adaptor | IE | 1 rW |  | in0 Industrial In★; in1 Power In★ (E); out0 Industrial Out; out1 Passthrough (E) | `IndustrialStorageAdaptor` | hidden | high | industrial |
| `strobelight` | Strobe Light | E |  |  | in0 Toggle★; in1 Turn On; in2 Turn Off | `StrobeLight` | generic | high | inputs are triggers |
| `target.reactive` | Reactive Target | E | 1 rW |  | in0 Power In★; in1 Reset; in2 Lower; out0 Power Out | `ReactiveTarget` | own → Task 10 | high |  |
| `telephone` | Telephone | E | 1 rW |  | in0 Power In★; out0 Call Passthrough | `Telephone` | own → Task 10 | medium | Call Passthrough is a status output |
| `vending.machine` | Vending Machine | E | 5 rW |  | in0 [Fridge] Power In★ | `VendingMachine` | generic | high |  |
| `water.barrel` | Water Barrel | F |  |  | in0 Water In★; out0 Water Out | `LiquidContainer` | own → Task 11 | high |  |
| `water.catcher.large` | Large Water Catcher | F |  |  | in0 Water In★; out0 Water Out | `WaterCatcher` | own → Task 11 | high |  |
| `water.catcher.small` | Small Water Catcher | F |  |  | in0 Water In★; out0 Water Out | `WaterCatcher` | own → Task 11 | high |  |
| `water.purifier` | Water Purifier | F |  |  | in0 Water In★; out0 Water Out | `WaterPurifier` | own → Task 12 | high |  |
| `waterpump` | Water Pump | EF | 5 rW | 510 ml/min | in0 Power In★; out0 Water Output (F) | `WaterPump` | own → Task 12 | high |  |
| `xmas.lightstring.advanced` | Deluxe Christmas Lights | E | 5 rW |  | in0 Power In★; out0 Passthrough | `ChristmasLights` | generic | high |  |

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
  plus frame rounding. The OR and XOR switches cut a loop back into their main input instead
  (§7.12, §7.13).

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
- **One pending call per method:** Facepunch's invoke handler keys an invoke by its entity and
  method (`InvokeAction.Equals`). `InvokeHandlerBase.QueueAdd` drops a pending add of the same
  key and `ApplyAdds` replaces the scheduled one, so invoking a pending method again moves it,
  and `InvokeRepeating` restarts from the new call (`Facepunch.UnityEngine.dll`).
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

### 3.10 Child entities

- A few prefabs spawn a second IO entity as part of themselves (`IChildIOEntityProvider`):
  the purifiers spawn the `LiquidContainer` that holds their fresh water (§7.40). The catalog
  shows the pair as one item with the ports of both.
- The planner builds such an element as its entity plus its children (`IoEntity.children`).
  Each child owns the ports the game puts on it (a purifier's Water Out), the parent the
  rest, and a wire joins the part that owns its port. A wire from an element to itself stays
  invalid, whichever parts it joins.
- A child starts and initialises right after its parent and runs in the queues like any
  entity. It takes its rules under `<shortName>.storage` and none of the element's settings.
  The element's readings and events are the parent's; its output reading adds the
  children's.

### 3.11 Problems

`ProblemFinder` lists what the planner marks on the board: the build problems first, then each
element's in plan order. A child's problems are its parent's (§3.10). It reads the run as it
stands, so a consumer reads unpowered, though not underpowered, until the roots start at 1 s
(§3.5).

- **Consumers:** an element that reports its power (`logsPower`) and consumes more than 0.
  Sources, gates, batteries and containers are not consumers; the pump (§7.39) and the powered
  purifier (§7.41) are.
- `INPUT_UNCONNECTED`: a consumer whose main power input has no wire.
- `UNDERPOWERED`: a consumer whose main power input is wired and carries power, too little
  for its power flag (`HasPower`, §3.2). One that gets nothing is off, not underpowered: a
  switch, a sensor or a blocker upstream may hold it off on purpose, and the readings show
  it unpowered.
- `NON_ROOT_SOURCE`: a Root Combiner input wired from an entity that is not a root (§7.8).
- `NO_FLUID_SOURCE`: an element that needs water (sprinklers, purifiers) that holds none and has
  no water source upstream through water inputs. A container is a source while it holds water;
  a child's parent is upstream of it.
- `NOT_WORKING`: `loopDetected` of the Root Combiner (§7.8) and the XOR switch (§7.13), and
  `shortCircuit` of the memory cell (§7.14).

| Test | Expected |
|---|---|
| `INPUT_UNCONNECTED is reported` | an element missing from the catalog, an unwired consumer and an unwired barrel: `UNKNOWN_ELEMENT`, then `INPUT_UNCONNECTED` for the consumer |
| `UNDERPOWERED is reported` | 4 rW into a 5 rW consumer, and a barrel under an empty barrel: `UNDERPOWERED` for the consumer only |
| `a consumer that gets nothing is off, not underpowered` | a source, a switch left off, a consumer: no problem |
| `NON_ROOT_SOURCE is reported` | a branch into a Root Combiner |
| `NO_FLUID_SOURCE is reported` | a sprinkler under an empty barrel; not an unpowered purifier holding salt water, nor a sprinkler under its empty store |
| `NOT_WORKING is reported` | a memory cell with both outputs wired back into it |
| `a healthy circuit has no problems` | a source feeding a consumer and a pump, the pump over a 1 % barrel over a sprinkler, at 2 s |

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

### 4.4 Forecast

`ForecastRunner` looks one day-night cycle (`cycleSeconds`) ahead without touching the live
run: it copies the live `Simulation` (`Simulation.copy()`) and runs the copy on with no
further actions and the weather as it is.

- **The copy is exact.** It builds the same structure from the plan without `onStart` or
  `init`, then copies every mutable field through an identity map of parts: entity state,
  slots, the scheduler's queue, watches, the RF registry and the random generator.
- **The random generator copies too.** `CopyableRandom` reproduces `kotlin.random.Random(seed)`
  (XorWow, seeded as `Random(Int)` seeds it) draw for draw and adds `copy()`, so every golden
  row keeps its value.
- **Tests:** `SimulationCopyTest` runs a copy and the live run on side by side for rigs that
  hold every kind of mutable state; `SimulationCopyFieldsTest` compares every field right
  after a copy by reflection, which caught stale state the rigs never showed.
- **It can be stopped.** A forecast calls a checkpoint every game minute (3,600 frames), and
  stops when the checkpoint throws; an idle jump halts at a checkpoint and goes on, stepping
  nothing extra, so checkpoints change no result. Simulation mode's `ForecastJob` runs on its
  own copy, once, and stops at the next checkpoint once its coroutine is cancelled.

- **Samples:** every level sample after now (every 10 in-game minutes).
- **Per storage**, each element with a level: the lowest level from now on, at the first time
  it is reached (now and every `EMPTY` included), and the first `EMPTY` and `FULL` after now.

| Test | Expected |
|---|---|
| `forecast matches running the live simulation forward` | a battery at 50 % behind a switch toggled at 600 s, forecast at 900 s: its samples are the live run's next cycle |
| `battery that runs out at night reports when` | the `empties at night` circuit (§7.5): `EMPTY` at the live run's first, a minimum of 0 |
| `full battery reports its minimum and no empty time` | a large battery at 100 % under a 5 rW load: the live run's lowest sample, at its first time; no `EMPTY` or `FULL` |
| `forecast leaves the live simulation untouched` | its snapshot, events and samples are the same before and after |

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
- Containers, catchers, the fluid splitter and switch, pumps, purifiers and sprinklers are
  §7.35–7.43.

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

### 7.6 `Splitter`

`electric.splitter` (Splitter); the Fluid Splitter uses the same class (§7.37).

- **Rule:** a root entity (§3.5) that consumes nothing. `GetPassthroughAmount(slot)` gives 0
  to an output without a wire. Otherwise it divides `currentEnergy` by the connected outputs
  (`cachedOutputsUsed`, 1 when none), and the connected outputs, counted from output 0, get one
  more each until the remainder runs out. `OnCircuitChanged` forces an update on rewiring,
  which the planner does not need (§3.5).
- **Planner:** as the game.

Slots: input 0 `Power In`; outputs 0–2 `Power Out 1`–`Power Out 3`.

| Test | Expected |
|---|---|
| `a splitter divides power evenly between connected outputs` | 100 rW, three outputs: 34, 33, 33 |
| `a splitter gives the remainder to its first outputs` | 50 rW (a full medium battery), three outputs: 17, 17, 16 |
| `an unconnected splitter output gets nothing and the rest share` | 100 rW, outputs 1 and 3: 50, none, 50 |
| `a splitter is a root entity` | root, consumption 0 |

### 7.7 `ElectricalBranch`

`electrical.branch` (Electrical Branch).

- **Rule:** `ConsumptionAmount` is 0, so the whole input passes on. Output 1 (`Branch Out`)
  gets `Min(currentEnergy, branchAmount)`; output 0 (`Power Out`) gets
  `Clamp(currentEnergy − branchAmount, 0, currentEnergy)`. `branchAmount` starts at 2, and
  `SetBranchOffPower`, the only way a player sets it, clamps it to 1–10 000 000.
  `AllowDrainFrom` is true for both outputs, as in `IOEntity`.
- **Planner:** the element's `branchAmount` setting, clamped the same way; none means 2.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `ElectricalBranch.branchAmount` | 2 | field default | high |
| `ElectricalBranch.minimumBranchAmount` | 1 | `SetBranchOffPower` | high |
| `ElectricalBranch.maximumBranchAmount` | 10 000 000 | `SetBranchOffPower` | high |

Slots: input 0 `Power In`; output 0 `Power Out`, output 1 `Branch Out`.

| Test | Expected |
|---|---|
| `a branch sends its amount to the branch output and the rest on` | 100 rW, amount 30: 70 on, 30 to the branch |
| `a branch takes nothing for itself` | amount 45: the outputs add up to 100 |
| `a branch defaults to two` | no setting: 98 and 2 |
| `clamps out of range branch amount` | amount 0: 99 and 1; amount 150: 0 and 100 |

### 7.8 `ElectricalCombiner`

`electrical.combiner` (Root Combiner); the Fluid Combiner uses the same class (§7.37).

- **Rule:** a root entity that consumes nothing and passes on the sum of its inputs
  (`GetPassthroughAmount` ignores the slot). `HasPower` is input 1 or 2 above 0
  (`UpdateHasPower`); a third input, the Fluid Combiner's, passes on but sets no power.
- **Loops:** before it records an input above 0, `UpdateFromInput` calls
  `IsConnectedTo(this, slot, backtracking × 2, defaultReturn: true)`. That search follows main
  power inputs upstream; if it reaches the combiner, the input is recorded as 0 and `Reserved7`
  is set. A search that runs out of depth answers `defaultReturn`, so an input whose source is
  15 or more steps upstream is cut as well. The planner counts both inputs as main power inputs
  (`mainPowerSlot` is prefab data; medium): with only the first, a loop into the second would
  never be cut.
- **Non-root input:** both inputs are `rootConnectionsOnly`, so the wire tool refuses a wire
  from an entity that is not a root entity (`WireTool`; §3.5 lists the roots). The planner keeps
  such a wire but records 0 for it (`fedByRoot` is false), and Task 13 reports it as
  `NON_ROOT_SOURCE`.
- **Not working:** `loopDetected` (`Reserved7`): the last input was cut as a loop.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `IOEntity.backtracking` | 8 | static field (server variable) | high |

Slots: input 0 `Root Power 1`, input 1 `Root Power 2`; output 0 `Combined Power Out`.

| Test | Expected |
|---|---|
| `a root combiner sums its root inputs` | two Test Generators: 200 |
| `a root combiner passes nothing from a non-root input` | a branch's 30 and a Test Generator's 100: 100 |
| `a root combiner cuts a loop back into itself` | generator → combiner → splitter, splitter output 1 back into input 2: the combiner sends 100, the consumer on output 2 gets 50 |
| `a root combiner cuts an input 15 or more steps from its source` | 14 splitters between the generator and input 1, a generator on input 2: 200; 15 splitters: 100 |
| `a root combiner is a root entity` | root, consumption 0 |

### 7.9 `ElectricalBlocker`

`electric.blocker` (Blocker).

- **Rule:** consumes nothing. Input 1 (`Block Passthrough`) sets `On` while it has power
  (`UpdateBlocked`, which calls `MarkDirty` when `On` changes); input 0 (`Power In`) goes
  through `IOEntity.UpdateFromInput`. While `On`, `GetPassthroughAmount` is 0. `HasPower` is
  input 0 above 0. `WantsPower` is false while `On`, except on input 0 while flickering, so a
  battery's drain search (§7.5) stops at a closed blocker. `RANDSwitch` (Task 9) extends it.
- **Planner:** as the game.

Slots: input 0 `Power In`, input 1 `Block Passthrough`; output 0 `Power Out`.

| Test | Expected |
|---|---|
| `a blocker passes power through` | 100 |
| `a powered block input stops the passthrough` | 0 |
| `the passthrough returns when the block input loses power` | a 10 rW block input that turns off at 60 s: 0 at 30 s, 100 at 90 s |

### 7.10 `CableTunnel`

`electric.cabletunnel` (Cable Tunnel, 1 rW).

- **Rule:** four channels, input *n* to output *n*, each passed on whole (the consumption is
  not taken off). `IOStateChanged` records a channel's amount; `UpdateOutputs` sends each
  connected output its channel's recorded amount and never clears `ensureOutputsUpdated`.
  `WantsPower` is always true.
- **Quirk:** `IOStateChanged` runs only when `UpdateFromInput` sees `currentEnergy` or the
  passthrough change, and `currentEnergy` is the last amount received on any channel. A channel
  that brings the amount the tunnel last received is therefore not recorded, and its output
  keeps its old value. The planner reproduces this; it is on the list to check in game.

Slots: inputs 0–3 `Tunnel 1 In`–`Tunnel 4 In`; outputs 0–3 `Tunnel 1 Out`–`Tunnel 4 Out`.

| Test | Expected |
|---|---|
| `a cable tunnel carries each channel to its own output in full` | 100 on channel 1, 15 on channel 2: 100 and 15 |
| `a channel that brings the amount the tunnel already holds is not recorded` | 100 on both channels: 100 and 0 |

### 7.11 `ANDSwitch`

`electric.andswitch` (AND Switch).

- **Rule:** consumes nothing. `UpdateFromInput` stores Input A or Input B, lights `On` while
  both have power, and goes on to `IOEntity.UpdateFromInput`. `GetPassthroughAmount` is the
  larger input while both have power, else 0. `HasPower` is either input above 0. `WantsPower`
  is true only for the larger input (A when equal), and only while both have power, so a
  battery behind the switch drains through that input alone. No loop guard.
- **Planner:** as the game. No gate logs power events (`logsPower` false).

Slots: input 0 `Input A`, input 1 `Input B`; output 0 `Power Out`.

The gate tables feed Input A 30 rW and Input B 70 rW (a Test Generator through a branch set
to 30) and give what a consumer on the output gets and whether the gate is lit, for no input,
A only, B only and both.

| Test | Expected |
|---|---|
| `an and switch passes the larger input only when both are powered` | 0 off, 0 off, 0 off, 70 on |
| `an and switch consumes nothing and logs no power events` | consumption 0, `logsPower` false |

### 7.12 `ORSwitch`

`electric.orswitch` (OR Switch).

- **Rule:** consumes nothing. `UpdateFromInput` first calls `IsConnectedTo(this, slot,
  backtracking)` (depth 8, `defaultReturn` false): an input whose main power wire leads back to
  the switch is stored as 0. It then stores the input, lights `On` while either has power and
  goes on to `IOEntity.UpdateFromInput`. `GetPassthroughAmount` is the larger input. `HasPower`
  is either input above 0. `WantsPower` is true for the larger input (A when equal), for both
  while flickering, and for neither while both are 0.
- **Planner:** as the game. Only Input A is a main power input (§2), so the guard cuts a loop
  back into A but not one into B (medium; on the in-game check list).

| Test | Expected |
|---|---|
| `an or switch passes the larger powered input` | 0 off, 30 on, 70 on, 70 on |
| `an or switch consumes nothing and logs no power events` | consumption 0, `logsPower` false |
| `an or switch cuts a loop back into its main input` | a 10 rW pulse into B, the output back into A through a branch set to 1: the switch sends 10 while the branch returns 9; 0.5 s after the pulse stops, 0 |

### 7.13 `XORSwitch`

`electric.xorswitch` (XOR Switch).

- **Rule:** consumes nothing. `UpdateFromInput` stores an input above 0 as 0 when
  `IsConnectedTo(this, slot, backtracking)` finds its wire leading back, setting `Reserved7`.
  It then stores the input, updates the lights and goes on to `IOEntity.UpdateFromInput`.
  `GetPassthroughAmount` is 0 while both inputs have power, else the larger. `WantsPower` is
  true for both inputs while exactly one has power. `On` is lit while exactly one has power;
  the first update of the lights comes 0.1 s late (`UpdateFlags_Delayed`).
- **Loops:** as for the OR switch, only a loop into Input A is cut. A loop into Input B
  oscillates at the throttle (§3.4): the output changes state every 0.1 s, ten times a game
  second at 60 frames per second.
- **Not modelled:** after a server restart the output stays 0 until each input whose light
  was saved lit arrives again (`input1Set`, `input2Set`). A planner run starts fresh.
- **Not working:** `loopDetected` (`Reserved7`).

| Key | Value | Source | Confidence |
|---|---|---|---|
| `XORSwitch.updateFlagsDelaySeconds` | 0.1 | the first `Invoke` in `UpdateFromInput` | high |

| Test | Expected |
|---|---|
| `an xor switch passes an input only when exactly one is powered` | 0 off, 30 on, 70 on, 0 off |
| `an xor switch consumes nothing and logs no power events` | consumption 0, `logsPower` false |
| `xor feedback loop oscillates and settle returns` | a Test Generator into A, the output back into B through a branch: `settle()` returns; over the next 60 frames the output alternates between 100 and 0, changing 10 times |
| `an xor switch cuts a loop back into its main input` | the same with the generator on B and the loop into A: 100 on every frame of a second, `loopDetected` |

### 7.14 `ElectricalDFlipFlop`

`electrical.memorycell` (Memory Cell).

- **Rule:** consumes nothing; `HasPower` follows Power In only. Set, Reset and Toggle store
  their amounts; a change, or any update of Power In, runs `UpdateState`. That does nothing
  without power. With power, the cell turns on while Set has power (Set wins over Reset), off
  while only Reset has power, flips while only Toggle has power, and otherwise holds; a change
  calls `MarkDirtyForceUpdateOutputs`. It starts off.
- **Outputs:** `UpdateOutputs` sends `currentEnergy` (from Power In) to Output while on and to
  Inverted Output while off, the other gets 0, and it never clears `ensureOutputsUpdated`.
  `AllowDrainFrom` follows the state (both while flickering), so a battery drains only through
  the live output.
- **Short circuit:** before each input, `DetectShortCircuit` follows both outputs downstream
  (`OutputsConnectedTo`, depth 8). If both lead back to the cell, `Reserved7` is set and every
  input above 0, Power In included, counts as 0, so the cell goes dark.
- **Toggle held high:** every update of Power In flips the cell again while Toggle still has
  power, as in the game.
- **Not working:** `shortCircuit` (`Reserved7`).

Slots: inputs 0–3 `Power In`, `Set`, `Reset`, `Toggle`; output 0 `Output`, output 1
`Inverted Output`.

The tests power the cell from a Test Generator and pulse test levers (10 rW, on for 0.5 s)
into Set, Reset and Toggle; they read Output and Inverted Output.

| Test | Expected |
|---|---|
| `a memory cell starts off with power on the inverted output` | 0, 100 |
| `set turns a memory cell on and it stays on` | after a Set pulse: 100, 0 |
| `reset turns a memory cell off` | Set, then Reset: 0, 100 |
| `set wins over reset` | both held: 100, 0 |
| `toggle flips a memory cell each time` | one Toggle pulse: 100, 0; a second: 0, 100 |
| `a memory cell without power ignores its inputs` | a Set pulse without power: 0, 0; then 10 rW of power: 0, 10 |
| `a memory cell with both outputs wired back into it is shorted` | Output → branch → Reset, Inverted Output → branch → Set: both outputs 0, `shortCircuit` |

### 7.15 `PowerCounter`

`electric.counter` (Counter).

- **Rule:** consumes nothing; `HasPower` follows Power In only. Any update above 0 on Increment
  Counter adds 1, on Decrement Counter takes 1 (not below 0), on Reset Counter sets the count
  to `resetTargetNumber`; the count stays within 0–999, and a change calls `MarkDirty`. Every
  update above 0 counts, so an input that changes between two powered amounts counts again.
  From the target on, `GetPassthroughAmount` passes Power In on (`IOEntity` rule); below it,
  0. `WantsPower` is true for Power In only, and only from the target on.
- **Target:** `targetCounterNumber` starts at 10; `SERVER_SetTarget` clamps it to 1–999.
- **Planner:** the element's `counterTarget` setting, clamped the same way; none means 10. No
  setting for the reset value (0) or for the display mode that shows and always passes the
  power (`Reserved3`). The count is the element's `stored` reading.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `PowerCounter.targetCounterNumber` | 10 | field default | high |
| `PowerCounter.minimumTarget` | 1 | `SERVER_SetTarget` | high |
| `PowerCounter.MAX_VALUE` | 999 | constant | high |
| `PowerCounter.resetTargetNumber` | 0 | field default | high |

Slots: inputs 0–3 `Power In`, `Increment Counter`, `Decrement Counter`, `Reset Counter`;
output 0 `Passthrough`.

| Test | Expected (count, passed) |
|---|---|
| `a counter counts each powered pulse` | 3 pulses: 3, 0 |
| `a counter passes power at and after its target` | target 3: 2, 0; 3, 100; 4, 100 |
| `a counter counts down to zero and no further` | 1 up, 2 down: 0, 0 |
| `reset returns a counter to zero` | target 2: 2, 100; after Reset: 0, 0 |
| `a counter defaults to a target of ten` | 9, 0; 10, 100 |
| `clamps out of range counter target` | target 0, one pulse: 1, 100 |

### 7.16 `TimerSwitch`

`electric.timer` (Timer): `CustomTimerSwitch`, a `TimerSwitch` whose length the player sets.

- **Rule:** consumes nothing; `HasPower` follows Power In only. `SwitchPressed`, from a press
  or from Toggle On changing to an amount above 0, starts the timer only when it is off and
  powered: `On`, `MarkDirty`, and `AdvanceTime` every 0.1 s. `AdvanceTime` ends the timer once
  `timerLength` seconds have passed since the start: off, `MarkDirty`. A trigger while it runs
  changes nothing. Losing power ends a running timer. While on and powered it passes Power In
  on (`IOEntity` rule), otherwise 0.
- **Length:** `timerLength` starts at 10 s. `SERVER_SetTime` takes any finite length while the
  timer is off, and the planner takes the whole-second `timerSeconds` setting the same way,
  unclamped: 0 s or less ends the timer in its first `AdvanceTime` tick. Whether that leaves a
  pulse on the output is on the in-game check (§8.10).
- **Not modelled:** the restart of a timer that was running when the server saved
  (`PostServerLoad`). A planner run starts fresh.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `TimerSwitch.timerLength` | 10 | field default | medium |
| `TimerSwitch.advanceTimeSeconds` | 0.1 | `StartTimer`'s `InvokeRepeating` | high |

Slots: input 0 `Power In`, input 1 `Toggle On`; output 0 `Power Out`.

| Test | Expected |
|---|---|
| `a timer passes power for its length after a press` | 5 s, pressed at 2 s: 100 at 6.9 s, 0 at 7.1 s |
| `a timer ignores a trigger while it runs` | pressed again at 5 s: 0 at 7.1 s |
| `a timer starts from its toggle input` | a lever turned on at 2 s: 100 at 6.9 s, 0 at 7.1 s |
| `a timer runs for ten seconds by default` | 100 at 11.9 s, 0 at 12.1 s |
| `a timer of 0 s or less ends in its first tick` | 0 s and −5 s, pressed at 2 s: 0 and off at 2.3 s |
| `a timer without power ignores a press` | pressed unpowered, powered 1 s later: 0, off |

### 7.17 `RANDSwitch`

`electric.random.switch` (RAND Switch): an `ElectricalBlocker` (§7.9) whose state is a coin.

- **Rule:** an update above 0 on Set rolls `Random.Range(0, 2) == 1` and turns the switch on
  or off by it; an update above 0 on Reset turns it off. A change calls `MarkDirty`. While on
  it passes Power In on whole (`GetCurrentEnergy`, no split), otherwise 0. `HasPower` follows
  Power In. `WantsPower` is true for Power In while on.
- **Planner:** the roll comes from the simulation's seeded random (`IoHost.random`, seed 0),
  so a run repeats exactly.

Slots: input 0 `Power In`, input 1 `Set`, input 2 `Reset`; output 0 `Power Out`.

| Test | Expected |
|---|---|
| `a rand switch rolls on each powered set input the same way every run` | twelve Set pulses: the same sequence in two runs, both 0 and 100 in it |
| `reset turns a rand switch off` | once a roll comes up on, a Reset pulse: 0 |

### 7.18 `DigitalClock`

`electric.digitalclock` (Digital Clock, 1 rW).

- **Rule:** lit (`On`) while powered. `OnMinute` checks up to five alarms against the game
  time; a match rings for 5 s, and only while ringing does it pass power on. Losing power stops
  the ringing.
- **Planner:** the plan has no alarm setting (the spec lists none), so the clock lights while
  powered and never rings or passes power. An alarm setting is a follow-up.

Slots: input 0 `Power In`; output 0 `Power Out`.

| Test | Expected |
|---|---|
| `a digital clock lights only while powered and passes nothing without alarms` | powered for 120 s: lit, passes 0; unpowered: dark |

### 7.19 `ElectricSwitch`

`electric.switch` (Switch).

- **Rule:** consumes nothing. `UpdateHasPower`: an update above 0 on Switch On calls
  `SetSwitch(true)`, on Switch Off `SetSwitch(false)`; only Power In sets `HasPower`.
  `CalculateCurrentEnergy` keeps the energy for the two switch inputs. `SetSwitch` changes
  `On` and calls `MarkDirty`. While on it passes `GetCurrentEnergy` whole, otherwise 0.
  `WantsPower` is true for Power In while on. A player's press is `Flip`.
- **Planner:** `switchedOn` is the state at the start. `Toggle` flips it. Every change logs
  `SWITCHED_ON` or `SWITCHED_OFF`. The 0.5 s `Busy` flag gates nothing on the server, so it
  is left out.

Slots: inputs 0–2 `Power In`, `Switch On`, `Switch Off`; output 0 `Power Out`.

| Test | Expected |
|---|---|
| `a switch starts off and passes nothing` | Test Generator → switch → consumer: 0, off |
| `switchedOn sets a switch on at the start` | 100 |
| `toggle flips a switch and logs it` | on: 100, `SWITCHED_ON`; again: 0, `SWITCHED_OFF` |
| `switch on and switch off inputs set a switch` | a pulse into Switch On: 100; into Switch Off: 0 |

### 7.20 `SmartSwitch`

`smart.switch` (Smart Switch): an `AppIOEntity` whose IO code is the same as §7.19 line for
line; `Value` (the companion app's switch) is `SetSwitch`. The planner reuses §7.19.

| Test | Expected |
|---|---|
| `a smart switch toggles like a switch` | on: 100, `SWITCHED_ON` |
| `switch on and switch off inputs set a smart switch` | Switch On pulse: 100; Switch Off pulse: 0 |

### 7.21 `PressButton`

`electric.button` (Button, 2 rW).

- **Rule:** consumes nothing. `Press`, when off: `On` and `Reserved3` (emitting), `MarkDirty`,
  `UnpowerTime` after `pressPowerTime` (clears emitting, `MarkDirty`) and `Unpress` after
  `pressDuration` (off, `MarkDirty`). A deployed button has a `sourceItem`, so while on and
  emitting it passes `Max(pressPowerAmount, input passthrough)`, while on and not emitting 0,
  and while off 0. A press while on changes nothing.
- **In game:** a press sends at least 2 rW for 0.5 s, with or without power; the button stays
  down 5 s. Players describe "a quick charge"; no source gives the times, so both are the
  class's field defaults and on the in-game check list.
- **Planner:** `Press` presses it; `TRIGGERED` at the press, `RELEASED` when it pops back.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `PressButton.pressDuration` | 5 | field default | medium |
| `PressButton.pressPowerTime` | 0.5 | field default | medium |
| `PressButton.pressPowerAmount` | 2 | field default; the catalog's 2 rW | high |

Slots: input 0 `Power In`; output 0 `Power Out`.

| Test | Expected |
|---|---|
| `a powered button passes its input for half a second` | pressed at 2 s: 100 at 2.4 s, 0 at 2.6 s; down until 7 s; `TRIGGERED` 2 s, `RELEASED` 7 s |
| `an unpowered button sends 2 rW` | 2 at 2.4 s, 0 at 2.6 s |
| `a press while the button is down changes nothing` | pressed at 2 s and 4 s: up at 7 s, one `TRIGGERED` |

### 7.22 `BaseDetector`

The base of §7.23–§7.25; no item uses it alone.

- **Rule:** `OnObjects` (something enters) sets `Reserved1` (has contents); `OnEmpty` clears
  it. Each then, if `ShouldTrigger` (powered, by default), calls `OnDetectorTriggered` or
  `OnDetectorReleased` and `MarkDirty`. Passthrough is 0 without contents, otherwise the
  `IOEntity` rule.
- **Planner:** presence detection follows taps (spec): `Toggle` calls `OnObjects`, the next
  `OnEmpty`. Each logs `TRIGGERED` or `RELEASED`, powered or not, since it records what
  happened at the base. What enters counts for the sensor: seen by a laser, standing on a pad,
  a player an HBHF sensor's filter includes.

### 7.23 `PressurePad`

`electric.pressurepad` (Pressure Pad).

- **Rule:** consumes nothing; a root; `ShouldTrigger` is always true. `OnDetectorTriggered`
  sets `Reserved3` (emitting) and invokes `UnpowerTime` after `pressPowerTime`;
  `OnDetectorReleased` and `UnpowerTime` clear it. With contents it passes
  `Max(pressPowerAmount, passthrough)` while emitting, the passthrough while powered, else 0.
  So a pad sends at least 2 rW for 0.5 s when stepped on, then its input while occupied.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `PressurePad.pressPowerTime` | 0.5 | field default | medium |
| `PressurePad.pressPowerAmount` | 2 | field default | medium |

Slots: input 0 `Power In`; output 0 `Power Out`.

| Test | Expected |
|---|---|
| `a powered pad passes its input while occupied` | stepped on at 2 s: 100 at 2.4 s and 2.9 s; left at 3 s: 0; `TRIGGERED`, `RELEASED` |
| `an unpowered pad sends 2 rW for half a second` | 2 at 2.4 s, 0 at 2.6 s while still occupied |

### 7.24 `LaserDetector`

`electric.laserdetector` (Laser Detector, 1 rW).

- **Rule:** `OnFlagsChanged`: while powered with contents, `VisibilityCheck` repeats every
  second from now; otherwise it stops. `VisibilityCheck` sets `Reserved12` (sees something)
  and calls `MarkDirty`. `OnEmpty` clears it, as does `UpdateHasPower` with 0. While it sees
  something it passes `currentEnergy`, the whole input, consumption included.
- **Planner:** what enters is in the beam. The check starts when power and contents meet.
  The game restarts it on every flag change (§3.7); the planner does not, because whatever
  is inside is always seen, so a restart only moves the phase of a check that changes
  nothing.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `LaserDetector.visibilityCheckSeconds` | 1 | `InvokeRepeating` in `OnFlagsChanged` | high |

Slots: input 0 `Power In`; output 0 `Power Out`.

| Test | Expected |
|---|---|
| `a laser detector passes its whole input while it sees something` | 100 in: 100 while detecting, 0 after |
| `a laser detector starts seeing once power arrives` | detecting unpowered: 0; 10 rW on at 3 s: 10 at 3.5 s |

### 7.25 `HBHFSensor`

`electric.hbhfsensor` (HBHF Sensor, 1 rW).

- **Rule:** passes `Min(detectedPlayers, GetCurrentEnergy)`: one rW per player. `OnObjects`
  and `OnEmpty` recount at once (`UpdatePassthroughAmount`, only while powered; a change calls
  `MarkDirty`); `OnObjects` also recounts every second, `OnEmpty` stops that. `UpdateHasPower`
  with 0 sets the count to 0, so after a cut the count returns at the next recount.
- **Planner:** a detection is one player its filter includes. The recount's ±0.1 s jitter
  (`InvokeRandomized`) is left out; the recount runs every 1 s.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `HBHFSensor.updatePassthroughAmountSeconds` | 1 | `InvokeRandomized` in `OnObjects` | high |
| `HBHFSensor.playersOnTap` | 1 | planner | high |

Slots: input 0 `Power In`; output 0 `Power Out`.

| Test | Expected |
|---|---|
| `an hbhf sensor passes one rW per detected player` | 1 while detecting, 0 after; `TRIGGERED`, `RELEASED` |
| `an hbhf sensor counts again within a second of power arriving` | detecting from 2 s, 10 rW from 3 s: 0 at 3.5 s, 1 at 4.5 s |
| `an hbhf sensor counts nobody from a power cut to its next recount` | detecting at 2.5 s, cut at 3 s, back at 3.2 s: 0 at 3.3 s, 1 at 3.7 s |

### 7.26 `SeismicSensor`

`electric.seismicsensor` (Seismic Sensor, 1 rW).

- **Rule:** nearby impacts call `SetVibrationLevel` on powered sensors: a higher level turns
  it on with that level (`MarkDirty`), and every impact re-arms `SetOff` after `holdTime`.
  `SetOff` clears the level (`MarkDirty`). While powered it passes the level, which can exceed
  its input; `UpdateHasPower` with 0 runs `ResetIOState` (level 0, off).
- **Planner:** `Toggle` starts shaking at level 1, the next `Toggle` stops it. While shaking
  the sensor holds its level, and power returning resumes it; once it stops, `SetOff` follows
  `holdTime` later. `TRIGGERED` and `RELEASED` follow the taps.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `SeismicSensor.holdTime` | 3 | constant | high |
| `SeismicSensor.vibrationLevelOnTap` | 1 | planner | high |

Slots: input 0 `Power In`; output 0 `Power Out`.

| Test | Expected |
|---|---|
| `a seismic sensor passes its level while shaken and three seconds after` | shaken 2–4 s: 1 at 6.9 s, 0 at 7.1 s |
| `a seismic sensor resumes when power returns while it shakes` | power cut and back while shaken: 0, then 1 |

### 7.27 `RFBroadcaster`

`electric.rf.broadcaster` (RF Broadcaster, 1 rW), with the game's `RFManager`, ported as
`RfRegistry`.

- **Rule:** `WantsPower` is always true. After the `IOEntity` update, any input above 0 adds
  it to its frequency's broadcasters and 0 removes it. `RFManager`: the first broadcaster on a
  frequency calls `RFSignalUpdate(true)` on its listeners, the last one leaving
  `RFSignalUpdate(false)`; a listener added hears the current state, one removed hears false.
  `ClampFrequency` keeps a frequency within `minFreq`–`maxFreq`.
- **Planner:** one `RfRegistry` per simulation (`IoHost.rf`), since a plan is one base. The
  `rfFrequency` setting is clamped as `ClampFrequency` does; none means the field default 0,
  which clamps to 1. The reserved channels (4760–4790) cannot be set in game; the planner does
  not refuse them.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `RFManager.minFreq` | 1 | static field | high |
| `RFManager.maxFreq` | 999999 | static field | high |
| `RFBroadcaster.frequency` | 0 | field default | medium |

Slots: input 0 `Power In`.

| Test | Expected |
|---|---|
| `a broadcaster that loses power turns its receivers off` | lever on: the receiver (on a Test Generator) passes 99; off: 0 |

`RfRegistryTest` covers the registry: a listener hears the state when it joins, the first
broadcaster starting and the last stopping, and off when it leaves.

### 7.28 `RFReceiver`

`electric.rf.receiver` (RF Receiver, 1 rW).

- **Rule:** after the `IOEntity` update, an input above 0 while off adds it as a listener, and
  0 removes it and turns it off. `RFSignalUpdate(on)` sets `On` and calls `MarkDirty` when the
  state differs, but never turns an unpowered receiver on. While on it passes
  `GetCurrentEnergy`. `WantsPower` is true while on.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `RFReceiver.frequency` | 0 | field default | medium |

Slots: input 0 `Power In`; output 0 `Power Out`.

| Test | Expected |
|---|---|
| `a powered broadcaster powers receivers on its frequency and no others` | receiver on 100: 99; on 200: 0 |
| `an unpowered receiver turns on when power arrives` | 0, then 9 with 10 rW; one on a silent frequency stays at 0 |
| `clamps out of range frequency` | broadcaster at 0 reaches a receiver at 1; at 1,000,000 one at 999,999 |

### 7.29 `ReactiveTarget`

`target.reactive` (Reactive Target, 1 rW) and `paintabletarget.reactive`, whose class adds
nothing.

- **Rule:** consumes 1 rW; a root. `On` is upright, off is lowered; `Reserved1` marks a
  knockdown. A hit that empties `knockdownHealth` knocks an upright target down: lowered,
  knocked down, `QueueReset`, `SendPowerBurst`. `QueueReset` invokes `ResetTarget` after 6 s,
  or 0.25 s while Reset has power. `ResetTarget` stands a lowered target up when `CanToggle`
  and `CanReset` allow; `LowerTarget` lowers one that is not knocked down when `CanToggle` and
  `CanLower` allow. `CanToggle`: more than 1 s (0.25 s while Reset has power) since the last
  toggle. `CanLower`/`CanReset` let the stronger of the two inputs win. `SendPowerBurst`
  records the time and calls `MarkDirtyForceUpdateOutputs` now and after
  `activationPowerTime` × 1.01. Inputs above 0 on Reset and Lower call `ResetTarget` and
  `LowerTarget`; only Power In reaches the `IOEntity` update.
- **Output:** while lowered: the passthrough when powered; when unpowered and knocked down,
  `activationPowerAmount` until `activationPowerTime` after the toggle; else 0.
- **Planner:** `Press` is a knockdown hit. `TRIGGERED` at the knockdown, `RELEASED` when it
  stands up again. A target starts upright.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `ReactiveTarget.activationPowerTime` | 0.5 | field default | medium |
| `ReactiveTarget.activationPowerAmount` | 1 | field default | medium |
| `ReactiveTarget.queueResetSeconds` | 6 | `QueueReset` | high |
| `ReactiveTarget.queueResetWithInputSeconds` | 0.25 | `QueueReset` | high |
| `ReactiveTarget.toggleCooldownSeconds` | 1 | `CanToggle` | high |
| `ReactiveTarget.toggleCooldownWithInputSeconds` | 0.25 | `CanToggle` | high |
| `ReactiveTarget.burstRefreshFactor` | 1.01 | `SendPowerBurst` | high |

Slots: inputs 0–2 `Power In`, `Reset`, `Lower`; output 0 `Power Out`.

| Test | Expected |
|---|---|
| `a knocked down target passes power until it stands up six seconds later` | hit at 2 s: 99 at 7.9 s, 0 at 8.1 s; `TRIGGERED` 2 s, `RELEASED` 8 s |
| `an unpowered knocked down target sends 1 rW for half a second` | 1 at 2.4 s, 0 at 2.6 s |
| `lower and reset inputs move a target` | Lower pulse: 99, still 99 after it ends; Reset pulse: 0 |
| `a paintable target is a reactive target` | `paintabletarget.reactive` knocked down: 99 |

### 7.30 `StorageMonitor`

`storage.monitor` (Storage Monitor, 1 rW).

- **Rule:** a change in the watched container, while powered, turns it on (`MarkDirty`) and
  invokes `ResetSwitch` 0.5 s later (off, `MarkDirty`). Power Out passes
  `Min(1, GetCurrentEnergy)` while on, else 0; Passthrough passes `GetCurrentEnergy`, less
  1 while on.
- **Planner:** `Press` is a change in the container. `TRIGGERED` when it fires, `RELEASED`
  when it resets.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `StorageMonitor.resetSwitchSeconds` | 0.5 | `OnContainerChanged` | high |

Slots: input 0 `Power In`; output 0 `Power Out`, output 1 `Passthrough`.

| Test | Expected (Power Out, Passthrough) |
|---|---|
| `a storage monitor pulses when its contents change` | 0, 99; at 2.4 s 1, 98; at 2.6 s 0, 99 |
| `a storage monitor resets half a second after the last change` | changes at 2 s and 2.3 s: on at 2.7 s, off at 2.9 s; `RELEASED` at 2.8 s |
| `an unpowered storage monitor ignores changes` | off, no events |

### 7.31 `AutoTurret`

`autoturret` (Auto Turret, 10 rW from the catalog, as `ConsumptionAmount` returns).

- **Rule:** `IOStateChanged`: powered and offline → `InitiateStartup` (online after 2 s);
  unpowered and online, or booting → `InitiateShutdown` (offline now). Offline clears the
  target. `SetTarget` with a different target calls `MarkDirtyForceUpdateOutputs` when Has
  Target is wired. Outputs pass `Min(1, GetCurrentEnergy)`: Has Target while it has a target,
  Low Ammo at 50 rounds or fewer, No Ammo at none.
- **Planner:** a plan's turret is loaded, so Low Ammo and No Ammo pass 0. `Toggle` puts a
  target in range or takes it away; an online turret has it at once (the game's scan runs
  every 0.2 s), and one coming online picks it up. `TRIGGERED` and `RELEASED` follow Has
  Target.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `AutoTurret.startupSeconds` | 2 | `InitiateStartup` | high |

Slots: input 0 `Power In`; outputs 0–2 `Has Target`, `Low Ammo`, `No Ammo`.

| Test | Expected |
|---|---|
| `a turret comes online two seconds after power arrives` | off at 2.9 s, on at 3.2 s |
| `an online turret reports a target` | target at 4–5 s: Has Target 1, then 0; ammo outputs 0; `TRIGGERED`, `RELEASED` |
| `a target seen while booting counts once the turret is online` | target from 2 s: 0 at 2.9 s, 1 at 3.2 s |

### 7.32 `SamSite`

`samsite` (SAM Site, 25 rW from the catalog, as `ConsumptionAmount` returns).

- **Rule:** `HasPower` follows Power In only. A change on Invert Mode flips the target mode,
  which changes what it shoots, not its power. `SetTarget` with a new target calls
  `MarkIODirty` (forgets the last passthrough, `MarkDirtyForceUpdateOutputs`). Outputs:
  Has Target, Low Ammo and No Ammo pass `Min(1, GetCurrentEnergy)` when they apply;
  Passthrough passes `GetCurrentEnergy`. Targets are scanned only while powered.
- **Planner:** loaded; `Toggle` as for the turret, counted while powered.

Slots: input 0 `Power In`, input 1 `Invert Mode`; outputs 0–3 `Has Target`, `Low Ammo`,
`No Ammo`, `Passthrough`.

| Test | Expected |
|---|---|
| `a sam site passes power on and reports a target` | Passthrough 75; target: Has Target 1, then 0; ammo outputs 0 |

### 7.33 `BiofuelGenerator`

`generator.biofuel` (Biofuel Generator): a consumer of `powerConsumption` (5 rW from the
catalog) that turns food into fuel.

- **Rule:** `DesiredPower` is 0 unless cooking (`Reserved3`: food in, stirred and powered).
  Needs Stirring passes 1 while powered and `Reserved4` (food in, not stirred) is set, so the
  two never hold together.
- **Planner:** it holds food. Stirred, it cooks and a battery counts its 5 rW; `Toggle`
  raises "needs stirring", which stops the cooking, or clears it. Both are logged as
  `TRIGGERED` and `RELEASED`.

Slots: input 0 `Power In`; output 0 `Needs Stirring`.

| Test | Expected |
|---|---|
| `a biofuel generator flags stirring while powered` | 0; flagged: 1; cleared: 0 |
| `a biofuel generator does not cook while it needs stirring` | `DesiredPower` 5, then 0 |

### 7.34 `Telephone`

`telephone` (Telephone, 1 rW).

- **Rule:** Call Passthrough passes the `IOEntity` passthrough while a call rings or runs;
  every change of call state calls `MarkDirtyForceUpdateOutputs`. The phone needs power to
  call (`RequirePower`), and losing power hangs up.
- **Planner:** `Toggle` starts a call when powered and ends it; `TRIGGERED` and `RELEASED`.
  Confidence stays medium, as in §2.

Slots: input 0 `Power In`; output 0 `Call Passthrough`.

| Test | Expected |
|---|---|
| `a call passes power while it lasts` | 99 during the call, 0 after |
| `losing power ends a call` | 10 rW: 9; cut and restored: 0; `RELEASED` and `POWER_LOST` at the cut, `POWER_RESTORED` after |

### 7.35 `LiquidContainer`

`water.barrel` (Water Barrel) and `hitchtroughcombo` (Hitch & Trough). `HitchTrough` is a
`StorageContainer` without IO; its Water In belongs to the child `LiquidContainer` it spawns
(`waterStoragePrefab`), which the planner builds in its place. Rows use `test.tap`, a fluid
consumer that is On while any water reaches it and draws 5 ml a second (`test.tap.big`: 20).

- **Rule:**
  - *Store:* one slot, so one liquid at a time (`water` or `water.salt`), up to
    `maxStackSize` ml. `ItemContainer.AddItem` tops up the held liquid and
    `Item.MoveToContainer` fills an empty slot to the size; the rest is lost. A root
    (`IsRootEntity`), On while it holds liquid (`UpdateOnFlag`).
  - *Signal:* `GetCurrentEnergy` is `Clamp(liquid, 0, maxOutputFlow)`, which the `IOEntity`
    passthrough splits between connected outputs. `OnInventoryDirty` does not mark the IO
    dirty, so the signal only changes when the container next updates its outputs.
  - *Drain:* `UpdateDrainAmount` walks downstream from Water Out to depth `backtracking × 2`
    through entities that let liquid pass (`AllowLiquidPassthrough`), never into another
    `LiquidContainer` (`CalculateDrain`). It adds the `DesiredPower()` of each entity that is
    On and does not block draining, tells each `SetFuelType(liquid, this)` and caps the sum at
    `maxOutputFlow`. While the sum is above 0, `DeductFuel` takes it every second
    (`InvokeRepeating(…, 0, 1)`) and removes the item at 0. The walk runs from `UpdateOutputs`
    at most every 0.2 s and again 0.1 s later, and from `OnCircuitChanged`.
  - *Arrival and emptying:* `OnItemAddedOrRemoved` fires when an item is inserted into the
    empty slot or removed, not on a top-up. It updates the On flag, forces an output update,
    walks the drain again 0.1 s later and sends a forced change from every drain up to its
    roots (`SendChangedToRootRecursive`). On an arrival it holds pushing for 10 s
    (`waterTransferStartTime`) and, with `autofillOutputs`, rebuilds the push targets 0.1 s
    later.
  - *Pushing:* with `autofillOutputs`, `UpdatePushLiquidTargets` (at `ServerInit`, after an
    arrival and on `OnCircuitChanged`) collects up to 12 containers downstream within depth
    `backtracking × 4` that accept the liquid (`CanAcceptItem`), stopping at each one
    (`CheckPushLiquid`). It collects none when its own input leads back to it
    (`IsConnectedTo`). `PushLiquidThroughOutputs` then runs every `autofillTickRate`. From 10 s
    after the last arrival it gives each target `Clamp(autofillTickAmount, 0, liquid) /
    targets` ml, the whole content when that rounds to 0, but only to a target that is empty
    or holds the same liquid, capped by the room left. It stops once empty.
    `server.waterContainersLeaveWaterBehind` (off) would keep the last unit back.
- **Planner:**
  - A container is not a consumer: it logs no power events and is never `UNDERPOWERED`
    or `INPUT_UNCONNECTED` (§3.11).
  - `startLevelPercent`, clamped to 0–100, of `waterSource` (fresh by default) is in the
    container from the start: On, pushing from 10 s, its signal out with the other roots at
    1 s.
  - `levelPercent()` is 100 when full, 0 when empty and otherwise the share held, kept within
    1–99, so `FULL` and `EMPTY` fall where the slot fills and empties. `stored()` is the ml
    held, `liquid` the kind. It is a water source while it holds water.
  - Heights are not modelled: an entity with an input lets liquid pass
    (`AllowLiquidPassthrough`), and the gravity checks of `CheckPushLiquid` always pass.
  - The ±20 % randomisation of the push tick is not modelled (`InvokeRandomized`).
  - `Item.Remove` zeroes the item at once but takes it out of the slot at the item manager's
    next heartbeat, once a second (`ItemManager.DoRemoves`); only then does the container
    hear it. The planner takes it out at once, so an emptied container's signal and drains
    stop up to a second earlier than in game.
  - Every container accepts both liquids (`ValidItems` is prefab data); one liquid per
    container still holds.
  - Capacities, flows and `autofillOutputs` are prefab values. The item description's "10 ml
    a second" is older than the 720 ml/min that RustHelp reads from the prefab.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `IOEntity.backtracking` | 8 | static field | high |
| `LiquidContainer.autofillTickRate` | 2 | field default | medium |
| `LiquidContainer.autofillTickAmount` | 2 | field default | medium |
| `LiquidContainer.maxPushTargets` | 12 | const | high |
| `LiquidContainer.waterTransferStartTime` | 10 | `OnItemAddedOrRemoved` | high |
| `LiquidContainer.drainUpdateSeconds` | 0.2 | `UpdateOutputs` | high |
| `LiquidContainer.recheckSeconds` | 0.1 | the 0.1 s `Invoke`s | high |
| `LiquidContainer.deductFuelSeconds` | 1 | `InvokeRepeating(deductFuelAction, 0f, 1f)` | high |
| `Server.waterContainersLeaveWaterBehind` | 0 | ConVar default | high |
| `water.barrel.maxStackSize` | 20 000 | RustHelp, Corrosion Hour | medium |
| `water.barrel.maxOutputFlow` | 12 | RustHelp 720 ml/min (description: 10 ml/s) | medium |
| `water.barrel.autofillOutputs` | 1 | prefab, unread; a chain of barrels needs it, since drains stop at containers | low |
| `hitchtroughcombo.maxStackSize` | 5 000 | RustHelp | medium |
| `hitchtroughcombo.maxOutputFlow` | 0 | RustHelp "max output 0" | medium |
| `hitchtroughcombo.autofillOutputs` | 0 | no output | high |

Slots: input 0 `Water In`; output 0 `Water Out` (the trough has none).

| Test | Expected |
|---|---|
| `a container starts at its start level of its water source` | 50 %: 10 000 ml, 50 %, fresh, a water source; 1 % salt: 200 ml, salt |
| `clamps out of range container start level` | 140: 20 000 ml, 100 %; −5: 0 ml, 0 %, nothing held, not a water source |
| `a container signals its water up to its output flow` | 200 ml into a fluid splitter: 12 |
| `a container feeds what its consumers draw each second` | 200 ml, `test.tap`: 170 ml at 6.5 s |
| `a container's draw is capped at its output flow` | 200 ml, `test.tap.big`: 128 ml at 6.5 s |
| `a container empties and reports it` | 200 ml, `test.tap.big`: 8 ml at 16.5 s; `EMPTY` at 17 s; the tap gets 0 |
| `a container does not drain past the container below it` | 200 ml above 200 ml above `test.tap`: 200 and 170 ml at 6.5 s |
| `a container fills from the container above it and reports it` | 50 % above a trough at 99 % (4 950 ml): 4 950 at 9.9 s, 4 952 at 10 s, `FULL` at 58 s; the barrel then holds 9 950 |
| `a container shares each push between the containers below it` | 50 % above two empty troughs behind a fluid splitter: 1 ml each at 10 s, 2 each at 12 s |
| `a container with three containers below it pours out its content at once` | 200 ml above three empty troughs behind a fluid splitter: at 10 s the trough on Water Out 1 holds 200, the others 0, and the barrel is `EMPTY` |
| `salt water stays salt through a fluid splitter` | 50 % salt above an empty barrel behind a splitter: 2 ml salt at 10 s |
| `a container refuses the other liquid` | 50 % salt above 1 % fresh: 10 000 salt and 200 fresh at 20 s |
| `a container tells its consumers which water they draw` | 1 % salt above `test.tap`: the tap draws salt |

### 7.36 `WaterCatcher`

`water.catcher.small` (Small Water Catcher) and `water.catcher.large` (Large Water Catcher).

- **Rule:** a `LiquidContainer` (§7.35) that makes fresh water (`itemToCreate`). Its work
  queue runs `CollectWater` once `nextCollect` has passed, then sets it `collectInterval`
  plus `Random.Range(0, collectInterval × 0.1)` ahead. A full catcher skips. Otherwise it
  makes `CeilToInt(maxItemToCreate × rate)`, where `rate` is `baseRate`, plus fog ×
  `fogRate`, plus, outside, rain × `rainRate` and snow × `snowRate`
  (`WaterCatcherCollectRate`). `AddResource` hands it to the last container downstream of
  Water Out that holds less than its size of fresh water, searching depth first to depth
  `backtracking × 2` (`CheckPushLiquid`). That container takes it if it is empty or holds
  fresh water; otherwise the catcher keeps it.
- **Planner:** always outside, with no fog or snow; rain at full strength while `raining`.
  The random part of the interval comes from the seeded random. The start level replaces the
  1 ml of `ServerInit`. The oil rig, power grid and dripping flags are not modelled. It is
  always a water source.
- **Rates:** RustHelp gives the small catcher 3 ml/min clear and 5 003 in rain, the large one
  8 clear, 23 in snow, 68 in fog and 15 008 in rain. `CeilToInt(10 × 0.25)` = 3 and
  `CeilToInt(30 × 0.25)` = 8 fit `maxItemToCreate` 10 and 30 with the default `baseRate`;
  snow and fog fit the default `snowRate` and `fogRate`; rain fits `rainRate` 500 for both
  (`CeilToInt(10 × 500.25)` = 5 003).

| Key | Value | Source | Confidence |
|---|---|---|---|
| `WaterCatcher.collectInterval` | 60 | const | high |
| `WaterCatcher.collectIntervalRandom` | 0.1 | `Random.Range(0f, num * 0.1f)` | high |
| `WaterCatcherCollectRate.baseRate` | 0.25 | field default; RustHelp clear rates | high |
| `WaterCatcherCollectRate.rainRate` | 500 | RustHelp rain rates (field default 1) | medium |
| `water.catcher.small.maxItemToCreate` | 10 | field default; RustHelp | medium |
| `water.catcher.large.maxItemToCreate` | 30 | RustHelp | medium |
| `water.catcher.small.maxStackSize` | 10 000 | RustHelp, Fandom | medium |
| `water.catcher.large.maxStackSize` | 50 000 | RustHelp, Physgun | medium |
| `water.catcher.small.maxOutputFlow` | 6 | RustHelp 360 ml/min (description: 20 ml/s) | medium |
| `water.catcher.large.maxOutputFlow` | 12 | RustHelp 720 ml/min (description: 20 ml/s) | medium |
| `water.catcher.small.autofillOutputs` | 1 | prefab, unread; catcher chains pass water on | low |
| `water.catcher.large.autofillOutputs` | 1 | the same | low |

Slots: input 0 `Water In`; output 0 `Water Out`.

| Test | Expected |
|---|---|
| `a catcher collects its base rate while dry` | small: 0 at 59.9 s, 3 at 67 s, 6 at 133 s; large: 8 at 67 s |
| `a catcher collects its rain rate while raining` | small: 5 003 at 67 s; large: 15 008 |
| `a catcher sends what it collects to the last container below it` | small, in rain, above two empty barrels in a row: 5 003 in the lower one at 67 s, none in the upper one or the catcher |
| `a catcher keeps its water when the container below holds salt water` | small, in rain, above a barrel at 1 % salt: the catcher 5 003, the barrel 200 salt |
| `a catcher fills to its capacity and reports it` | small at 99 %, in rain: 10 000 and `FULL` at the first collection |
| `a catcher feeds its consumers up to its output flow` | small at 1 % (100 ml), `test.tap.big`: 64 ml at 6.5 s |
| `an empty catcher is a water source` | 0 ml: a water source |

### 7.37 Fluid splitter and combiner

`fluid.splitter` (Fluid Splitter) and `fluid.combiner` (Fluid Combiner).

- **Rule:** no class of their own: the Fluid Splitter is the game's `Splitter` (§7.6) and the
  Fluid Combiner its `ElectricalCombiner` (§7.8), on `Fluidic` slots. Only `LiquidContainer`,
  `Sprinkler`, `Splitter` and `ElectricalCombiner` override `BlockFluidDraining`, which matters
  only on fluid slots, and `ElectricalCombiner` keeps a third input (`input3Amount`) that the
  two-input Root Combiner never uses; the Fluid Combiner is the only such item with three. So
  both consume 0: the splitter gives each connected output an even share, the remainder one each
  to the first, and the combiner passes on the sum of its inputs, cuts an input whose wire loops
  back to it, and sets its power flag from inputs 1 and 2 only. Neither counts in a container's
  drain walk (§7.35).
- **Planner:** as the game; they build as `Splitter` and `ElectricalCombiner` (medium: which
  class a prefab carries is prefab data). The combiner keeps the Root Combiner's root-only
  inputs: whether the Fluid Combiner's prefab sets `rootConnectionsOnly` is prefab data too, so a
  fluid switch or a sprinkler feeding it reads 0 and is marked, until the in-game check says
  otherwise (§8.10). Containers, pumps, purifiers and splitters are root entities.

Slots: splitter input 0 `Water In`, outputs 0–2 `Water Out 1`–`Water Out 3`; combiner inputs
0–2 `Water In 1`–`Water In 3`, output 0 `Water Out`.

| Test | Expected |
|---|---|
| `a fluid splitter divides the water signal between its connected outputs` | a barrel's 12: 6 and 6 on two taps; 4, 4 and 4 on three |
| `a container drains through a fluid splitter` | 200 ml, `test.tap` behind a splitter: 170 ml at 6.5 s |
| `one barrel through a fluid splitter feeds six sprinklers` | a barrel at 50 % into a splitter, a sprinkler on each output and a second behind each: all six on at 3 s |
| `a fluid combiner passes water from any input` | a barrel into `Water In 2`: the tap behind gets 12 |
| `a fluid combiner adds up its three inputs` | barrels into inputs 1 and 3: 24; into all three: 36 |
| `a fluid combiner fed only on its third input has no power flag` | 12 passes on with the flag off; on input 2 the flag is on |

### 7.38 `FluidSwitch`

`fluid.switch` (Fluid Switch & Pump).

- **Rule:** an `ElectricSwitch` (§7.19) on `Fluidic` that consumes 0. Fluid Output passes
  `GetCurrentEnergy` while on, and liquid passes it only while on (`AllowLiquidPassthrough`),
  for drains and pushes alike. Toggle and Pump Power are electric, so `UpdateFromInput`
  hands them to `IOStateChanged`. A change in Toggle's level calls `SetSwitch(level > 0)`.
  `SetSwitch` also invokes `DelayedSendChanged` after `responsetime × 2`, a forced change up
  to the roots (`SendChangedToRoot`), so the containers above walk their drains again
  (§7.35). Pump Power sets the pump flag, which lets liquid pass whatever the height, resets
  `lastPassthroughEnergy` and sends a forced change up. `IOStateChanged` replaces the base's
  without calling it, so the switch never counts as flickering (§3.6).
- **Planner:** heights are not modelled, so Pump Power only refreshes. A player's `Toggle`
  flips it and `switchedOn` sets it at the start, as for the switch.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `FluidSwitch.sendChangedResponseTimes` | 2 | `Invoke(delayedSendChangedAction, IOEntity.responsetime * 2f)` | high |

Slots: input 0 `Fluid Input`; input 1 `Toggle`; input 2 `Pump Power`; output 0
`Fluid Output`.

| Test | Expected |
|---|---|
| `a fluid switch passes water only while on` | off: the tap gets 0; toggled on at 2 s: 12 at 2.5 s |
| `a fluid switch follows its toggle input` | lever on at 2 s: on, `SWITCHED_ON`; off at 3 s: off, `SWITCHED_OFF` |
| `a fluid switch opening starts the drain behind it` | off, 200 ml, `test.tap`: toggled on at 2 s, 175 ml at 6.5 s |
| `a closed fluid switch stops the drain behind it` | on from the start, 200 ml, `test.tap`: closed at 3.5 s, 185 ml at 3.6 s and at 6.5 s |

### 7.39 `WaterPump`

`waterpump` (Water Pump).

- **Rule:** a `LiquidContainer` (§7.35) that consumes `PowerConsumption` (5 rW, as in the
  catalog). Its `ioType` is electric like Power In, so `UpdateFromInput` sets its power flag
  (`UpdateHasPower`, §3.2).
  - *Pumping:* when the flag turns on, `OnFlagsChanged` starts `CreateWater` every
    `PumpInterval`, the first after one interval (`InvokeRandomized(…, PumpInterval,
    PumpInterval, PumpInterval × 0.1)`), unless it is running, and forces an output update.
    When the flag turns off, it cancels it. `CreateWater` adds `AmountPerPump` of the water
    at its intake (`WaterResource.SV_GetAtPoint`) unless it is full (`IsFull`: its item is at
    `maxStackSize`), then sets On (`UpdateOnFlag`).
  - *Output:* Water Output passes `Clamp(liquid, 0, maxOutputFlow)` (`GetPassthroughAmount`),
    and every output update is forced (`UpdateOutputs` sets `ensureOutputsUpdated`).
  - *Without power:* only the pumping stops. Like any container it still feeds the drains
    below it and pushes into the containers below it (`autofillOutputs`). It is a gravity
    source (`IsGravitySource`), which matters only for heights.
- **Planner:**
  - The intake's water is the element's `waterSource`, fresh by default; so is the start
    level.
  - It is always a water source and logs power events.
  - The ±10 % of `InvokeRandomized` is not modelled (§7.35).
  - A pump that loses power therefore stops making water at once, but what it holds still
    leaves through Water Output: drains take it at their rate, containers below at the push
    rate (2 ml every 2 s with the field defaults).
- **Rates:** RustHelp gives 510 ml/min, a 2 000 ml tank and 720 ml/min out. How the prefab
  splits the rate is unread. The planner keeps the field default `PumpInterval` of 20 s and
  pumps 170 ml each time, the catalog's 510 ml/min. The field default `AmountPerPump` of 30
  would make 90 ml/min.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `waterpump.PumpInterval` | 20 | field default | low |
| `waterpump.AmountPerPump` | 170 | catalog 510 ml/min at the default interval (field default 30) | low |
| `waterpump.maxStackSize` | 2 000 | RustHelp | medium |
| `waterpump.maxOutputFlow` | 12 | RustHelp 720 ml/min | medium |
| `waterpump.autofillOutputs` | 1 | prefab, unread; a pump fills the barrel below it | low |

Slots: input 0 `Power In` (electric, main); output 0 `Water Output`.

| Test | Expected |
|---|---|
| `a pump needs its power` | 4 rW through a branch: unpowered, 0 ml at 61 s; 5 rW: powered, 170 ml at 21 s |
| `a pump makes its water source's water every interval` | 100 rW, salt: 0 at 20.9 s, 170 salt at 21 s, 340 at 41 s; no setting: fresh; a water source while empty |
| `a pump fills to its capacity and reports it` | 2 000 ml and `FULL` at 241 s; still 2 000 at 300 s |
| `a pump stops without power and resumes with it` | through a switch, off at 30 s: `POWER_LOST` at 30 s, 170 ml at 70 s; on at 70 s: `POWER_RESTORED`, 340 ml at 90.1 s |
| `a pump without power still feeds what is below it` | `test.tap` below, off at 30 s with 120 ml: the tap draws on, `EMPTY` at 54 s |
| `a pump fills the container below it` | an empty barrel below: 0 at 31 s, 2 at 31.2 s and 10 at 41 s, when the pump holds 330 |

### 7.40 `WaterPurifier`

`water.purifier` (Water Purifier).

- **Rule:** the deployed purifier is a furnace (`BaseOven`) that carries two IO entities. The
  `WaterPurifier` is a `LiquidContainer` whose slot holds the water to purify, behind Water
  In. The child `LiquidContainer` it spawns (`storagePrefab`) holds the fresh water and owns
  Water Out (§3.10).
  - *Store:* `SpawnStorageEnt` connects the store to the purifier (`SetConnectedTo`), so the
    store never pushes into its own purifier (`ConsiderConnectedTo`, §7.35).
  - *Heat:* while the furnace burns fuel, its work queue cooks in steps of 0.5 s
    (`BaseOvenWorkQueue`, `Cook(0.5 × n)`) and passes each step to the purifier in its fire
    slot (`SendMessage("Cook")`).
  - *Boiling:* `Cook` sets the boiling flag and calls `ConvertWater(timeCooked)` while the
    slot holds water (`HasDirtyWater`). `CheckCoolDown` clears the flag every 2 s once the
    fire is out or the water is gone.
  - *`ConvertWater`:*
    1. It returns if `stopWhenOutputFull` and the store is full.
    2. It boils `timeCooked × waterToProcessPerMinute / 60`, at most the store's room ×
       `freshWaterRatio`, and carries the fraction (`dirtyWaterProcssed`).
    3. It takes the whole millilitres from the slot (`UseItem`, which removes the item at 0).
    4. A `freshWaterRatio`-th of them becomes fresh water, carried in `pendingFreshWater`.
       The whole millilitres go into the store, up to its size; a store holding another
       liquid loses it, and the batch with it.
- **What it needs:** wood in the furnace and a player lighting it. It stops when the wood runs
  out.
- **Planner:**
  - The fire is lit as the run starts and never runs out: `Cook(0.5)` every 0.5 s from 0.5 s.
  - The boiling flag is not modelled. It gates `ConvertWater` only from the `Cook` that sets
    it, so it changes nothing.
  - The element's level and `stored()` are the water to purify; the start level fills it,
    with `waterSource` water (fresh by default).
  - The store starts empty, so it only ever holds fresh water. Its level shows in no reading
    or event.
  - Both tanks take either liquid (§7.35), and fresh water fed in is boiled like salt.
- **Rates:** RustHelp gives 5 000 ml, 1 000 ml/min boiled at 4 : 1 and 720 ml/min out.
  Tradeit gives 250 ml/min of fresh water with the fire lit. The field defaults are 120 ml/min
  and 4. The store's 2 000 ml comes from player guides.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `BaseOven.UpdateRate` | 0.5 | const; `BaseOvenWorkQueue` | high |
| `water.purifier.waterToProcessPerMinute` | 1 000 | RustHelp, Tradeit (field default 120) | medium |
| `water.purifier.freshWaterRatio` | 4 | field default; RustHelp 4 : 1 | high |
| `water.purifier.stopWhenOutputFull` | 0 | field default; prefab unread | low |
| `water.purifier.maxStackSize` | 5 000 | RustHelp | medium |
| `water.purifier.maxOutputFlow` | 12 | RustHelp 720 ml/min; the purifier itself has no output | medium |
| `water.purifier.autofillOutputs` | 0 | no output | high |
| `water.purifier.storage.maxStackSize` | 2 000 | player guides | low |
| `water.purifier.storage.maxOutputFlow` | 12 | RustHelp 720 ml/min | medium |
| `water.purifier.storage.autofillOutputs` | 1 | prefab, unread; a purifier fills the barrel below it | low |

Slots: input 0 `Water In` (the purifier); output 0 `Water Out` (the store).

| Test | Expected |
|---|---|
| `a purifier turns salt water into fresh water while its fire burns` | 10 % salt (500 ml): 400 salt and 25 fresh at 6 s; at 30 s `EMPTY` and 125 fresh |
| `a purifier pours its fresh water into the container below it` | 10 % salt above an empty barrel: the wire shows 4; the barrel holds 2 fresh at 11 s and 12 at 21 s, the store 75 |
| `a purifier boils what the container above it pours in` | 1 % salt barrel above: each 2 ml boils as it arrives; 1 fresh at 13 s, 3 at 21 s |
| `a purifier does not pour its fresh water back into itself` | 10 % fresh, Water Out looped back to Water In through a fluid splitter: `EMPTY` at 30 s, then 0 ml and 125 in the store at 60 s |

### 7.41 `PoweredWaterPurifier`

`powered.water.purifier` (Powered Water Purifier).

- **Rule:** a `WaterPurifier` (§7.40) without a furnace that consumes `PowerDrain` (5 rW, as
  in the catalog). Its store is its own child (`SetParent(this)`), connected to it as in
  §7.40.
  - *Power:* Power In is electric and Water In fluidic, and only an electric `ioType` lets
    `UpdateHasPower` see the power (§3.2). Water In's signal then reaches only
    `IOStateChanged`; the water itself arrives as items pushed from above.
  - *Converting:* when the power flag turns on, `OnFlagsChanged` starts `ConvertWater()`
    every `ConvertInterval`, the first after one interval (`InvokeRandomized`), unless it is
    running; when it turns off, it cancels it. `OnItemAddedOrRemoved` starts it the same
    way when water arrives in the empty slot while powered, and cancels it when the slot
    empties. `ConvertWater()` runs `ConvertWater(ConvertInterval)` while the slot holds
    water, then drops the fraction it carried (`dirtyWaterProcssed = 0`).
  - It copies its power flag onto the store, which changes nothing there.
- **Planner:** as §7.40, but with no fire: it converts while powered. Its `ioType` is
  electric, and Power In is its main power input. Unlike a container, it logs power events.
  The ±10 % is not modelled.
- **Rates:** RustHelp gives 5 000 ml, 4 000 ml/min at 2 : 1 and 720 ml/min out. The store's
  size is not published; the planner takes the unpowered purifier's 2 000.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `powered.water.purifier.ConvertInterval` | 5 | field default | medium |
| `powered.water.purifier.waterToProcessPerMinute` | 4 000 | RustHelp | medium |
| `powered.water.purifier.freshWaterRatio` | 2 | RustHelp 2 : 1 (field default 4) | medium |
| `powered.water.purifier.stopWhenOutputFull` | 0 | field default; prefab unread | low |
| `powered.water.purifier.maxStackSize` | 5 000 | RustHelp | medium |
| `powered.water.purifier.maxOutputFlow` | 12 | RustHelp 720 ml/min | medium |
| `powered.water.purifier.autofillOutputs` | 0 | no output | high |
| `powered.water.purifier.storage.maxStackSize` | 2 000 | the unpowered purifier's | low |
| `powered.water.purifier.storage.maxOutputFlow` | 12 | RustHelp 720 ml/min | medium |
| `powered.water.purifier.storage.autofillOutputs` | 1 | prefab, unread | low |

Slots: input 0 `Water In`; input 1 `Power In` (electric, main); output 0 `Water Out` (the
store).

| Test | Expected |
|---|---|
| `a powered purifier needs its power` | 10 % salt, 4 rW through a branch: unpowered; 500 salt and no fresh at 30 s |
| `a powered purifier turns salt water into fresh water every five seconds` | 10 % salt (500 ml), 100 rW: 167 salt and 166 fresh at 6 s; `EMPTY` at 11 s with 250 fresh |
| `a powered purifier stops when its store is full` | full (5 000 ml salt): 1 998 fresh at 61 s, 2 000 at 66 s; 1 000 salt left at 120 s |
| `a powered purifier stops without power` | through a switch, off at 7 s: `POWER_LOST` at 7 s; 167 salt and 166 fresh at 30 s |
| `a powered purifier converts what the container above it pours in` | 1 % salt barrel above: 1 fresh at 11 s, 4 at 17 s, 7 at 23 s (each arrival converts five seconds later) |

### 7.42 `Sprinkler`

`electric.sprinkler` (Sprinkler).

- **Rule:** an `IOEntity` on fluid that consumes 2 (`ConsumptionAmount`): the catalog's
  120 ml/min is 2 ml a second.
  - *State:* its current energy is its input (`CalculateCurrentEnergy`). `UpdateHasPower`
    sets the power flag from the water signal (§3.2), then `RefreshSprinklerState(input)`:
    On while the signal is at least 2. Turning On starts `DoSplash` every `SplashFrequency`,
    the first after half of it (`InvokeRandomized`, ±20 %), unless it is running; Off cancels
    it and forgets its container.
  - *Drain:* `DesiredPower` is 2 while its energy is at least 2, else 0, with no main-input
    or flicker check. A container's drain walk counts it, so `DeductFuel` takes 2 ml a second
    for it (§7.35). `SetFuelType` keeps the liquid and the container and refreshes the
    state; while it has a container it blocks other drains (`BlockFluidDraining`).
  - *Asking for water:* `IOStateChanged` sends a forced change to the roots while it is On
    without a container (`SendChangedToRoot`). `DoSplash` asks the same at most every
    `SplashFrequency × 2` while it has no liquid; with one, it wets what is nearby and decays.
  - *Passthrough:* the rest of the signal, minus 2 (`IOEntity`'s passthrough), so each
    sprinkler in a row takes 2.
- **Planner:** it needs water, not power. Its power events are its water signal: lost when
  the signal falls below 2. Splashing, decay and radiation are not modelled, nor is the
  ±20 %.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `Sprinkler.ConsumptionAmount` | 2 | `ConsumptionAmount()` | high |
| `electric.sprinkler.SplashFrequency` | 1 | field default; prefab unread | medium |

Slots: input 0 `Water In` (main); output 0 `Passthrough`.

| Test | Expected |
|---|---|
| `a sprinkler uses water every second without power` | 1 % barrel (200 ml) above: On, 188 ml left at 6.5 s |
| `a sprinkler stops when its supply stops` | the same: the barrel `EMPTY` at 100 s, the sprinkler Off with `POWER_LOST` |
| `sprinklers in a row pass on the rest of the signal` | the same with two in a row: the second gets 10; 176 ml left at 6.5 s |

### 7.43 Water circuits

Tests in `WaterCircuitTest`.

| Test | Expected |
|---|---|
| `pump without power stops and sprinklers behind it stop` | generator → switch → pump → 5 % barrel (1 000 ml) → two sprinklers in a row; switch off at 30 s: pump `POWER_LOST` at 30 s and 160 ml at 41 s (no water after the cut); its 170 ml trickle into the barrel until `EMPTY` at 199.1 s; both sprinklers On until the barrel's `EMPTY` at 293 s, then Off with `POWER_LOST` |
| `a powered purifier purifies the salt water a pump feeds it` | salt pump → powered purifier, both on 50 rW: at 60.5 s the store holds 15 fresh, the purifier 0 and the pump 310 salt |

## 8. Reference circuits

These circuits are for the in-game check before the planner ships. Each is a test in
`ReferenceCircuitsTest`, named after its heading; the readings come from the rules cited, not
from a run. A reading the game does not show is fixed in the engine and in the cited rule,
never in the reading alone.

- **Where:** a server where items are free, since the Test Generator
  (`electric.generator.small`, 100 rW) cannot be crafted. §8.4 starts at 15:00 (`env.time 15`).
- **Time 0** is the moment the source's wire goes in. Roots push one second later (§3.5), so
  readings start at 2 s.
- **Power on a wire:** splice in a Counter in its display mode, which consumes nothing and
  passes all of it on (§7.15). It cannot sit in front of a Root Combiner input, where the wire
  tool refuses a wire from anything but a root (§7.8). The plans below leave the meters out.
- **Water:** open the container and read the amount.
- **Tolerances** are what a person can read: ±3 game minutes at night (a night hour lasts
  75 s) and ±1 s for water.

### 8.1 Branch and splitter chain

- **Build:** Test Generator Output 1 → Branch (branch amount 30) Power In; Branch Out → heater
  h; the branch's Power Out → splitter s1; s1 Out 1 → splitter s2, Out 2 → ceiling light l1,
  Out 3 → l2; s2 Outs 1–3 → l3, l4 and l5.
- **At 2 s:** h 30; s1 70; s2 24; l1 and l2 23; l3–l5 8; every consumer powered (§7.6, §7.7).

### 8.2 Root combiner

- **Build:** two Test Generators, Output 1 of each into Root Power 1 and Root Power 2 of a Root
  Combiner; Combined Power Out → splitter s; s Outs 1–3 → heaters h1–h3.
- **At 2 s:** s 200; h1 67, h2 67, h3 66 (§7.8, §7.6).

### 8.3 Root combiner loop

- **Build:** Test Generator Output 1 → Root Combiner c Root Power 1; c → splitter s; s Out 1 →
  c Root Power 2 (the loop); s Out 2 → heater h.
- **From 2 s, over a second:** s holds 100 without a change; the loop wire carries 50, which c
  records as 0; h 50 (§7.8). The planner marks c as not working (§3.11).

### 8.4 Battery through a night

- **Build:** Large Solar Panel → Small Battery b (empty) Power In; b Power Output → ceiling
  light l; l Passthrough → heater h. Start at 15:00.
- **The panel's output** (b's input): 20 rW at 15:15, 11 at 16:30, 6 at 17:00, 0 at 17:35.
- **At 18:00** b holds about 2 200 rW·s ± 120 (37 rWm ± 2).
- **At 23:53 ± 3 game minutes** b runs dry, and l and h go off, once each.
- Derived with a per-second model of §4.2 and §7.5, with the sun updated every 5, 6 or 7 s.
  The readings avoid whole hours, where the panel's output steps.

### 8.5 Memory cell latch

- **Build:** Test Generator Output 1 → Memory Cell m Power In; button "set" → m Set; button
  "reset" → m Reset; m Output → ceiling light l; m Inverted Output → heater h. The buttons
  have no power: a press sends 2 rW anyway (§7.21).
- **At 4 s** l 0 and h 100. Press set at 5 s: **at 12 s** l 100 and h 0. Press reset at 15 s:
  **at 20 s** l 0 and h 100.

### 8.6 XOR loops

- **Into Input B:** Test Generator Output 1 → XOR Switch x Input A; x Power Out → Branch br
  (default amount) Power In; br Power Out → x Input B; br Branch Out → ceiling light l. From
  2 s, over one second, x's output switches between 0 and 100 ten times and l goes on and off
  ten times: the throttle at work (§3.4, §7.13).
- **Into Input A:** the same with the generator on Input B and the loop into Input A. x's
  output holds 100 and l stays lit, since the switch cuts a loop into its main input (§7.13,
  medium).

### 8.7 Timer and counter

- **Build:** Test Generator Output 1 → Timer t Power In; button b1 → t Toggle On; t Power
  Out → ceiling light l1. Output 2 → Counter k Power In (target 3); button b2 → k Increment
  Counter; k Passthrough → ceiling light l2. The generator splits 50/50 between its outputs.
- **Timer:** press b1 at 2 s; l1 gets 50 at 11.5 s and 0 at 12.5 s (the default 10 s, §7.16).
- **Counter:** press b2 at 20, 22, 26 and 32 s and read at 24, 24, 30 and 34 s: the count is 1,
  1, 2 and 3, and l2 gets 0 until it reaches 3, then 50. The press at 22 s does nothing: the
  button is still down from 20 s (5 s, §7.21).

### 8.8 Pump losing power

The circuit of §7.43, read as in game.

- **Build:** Small Fuel Generator (on, fuelled) → switch sw (on) → water pump; pump Water
  Output → water barrel b; b Water Out → sprinkler s1; s1 Passthrough → sprinkler s2. Pour
  1 000 ml into b first (5 %).
- **25 s:** the pump holds 170 ml. Turn sw off at 30 s.
- **41 s:** the pump holds 160 ml; from 31 s it gives b 2 ml every 2 s.
- **About 199 s:** the pump is empty.
- **290 s:** both sprinklers spray. **About 293 s:** b is empty and both stop.

### 8.9 Purifier fed salt water

- **Build:** Test Generator Output 1 → water pump (on salt water) Power In; Output 2 → Powered
  Water Purifier p Power In; pump Water Output → p Water In.
- **62 s:** p's fresh-water store holds 15 ml, and p itself at most 6 ml of salt water.
- **303 s:** the store holds 135 ml.
- The pump pushes 2 ml every 2 s from 31 s, and p converts 5 s after water arrives in its empty
  slot, so every 6 s turns 6 ml of salt water into 3 ml of fresh (§7.41).

### 8.10 Also on the check list

Rules of medium or low confidence that the circuits above do not read:

- The 45-minute day and 15-minute night (§4.1, medium).
- Sunrise at 6:00 and sunset at 18:00 (§4.1, low).
- The cable tunnel's quirk (§7.10).
- A button's 2 rW for 0.5 s and its 5 s down (§7.21).
- The Fluid Splitter and Fluid Combiner as the game's `Splitter` and `ElectricalCombiner`
  (§7.37, medium): a barrel's 12 split 4, 4 and 4, so §7.37's six sprinklers all spray; two
  barrels into a combiner pass 24; and whether a fluid switch can feed a combiner.
- A timer set to 0 s (§7.16): whether it sends any pulse.
- That catchers, pumps and purifier stores push water on by themselves
  (`autofillOutputs`), and the stores' 2 000 ml (§7.36, §7.39–§7.41, low).

### 8.11 Forecast speed

`EnginePerformanceTest` builds 100 elements: 10 Large Solar Panels joined by 9 Root Combiners,
4 Large Batteries at 50 % with 3 branches, 60 ceiling lights in chains of 15, and a pump
feeding a barrel and 10 sprinklers.

- A forecast of one day-night cycle (216 000 frames) took 129–151 ms on an M3 Pro (JVM 17),
  timed after three warm-up runs; the limit is 200 ms. A fresh JVM keeps compiling through the
  first runs (about 230, 165, 135 and 110 ms), so the engine is timed once the JIT settles.
- Nearly every frame is stepped: water events walk the root chain up through the whole power
  tree (§7.35), and the throttle keeps something queued.
- The engine re-checks only the elements whose power or level changed, keeps pending invokes
  in due order, and marks root walks on the entities. None of this changes a reading.
- A forecast runs a copy of the live run (§4.4), so its cost no longer grows with the run.
  `a forecast five cycles into a run finishes under 200 ms` took 66 ms on the M3 Pro
  (2026-12-16); the replay it replaced needed about (cycles run + 1) times the figures above.
- **On a phone** (Samsung S942B, `productionDebug`, 2026-12-16): the 100-element debug plan's
  forecast took 338 ms the first time, then 185, 167, 144, 137, 130 and 124 ms on restarts, as
  the runtime warmed up. Timed around `ForecastJob.run()` with a temporary log; the copy itself
  is not included. A release build is faster. The spec's budget is "well under a second".

## 9. Catalog and storage

The planner's data layer (Plan 2). Paths under `shared/...` are in the app; paths under
`thedome/...` are in the backend repository (`src/main/kotlin/pl/cuyer/thedome/`).

### 9.1 Source

- **Endpoint:** `GET api.rusthub.me/items/io?language=…`, served by `getIoItems` in
  `thedome/.../services/ItemsService.kt` and routed in `routes/ItemsEndpoint.kt`.
- **What it lists:** every item document with `schema_version` 2 whose `io` is a non-empty
  object, sorted by short name and then id. Each row carries the id, short name, image,
  categories and the raw `io` field.
- **Names:** the name for the requested language, with the English name as the fallback.
- **Cost:**
  - Each language's response is cached in memory for an hour (`IO_CACHE_TTL_MS`).
  - A cache miss reads the partial index `items_io_short_name` (`di/KoinModules.kt`), so it
    touches only the ~110 items that have ports instead of scanning the collection.
  - The route sets the same reference-data cache headers as the other item reads, and
    `utils/RateLimiting.kt` lists it with the public read paths.
- **Polish asks for English** (`RefreshElectricityCatalogUseCase`), as the item list does: the
  API has no Polish catalog.

### 9.2 Mapping

`shared/.../data/network/electricity/mapper/ElectricityCatalogMapper.kt` turns each row into an
`ElectricityComponent`:

- **Kinds**, case ignored: `Electric`, `Fluidic`, `Kinetic`, `Industrial` and `Generic`.
  **Directions:** `Input` and `Output`.
- **An item drops out** when the app cannot represent it: a blank short name, no `io`, no
  connections, a blank port name, or a direction or kind (in a port or in `types`) this
  version does not know. The rest of the catalog still loads, and a saved element of a dropped
  item shows as the engine's unknown element.
- **Port names** are kept exactly as the catalog spells them, since saved wires address ports
  by name. The elevator's two inputs both named "Call Elevator" stay as they are (§7).
- **Kinds fallback:** the item's declared `types`; when it declares none, the kinds of its
  ports.
- **Rates:** consumption and generation are rounded to whole units; a value that is not finite
  means none.
- **The rest:** the name falls back to the short name, and a blank image means no icon.
- **A repeated short name:** the first row wins, since plans address components by short name.

### 9.3 Cache

- `electricityComponentEntity` holds one row per short name. Its payload is the cache's own
  JSON record (`shared/.../data/local/electricity/ComponentRecord.kt`), kept apart from the
  domain type so a change to one does not silently change the other. A row that no longer
  decodes is skipped.
- **A refresh replaces the whole cache in one transaction**
  (`ElectricityCatalogDataSourceImpl.replaceCatalog`), so an open editor sees the old list and
  then the new one, never an empty one.
- **An empty download keeps the old cache** and is reported as an error: an empty catalog
  would turn every saved element into an unknown one. A failed download keeps it too.
- **The table is empty until the first download succeeds.** That is Plan 3's empty state.

### 9.4 Plans

- **Table:** `electricityPlanEntity` has `id`, `name`, `updated_at`, `element_count`,
  `imported` (the plan came from a link, Plan 4) and `payload`, the plan's JSON from
  `ElectricityPlanCodec`. The plans list reads the other columns only, newest change first.
  Sync adds `server_version`, `sync_state` and `unacked_hashes` (§9.6).
- **Decoding** (`shared/.../domain/model/electricity/ElectricityPlanCodec.kt`) gives one of
  three results:
  - `Decoded`: the plan.
  - `NewerSchema`: the plan was saved by a newer app. Plan 3 asks the player to update the app.
  - `Invalid`: not a plan object, a `schemaVersion` that is missing, not a whole number or
    below 1, or fields that do not decode.
- **Unknown enum values** (a wire colour or water source from a newer app) read as the
  field's default instead of failing the plan (`coerceInputValues` in `ElectricityPlanJson`).
- **The shape is frozen per schema** (`PlanSchemaShapeTest`). An app edits every plan up to its
  own `CURRENT_SCHEMA` and drops on its next save what it cannot read: an unknown field, or an
  enum value it reads as the default. Sync carries that save to the account's other phones. So
  a new field, or a new value of a stored enum, raises `CURRENT_SCHEMA`; Industrial 2 bumps to
  3 if it adds any.
- **A save is an SQL `UPDATE`, never an upsert.** An autosave that lands after the player
  deleted the plan changes nothing and reports `GONE`, so a deleted plan stays deleted.
- **The name has one writer, rename.** A save keeps the stored name, and a rename reads and
  rewrites the plan in one transaction, so a rename and an autosave end with the editor's
  content and the new name in either order.
- **Write results** (`PlanWriteResult`): `SAVED`; `GONE`, the player deleted the plan;
  `REFUSED`, a blank name or a plan this app cannot read; `FAILED`, the database failed and
  the error went to Crashlytics. Create and duplicate return no plan when the row was not
  stored, so the editor never opens a plan that is not on disk.
- **Rename and duplicate** refuse a plan this app cannot decode, so a newer app's plan is
  never rewritten. A duplicate gets a new id and is the player's own, even when the original
  came from a link.
- **Names** (`ElectricityPlan.normalizeName`): runs of whitespace, newlines included, fold into
  one space; the name is capped at 60 UTF-16 units (`NAME_MAX_LENGTH`) and never cut through
  an emoji; a name with nothing left is refused. Plan 4's backend caps shared names the same
  way.
- **Ids** are random UUIDs (`randomElectricityId`). An insert refuses a repeated id, so
  Plan 4's import gives every imported plan a fresh one.

### 9.5 Rule overrides

Removed on 2026-12-20, with every other Remote Config parameter (the owner: none is needed).
The engine runs on `ElectricityRules.Default`, the game's own numbers; a wrong one is fixed in
a release. `RemoteConfig` stays as a skeleton with no keys.

### 9.6 Sync

Design: `docs/superpowers/specs/2026-12-18-electricity-plan-sync-design.md`. Every plan syncs
with the signed-in account through `POST /electricity/plans/sync` (thedome), up to the
account's limit (100 plans, sent back with every answer).

- **Bookkeeping** (database version 38): per plan, `server_version` (the version the phone
  last agreed with the server, null before the first upload), `sync_state` (`SYNCED`,
  `PENDING`, `OVER_LIMIT`, `INVALID`) and `unacked_hashes` (hashes of up to 5 uploads whose
  answer never came). `electricityPlanDeleteEntity` keeps deletes the server has not
  confirmed; `electricityPlanSyncStateEntity` keeps the cursor, the owning account, the last
  full pull, whether the last attempt failed, and the limit.
- **When:** 15 seconds after the last edit (`ElectricityPlanSyncScheduler.schedule`), and right
  away when the editor closes, the plans list opens or the app starts with an account
  (`RequestElectricityPlanSyncUseCase`: only when the phone owes the server changes or the
  last full pull is 5 minutes old). Android runs it as the unique WorkManager job
  `electricity_plan_sync`; iOS as `IosBackgroundWorkKind.ELECTRICITY_PLAN_SYNC`. Both need a
  network.
- **One run** (`ElectricityPlanSyncWork`): at most 20 plans or 1 MiB per request, 1 second
  between requests, 40 requests per run; 409, 429, 404 and network errors retry later. A
  batch the server rejects whole marks its plans `INVALID` and goes on.
- **Answers** (`PlanReconciliation.kt`, executed by `ElectricityPlanSyncStoreImpl`):
  - The server's newer version of an unedited plan replaces it; a plan edited on both phones
    keeps the server's version under its id and saves the phone's as "Name (conflict)" (the
    `electricity_plan_conflict` analytics event, no plan content).
  - A conflict that is the phone's own upload whose answer was lost (its hash is in
    `unacked_hashes`) counts as applied, so a retry makes no copy.
  - A delete that lost to an edit on another phone brings the edit back.
  - A plan saved by a newer app is stored as it came and never rewritten here.
- **The open editor** holds its plan (`ElectricityPlanEditGuard`): when a pull replaces or
  deletes it, the editor's later saves go to a conflict copy instead of over the other
  phone's version.
- **Accounts:** sign-out first gives sync 10 seconds. A full account then takes its synced
  plans along and leaves unsynced ones on the phone; they upload to whichever account signs
  in next. A guest keeps every plan. Deleting the account deletes every plan on the phone.
- **Plans list:** a row is marked only when something is wrong: a cloud with a line through
  it when the phone is offline, the last attempt failed or the server refused the plan; a
  phone and "Only on this phone" when the account is at its limit.
- **Privacy:** Crashlytics and analytics get plan ids and counts, never plan content.

### 9.7 Storage lists

The industrial parts' data (Industrial 1): the containers a Storage Adaptor fits, and every
item with its stack size and category.

- **Endpoint:** `GET api.rusthub.me/items/storage?language=…`, served by `getStorageItems` in
  `thedome/.../services/ItemsService.kt`. One response holds both lists:
  - `containers`: every item document with `schema_version` 2 whose
    `storage.storage_adaptor` is true, with its slots and adaptor sockets;
  - `items`: every item document with `schema_version` 2, with its stack size and
    categories.
  - Names as in §9.1. Each language's response is cached in memory for an hour, as the io
    list is, and `utils/RateLimiting.kt` lists the path with the public reads.
- **Mapping** (`shared/.../data/network/electricity/mapper/ElectricityStorageMapper.kt`):
  - a container drops out without a short name or without slots; a missing socket count
    reads as 1;
  - an item drops out without a short name; a stack size below 1 reads as 1, so a container
    can always hold it;
  - the category is the item's first thedome category under the game's `ItemCategory` name,
    which conveyor filters store (§11.4): `Weapons` → `Weapon`, `Ammo` → `Ammunition`,
    `Clothes` → `Attire`, `Tools` → `Tool`, `Components` → `Component`, the rest as they are.
    A category the game does not have reads as none.
  - Of two rows with one short name, the first wins.
- **Cache** (database version 39): `electricityContainerEntity` and `electricityItemEntity`,
  one row per short name with a JSON payload, as in §9.3. A refresh replaces both tables in one
  transaction, so an open editor never sees one list swapped and not the other.
- **Refresh:** after each successful catalog swap (§9.3), `RefreshElectricityCatalogUseCase`
  refreshes the storage lists too (`RefreshElectricityStorageCatalogUseCase`), Polish asking
  for English. Its result never fails the catalog refresh: the planner works without the
  lists, and only the industrial parts wait for them. An answer with no containers or no
  items keeps the old copy and is an error, as for the catalog.
- **Without the lists** (before the first download, or a backend without the endpoint): a
  container builds as an unknown element (§11.2), and a filter's item matches nothing
  (§11.4).

## 10. Editor

The board editor (Plan 3a) runs the engine in edit mode and keeps the plan saved as it
changes. This section covers what it reads and how; simulation mode comes with Plan 3b.

### 10.1 Readings

- **What runs:** `ReadElectricityPlanUseCase` builds the plan, advances it
  `ROOT_START_DELAY_SECONDS` + 1 game-seconds (2 s with the game's rules) and settles it.
  - Roots start at 1 s (§3.5), and §8.1's healthy circuit reads clean at 2 s, so that is
    the first moment every powered part shows its power.
  - It reports the snapshot and `ProblemFinder`'s problems as `PlanReadings`.
  - A plan with a solar panel runs `SOLAR_FIRST_SUN_UPDATE_SECONDS` + 1 game-seconds
    (10 s) instead: the panel first reads the sun at 9 s (§7.1), so a 2 s run left it
    reading 0 rW even at noon.
  - The longer run reads the whole plan at 10 s, not only the panel: a timer of 8 s or less
    started by the roots has already run out, and a container's first push (10 s) may show.
  - The run starts at the plan's start time, so a solar panel planned for midnight reads
    dark. The clock moves 1.6 game-minutes in 2 s, 8 in 10 s.
- **What it cannot show:** water that needs longer stays at its start level until simulation
  mode. A pump's first pump comes at 20 s and a container's first push at 10 s (seen only
  in a plan with a solar panel, whose run is 10 s).
  - Pumps and catchers are water sources from the start (`isWaterSource`), so edit mode
    raises no false `NO_FLUID_SOURCE`.
- **Totals (`PlanTotals`):**
  - Generated power is what root sources send on their power outputs. Batteries are left
    out because they pass on stored power, and water roots because they send water.
  - Used power is the full `consumptionAmount` of every electric consumer (`isConsumer`)
    that receives any power. A turret getting 8 of its 10 rW counts 10, and an unlit lamp
    counts 0. This matches the strip's "+40 / −10 rW".
  - Water in and out add each part's `waterPerSecond` above and below zero, both reported
    as positive ml per game-second.
  - The battery level is all batteries' charge over all their capacity, floored to a whole
    percent, or null without batteries.
  - The battery trend is the sign of what the batteries take in minus what they give out.
- **Water rates (`waterPerSecond`):**

  | Part | Rate | Source |
  |---|---|---|
  | Water pump | +`AmountPerPump` / `PumpInterval` (170 / 20 = 8.5 ml/s) while powered and not full | §7.39 |
  | Water catcher | +`CeilToInt(maxItemToCreate × rate)` / `collectInterval`, at today's weather, without the random part; 0 when full | §7.36 |
  | Sprinkler | −2 ml/s while On | §7.42 |
  | Water purifier | −`waterToProcessPerMinute` / 60 while it holds salt water and its store does not stop it | §7.40 |
  | Powered water purifier | the same, only while powered | §7.41 |

  - The small catcher makes 3 ml/min in clear weather and 5 003 in rain; the large one
    makes 8 in clear weather.
  - The powered purifier really converts `floor(5 s × 4 000 / 60)` = 333 ml per interval
    (3 996 ml/min). The strip shows the rate the game states.

### 10.2 Plan edits

- **Pure edits** (`PlanEdits.kt`): add, move, delete, duplicate, settings, connect, delete
  wire and wire colour, each a function from plan to plan.
  - Element and wire ids are short per-plan sequences, `e1` and `w1`, continuing after the
    highest one in use. They only need to be unique inside a plan, and Plan 4's share
    payload stays small.
  - Deleting an element deletes its wires. A duplicate keeps the settings, sits 64 units
    down and right, and has no wires.
- **Connection rules** (`PlanEdits.check`), in the order they run:
  1. Both ports must exist in the catalog (`UNKNOWN_PORT`).
  2. One end must be an output and the other an input (`NOT_OUTPUT_TO_INPUT`).
  3. Both must carry the same kind, power or water (`KIND_MISMATCH`).
  4. Each port takes one wire, at both ends (`PORT_TAKEN`).
  - A wire is stored output first and takes its ports' kind.
  - An element may be wired into itself: an output into its own input, as a memory cell's
    loop is in §8.
  - A refusal is shown as one line under the board and cleared after 3 s.
- **Settings** (`ElementSettingsSpec.kt`): the element sheet offers only the settings the
  type's entity reads, within the ranges and clamps that entity uses (§7). Ranges come from
  the rules, which the editor state carries. The timer has no range in the game (§7.16); the
  sheet keeps it to 1–86 400 s.
- **Undo** (`EditHistory.kt`): 50 steps, in memory for one editor session.
  - A whole drag is one step: the board keeps the live position and sends one
    `MoveElement` at the drop.
  - Typed labels and numbers are one step each, saved when the field is left.
  - Renaming is not a step. Rename is the name's only writer (§9.4), and undo keeps the
    current name.

### 10.3 Autosave

- **Who writes** (`ElectricityPlanAutosaver.kt`): an app-scoped singleton, so a save outlives
  the editor that asked for it.
  - It keeps only the newest plan per id and writes it 600 ms after the last change.
  - One write runs at a time, so an older plan never lands after a newer one.
  - A save only updates a stored row: an autosave arriving after a delete cannot bring the
    plan back (§9.4).
- **When it flushes** (`ElectricityEditorViewModel.kt`):
  - when the app stops (`ON_STOP`, sent by the editor's navigation entry);
  - when the editor closes, by Back or by the ViewModel being cleared;
  - before a rename and before a duplicate, so they start from the saved plan.
- **Delete** drops the pending plan and cancels the readings run, so nothing writes the plan
  again.
- **What can still be lost:** a process killed within 600 ms of an edit, with no stop event
  first.

### 10.4 Board

- **Units** (`BoardGeometry.kt`): the board is in dp at scale 1. `BoardTransform` holds the
  pan offset and the zoom, 0.3–3×. Gestures divide pixels by the density first.
- **Nodes:** an element is a circle of radius 28 at its centre.
  - Inputs sit across the top half of the rim and outputs across the bottom half, each
    spread evenly left to right in catalog order (`portPosition`).
  - A port the catalog no longer lists sits on the rim's fallback point, so its wire still
    draws and shows `UNKNOWN_PORT`.
- **Wires** are cubic curves from output to input (`wireCurve`): each leaves its output
  straight down and enters its input from straight above, its ends reaching out by 0.4 of
  its length, within 40 and 120 board units. A wire that met its port from the side ran
  across the port beside it and seemed to share it. A wire up into an input above its
  output, and within that reach to either side, loops out to the side it heads to (right
  when straight up), not back through its parts. Power wires take their colour (§6); water
  pipes are thicker and have none.
- **Hits:** a port or a wire is hit within 24 dp on screen, whatever the zoom; the nearer of
  a port and the node's centre wins a press.
- **Culling:** nodes, labels and wires outside the view are not drawn (`isVisible`). Fit to
  view frames every element and its label inside the view less 48 dp, at the largest zoom
  allowed (`fitTransform`).
- **Drawing** (`BoardCanvas.kt`, `BoardColors.kt`, `BoardPalette.kt`):
  - One canvas draws from a cache rebuilt only when the plan, its readings or the selection
    change. The transform, the drag overlay and the flow phase are read while drawing, so
    pan, zoom and drags never recompose the screen.
  - Flow dashes step through precomputed strokes.
  - A store's level ring eases to a new level over 300 ms instead of jumping
    (`LevelAnimator`); a store seen for the first time shows its level at once. Its clock
    is read while drawing and advances about 30 times a second only while a ring moves.
  - Level of detail: the dot grid hides below 0.4×, labels below 0.5× and value pills below
    0.6×.
  - The board follows the app's theme (`BoardColors`): ground, nodes, labels and pills take
    the scheme's roles, and marks the scheme has no role for (water, glow, switch light)
    carry a light and a dark value. The game's own colours, wires, pipes and sockets, are
    the same in both (`BoardPalette`); by day a dark casing outlines them on the sand
    ground.
- **Marks** (`BoardMarks.kt`):
  - **Sockets:** power is a yellow square, water a blue circle. An input that commands its
    part (Switch On/Off, Toggle, Toggle On/Play, Turn On/Off, Set, Reset, Increment, Decrement
    and Reset Counter, Open, Close, Lower, Call Elevator, Force Start/Stop, Invert Mode, Block
    Passthrough, Frame 1–5) is a trigger; an output that reports its part's state (Fully
    Charged, Has Target, Low Ammo, No Ammo, Needs Stirring, Call Passthrough) is a status.
    Both draw as violet diamonds, and the name bubble adds "Trigger" or "Status signal". The
    catalog has no socket role, so it comes from these names; any other electric socket is
    power, and a fluid socket is water whatever its name.
  - **Switch light:** a part whose sheet offers "Switched on" (Switch, Smart Switch, Fluid
    Switch & Pump, Small Generator) shows a light at its node's 3 o'clock, which no socket
    takes: green when the reading says on, grey when off, the start setting before a reading.
  - **Sprinkler spray:** a sprinkler the engine has On sprays: six jets fan over the top and
    the sides, clear of its label, each with three drops that leave the rim, travel 22 units
    and fade, stepping with the flow phase (`sprayFrames`, `isSpraying`). The spray draws
    over the wires and under the pills and nodes; the board animates while one sprays.
  - **Lamp glow:** a lamp whose reading is powered and that receives power glows in its
    tint: warm (the chandelier and most lamps), cool (fluorescent, strobe), red, green or
    blue (the industrial wall lights, the siren red), amber (flasher) or pink (neon signs).
    Flasher, siren and strobe show the glow for half of each flow period, so they blink while
    power flows. All glows draw in one pass under the wires, pills and nodes, so they tint
    none of them, and each is culled by its own reach (54 units), not its node's.
  - **Known gaps:** the engine treats the strobe as a generic part, so any powered input,
    Turn Off included, makes it glow. The Storage Monitor's status pulse leaves on "Power
    Out", a name every power output shares, so a name rule cannot mark it.
- **Values** (`NodeValues.kt`): under each node, the first that applies: the water it makes
  or uses, a store's level (with a battery's trend), what a source generates, what a
  consumer gets of what it needs, else what it passes on, in ml/min for a part whose every
  output is a pipe (a fluid splitter showed "12 rW" before). A wire's pill shows rW, or
  ml/min for a pipe, and turns red when a problem names the wire. An element whose item left the
  catalog draws as "unknown element", keeps its wires, and has no readings.

### 10.5 Gestures

- **Board** (`BoardGestures.kt`, `BoardInteraction.kt`):
  - A touch that stays within the touch slop is a tap: it selects the element (its body or
    one of its ports), else the wire, else clears the selection.
  - Past the slop, a press on a node moves it, and a press on a port starts a wire. The
    ports it may end on light up: free, compatible and of the other direction.
  - A release on a lit port connects, output first. A release on a refused port shows why;
    on the board or the start port it does nothing.
  - Two fingers pan and zoom around their centroid.
- **Port names** (`PortBubble.kt`): a finger held on a port, within the touch slop, for the
  long-press timeout gives a haptic tick and a bubble with the socket's name, as the catalog
  has it ("Switch On"). Letting go then does nothing; moving on draws a wire from that port.
  - A finger is never still on glass: it sends small moves all the time. The hold is judged
    by the time on each of those moves as well as by a wait no move cuts short
    (`BoardPress.kt`); waiting for the moves to stop never fired on a phone.
  - Letting go past the timeout, before any move told the time, is a hold too.
  - While a wire is dragged, the bubble names the lit port under the finger.
  - In wire mode it names the port waiting for its other end.
- **Hold menu** (`HoldMenu.kt`): a hold on a node's body, or on a wire, gives the same tick and
  a menu hanging from the node (from the press, for a wire), below it or above when there is
  no room.
  - A part offers Duplicate, Label (Edit label when it has one) and Delete; a part whose item
    left the catalog only Delete; a wire only Delete (`holdMenuItems`).
  - A hold does not select. Letting go keeps the menu open; a pick acts as the sheet's icons
    do, once, and a tap outside or Back closes it. The menu follows the board if it is still
    moving (`menuAnchor`).
  - A label pick selects the part and opens its sheet with the label field open and focused.
  - Moving on past the slop closes the menu and goes on as a press would: the part follows
    the finger, or the board pans.
  - In wire mode a hold names the port a tap there would tap; elsewhere on a part or a wire it
    opens the menu.
- **Floating buttons** (`EditorFabs.kt`): a small Wire toggle above a "+" in the board's
  bottom end corner. The "+" opens the palette and turns into an "X" that closes it.
  - On a phone they ride on the sheet's top edge, never past the board's top; beside the side
    panel they stay in the board's corner.
  - Under the board are only the line for hints and refusals and the summary strip.
- **Wire mode:** tapping two ports connects them, with no drag. The line under the board
  says "Tap a socket to start a wire", then "Now tap where it goes".
- **Palette** (`PaletteSheet.kt`):
  - A tap places the part in the middle of the board above the sheet.
  - A long press lifts it: the sheet hides and a ghost follows the finger. A drop on the
    board adds the part there; a drop anywhere else does nothing.
  - While a part is lifted the sheet takes no swipes. The finger still belongs to the
    palette grid inside the sheet, and the grid sends the sheet a scroll and a fling of
    nothing; Material 3 takes a fling as a swipe and slid the hidden sheet back up while the
    screen thought it closed, and a tap on the board could not close it.
  - In the side panel the panel stays open, since the board is beside it.
- **Back** closes an open sheet, then leaves wire mode, before it leaves the editor.
- **Sheets** (`ElementSheet.kt`, `WireSheet.kt`): Duplicate and Delete are icons in the
  header, with no confirmation since Undo brings a part back; a wire has only Delete.
  - Numbers use Farming's connected stepper, − | value | +, and the value can be typed.
  - A part without a label shows "+ Label"; its field opens only on that tap. Clearing the
    label brings the button back.
  - Palette tiles fade and slide as a search or a tab changes them, and the phone sheet
    animates its height.
  - A sheet keeps showing its element or wire while it slides away after a delete, instead
    of going blank (`sheetElement`, `sheetWire`).
  - On a phone, a selected element the sheet would cover moves up, once the sheet is up,
    just far enough that the element and its label sit above the sheet with a 16 dp margin
    (`revealTransform`); a sheet so tall that the element would not fit above it leaves the
    board where it is. Closing the sheet takes the board back, unless the player moved it in
    between (`RevealMemory`), so a tap on the last part of a long plan never strands the view
    there. A focused problem centres its element instead.
  - The plan menu has Clear board: every part and wire goes as one undo step, and the
    snackbar's Undo takes back just that; the plan and its name stay.

### 10.6 Palette

- **What it lists** (`Palette.kt`): every catalog item with ports, except items with ports
  the engine does not model (industrial, kinetic, generic) and the admin-only command block.
- **Categories:** Power, Logic, Consumers, Water and Test, checked in this order:
  - the Test Generator and the Cable Tunnel are Test: players cannot obtain them in the
    game. The list is hand-kept (`unobtainable`), since the catalog has no "obtainable" flag
    and its crafting and loot fields are empty for real DLC and event items too;
  - anything with a water port is Water, so the pump is Water;
  - gates, memory, timers, RF, switches, buttons and sensors are Logic, so the button is
    Logic;
  - generators, batteries and routing (branch, splitter, root combiner, blocker) are Power;
  - everything else is Consumers.
- **Tabs:** Circuits comes first (§10.12) and holds ready-made circuits, never a part; the
  palette still opens on Power. Test comes last. The tabs take their natural width and
  scroll sideways, since six equal tabs do not fit a phone in every language. The Test tab
  says in one line that its parts cannot be obtained in the game.
- **Order and search:** by category, then by name. A search matches the name, ignoring case
  and surrounding spaces, across every category.
- **Power pill:** a bolt and the draw in rW mark parts with an electric input that consume
  power (`PaletteEntry.powerDraw`); screen readers hear "uses 5 rW" with the name.

### 10.7 Accessibility

- **Board** (`BoardSemantics.kt`): one invisible node per visible element, and in wire mode
  one per port, over the canvas.
  - An element reads its name, value and problems. A port reads its element, its name, its
    direction and whether it is free or wired.
  - A double tap selects the element, or taps the port in wire mode, so two ports connect
    with no drag.
  - Nodes are at least 48 dp. They take no pointer input, so touches reach the board.
  - The visible set is derived from the transform and recomposes only when a node enters or
    leaves. The transform is read while placing, so pan and zoom move the nodes without
    recomposing them.
- **Announcements:** the problem count in the strip and the line under the board are polite
  live regions.
- **Controls:** every icon button has a label, colour swatches name their colour, and the
  steppers say "Decrease" and "Increase".
- **The port bubble** is visual only: screen readers hear port names from the board's port
  nodes.

### 10.8 Base

- **No flag:** `ELECTRICITY_PLANNER_ENABLED` was removed on 2026-12-20 with every other Remote
  Config parameter; the planner had been on in every build since 2026-12-16.
- **The bar** (`BottomNavItem.kt`): Base takes Farming's place. Its Electricity | Farming
  switch (`BaseHeader.kt`) sits above both segments' content.
  - The segments are the top-level keys `ElectricityPlans` and `FarmingCalculator`. They
    replace each other on the top-level stack, so Back never steps between segments.
  - The segment shown last is stored (`base_segment_farming` in the user preferences) and
    opens next time; the first visit opens Electricity.
- **Farming is unchanged:** its content, clones, analytics names and `screen_view` stay as
  they were. Switching to Electricity counts as leaving Farming for its interstitial, like a
  tab change.
- **The editor** is single pane, and hides the navigation bar and the banner with it.

### 10.9 Simulation mode

- **Entry:** ▶ in the top bar, between redo and the menu, starts a run of the plan as it is,
  playing at 10×. ✕ or Back ends it and returns to edit mode.
- **The run** (`ElectricitySimulationSession`, driven by `EditorSimulation`):
  - starts at the plan's start time with its start levels and dry weather;
  - speeds: 1×, 10×, 60× and 1 h/s. Pause holds the clock; step runs one game second;
    restart starts a new run from the plan;
  - the editor's frame loop sends a tick about every 100 ms. A tick advances at most 0.5 real
    seconds, so a run in the background stops, and coming back jumps at most half a second of
    real time (half a game hour at 1 h/s). Ticks that arrive while one runs add to the next,
    still capped at 0.5 s;
  - the engine runs off the main thread. A tick advances in turns of at most 0.1 real
    seconds, so a tap or a restart waits for one turn, not for a whole merged tick.
- **The board acts on taps.** A tap on a part that takes a player action toggles it (switch,
  sensor, generator) or presses it (button, timer, target, storage monitor). A tap elsewhere
  (bare board, a wire, any other part) folds the phone's open panel into its capsule, as a tap
  on bare board closes a sheet in edit mode; the side panel on a wide screen stays. A hold on
  a port still names it. Simulation mode offers no add, delete,
  rewire, settings, undo or redo, so nothing can end the run by an edit. Moving an element is
  allowed: the run goes on and the move is saved.
- **The panel** (expanded, collapsible to a capsule, or in the side panel on wide screens):
  - the game clock, a sun or moon icon and the day, with the collapse chevron on phones;
  - restart, play or pause, and step, with the rain switch at the end of the row;
  - these two rows stay put; everything below scrolls on its own when the panel is short
    (a phone's panel is capped at 420 dp, which a typical phone does not reach). A panel
    that scrolled as a whole took its chevron along, which read as the top bar coming loose;
  - the speeds;
  - the chart: all batteries' charge over their capacity and all water containers' content
    over their capacity, one line each; the last 12 game hours solid, the next 12 dashed, now
    in the middle. A plan with no battery and no water container has no chart and no verdict;
  - the verdict, naming the most urgent store: the first to run empty within the forecast,
    else the one with the lowest minimum. Batteries "run flat", water stores "run dry"; one
    that never empties "lasts the day". A level is 0 % only when the store is empty, so a
    store at 0 % has run empty even without an `EMPTY` event: a battery empty at the start
    that only charges "runs flat" at the start, not "lasts the day, lowest 0 %";
  - the newest event, and "Log" for the event log sheet (the newest 200 events). Each entry
    has an id that only grows, the list's key, so rows keep their place as new ones arrive.
- **The forecast** (§4.4) runs after the run starts or restarts, after a player action or a
  rain change (debounced 300 ms), and once the run has gone 12 game hours past the last
  forecast's start. "Forecasting" shows only when a forecast takes over 400 ms, and then
  stays up at least 500 ms, so a quick forecast never flashes it. A restart keeps the chart
  and the verdict on screen until the new forecast replaces them. A forecast that fails is
  reported to Crashlytics; the label comes down, the verdict goes, and the chart follows the
  run without a forecast line until the next forecast.
- **Analytics:** `electricity_simulation_started` with the speed and the element count.
- **Engagement:** the first edit or simulation start sets the editor state's `engaged`, which
  arms the planner's interstitial (§10.10).

### 10.10 Interstitial

- **The opportunity is leaving the editor** after a session that changed the plan or ran a
  simulation. The editor entry arms `ElectricityInterstitialController` once when `engaged`
  turns true. `NavigationRoot` watches the current key: an editor replaced by anything that
  is not an editor is leaving (`leftElectricityEditor`). Editor over editor, as a duplicate
  opens, is not. Deleting the plan returns to the list, so it is leaving.
- **Not resumed:** a change while the app is not resumed consumes the arm without showing.
- **Pacing** (`InterstitialPacingPolicy.DEFAULT`, shared with Farming): on for both platforms,
  10 minutes between any two interstitials, 3 a day, no free sessions. These were Remote
  Config keys until 2026-12-20. The cooldown
  counts the other feature's last show too, so the planner and Farming never show back to
  back; each daily cap counts only its own shows.
- **Storage:** Android DataStore `electricity_interstitial_pacing` (`completed_sessions`,
  `recent_shows`); iOS NSUserDefaults `electricity_interstitial_completed_sessions` and
  `electricity_interstitial_recent_shows`. A show is written before it appears, and taken
  back if it fails.
- **Analytics:** `electricity_interstitial_opportunity` with the outcome: `shown`,
  `first_plans`, `cooldown`, `daily_cap` or `not_ready`. Debug builds log it under
  `ads_diag_electricity_plan`.
- **Eligibility:** the `ELECTRICITY_PLAN` placement (`AdPlacementViewModel`) feeds
  `updateEligibility`, so Pro and "remove ads" turn it off.
- **On the phone** (2026-12-16): leaving after a move and a run showed the test interstitial
  (`outcome=shown`); deleting a plan two minutes later logged `outcome=cooldown`.

### 10.11 Tour

- **What:** a guided tour built on Reveal (`com.svenjacobs.reveal:reveal-core`). Each step
  dims the screen around one control and shows a card beside it with Skip and Next (Done on
  the last step). A tap on the dimmed area or on the control is Next; Skip and Back end it.
  - **Editor tour**, the first time a plan opens on this install, once the catalog is in:
    the palette button, the Wire button, the summary strip and ▶.
  - **Simulation tour**, the first time a run starts: the speeds, the chart (only when the
    plan has a battery or a water store) and the collapse chevron (phones only).
  - A step whose control is not on screen is left out; the last one left says Done.
- **When:** the view model puts the tour in `ElectricityEditorState.tour`; the screen's
  `EditorTourHost` starts it 500 ms later, once no sheet, dialog or log is open and its
  first control is on screen, and reports `TourShown`. Starting a run drops an editor tour;
  ending one drops its simulation tour.
- **Once per install:** `TourShown` marks the tour seen in the user preferences
  (`electricity_editor_tour_seen`, `electricity_simulation_tour_seen`), so a tour cut short
  does not come back, and a tour never shown does. They stay out of the portable backup.
- **Replay:** "Show guide" in the plan menu closes any open sheet and runs the editor tour
  again.
- **A control leaving the screen** (the panels swap on a rotation) hides Reveal's dimming;
  the walk then starts over from the first step on screen.
- **Automated runs** (`isAutomatedRun()`: store screenshots, benchmarks) never show it.
- **Analytics:** `electricity_tour_finished` with `tour` (`editor` / `simulation`) and
  `skipped`.

### 10.12 Circuits

- **What:** fifteen ready, wired circuits on the palette's first tab, eight for power,
  three for water and four industrial (§10.13) (`ElectricityCircuits.all`, bundled data: parts, positions, settings and
  wires by the catalog's English port names). A card shows up to four of its parts' icons,
  the name, one line on what it does and how many parts it has, with "N parts missing" when
  the cached catalog lacks some. While the tab is open the search matches circuit names.
- **Preview:** a tap opens it in place of the palette: the circuit drawn read-only with the
  board's own drawing, fitted whole into 280 dp, below the board's smallest scale when a
  circuit is too tall for it (`circuitPreviewTransform`), "What it does", the parts with
  counts and power pills (a part the catalog lacks is greyed, "Not in the catalog"), and
  "Insert into the plan".
- **Insert** (`CircuitInsert.insert`, `ElectricityEditorAction.InsertCircuit`):
  - the circuit's top-left lands `CircuitInsert.GAP` (250 board units) right of the plan's
    rightmost element, level with its topmost; an empty plan gets it at the origin;
  - new ids continue after the highest in use (`e8` after `e7`);
  - each part starts with its defaults (`ElementSettingsSpec.defaults`) plus the circuit's
    overrides (switched on, branch amount, timer length, start level, water source, a
    container's start contents, a conveyor's mode and filters);
  - a part the catalog lacks is left out with its wires, and the snackbar says how many;
    an insert that would add nothing does nothing;
  - it is one undo step, refused in simulation mode like any edit;
  - the sheet closes and the view fits the new parts only
    (`ElectricityEditorState.fitElementIds`); Fit to view fits the whole plan again;
  - the snackbar ("Inserted “Night lights”: 6 parts, 6 wires.") offers Undo while the plan
    is still the one the insert made, by identity, so it never takes back a later edit;
  - analytics: `electricity_circuit_inserted` with `circuit` and `parts_left_out`.
- **The circuits**, each checked in the engine by `CircuitClaimsTest`:

| id | Parts | What it does, as tested | Test |
|---|---|---|---|
| `night_lights` | Large Solar Panel, Branch, Small Battery, Blocker, Ceiling Light ×2 | Off at 14:00, on at 22:00 and 04:00: by day the branch holds the blocker shut. | `night lights stay off by day and come on after dark` |
| `solar_battery` | Large Solar Panel ×2, Root Combiner, Medium Battery, Splitter, Ceiling Light ×2 | Lights on at 23:00 and at 05:00. | `solar battery keeps the lights on through the night` |
| `turret_defense` | Wind Turbine, Large Battery, Branch (25), SAM Site, Splitter, Auto Turret ×2 | All three powered after ten minutes. | `turret defense powers both turrets and the sam site` |
| `hbhf_alarm` | Large Solar Panel, Small Battery, HBHF Sensor, Siren Light | Off; on once the sensor is triggered. | `hbhf alarm lights the siren when triggered` |
| `pad_trap` | Small Generator (on), Pressure Pad, Tesla Coil | Off; on while the pad is pressed. | `pad trap fires the coil while the pad is pressed` |
| `button_toggle` | Small Generator (on), Splitter, Button, Memory Cell, Ceiling Light | A press turns it on, the next off. | `one button toggles the light on and off` |
| `timer_light` | Small Generator (on), Splitter, Button, Timer (30 s), Ceiling Light | On after a press, off 31 s later. | `timer light stays on for thirty seconds` |
| `smart_lights` | Large Solar Panel, Medium Battery, Smart Switch, Splitter, Ceiling Light ×3 | Off; on once the switch is toggled. | `smart lights come on when the switch is toggled` |
| `farm_sprinklers` | Large Water Catcher (half full), Fluid Splitter, Sprinkler ×3 | All three spray after 10 s, with no power anywhere. | `farm sprinklers spray from the catcher` |
| `sea_water` | Small Generator (on), Splitter, Water Pump (salt water), Powered Water Purifier, Water Barrel | After 5 min the barrel holds fresh water. | `sea water fills the barrel with fresh water` |
| `sprinkler_switch` | Small Generator (on), Switch, Water Barrel (full), Fluid Switch, Sprinkler ×2 | Dry until the switch is flipped; both spray 3 s later. | `sprinklers wait for the switch` |
| `smelt_furnaces` | Large Wood Box (Metal Ore, Sulfur Ore, 2000 Wood), Small Generator (on), Splitter ×2, Conveyor ×2, Industrial Splitter, Furnace ×2 (lit), Industrial Combiner, Large Wood Box | After 5 min the output box holds only Metal Fragments, Sulfur and Charcoal, and ore has left the ore box. | `smelting furnaces fill the output box with what they make` |
| `smelt_electric` | Large Wood Box (Metal Ore, Sulfur Ore), Small Generator (on), Splitter ×2, Conveyor ×2, Industrial Splitter, Electric Furnace ×2, Industrial Combiner, Large Wood Box | After 5 min the output box holds Metal Fragments and Sulfur, and no charcoal: no wood burns. | `electric furnaces smelt with no wood` |
| `smelt_sorted` | Large Wood Box (Metal Ore, Sulfur Ore, 2000 Wood), Small Generator (on), Splitter, Conveyor ×3 (Metal Fragments, Any and Except), Large Furnace (lit), Industrial Splitter, Large Wood Box ×2 | After 5 min one box holds only Metal Fragments, the other Sulfur and Charcoal. | `sorted smelting puts fragments in one box and the rest in the other` |
| `loot_sorter` | Large Wood Box (a run's loot), Small Generator (on), Splitter, Industrial Splitter, Conveyor ×3 (Resources, Component, Weapon), Large Wood Box ×3 | After 60 s each box holds only its category; the ammunition nothing sorts stays in the loot box. | `the loot sorter sends each category to its box and keeps the rest` |

- **If the engine contradicts a claim,** the circuit is fixed, never the test.
- **Every circuit runs clean:** no problem at 12:00 plus 2 s, 14:00, 22:00 or 04:00
  (`every circuit runs without problems`). Parts that a switch, a sensor or a blocker holds
  off are off, not underpowered (§3.11).
- **Layout** (`CircuitLayoutTest`): every wire runs down the board, an input at least a node
  radius below its output; no wire passes within a node radius plus 8 of a part it does not
  join; parts keep four node radii apart. The palette's light is the Ceiling Light, the one
  players use most.

### 10.13 Industrial editor

- **Palette:** the Industrial tab (between Water and Test) holds the Conveyor, the Industrial
  Splitter and Combiner, and the four containers the storage lists describe (Wood Box, Large
  Wood Box, Furnace, Large Furnace, §9.7); the Storage Adaptor stays hidden, because a
  container carries its own. Containers draw no power and show no power pill. Without the
  storage lists the tab holds the pipe parts only, says the containers come with the item
  lists, and offers "Try again" (`RetryStorageLists`, a snackbar when it fails); a container
  already in a plan waits for them (`LISTS_MISSING`), never "no longer in the game".
- **Board:** industrial ports are orange hexagons; pipes are copper lines without a pill.
  A container's value is "used/total" slots with a ring of how full it is; a conveyor's is
  the first item it moved last run, "+N" for the others, or why it stands (no power, no
  source, nothing matches, destination full, Max reached); a splitter or a combiner, which
  only routes items, shows none. A conveyor with no pipe in or out is a problem
  (`CONVEYOR_NO_SOURCE`, `CONVEYOR_NO_DESTINATION`).
- **Conveyor sheet** (`ConveyorSection`, `ConveyorEdits`): mode Any / All / Except, up to
  30 filters, each an item or a category, with Max in destination, Buffer and Keep in source
  (0 to 99 999, 0 means no limit). A pipe's sheet names what flows through it ("everything"
  with no filters, in every mode) and its conveyor, upstream first, else downstream, through
  splitters, combiners and containers as the engine walks them (`pipeConveyor`), with
  "Change" opening it. The item search puts the exact name first, then names that start
  with it (`pickerItems`).
- **Container sheet** (`ContainerSection`, `ContainerContents`): the slot grid, an amount
  with 100 / One stack / Fill, and Clear; the grid steps aside while the item search is open,
  so the keyboard never hides the results. The contents are the plan's start contents: one
  undo step each, restored by Reset in simulation. A furnace refuses what it cannot burn or
  smelt, with a snackbar naming the item; an add that only partly fits says how much stayed
  out. In simulation a tap on a container shows its live contents, read-only, with no
  Duplicate, Delete or label (`sheetEdits`).
- **Simulation** (`EditorSimulation`, `IndustrialRoutes`):
  - each move sends a token with the item's icon along its pipes, through splitters,
    combiners and chained containers (`industrialRoute`), for 1.2 s of real time from the
    first frame that draws it (`tokenProgress`); a route holds at most 3, which finish their
    flight while later arrivals go undrawn; none with reduced motion, and none while paused;
  - pipes flow while their conveyor moved something in its last run; Reset stops them;
  - a conveyor's moves in one update are one log line with its items summed ("Conveyor ·
    moved 128 × Metal Ore"), placed among the engine's events by game time, so a fast run
    never pushes "is empty" or "is full" out of the log;
  - a plan with containers gets a forecast and a verdict (`planVerdict`): a battery or water
    store that runs out first, then the earliest container that empties, fills or meets a
    Max, then the store that lasts.
- **Furnaces** (§11.9): a wood furnace offers Lit, on by default: its player lights it as soon
  as it first has wood, and once it runs out of wood or room it goes out and stays out, as in
  the game, which the log says. An electric furnace (Electric and Industrial Electric
  Furnace) smelts while its Power In has 3 rW, with no wood; the palette shows its draw.
- **Ready-made circuits:** four industrial circuits in §10.12, inserted with their start
  contents and filters. Without the storage lists their containers are left out, like any
  part the catalog lacks.

---

## 11. Industrial

Stage 1 of the industrial parts (spec `2026-12-20-electricity-circuits-and-industrial-design.md`,
part B): items move between containers through pipes, as the game moves them.

- **In scope:** the Industrial Conveyor, Splitter, Combiner and Storage Adaptor, over the Wood
  Storage Box, Large Wood Box, Furnace and Large Furnace.
- **Stage 2:** smelting (a furnace holds items but never cooks them), the Industrial Crafter
  and the Hopper.
- **Shape:** as in §7, each subsection ports one game class: the rule with the members it
  comes from, the planner's choices, the rule keys and a golden table whose rows are tests.
- **Item facts:** stack sizes and categories come from the storage lists (`GET
  /items/storage`, cached in Room next to the catalog) and reach the run with the catalog. An
  item the lists do not know stacks to one and has no category.
- **The container node:** a container element is one node of the run: its Storage Adaptor over
  its item container (§11.2).
- **Never split:** the game spreads a long transfer over frames once it exceeds
  `industrialFrameBudgetMs`. That is server load, not a rule, so the planner finishes every
  transfer in its frame (§11.6).

### 11.1 `ItemContainer`

One container's slots, stacking and acceptance: `ItemContainer`, `Item.MoveToContainer`,
`Item.CanStack`, `Item.MaxStackable` and `BaseOven`.

- **Rule:**
  - *Slots:* the storage list's `slots`.
  - *Stacking:* a stack holds one item, up to its `stackable`. `MaxStackable` would lower that
    to the container's `maxStackSize`, which is 0 (no limit) for these four. An item whose
    stack size is 1 never stacks (`CanStack`).
  - *A conveyor's insert* (`IndustrialConveyor.RunConveyor` with `Server.industrialAllowQuickMove`
    true, its default): `ItemContainer.QuickIndustrialPreCheck` looks for a partial stack of the
    item in the slot range, in `itemList` order, the order the stacks entered the container.
    It tops that one up with as much as fits, and the rest stays in the source. With no partial
    stack, the whole amount goes to the first free slot of the range that the container
    accepts the item in (`MoveToContainer` to slot `j`, `CanMoveTo`, `ItemFilter`). Full stacks
    and other items' slots are skipped. One insert fills one slot.
  - *Ovens:* fuel, input and output slots in that order (`_inputSlotIndex = fuelSlots`,
    `_outputSlotIndex = _inputSlotIndex + inputSlots`). `GetAllowedSlots` sends the fuel item
    (`IsBurnableItem`: burnable and the oven's `fuelType`) to the fuel slots, an output
    (`IsOutputItem`: something the oven makes, or the fuel's byproduct) to the output slots and
    a material input (`IsMaterialInput`: cookable at the oven's temperature) to the input slots.
    It refuses anything else. `ItemFilter` refuses outputs only from a player, so a conveyor
    may place them.
- **Planner:**
  - `ItemContainer.insert` is one conveyor insert into one slot, and never puts more than a
    stack there. The game would place an oversized item whole into a free slot, but a
    conveyor never hands it more than a stack (§11.4).
  - `OvenAccept` replaces the temperature test with the spec's stage 1 list. It is low
    confidence: the game cooks more (empty cans, for example), and stage 2 replaces the list
    with catalog data.

    | Slots | Items |
    |---|---|
    | Fuel | Wood |
    | Input | Metal Ore, Sulfur Ore, High Quality Metal Ore |
    | Output | Metal Fragments, Sulfur, High Quality Metal, Charcoal |

  - *Oven slot counts:* the prefab sets `fuelSlots`, `inputSlots` and `outputSlots`. The
    industrial slot ranges give two of the three:
    - Furnace: `InputSlotRange` (0, 2) holds the fuel and input slots, `OutputSlotRange` (3, 5)
      the output. 1 + 2 + 3 matches the storage list's 6 slots.
    - Large Furnace: (0, 6) holds 7 fuel and input slots, (7, 16) holds 10 output slots. 7 + 10
      matches the list's 17. The split of the 7 into 2 fuel and 5 input slots comes from
      RustClash's item page.
    - Ranges past the container's slot count are cut at it.
  - *Start contents* (`ElementSettings.contents`) load in list order, each stack checked on its
    own:
    - a slot below 0 or at or past the slot count is skipped;
    - a second stack in one slot is skipped;
    - an amount of 0 or less is skipped;
    - an amount above the item's stack size is clamped to it;
    - an item the container refuses in that slot is skipped.
  - *Fill:* used slots × 100 / slots, rounded down, so 100 means every slot is used.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `furnace.fuelSlots` | 1 | `BaseOven.InputSlotRange` (0, 2), storage list 6 slots | medium |
| `furnace.inputSlots` | 2 | `BaseOven.InputSlotRange` (0, 2) | medium |
| `furnace.outputSlots` | 3 | `BaseOven.OutputSlotRange` (3, 5) | medium |
| `furnace.large.fuelSlots` | 2 | RustClash item page | low |
| `furnace.large.inputSlots` | 5 | `InputSlotRange` (0, 6) less the fuel slots | low |
| `furnace.large.outputSlots` | 10 | `OutputSlotRange` (7, 16), storage list 17 slots | medium |

| Test | Expected |
|---|---|
| `an item stacks onto its own stack before taking a free slot` | 500 Wood in slot 3; insert 100 Wood over every slot: slot 3 holds 600, slot 0 stays empty |
| `a full stack spills into the next free slot in range` | 1 000 Wood in slot 0; insert 100 Wood: slot 1 holds 100 |
| `insert stops at the end of the range and returns what fit` | Stones in slot 0, 950 Wood in slot 1; insert 100 Wood over 0–1: 50 moved; again: 0 |
| `topping up a stack leaves the rest with the caller` | 950 Wood in slot 1; insert 100 Wood over every slot: 50 moved, slot 2 stays empty |
| `the stack that entered first is topped up first` | 100 Wood loaded into slot 5, then 100 into slot 2; insert 10: slot 5 holds 110 |
| `a furnace takes wood only in its fuel slot` | Wood allowed in 0–0; insert lands in slot 0; with slot 0 full, insert over 0–2 moves 0 |
| `a furnace takes ore only in its input slots and refuses stones` | the three ores allowed in 1–2, Stones refused; insert Metal Ore lands in slot 1 |
| `a furnace takes metal fragments only in its output slots` | Metal Fragments and Charcoal allowed in 3–5; insert over 0–2 moves 0, over 0–5 lands in 3 |
| `a large furnace has two fuel, five input and ten output slots` | Wood 0–1, Metal Ore 2–6, Metal Fragments 7–16 |
| `an item the list does not know stacks to one` | stack size 1; insert 5 twice: 1 in slot 0, 1 in slot 1 |
| `fill counts used slots of all slots` | 3 stacks in 18 slots: 3 used, fill 16; one removed: 2 used |
| `start contents that do not fit are skipped or clamped` | a furnace loaded with each case above holds 1 000 Wood in 0 and 50 Metal Ore in 1 |
| `a copy holds the same stacks and moves on its own` | a copy topped up leaves the original as it was, and keeps the entry order |

### 11.2 `IndustrialStorageAdaptor` and the container node

`box.wooden`, `box.wooden.large`, `furnace` and `furnace.large`, each built from the
`storageadaptor` row (1 rW).

- **Rule:**
  - *Power:* it consumes `ConsumptionAmount` (the catalog's 1 rW) from Power In and passes the
    rest on: `GetPassthroughAmount` is `GetCurrentEnergy()` on every output, undivided. Items
    move without power: only sorting (`RequestSort`) checks `IsPowered`, and conveyors never
    ask.
  - *Slot ranges* (`IIndustrialStorage`): `InputSlotRange` is where conveyors put items and
    `OutputSlotRange` where they take them from. The adaptor asks its parent. An oven answers
    with its own ranges (`BaseOven.InputSlotRange` and `OutputSlotRange`: fuel and input slots
    in, output slots out, §11.1). Plain storage gets every slot both ways (`0..capacity-1`).
- **Planner:**
  - A container element is one node: the adaptor, whose `container` is the parent's
    `ItemContainer` (§11.1), loaded with the element's start contents when the run is built.
    A restart builds the run again, so it reloads them.
  - Each container part is the `storageadaptor` row under the container's short name, name and
    icon (`IndustrialParts.containerComponents`). With no adaptor row in the catalog there are
    no container parts.
  - `ioType` is Industrial, the row's first port, and the main power input is Power In
    (`mainPowerInput`). *Low confidence:* the prefab value is not in the decompiled code, but
    the code points to Industrial. `UpdateFromInput` hands an input of another type to
    `IOStateChanged`, where the adaptor keeps Power In itself (`cachedPassthroughPower`, read
    back by `GetCurrentEnergy`) and the conveyor sets its own energy; infinite power feeds the
    main power slot of entities in the Industrial queue. §11.8.8 settles it in game.
  - An industrial slot never carries power (`UpdateFromInput` ignores it), so by default an
    entity whose `ioType` is Industrial has no main power input; the conveyor and the adaptor
    name Power In. The Industrial Splitter and Combiner, plain IO entities in the game, so show
    no power problem.
  - The problem finder skips containers, which move items unpowered, except electric furnaces,
    which need their 3 rW (§11.9).
  - A container that the storage lists do not know builds as an unknown element, and the rest
    of the run goes on; an electric furnace builds as the plain 3 rW consumer it was before.
  - An electric furnace's part has no Passthrough: the game's own has only Power In.
  - Sorting (`SortSettings`) is left out.
- **Allow-list** (`IndustrialParts.containers`):

  | Containers | Game class | Slot ranges |
  |---|---|---|
  | Wood Storage Box, Large Wood Box | `StorageContainer` | every slot both ways |
  | Furnace, Large Furnace | `BaseOven` | fuel and input in, output out (§11.1) |

  Lockers wait: `Locker.GetIndustrialSlotRange` picks the slots from where the adaptor sits on
  the locker, which a plan does not record. Drop boxes wait too, for their own slot rules: in
  through the drop slot, out from every slot. So does every other adaptor container.

Slots: the container node has inputs 0 `Industrial In` and 1 `Power In`, outputs 0 `Industrial
Out` and 1 `Passthrough`. The Industrial Splitter has input 0 `Industrial In` and outputs 0–2
`Industrial Out 1`–`3`; the Industrial Combiner inputs 0–2 `Industrial In 1`–`3` and output 0
`Industrial Out`. No keys.

| Test | Expected |
|---|---|
| `the adaptor needs 1 rW and passes the rest through` | 100 rW into Power In, both outputs wired: the box takes 1 and its Passthrough sends 99 |
| `an adaptor on a box offers every slot both ways` | Wood Storage Box: in 0–17, out 0–17 |
| `an adaptor on a furnace takes in through fuel and input and gives out from its outputs` | Furnace: in 0–2, out 3–5; Large Furnace: in 0–6, out 7–16 |
| `a container without storage data is unknown and the rest still runs` | no storage lists: the furnace is an unknown element, the source still powers its consumer |
| `a container starts with its start contents` | the element's contents are in its container |
| `an unpowered container is no problem` | a box with nothing on Power In reports no problem |
| `industrial splitters and combiners take no power` | both build, with no main power input and no problem |

### 11.3 `FindContainerSource`

`IOEntity.FindContainerSource(found, depth, input, ignoreList, parentId, stackSize)` lists the
storages a conveyor reaches through pipes. A conveyor walks its inputs for sources (`input`
true, stack size 0) and its outputs for destinations (`input` false, stack size
`MaxStackSizePerMove`), each walk with a fresh ignore list and a depth of 32.

- **Rule:**
  - It returns at once when `depth` is 0 or `found` holds 32 or more. The count is checked only
    when a call starts, so one call's later slots may still add past 32.
  - Walking outputs, the stack size is divided by the entity's industrial outputs, connected
    or not; walking inputs, by 1.
  - For each industrial slot on the walked side whose pipe leads to an entity not on the ignore
    list:
    - a storage (`IIndustrialStorage`) is added with the divided stack size, unless `found`
      already holds it twice (`GetExistingCount`);
    - anything else goes on the ignore list;
    - the walk goes on into it with `depth - 1` and the divided stack size, unless it is a
      conveyor, or a storage that is not an adaptor. It goes on into adaptors whether they were
      added or not.
- **Planner:**
  - The parent index and sibling count the game also records are left out: the conveyor never
    reads them.
  - In stage 1 every storage is an adaptor with one industrial input and one output, and each
    slot takes one pipe, so in practice a storage is found at most once. The twice rule is for
    storages with more industrial slots (the Industrial Crafter, stage 2); its test uses a
    synthetic one.

| Key | Value | Source | Confidence |
|---|---|---|---|
| `IndustrialConveyor.MaxContainerDepth` | 32 | `MaxContainerDepth`, the walk's `depth` | high |
| `IOEntity.containerSourceMaxFound` | 32 | `FindContainerSource`, `found.Count >= 32` | high |
| `IOEntity.containerSourceMaxPerStorage` | 2 | `GetExistingCount(storage) < 2` | high |

| Test | Expected |
|---|---|
| `a conveyor finds the box on its input pipe` | a box into the conveyor's Industrial Input: the inputs walk finds it, stack size 0 |
| `a splitter divides the stack size by its industrial outputs` | conveyor, splitter, boxes on two of its three outputs: both found with 128 / 3 = 42 |
| `the walk passes combiners and splitters and stops at a conveyor` | conveyor, combiner, splitter, box A, and a second conveyor before box B: A only |
| `a storage is found at most twice` | a synthetic storage on all three splitter outputs: found twice |
| `the walk stops at depth 32 and at 32 storages` | box, combiner, box, … in a chain: 16 found; a splitter with a chain of 31 boxes and two more boxes: 33 found |
| `a pipe loop ends and follows the code` | conveyor, combiner, splitter, box A, box B, the splitter's second output back into the combiner: A and B, each 42 |

### 11.4 `IndustrialConveyor`

`industrial.conveyor` (1 rW): every 5 s while it is on, it moves stacks from the storages on its
Industrial Input pipe to the storages on its Industrial Output pipe (§11.3), through its
filters.

- **Rule:**
  - *Power and On* (`IOStateChanged`, `SetSwitch`):
    - Power In decides the powered flag (`Reserved8`): input at least `ConsumptionAmount` and
      above 0. `UpdateHasPower` is empty, so no other input touches it. The energy becomes
      Power In's input.
    - An on conveyor that loses power remembers it (`wasOnWhenPowerLost`) and turns off once
      the input is 0. When power comes back, one that was on turns on again.
    - Turn On turns a powered conveyor on, and Turn Off turns it off, each when its input is
      above 0.
    - Turn On and Turn Off are not of `ioType` (Industrial, §11.2), so `UpdateFromInput` hands
      them to `IOStateChanged` and they never change the energy: Passthrough and the filter
      outputs follow Power In alone. With an Electric `ioType` they would set the energy to
      their own input, and Passthrough would read 0 after a pulse; §11.8.8 tells the two apart
      in game.
    - `SetSwitch` sets On, clears Filter Pass, Filter Fail and the active buffers, and turning
      off forgets the last filter state.
  - *Moves* (`OnFlagsChanged`, `ScheduleMove`, `RunJob`):
    - Turning on starts `InvokeRandomized(ScheduleMove, f, f, f × 0.5)` with f =
      `Server.conveyorMoveFrequency`, and turning off cancels it.
    - Facepunch's `InvokeHandlerBase` (decompiled with the server) runs the first call after
      exactly f. Each repeat's due time moves by `Random.Range(-f × 0.5, f × 0.5)`, so moves
      come 2.5 to 7.5 s apart, 5 s on average.
    - `ScheduleMove` queues the conveyor on the industrial queue (§11.6), which runs
      `RunConveyor`. `RunConveyor` checks neither power nor On.
  - *`RunConveyor`:*
    1. Sources and destinations come from `FindContainerSource` over the inputs and the
       outputs (§11.3), found again whenever the pipes change.
    2. `CheckIfAnyInputPassesFilters` (below) says whether anything may move. If not, the
       filter outputs switch to Filter Fail, unless that was already the last state, and the
       run ends.
    3. *The pass list:* every stack in a source's output slot range, in `itemList` order,
       once even when its storage was found twice.
       - With no filters, every stack passes.
       - Any and All take a stack that `FilterHasItem` finds: item filters first, then
         category filters, and the first filter for an item or a category wins.
       - Except takes a stack it does not find.
       - When nothing passes, the run ends without touching the filter outputs.
    4. *Each destination* in walk order, then each listed stack in order:
       - It skips a stack already in this destination or no longer in its source (one moved
         whole earlier in the run).
       - It skips when every slot of the destination is used (`IsFull`) and the item does not
         stack or has no partial stack there (`HasAnyWithSpace`).
       - Any and All, item filter with Max in destination: it skips, and marks Max reached,
         when the destination's input range already holds Max of the item.
       - *The amount* is `Min(MaxStackSizePerMove, stack size) / destinations found`, rounded
         down. The count is the length of the found list. The walk's divided stack size
         (§11.3) is computed but never read here.
       - Any and All with Keep in source: at most the source's total of the item in its output
         range, less Keep. A category filter counts the category over the destination's input
         range numbers, applied to the source container, as decompiled. 0 or less skips the
         stack.
       - A stack of one, or an amount of 0 while items remain, moves 1.
       - Any and All with Buffer: at most what the filter's active buffer has left, 0 without
         one.
       - Any and All with Max in destination: at most Max less what the destination's input
         range holds of the item (or the category). 0 or less marks Max reached.
       - At most the stack's amount; 0 skips.
       - *The insert* (§11.1): a destination that takes none skips the stack
         (`QuickIndustrialPreCheck`). What moved leaves the source and comes off the filter's
         active buffer.
    5. `maxItemStacksMovedPerTickIndustrial` is checked against a counter that starts at 0 for
       each stack, and a stack moves at most once per destination. The cap of 12 never binds.
    6. When nothing moved and Max was reached, the run counts as nothing passing. If that
       differs from the last state, `UpdateFilterPassthroughs` sets Filter Pass when something
       passes and Filter Fail when nothing does.
  - *`CheckIfAnyInputPassesFilters`:*
    - With no filters: true when any source holds a stack in its output range.
    - Otherwise each filter in turn, over each source's output-range stacks (`FilterMatches`,
      inverted in Except mode):
      - Buffer above 0: it counts the matching items. It passes when the filter still has an
        active buffer, or when the count reaches Buffer plus Keep. In Any and Except that
        starts an active buffer of Buffer.
      - Keep above 0: it passes when one source holds more than Keep plus Buffer.
      - Neither: it passes at the first match.
      - Any and Except return true at the first pass.
      - A filter with an active buffer and no matching items left loses the buffer.
    - All: true when the passes, counted once per filter per source, reach the filter count
      or the active buffer count. On such a run with no active buffers, every filter gets one
      of its Buffer. A filter passing in two sources counts twice (quirk).
  - *Filters* (`RPC_ChangeFilters`): the first 60 entries are read, at most `MAX_FILTER_SIZE`
    are kept, and a filter with neither an item nor a category, or equal to one already kept,
    is dropped. The limits are not clamped: Max 0 or less means none, and a negative Buffer
    or Keep never passes (no branch of `CheckIfAnyInputPassesFilters` counts it). The RPC's
    `MaxRepeatedElements(30)` attribute is not checked in its decompiled dispatch.
  - *Outputs* (`GetPassthroughAmount`): Passthrough sends the energy past the conveyor's own
    1 rW. Filter Pass and Filter Fail send `Min(1, that)` while their flag is set, and the
    Industrial Output sends nothing.
  - `WantsPower` only on Power In; `ShouldDrainBattery` while on.
- **Planner:**
  - *Starting on:* `ElementSettings.switchedOn` marks a conveyor the player turned on before
    the run. It starts as one that was on when it lost power, so it turns on once Power In is
    powered. The game's own default is off.
  - *A tap* (`SvSwitch`) turns an on conveyor off, and a powered one on. The server's RPC does
    not check power; the planner follows the game's menu, which offers the switch only with
    power. Low confidence until the in-game check.
  - Turning on or off logs `SWITCHED_ON` or `SWITCHED_OFF`, as a switch does.
  - *Bad filters:* a filter with both an item and a category, or one naming an item the
    storage lists do not know, stays in the list and matches nothing. The planner cannot tell
    which of the two the player meant, and an item newer than the lists is one the game knows,
    so neither lets anything through in Any or All mode.
  - *Categories:* a category filter matches the storage list's category
    (`StorageItem.category`), low confidence until the in-game check.
  - Blueprints, item redirects and item condition are left out: planner items have none.
  - `Busy` and `Unbusy` (a 0.5 s lock for the menu) and the network updates are left out.
  - *Transfers:* each run's moves are logged as `ItemTransfer` (time, conveyor, from, to,
    item, amount). Moves of one item between the same two containers in one run are merged,
    as the game's `AddTransfer` merges a run's moves per item.
  - *An emptied stack* leaves its container at once. The game keeps it in `itemList`, at
    position −1, until `ItemManager.DoRemoves`, so `IsFull` on a box that is both a source
    and a destination of one conveyor may count it a moment longer.
  - The multi-frame transfer (`strictMode`, `multiFrameTransferInProcess`) is left out
    (§11.6).

| Key | Value | Source | Confidence |
|---|---|---|---|
| `IndustrialConveyor.MaxStackSizePerMove` | 128 | `MaxStackSizePerMove` | high |
| `IndustrialConveyor.MAX_FILTER_SIZE` | 30 | `MAX_FILTER_SIZE`, `RPC_ChangeFilters` | high |
| `IndustrialConveyor.changeFiltersMaxRead` | 60 | `RPC_ChangeFilters`, `Mathf.Min(filters.Count, 60)` | high |
| `Server.conveyorMoveFrequency` | 5 | `ConVar.Server.conveyorMoveFrequency` | high |
| `IndustrialConveyor.moveRandomFraction` | 0.5 | `OnFlagsChanged`, `conveyorMoveFrequency * 0.5f`; `InvokeHandlerBase.DoTick` | high; the argument order of `InvokeRandomized`, not decompiled, medium |
| `Server.maxItemStacksMovedPerTickIndustrial` | 12 | `ConVar.Server.maxItemStacksMovedPerTickIndustrial` | high |

Slots: inputs 0 `Industrial Input`, 1 `Power In`, 2 `Turn On`, 3 `Turn Off`; outputs 0
`Industrial Output`, 1 `Passthrough`, 2 `Filter Fail`, 3 `Filter Pass`. `ioType` is Industrial,
as on the adaptor, and the main power input is Power In (§11.2).

| Test | Expected |
|---|---|
| `a conveyor without power moves nothing` | set to start on, no power, tapped: off, nothing moves |
| `a powered conveyor moves 128 of a stack every 5 s` | box to box, Any, no filters, 1 000 Metal Ore: the first move 5 s after it turns on, 128; the second 2.5–7.5 s later, 256; the gaps vary |
| `turn off stops the moves and turn on resumes them` | buttons on Turn On and Turn Off, fed 50 rW each from a splitter on a second source; Power In 100: on moves, off stops, on resumes |
| `turn on and turn off leave the energy alone` | buttons on Turn On and Turn Off, Power In 100, Passthrough to a lamp: Passthrough 99 before and after a press on Turn On, after Turn Off (off) and after Turn On again (on) |
| `a conveyor led back into its own input moves nothing` | box → combiner → conveyor → splitter → back into the combiner: the walk stops at the conveyor, so there is no destination; nothing moves, idle `NO_DESTINATION` |
| `one box as source and destination moves nothing` | a box piped out to the conveyor and back in: a stack whose destination is its source is skipped; nothing moves, idle `NOTHING_MATCHES` |
| `a splitter to two furnaces divides each move` | 128 / 2: each furnace gets 64, the box keeps 872 |
| `max in destination stops a flow at the limit` | Max 300: moves of 128, 128, 44, then none |
| `buffer waits for its amount and keep in source leaves that much behind` | Buffer 300: 200 waits; 400 moves 128, 128, 44 and waits with 100. Keep 900: 100 moves, 900 stay |
| `all mode moves only when every filter passes` | All, Metal Ore and Sulfur Ore: ore alone waits, both move; Metal Ore in two boxes moves alone (counted twice) |
| `except mode moves everything but the filters` | Except Stones: Metal Ore moves, Stones stay |
| `a full destination keeps the items in the source` | a box full of Stones: the Metal Ore stays, and the runs light Filter Pass |
| `a furnace refuses stones and they stay in the box` | box of Stones to a furnace: nothing moves, and the runs light Filter Pass |
| `filter pass and filter fail follow what the filters see` | Metal Ore filter: ore lights Filter Pass, Stones light Filter Fail; Max reached lights Filter Fail |
| `the twelve-stack cap never binds as decompiled` | 20 stacks of Metal Ore into an empty box: all 20 move in the first run, 2 512 in all (two moves stop at 104, where a destination stack fills) |
| `a filter on an unknown item matches nothing` | an unknown item, or both item and category: nothing moves; a filter with neither is dropped, so All with it and Metal Ore moves the ore |
| `filter limits are clamped as the game clamps them` | a 31st filter is ignored, a duplicate does not count, entries past 60 are not read, a negative Buffer or Keep never passes, a negative Max is no limit |
| `a category filter matches the item's category` | Resources moves the ore and leaves a Tool; Tool moves the hatchet |
| `moves run on the industrial queue in the game's order` | the first move runs in the frame its invoke is due; Filter Pass changes the frame after |
| `a copy moves on exactly as the live run` | a copy taken mid-buffer runs on with the same moves and contents |

### 11.5 `IndustrialSplitter` and `IndustrialCombiner`

`industrial.splitter` and `industrial.combiner` are plain `IOEntity` prefabs with industrial
slots; neither has a class of its own.

- **Rule:** a conveyor's walk passes through them (§11.3); they hold nothing and take no
  power. A splitter feeding two storages makes the conveyor find two destinations, which
  halves each move (§11.4).
- **Planner:** both build as `IoEntity` (§11.2), with no main power input.

Slots: as in §11.2. No keys. No rows of their own: §11.2's `industrial splitters and combiners
take no power`, §11.3's walk rows and §11.4's `a splitter to two furnaces divides each move`
cover them.

### 11.6 The industrial queue

`IndustrialEntity.Queue`, an `IndustrialProcessQueue` (`ObjectWorkQueue<IndustrialEntity>`),
runs each queued entity's `RunJob`.

- **Rule:**
  - `ServerMgr.Update` runs `IOEntity.ProcessQueue` and later, in the same update,
    `IndustrialEntity.Queue.RunQueue(Server.industrialFrameBudgetMs)`. Industrial jobs run
    after the IO queues of their frame.
  - A conveyor is queued by its move invoke (§11.4).
  - The game stops the queue when a frame's budget (0.5 ms) is spent. A conveyor in
    `strictMode` also stops a transfer that runs past three budgets and finishes it on later
    runs (`multiFrameTransferInProcess`).
- **Planner:**
  - A frame runs the due invokes, the IO queues, every queued industrial job, then the
    watches.
  - *Never split:* there is no budget. Every queued job runs in its frame, and every transfer
    finishes there. The budget is server load, not a rule (spec B3).
  - A conveyor queues itself only from its move invoke, so it is never queued twice in a
    frame. Facepunch's queue skips duplicates too, but it is not decompiled, so nothing relies
    on that.
  - A copy of a run (§8.11) holds the queue and each conveyor's state.

No keys. Test: §11.4's `moves run on the industrial queue in the game's order`.

### 11.7 Events, readings and the forecast

The planner's view of the industrial parts. None of it is a game rule: the game shows
containers and conveyors through their own menus, so this section has no game class.

- **Transfers:** each run logs its moves as `ItemTransfer` (§11.4): one record per item and
  pair of containers, with the run's time. `Simulation.transfers` keeps them;
  `takeTransfers` hands them on and forgets them, as `takeEvents` does.
- **Container level:** a container's `levelPercent` is how many of its slots hold a stack, as
  a percent rounded down (`ItemContainer.fillPercent`). The watches (§8.11) then log `FULL`
  when the last slot fills and `EMPTY` when the last stack leaves, at the move's time, and the
  level samples carry it. `PlanTotals` stays batteries and water only.
- **`LIMIT_REACHED`:** logged for the conveyor when a filter's Max in destination first stops
  a move to a destination, because the destination already holds the Max (either check in
  §11.4 step 4). A Buffer that holds a stack back also leaves the move at nothing and empties
  `hasItems` (the game's flag), but logs nothing and reads as nothing passing. The event
  names the destination as `relatedId`, and the filter as `filterIndex`, its first place in
  the plan's list. It is logged again only after a move under that filter to that
  destination. Turning the conveyor
  off or on does not reset it.
- **Readings:** `ElementReading.contents` is a container's stacks in slot order, null for
  every other part. `ElementReading.conveyor` is a conveyor's `ConveyorReading`:
  - `lastMoved` is the last run's moves summed by item, in the order they moved;
  - `idle` is null after a run that moved something, and before the first run since the
    conveyor turned on; otherwise the first reason that applies, in this order: no power, off
    (both as they are now), then what the last run found: no source, no destination,
    nothing passes the filters, a destination full or refusing the item, a Max reached. A run
    whose only stacks were already in their destination, or held back by Keep or Buffer,
    reads as nothing passing.
  - Switching off clears the last run, so an off conveyor reads only `OFF`.
- **Forecast:** `ForecastResult.storages` includes the containers with no new code: each
  one's first empty and full time. `ForecastResult.limits` holds the first `LIMIT_REACHED` of
  each conveyor, destination and filter as a `LimitForecast`. The forecast reads no
  transfers.
- **Totals:** a powered conveyor or container counts its draw in the plan's used power, at its
  electric main input (`a powered conveyor and container count in the power used`, in
  `PlanTotalsTest`).
- **Copies:** a copy (§8.11) carries each container's stacks and each conveyor's buffers, last
  run, logged limits and filter outputs, and the storage lists. Its transfer log starts empty,
  as its event log does.

No keys. Golden rows, in `IndustrialResultsTest`:

| Test | Scenario |
|---|---|
| `each move is one transfer record` | Metal Ore, Sulfur Ore and Metal Ore stacks: the first run logs 256 Metal Ore and 128 Sulfur Ore, and a minute later the records add up to what box "b" holds |
| `a container that fills logs full and one that empties logs empty` | 128 Metal Ore into a box with 17 stacks of Stones: the source logs `EMPTY` and the box `FULL`, at the move's time, once |
| `max in destination logs limit reached once until a move happens again` | Max 300: `LIMIT_REACHED` (destination "b", filter 0) once; a second conveyor takes 128 from "b", the first refills it, and the event comes once more |
| `a buffer that holds a stack back is no reached max` | filters Metal Ore, then Sulfur Ore with Buffer 300 and Max 1 000; 1 000 Metal Ore and 100 Sulfur Ore: the ore moves, the sulfur stays, no `LIMIT_REACHED` and no limit in the forecast |
| `a container reading carries its contents and fill` | Metal Ore and Wood: the stacks in slot order and 11 % (2 of 18 slots), before and after a move; other parts read null |
| `a conveyor reading says what it moved last run or why it is idle` | nothing before the first run, then 128 of each item; each `ConveyorIdle` from its own plan, a furnace refusing Stones as a full destination |
| `the forecast records when containers empty or fill and when each max is reached` | two chains: the forecast's empty, full and limit times equal the live run's |
| `a replay after a day equals the live run` | the industrial copy rig, copied at frame 0 and replayed with the live run's actions for a day: every container's contents, the transfers and the events match |

Performance (§8.11): `forecast of a hundred elements with ten conveyors over one day is fast`,
on `hundredElementsIndustrialPlan`, keeps the 200 ms budget.

### 11.8 Reference industrial circuits

These circuits are for the in-game check of the industrial parts. The owner builds these in
game before Industrial 2's palette tab ships (there is no flag: the owner removed every Remote
Config parameter on 2026-12-20). Each is a test in
`ReferenceIndustrialCircuitsTest`, named after its heading. The counts come from §11.1–§11.7,
not from a run. A count the game does not show is fixed in the engine and in the cited rule,
never in the count alone.

- **Where:** a server where items are free, as in §8. Each conveyor takes Output 1 of a Test
  Generator (100 rW) into Power In, and is switched on by hand once its pipes are in.
- **Time 0** is the moment the conveyor turns on. Its first move comes at 5 s; each later one
  comes 2.5 to 7.5 s after the one before (§11.4). So the counts below follow a numbered
  move, not a time.
- **Parts:** boxes are Wood Storage Boxes (18 slots), and furnaces stay unlit.
- **Reading:** open the container and count. A Counter in its display mode on an output shows
  what it carries (§8).

#### 11.8.1 Box to box

- **Build:** box a holds one stack of 1 000 Metal Ore; a → conveyor cv (no filters) → box b.
- **After the first move:** a 872, b 128.
- **After the eighth:** a empty, b one stack of 1 000: seven moves of 128, then 104.

#### 11.8.2 A splitter to two furnaces

- **Build:** a holds 1 000 Metal Ore; a → cv → Industrial Splitter; its Out 1 → furnace f1, its
  Out 2 → furnace f2.
- **After the first move:** f1 and f2 hold 64 each, in their first ore slot; a 872. A move's
  128 is split by the two destinations (§11.4 step 4).
- **After the fourth:** f1 and f2 256 each; a 488.

#### 11.8.3 Max in destination

- **Build:** a holds 1 000 Metal Ore; a → cv → b. cv's filter: Metal Ore, Max in destination
  300. Counters on Filter Pass and Filter Fail.
- **The moves:** 128, 128 and 44, then none. b 300, a 700.
- **Outputs:** Filter Pass 1 from the first run. At the run after the third move, Filter Pass
  goes to 0 and Filter Fail to 1 (§11.4 step 6).

#### 11.8.4 Buffer

- **Build:** a holds 200 Metal Ore; a → cv → b. cv's filter: Metal Ore, Buffer 300.
- **With 200:** nothing moves for a minute.
- **Then 200 more into a's stack (400):** the moves are 128, 128 and 44, then none. a 100,
  b 300 (§11.4, `CheckIfAnyInputPassesFilters`).

#### 11.8.5 All mode

- **Build:** a → cv → b. cv in All mode, with the filters Metal Ore and Sulfur Ore.
- **a with 1 000 Metal Ore only:** nothing moves for a minute.
- **a with 1 000 Metal Ore and 1 000 Sulfur Ore:** the first move takes 128 of each.
- **Metal Ore alone in two boxes, a1 and a2 with 1 000 each, through an Industrial Combiner into
  cv:** it moves, 128 from each box (b 256 after the first move). The game counts a passing
  filter once per box, and two count as both filters passing (§11.4).

#### 11.8.6 Filter Pass and Fail

- **Build:** a → cv → b. cv's filter: Metal Ore. Counters on Filter Pass and Filter Fail.
- **a with 1 000 Metal Ore:** from the first run, Filter Pass 1 and Filter Fail 0.
- **a with 1 000 Stones only:** from the first run, Filter Pass 0 and Filter Fail 1.

#### 11.8.7 A category filter

- **Build:** a holds 1 000 Metal Ore and a Hatchet; a → cv → b. cv's one filter: the category
  Resources.
- **After the first move:** b 128 Metal Ore. The Hatchet stays in a, then and later.
- Category matching is low confidence (§11.4): the planner takes each item's category from
  the storage lists. A Hatchet that moves, or Metal Ore that does not, is a mapping bug.

#### 11.8.8 Turn On and Passthrough

- **Build:** box a1 (1 000 Metal Ore) → conveyor A → box b1; box a2 (1 000 Metal Ore) →
  conveyor B → box b2. A Test Generator's Output 1 → A Power In; A Passthrough → B Power In,
  with a Counter on it. A second Test Generator → a splitter → two buttons, "on" into A's
  Turn On and "off" into A's Turn Off. Both conveyors switched on.
- **The counts:** A's Passthrough reads 99 throughout: before a press, after a press on "on"
  while A runs, after "off" (A stops, b1 stays as it is) and after "on" again (A moves again).
  B never stops, so b2 keeps filling.
- **The other reading:** if A's Passthrough reads 0 once a press ends, and B stops, the
  conveyor's `ioType` is Electric, not Industrial: §11.2, §11.4 and their rows flip.

#### 11.8.9 Smelting rates

- **Build:** a Furnace with 100 Wood and 100 Metal Ore, lit; a Large Furnace with the same; an
  Electric Furnace with 100 Metal Ore on a Small Generator.
- **After 100 s:** the Furnace 10 Metal Fragments and 50 Wood left; the Large Furnace 50
  Fragments and 50 Wood; the Electric Furnace 10 Fragments. Sulfur Ore twice as fast as Metal
  Ore, High Quality Metal Ore half as fast. About 3 Charcoal for every 4 Wood burnt.
- **Two stacks:** 100 + 100 Metal Ore in a Furnace make 10 Fragments in 100 s together, not 20.
- **The other readings:** different counts are the rule values of §11.9 (smelt speeds, cook
  times), which the decompiled code does not carry; change those rows, not the engine.

### 11.9 Smelting: `BaseOven`

A port of `BaseOven.Cook`, `IncreaseCookTime`, `ConsumeFuel` and `ItemModCookable.CycleCooking`
(`data/electricity/engine/industrial/Oven.kt`), run every 0.5 s of game time while the oven is on
(`BaseOven.UpdateRate`, the work queue).

- **Speed:** each call adds `0.5 × smeltSpeed` of cook time, shared by every stack in the input
  slots (`amount / cookingCount`): two stacks cook no faster together than one. A stack's spent
  time turns into whole units (`1 + floor(over / cookTime)`), the rest carries over.
- **Products:** a unit becomes `amountOfBecome` of its product, which tops up the oldest stack
  of it in the output slots, else takes a free output slot. With no room the oven is full: it
  goes out (`OvenFull`) and the product is lost, as the game drops it (`OVEN_FULL`).
- **Fuel:** the first wood burns `1000 / 200 = 5` of its 10 fuel a second: a wood every 2 s.
  A burnt wood leaves charcoal with chance 0.75; the planner carries the fraction instead of
  rolling, so a run is the same every time (so do fractional products). Out of wood, the oven
  goes out (`OUT_OF_FUEL`).
- **Power:** an electric furnace is an Electric part (`ElectricFurnaceIO`): its 3 rW drain a
  battery like any consumer's, while a box never drains one (`shouldDrainBattery`). A wood
  furnace needs no power.
- **Full:** a full wood furnace goes out; a full electric one pauses until a stack leaves
  (`ElectricOven.OvenFull`, `PauseCooking`) and then goes on, keeping its ore. A furnace never
  logs "is full" from its slots, which are in use while it works; the forecast says when a
  wood furnace goes out (`ForecastVerdict.GoesOut`), before any box that empties.
- **Lighting:** a wood furnace lights when the plan has it lit and it first has wood, at the
  start or when a conveyor brings some; once it went out it stays out until Reset. An electric
  furnace (`ElectricFurnaceIO`) starts when its input reaches 3 rW and stops when it drops.
- **Slots** (§11.1): Furnace fuel 1, input 2, output 3; Large Furnace 2, 5, 10; Electric
  Furnace no fuel, input 2, output 3 (`IndustrialSlotMode.ElectricFurnace`: in 0–1, out 2–4).

| Rule | Value | Source | Confidence |
|---|---|---|---|
| `furnace.smeltSpeed` | 1 | Rust wiki furnace table: Metal Fragments 6 a minute | medium |
| `furnace.large.smeltSpeed` | 5 | Rust wiki: a small furnace uses about 5× the wood of a large one | low |
| `electric.furnace.smeltSpeed` | 1 | assumed equal to the small furnace | low |
| `metal.ore.cookTime` | 10 s | wiki: 5 Wood (10 s) per fragment | medium |
| `sulfur.ore.cookTime` | 5 s | wiki: 2.5 Wood per sulfur | medium |
| `hq.metal.ore.cookTime` | 20 s | wiki: 10 Wood per High Quality Metal | medium |
| `wood.fuelAmount` | 10 | wiki: a wood every 2 s at 1000° | medium |
| `wood.charcoalShare` | 0.75 | wiki: charcoal is three quarters of the wood burnt | medium |

§11.8.9 settles them in game.
