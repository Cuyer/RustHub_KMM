# Electricity Player Feedback (Batch 1) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The simulation panel's header stops scrolling, unobtainable items get a "Test"
palette category, and palette tiles show their power draw next to the bolt.

**Architecture:** `Palette.kt` (pure) gains `PaletteCategory.TEST` and `PaletteEntry.powerDraw`;
`PaletteSheet.kt` renders a sideways-scrolling category row, the Test note and a bolt + number
pill. `SimulationPanel` lays out a pinned header over a body that scrolls on its own; its two
callers stop scrolling it.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform 1.13 (Material 3 Expressive),
Moko resources, kotlin.test.

**Spec:** `docs/superpowers/specs/2026-12-17-electricity-player-feedback-design.md`

## Global Constraints

- Branch `feat/electricity-feedback` in `.worktrees/electricity-feedback`; stage by explicit
  path; never push without the owner's OK.
- Lines ≤ 100 characters, 4-space indent; commit prefixes `Feat:` / `Fix:` / `Docs:`.
- Strings in all eight locales (`base, de, es, fr, pl, pt, ru, uk`) as literal UTF-8, never
  `\u` escapes; "rW" stays untranslated.
- New composable parameters are stable types (`@Immutable` data classes, primitives).
- CLAUDE.md: builds and tests run only with the owner's explicit OK. Commands, when allowed:
  `./gradlew :shared:testAndroidHostTest` and `./gradlew :shared:compileKotlinIosSimulatorArm64`.

## Review Focus

1. A search typed while the Test tab is selected still spans every category, and "test"
   finds the Test Generator from any tab. Test: `search finds Test items from any tab`.
2. A part with an electric input but no consumption (button, splitter) shows no pill.
   Test: `power draw is null for parts that need no power`.
3. A water-only consumer (sprinkler, 120 ml/min) shows no pill: its consumption is not rW.
   Covered by the same test (sprinkler asserted null).
4. A short screen or landscape phone: the panel's header stays, the body scrolls (device check).
5. Restored with Test selected (rotation), the category row shows the selected segment
   (device check; the row may need to scroll it into view).

---

### Task 1: Palette model — Test category and power draw

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/electricity/editor/Palette.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/presentation/features/electricity/editor/PaletteTest.kt`

**Interfaces:**
- Produces: `enum class PaletteCategory { POWER, LOGIC, CONSUMERS, WATER, TEST }`;
  `PaletteEntry(shortName, name, iconUrl, category, powerDraw: Int?)` with
  `val needsPower: Boolean get() = powerDraw != null` kept for callers.

- [ ] **Step 1: Update the tests**

In `PaletteTest`:
- remove `"electric.generator.small"` and `"electric.cabletunnel"` from the Power test;
- add:

```kotlin
@Test
fun `unobtainable items are Test, ahead of every other rule`() {
    assertCategory(PaletteCategory.TEST, "electric.generator.small", "electric.cabletunnel")
}

@Test
fun `power draw is the consumption of a part that needs power`() {
    assertEquals(2, entry("ceilinglight").powerDraw)
    assertEquals(5, entry("waterpump").powerDraw)
    assertEquals(25, entry("electric.teslacoil").powerDraw)
    assertEquals(1, entry("electric.cabletunnel").powerDraw)
}

@Test
fun `power draw is null for parts that need no power`() {
    listOf("electric.button", "electric.splitter", "electric.sprinkler", "electric.generator.small")
        .forEach { assertEquals(null, entry(it).powerDraw, it) }
}

@Test
fun `search finds Test items from any tab`() {
    assertEquals(listOf("electric.generator.small"), palette.search("test").map { it.shortName })
}
```

The existing `entries come by category, then by name` test now also proves Test is last.

- [ ] **Step 2: Run the tests to see them fail** (with the owner's OK)

Run: `./gradlew :shared:testAndroidHostTest --tests '*PaletteTest*'`
Expected: compile failure (`TEST`, `powerDraw` unknown).

- [ ] **Step 3: Implement in `Palette.kt`**

- `TEST` appended to `PaletteCategory`, KDoc updated ("five groups").
- `private val unobtainable = setOf("electric.generator.small", "electric.cabletunnel")`
  with a KDoc saying why it is hand-kept (spec §2); remove `electric.cabletunnel` from
  `routing`.
- `category()`: `shortName in unobtainable -> PaletteCategory.TEST` as the first branch.
- `PaletteEntry.needsPower: Boolean` constructor field → `powerDraw: Int?`;
  `needsPower` becomes a computed property. `buildPalette` sets
  `powerDraw = component.consumption.takeIf { component.needsPower() }`.

- [ ] **Step 4: Run the tests to see them pass** (with the owner's OK)

Run: `./gradlew :shared:testAndroidHostTest --tests '*PaletteTest*'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -- shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/electricity/editor/Palette.kt shared/src/commonTest/kotlin/pl/cuyer/rusthub/presentation/features/electricity/editor/PaletteTest.kt
git commit -m "Feat: Test palette category and power draw per part" -- <same paths>
```

### Task 2: Palette sheet — category row, Test note, power pill

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/PaletteSheet.kt`
- Modify: `shared/src/commonMain/moko-resources/{base,de,es,fr,pl,pt,ru,uk}/strings.xml`

**Interfaces:**
- Consumes: Task 1's `PaletteCategory.TEST`, `PaletteEntry.powerDraw`.

- [ ] **Step 1: Strings**, next to `electricity_category_water` in each locale:

| key | base | de | es | fr | pl | pt | ru | uk |
|---|---|---|---|---|---|---|---|---|
| `electricity_category_test` | Test | Test | Prueba | Test | Testowe | Teste | Тестовые | Тестові |
| `electricity_category_test_note` | Not obtainable in the game. For testing circuits. | Im Spiel nicht erhältlich. Zum Testen von Schaltungen. | No se puede conseguir en el juego. Para probar circuitos. | Impossible à obtenir dans le jeu. Pour tester des circuits. | Niedostępne w grze. Do testowania obwodów. | Não pode ser obtido no jogo. Para testar circuitos. | Нельзя получить в игре. Для проверки схем. | Не можна отримати в грі. Для перевірки схем. |
| `electricity_palette_power_draw` | uses %1$d rW | verbraucht %1$d rW | consume %1$d rW | consomme %1$d rW | pobiera %1$d rW | consome %1$d rW | потребляет %1$d rW | споживає %1$d rW |

- [ ] **Step 2: Category row** — the segment `Row` gets `horizontalScroll(rememberScrollState())`;
  segments drop `weight(1f)` and take their natural width. `label()` maps `TEST`.

- [ ] **Step 3: Test note** — when not searching and `category == TEST`, one
  `bodySmall` / `onSurfaceVariant` line with `electricity_category_test_note` under the row,
  inside the same `AnimatedVisibility` rule as the row.

- [ ] **Step 4: Power pill** — `PaletteIcon` draws, when `entry.powerDraw != null`, a pill at
  `TopEnd` (same outset and colours as today's badge): `Row` of the bolt (12 dp) and the
  number in `labelSmall` (`onTertiaryContainer`), horizontal padding 4 dp, height 18 dp,
  `MaterialTheme.shapes.extraSmall`. Its semantics carry
  `contentDescription = stringResource(electricity_palette_power_draw, powerDraw)` so the
  tile's merged node reads name + draw. Remove `BadgeSize` if unused.

- [ ] **Step 5: Static check** — `grep -rn 'needsPower' shared/src` shows only Palette.kt
  and PaletteTest; every locale has the three keys
  (`grep -c 'electricity_category_test\|electricity_palette_power_draw' */strings.xml` = 3).

- [ ] **Step 6: Commit** — `Feat: palette shows the Test tab and each part's power draw`.

### Task 3: Simulation panel — pinned header, compact body

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/simulation/SimulationPanel.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/feature/electricity/editor/ElectricityEditorScreen.kt`

**Interfaces:**
- `SimulationPanel(simulation, plan, catalog, collapsible, onAction, onOpenLog, modifier)`
  keeps its signature; the modifier now bounds the panel's height and the panel scrolls
  its own body.

- [ ] **Step 1: Layout** — the outer `Column` holds:
  1. the clock row (clock + chevron when `collapsible`), unchanged;
  2. a controls row: `SimulationControls`, `Spacer(Modifier.weight(1f))`, then the rain
     toggle (label + `Switch`, the pair `toggleable` with `Role.Switch`, as `RainRow` is);
  3. a body `Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()))`
     with `spacedBy(spacing.small)`: `SpeedGroup`, chart, verdict, last event + "Log".
  `RainRow` becomes the compact `RainToggle` (no `fillMaxWidth`).
- [ ] **Step 2: Callers** — `SimulationBottomBar` keeps `heightIn(max = SimulationPanelMaxHeight)`
  and drops `verticalScroll`; the wide panel call drops `Modifier.verticalScroll(...)` and passes
  `Modifier.fillMaxHeight()`. Update the KDoc on `SimulationBottomBar` ("the body scrolls when
  the screen is short; the header stays") and remove now-unused imports.
- [ ] **Step 3: Static check** — `grep -n 'verticalScroll' ElectricityEditorScreen.kt` shows no
  call on a `SimulationPanel`; only line-length check
  (`awk 'length > 100' <files>` prints nothing).
- [ ] **Step 4: Commit** — `Fix: simulation panel keeps its header while the body scrolls`.

### Task 4: Docs and verification

**Files:**
- Modify: `docs/electricity-planner.md` (§10.6 Palette, §10.9 Simulation mode)

- [ ] **Step 1: §10.6** — categories become five: Test first in the rules ("Test Generator and
  Cable Tunnel, which the game does not let players obtain; hand-kept list"), shown last; the
  row scrolls sideways; the bolt badge becomes a pill with the draw in rW, read out as
  "uses N rW".
- [ ] **Step 2: §10.9** — "The panel": the clock, the run controls with the rain switch and the
  chevron stay put; the speeds, chart, verdict and log scroll when the panel is short.
- [ ] **Step 3: Verify** (with the owner's OK): `./gradlew :shared:testAndroidHostTest` and
  `./gradlew :shared:compileKotlinIosSimulatorArm64` both succeed; on a device, Review Focus
  4 and 5.
- [ ] **Step 4: Commit** — `Docs: palette Test tab, power pill and pinned simulation header`.
