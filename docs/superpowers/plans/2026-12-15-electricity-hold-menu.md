# Electricity Hold Menu Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A long press on a part or a wire opens a menu (Duplicate, Label or Edit label,
Delete; a wire only Delete).

**Architecture:** `BoardInteraction.hold` returns what a hold holds (a port, an element or a
wire) instead of a port only. A pure `holdMenuItems` lists the menu's items. The gesture code
reports the hold; `EditorBoard` shows a `DropdownMenu` anchored on the node and closes it when
the finger moves on. A label pick selects the part and asks its sheet to open the label field.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform, Material 3 1.5.0, kotlin.test.

**Spec:** `docs/superpowers/specs/2026-12-15-electricity-hold-menu-design.md`

## Global Constraints

- Commits go on `main` (the owner's rule); stage files by explicit path; never push.
- Lines ≤ 100 characters, 4-space indent; commit prefixes `Feat:`/`Fix:`/`Docs:`.
- Strings in all eight locales as literal UTF-8, never `\u` escapes.
- Tests: `./gradlew :shared:testAndroidHostTest`; iOS compile:
  `./gradlew :shared:compileKotlinIosSimulatorArm64`.

## Review Focus

1. A hold in wire mode on a port's reach that covers the node names the port, not the menu
   (a tap there taps the port). Test: `in wire mode a hold names the port a tap there would tap`.
2. A part whose item left the catalog offers Delete only. Test in `HoldMenuTest`.
3. Moving on after the menu appeared closes it and still drags the part (device check).
4. The popup appearing while the finger is down does not cancel the gesture (device check).
5. "Edit label" on a part whose sheet is already open opens and focuses the field (device).

---

### Task 1: What a hold holds, and the menu's items

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/BoardInteraction.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/HoldMenu.kt` (pure part)
- Test: `.../editor/BoardInteractionTest.kt`, `.../editor/HoldMenuTest.kt`

**Interfaces:**
- Produces: `sealed interface BoardHold { Port(ref: PortRef); Element(id: String); Wire(id: String) }`;
  `BoardInteraction.hold(at: Offset, scale: Float, wireMode: Boolean): BoardHold?`;
  `enum class HoldMenuItem { DUPLICATE, ADD_LABEL, EDIT_LABEL, DELETE }`;
  `fun holdMenuItems(hold: BoardHold, plan: ElectricityPlan, catalog: Map<String, ElectricityComponent>): List<HoldMenuItem>`.

- [ ] **Step 1: Tests.** In `BoardInteractionTest`: a hold on a port is `BoardHold.Port(outA)`;
  on a node's body `BoardHold.Element("s")`; on a wire's middle `BoardHold.Wire("w1")`; on
  empty board null; in wire mode on the port `Port`, and at scale 0.5 inside the consumer's
  port reach `Port(consumerIn)` in wire mode and `Element("c")` outside it. In `HoldMenuTest`:
  a known part without a label gives `[DUPLICATE, ADD_LABEL, DELETE]`; with a label
  `[DUPLICATE, EDIT_LABEL, DELETE]`; a blank label counts as none; an unknown item
  `[DELETE]`; a wire `[DELETE]`; a port or a missing element `[]`.
- [ ] **Step 2: Run, see them fail** (compile errors: `BoardHold`, `holdMenuItems` missing).
- [ ] **Step 3: Implement.** Not in wire mode, `press` decides: Connecting is the port, Moving
  the element, Panning a wire under the finger or null. In wire mode the port a tap would tap,
  else the element, else the wire.
- [ ] **Step 4: Run, see them pass.**

### Task 2: The menu on the board

**Files:**
- Modify: `BoardGestures.kt`, `ElectricityEditorScreen.kt`, `ElementSheet.kt`, `HoldMenu.kt`
- Modify: `shared/src/commonMain/moko-resources/*/strings.xml` (8 locales): `electricity_edit_label`

- [ ] **Step 1:** `boardGestures` takes `onHold: (BoardHold, Offset) -> Unit` (the press in
  screen dp) and `onHoldMoved: () -> Unit`; the bubble stays for a port; a release past the
  timeout calls the hold too.
- [ ] **Step 2:** `EditorBoard` keeps the open menu, shows `HoldMenu` anchored on the node (the
  press for a wire), closes it on dismiss, on a pick and on `onHoldMoved`.
- [ ] **Step 3:** A label pick: `EditorReady` remembers the element id, selects it, and passes
  `editLabel` to `ElementSheet`, whose `LabelSetting` opens and focuses the field, then
  reports it done.
- [ ] **Step 4:** Compile, run the whole host suite.
- [ ] **Step 5: Commit** `Feat: electricity editor menu on a long press`.

### Task 3: Check and document

- [ ] Full host suite and iOS compile pass.
- [ ] On the Samsung: hold a part, a wire, a port; release; pick each item; move on after the
  menu; wire mode; an open sheet then Edit label.
- [ ] `docs/electricity-planner.md` §10.5 and the handoff note; commit `Docs:`.
