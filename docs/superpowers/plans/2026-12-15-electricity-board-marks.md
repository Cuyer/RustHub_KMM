# Electricity Board Marks Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Signal sockets as violet diamonds with a role line in the bubble, a light for parts
with their own switch, and a glow for lamps with power.

**Architecture:** Pure functions in `BoardMarks.kt` decide each mark (`portRole`,
`switchLight`, `lampGlow`); `buildScene` stores the results in `NodeDraw`/`PortDraw`, and the
draw code only paints them. `PortBubble` takes an optional role line.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform, kotlin.test.

**Spec:** `docs/superpowers/specs/2026-12-15-electricity-board-marks-design.md`

## Global Constraints

- Commits on `main`, by explicit path; never push. Lines ≤ 100; 4-space indent.
- Strings in all eight locales as literal UTF-8.
- Tests: `./gradlew :shared:testAndroidHostTest`; iOS: `./gradlew :shared:compileKotlinIosSimulatorArm64`.

## Review Focus

1. A trigger name on an output, or a status name on an input, is power (direction matters).
2. A fluid socket is water whatever its name.
3. A switch with no reading yet shows its start setting.
4. A lamp with a reading that is powered but receives 0 does not glow.
5. Glow and the light draw with a dragged node, not at its old place (device check).

---

### Task 1: The marks, test first

**Files:** Create `.../editor/BoardMarks.kt`; Test `.../editor/BoardMarksTest.kt`.

**Interfaces (produces):**
- `enum class PortRole { POWER, WATER, TRIGGER, STATUS }`; `fun portRole(port: IoPort): PortRole`
- `fun switchLight(element: PlacedElement, reading: ElementReading?): Boolean?` (null: no own switch)
- `enum class GlowTint { WARM, COOL, RED, GREEN, BLUE, AMBER, NEON }`;
  `data class LampGlow(val tint: GlowTint, val blinks: Boolean)`;
  `fun lampGlow(shortName: String, reading: ElementReading?): LampGlow?` (null: no glow now)

- [ ] Tests: Switch On input TRIGGER; Switch On output POWER; Fully Charged output STATUS;
  Fully Charged input POWER; Power In POWER; Frame 3 TRIGGER; a FLUID "Toggle" WATER.
  `switchLight`: switch reading on true/false; no reading uses `settings.switchedOn`; a
  consumer null. `lampGlow`: ceiling light powered with input WARM, not blinking; unpowered
  null; no reading null; powered with input 0 null; red wall light RED; flasher AMBER and
  blinks; igniter null.
- [ ] Run, see them fail; implement; run, see them pass.

### Task 2: Draw them

**Files:** `BoardCanvas.kt`, `BoardPalette.kt`, `PortBubble.kt`, `ElectricityEditorScreen.kt`,
`moko-resources/*/strings.xml` (`electricity_port_trigger`, `electricity_port_status`).

- [ ] `PortDraw.role` replaces `water`; TRIGGER/STATUS draw a violet diamond.
- [ ] `NodeDraw.switchLight` and `NodeDraw.glow`; the glow is drawn first, behind the node,
  as a radial gradient cached per tint; blinking glows show for half the flow phases.
- [ ] The bubble's role line; compile; full suite.
- [ ] Commit `Feat: electricity board marks signal sockets, switches and lamps`.

### Task 3: Check and document

- [ ] Full suite, iOS compile; on the Samsung: a switch, a battery, a lamp with and without
  power, a flasher, a hold on a trigger socket.
- [ ] `docs/electricity-planner.md` §10.4; commit `Docs:`.
