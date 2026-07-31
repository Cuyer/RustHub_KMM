# Farming (Genetics) Calculator — Implementation Analysis

Status: **being implemented** — see §11 for what shipped and what did not.
Scope: a new tenth feature block — enter clone genes (manually or by camera),
solve for the fastest breeding path to a target ("god") clone, render it as a
step-by-step planter plan.

Decisions taken since the first draft:

- Farming is **free** — no tier gating, no clone-library cap.
- Monetisation is a **frequency-capped interstitial** when a calculation
  completes (§10.1).
- Navigation takes **Option A**: Settings leaves the bottom bar (§6.2).
- **Android only** for this pass; no iOS actuals or SwiftUI screens.
- Camera scanning is **deliberately not in this change** (§11).

This document answers four questions before any code is written:

1. What are the *exact* game rules we must model?
2. What solver do we need, how expensive is it, and in what language?
3. How does camera input work across Android and iOS?
4. What has to change in navigation, and where does everything live?

---

## 1. Executive summary

| Decision | Recommendation | Why |
|---|---|---|
| Genetics model | Port the community-standard weighted model, **integer weights** (red = 5, green = 3, threshold = 3) | Reproduces every documented rule exactly; floats break it (§3.3) |
| Solver | Branch & bound DFS over donor multisets, incremental tally | ~1000× faster than exhaustive; N=60 in 23k nodes (§4) |
| Language | **Stay in Kotlin.** Do not add C/C++/Rust | Algorithm is worth ~1000×, language ~2–6×. Measured (§5) |
| Threading | `Dispatchers.Default`, cancellable, parallel over root branches | As requested; solver is pure CPU, zero I/O |
| Camera/ML | Shared CV pipeline in `commonMain`; `expect` **only the frame source** | Keeps recognition testable and portable (§6) |
| Model shipping | Colour prior + template matching first; tiny CNN only if needed | 0 MB added; alphabet is 5 glyphs on a fixed font (§6.3) |
| Persistence | New Room entities, DB 29 → 30, hand-written migration | Matches existing pattern |
| Backend | **None required.** Fully offline, no API work | Nice property — ship independent of server |
| Navigation | Drop Settings from the *bottom bar* (keep it top-level), add Farming | Smallest change; matches M3 guidance (§8) |
| Gene weights | Put them behind `RemoteConfig` | A game patch shouldn't need an app release (§2.4) |

Suggested sequencing: **manual entry + solver first, camera second.** The solver
is the product; scanning is the risky part and must not gate the release.

---

## 2. Domain model — the rules we must reproduce

### 2.1 Genes

Every plant has exactly **6 gene slots**. Each slot holds one of five types:

| Gene | Meaning | Class | Weight |
|---|---|---|---|
| `G` | Growth speed | good ("green") | 3 |
| `Y` | Yield / crop amount | good | 3 |
| `H` | Hardiness | good | 3 |
| `W` | Water requirement | bad ("red") | 5 |
| `X` | Empty | bad | 5 |

A "god clone" is any all-green genome; in practice players target a *composition*
(3G/3Y for temperate, more H for cold biomes), and **slot order does not matter**.
So the target must be modelled as a multiset (`{G:3, Y:3}`), not a string.

### 2.2 Crossbreeding

About 20 minutes after planting, a plant enters the crossbreed stage and looks at
its neighbours **in the same planter, not including itself**. Each of the 6 slots
is resolved **independently** — slot 3 only ever competes against slot 3.

Per slot, tally the weight of each gene across all donors, then:

- the gene with the **highest** tally wins;
- a tally must **exceed the threshold (3)** to win outright;
- a tally **equal** to the current best is **ambiguous** — the outcome is a
  uniform random pick among the tied genes;
- if nothing reaches the threshold, **no crossbreed happens** and the plant keeps
  its own gene at that slot (we render this as `?`).

This single rule reproduces every behaviour the community documents. Verified
against the canonical implementation (`wgn.si/genetics/genetics-worker.js`):

```
GGGGGG                        -> GGGGGG    single green donor is adopted
GGGGGG + YYYYYY               -> [YG]×6    tie -> 50/50
GGGGGG + GGGGGG               -> GGGGGG    two of a kind wins outright
WWWWWW + GGGGGG               -> WWWWWW    one red beats one green
WWWWWW + GGGGGG + GGGGGG      -> GGGGGG    two greens beat one red
WWWWWW ×2 + GGGGGG ×2         -> WWWWWW    two reds beat two greens
WWWWWW + XXXXXX               -> [WX]×6    red/red tie is still a tie
```

### 2.3 Planters, donors, and the receiving plant

- **Large planter box: 9 slots (3×3).** Corner plants have 3 neighbours, edge
  plants 5, and the **centre plant has 8**.
- **Small planters** isolate a genome you do not want crossbred.
- Plants in *different* planters never crossbreed.
- Never leave an empty slot next to a plant you care about — `X` is dominant and
  spreads.

This is why every calculator caps donors at **8**: the modelled plant is the
centre of a full large planter.

> **Differentiator.** Because a `?` slot means "keep your own gene", *which
> genome you put in the centre is a real decision* that the popular web
> calculators ignore. Our planner should pick the centre plant to cover exactly
> the slots the donors leave unresolved, and say so in the plan.

> **Second differentiator.** The reference calculators enumerate *distinct*
> genomes only — they never consider planting **two clones of the same plant**,
> even though that is the standard way to reach weight 6 and overpower a red.
> Since clones are genetically identical and cheap, our solver should search
> **multisets** bounded by how many clones the player actually has.

### 2.4 Confidence, and why weights belong in RemoteConfig

| Claim | Confidence |
|---|---|
| 6 slots, 5 types, per-slot independence, ties are random | **High** — unanimous across sources |
| Reds outrank greens; 2 greens beat 1 red | **High** |
| Large planter = 9, centre sees 8 neighbours | **High** |
| The exact 5 : 3 weight ratio and threshold semantics | **Medium** — community reverse-engineering, not an official Facepunch spec |
| Whether the receiver's own gene competes at full weight | **Medium** — the standard model folds this into the threshold |

Two consequences:

1. Keep every constant in one `GeneticsRules` object and **source it from
   `RemoteConfig`** (already wired in this repo). A Rust patch that retunes
   weights then becomes a config push, not an app release.
2. Add an in-app "report a mismatch" path and validate against real in-game
   results before advertising the feature as exact.

---

## 3. Solver design

### 3.1 Why it is combinatorial

Slots resolve independently, which *suggests* a per-slot DP — but the donor set
is **shared across all 6 slots**. That coupling is the entire difficulty: picking
a donor to fix slot 1 may wreck slot 4.

Search space, donors capped at 8:

| Pool size N | Distinct subsets | Multisets (with clones) |
|---|---|---|
| 10 | 1,012 | 43,757 |
| 20 | 263,949 | 3,108,104 |
| 30 | 8,656,936 | 48,903,491 |
| 40 | 100,146,723 | 377,348,993 |
| 60 | ~3.0 billion | — |

Exhaustive enumeration dies somewhere around N = 25 on a phone. A player with a
sack of 40 clones is completely normal, so pruning is not optional.

### 3.2 Scoring

Make the score **slot-separable** wherever possible, because that is what makes a
*tight admissible bound* possible:

```
slotValue(outcome) =
    clean desired green   -> +2.0
    clean other green     -> +1.0
    ambiguous all-green   -> mean(above) - 0.4     // uncertainty costs
    '?' (no crossbreed)   ->  0.0
    clean red (W/X)       -> -5.0
    ambiguous with a red  -> -3.0
```

plus one non-separable **composition term** rewarding closeness to the target
multiset (`{G:3, Y:3}`). The composition term is bounded by a constant, so the
overall bound stays admissible.

### 3.3 The float trap (found the hard way)

The reference JS implementation uses `0.6` / `1.0` and compares tallies with
`==`. That is fine when you rebuild the tally from scratch for every subset. It
is **not** fine in a DFS that incrementally adds and subtracts weights: `0.6`
accumulates representation error, exact-equality comparisons stop matching, and
residual `~1e-16` values make empty slots look occupied.

In my prototype this silently returned a score of **1.00** where the true optimum
was **7.50** — a wrong answer, not a crash.

**Fix: integer weights.** Scale by 5 — red = 5, green = 3, threshold = 3. This is
exactly equivalent (`3 == 3` adopts a lone green, `6 > 5` lets two greens beat one
red, `10 > 6` lets two reds win) and is exact under add/subtract. After switching
to `Int`, the pruned search matched exhaustive search on every test case.

> Use `IntArray`, never `DoubleArray`, for the tally. Write a unit test that
> asserts pruned == exhaustive on randomised pools; it is what caught this.

### 3.4 Branch & bound

DFS over donor indices with an **incremental** `IntArray(6 × 5)` tally
(add on descend, subtract on return) so each node costs O(6) rather than O(k·6).

At each node, bound the best reachable score: for each slot, take the best of
(a) keeping the current resolution, and (b) any green still reachable from the
remaining candidates — relaxed by ignoring the reds those candidates would drag
in. Add the constant composition ceiling. Prune when `bound <= best`.

Measured node counts (target 3G/3Y, ≤8 donors):

| N | Exhaustive nodes | Pruned nodes | Reduction |
|---|---|---|---|
| 20 | 263,950 | 3,612 | 73× |
| 30 | 8,656,937 | 17,004 | 509× |
| 40 | ~100 M | 6,481 | ~15,000× |
| 60 | ~3.0 B | 23,301 | ~130,000× |

Node counts are non-monotonic in N because a larger pool finds a perfect genome
sooner, which tightens the bound earlier.

### 3.5 Multi-generation planning ("fastest path")

One crossbreed rarely reaches a god clone. Model it as a search over pool states:

- **State** — the multiset of genomes the player holds (clones are free and
  effectively unlimited once you own a genome).
- **Action** — choose ≤8 donors + a centre plant → an outcome genome.
- **Goal** — the pool contains the target.

Use **iterative deepening with a beam**: solve depth 1; if the target is not
reached, keep the top B ≈ 8–16 distinct outcomes, add each to the pool, recurse.
Deduplicate states by a canonical pool signature.

**Rank plans by expected wall-clock, not step count.** An ambiguous slot is a
gamble: a step whose outcome is ambiguous across `k` genes succeeds with
probability `1/k`, and the player simply replants on failure. So

```
expectedRounds = Σ_steps  1 / P(step succeeds)
expectedTime   = expectedRounds × roundDuration   // ~20 min to crossbreed stage
```

This is what actually answers "easiest and fastest". A 2-step deterministic plan
beats a 1-step plan with a 25% chance every time, and step-counting would get
that backwards.

Cost estimate: each solver call is 1–20 ms, so depth 3 with beam 12 ≈ 144 calls
≈ 0.15–3 s, and the root branches parallelise cleanly across cores.

### 3.6 Threading

As requested, all of this runs on `Dispatchers.Default`:

- expose the solver as `suspend fun solve(...): BreedingPlan` with
  `withContext(Dispatchers.Default)`;
- check `ensureActive()` on a node counter (say every 4096 nodes) so a
  cancelled/superseded request dies promptly — `collectLatest` in the ViewModel
  gives us restart-on-input-change for free;
- emit progress (`nodes visited`, `best so far`) via a `Flow` so the UI can show
  a live-updating best result instead of a spinner;
- split the DFS root's first level across cores with `async` when N is large.

Never `runBlocking`, and never touch this from `Dispatchers.Main`.

---

## 4. Language choice — Kotlin vs C/C++/Rust

This was worth measuring rather than guessing. I implemented the **identical**
algorithm (same PRNG, same seed, same bound) in Rust, C, and Java — Java as the
proxy for Kotlin, since `IntArray` loops compile to the same bytecode. All three
produced identical node counts and identical optimal scores, confirming the
implementations really are equivalent.

**Exhaustive** (fixed work — a clean throughput comparison):

| N | Rust | C (gcc -O2) | Java (warm) |
|---|---|---|---|
| 20 | 12.2 ms | 30.7 ms | 31.0 ms |
| 25 | 81.7 ms | 198 ms | 197 ms |
| 30 | 399 ms | 903 ms | 882 ms |

**Pruned** (what would actually ship):

| N | Rust | C | Java (warm) |
|---|---|---|---|
| 20 | 0.9 ms | 1.6 ms | 1.9 ms |
| 30 | 2.7 ms | 5.4 ms | 16.2 ms |
| 40 | 0.9 ms | 1.7 ms | 6.0 ms |
| 60 | 3.4 ms | 5.9 ms | 20.4 ms |

*(Intel Xeon @ 2.10 GHz, 4 cores. JVM figures after JIT warm-up.)*

**Reading these numbers:**

- The **JVM is on par with `gcc -O2`** on exhaustive work. This is not a slow-language
  problem.
- Rust is ~2.2× faster than both — real, but small.
- **Pruning is worth 500–130,000×. Language is worth 2–6×.** Optimising the wrong
  one of those two is the classic mistake here.
- Worst measured pruned case is **20 ms in Java**. Android's ART on a mid-range
  phone is meaningfully slower than desktop HotSpot — call it 3–8×, so budget
  **60–160 ms**. That is a background computation with a progress indicator, not
  a performance problem. *(This last step is an extrapolation; I could not run
  ART here. Worth confirming with a microbenchmark on a real device.)*

**Recommendation: stay in Kotlin.** Native would cost:

- Android: NDK + JNI bindings, `cargo-ndk` in CI if Rust;
- iOS: a static lib + cinterop, or a second Kotlin/Native path;
- two more toolchains in a project that currently ships **zero** native code,
  a larger APK, harder crash symbolication, and a much worse debugging story.

That is a lot of permanent complexity for ~3× on something already inside a
frame budget. Revisit only if depth ≥ 4 multi-generation search proves too slow —
and even then, a better algorithm (memoisation, tighter bounds, beam narrowing)
should be tried before a second language.

---

## 5. Camera input

### 5.1 The actual scenario

The player is at a PC; the phone photographs the monitor. Expect glare, moiré,
perspective skew, and low effective resolution. But the target is unusually
friendly: **6 uniform boxes in a horizontal row**, fixed game font, and — crucially —
**colour already encodes the class** (green = `G`/`Y`/`H`, red = `W`/`X`).

### 5.2 Pipeline

1. **Locate** the gene row by HSV colour segmentation for the characteristic
   green/red fills; accept 6 similarly-sized, horizontally-aligned, evenly-spaced
   boxes.
2. **Rectify** with a perspective transform from the row's corners.
3. **Classify** each glyph — but the colour prior splits a 5-way problem into a
   2-way (`W`/`X`) and a 3-way (`G`/`Y`/`H`) decision. That is a very large
   accuracy win for free.
4. **Confirm.** Never auto-commit. Show 6 editable chips with per-glyph
   confidence, low-confidence ones visibly flagged.

### 5.3 Classifier options

| Option | Size | Notes |
|---|---|---|
| **Template matching (normalised cross-correlation)** | **0 MB** | Font is fixed; after rectification + colour prior this is a 2- or 3-way decision. **Start here.** |
| Tiny CNN (24×24 → 5 classes), LiteRT/TFLite | ~20–60 KB | Train on synthetic renders of the game font with blur/moiré/glare/JPEG augmentation. Fall back to this if templates disappoint. |
| ML Kit Text Recognition / Vision | few MB | General OCR on a stylised font at small size; `G`/`6`, `Y`/`V`, `H`/`N` confusions. Convenient but the weakest fit. |

### 5.4 KMP structure — `expect` the frame source, not the recognition

```kotlin
// commonMain — shared, pure, unit-testable against fixture bitmaps
class GeneRecognizer(private val rules: GeneticsRules) {
    fun recognize(frame: ImageFrame): GeneScanResult   // 6 × (gene, confidence)
}

// commonMain
expect class CameraFrameSource {
    fun frames(): Flow<ImageFrame>
}
```

Android `actual` uses CameraX `ImageAnalysis`; iOS `actual` uses AVFoundation.
Everything interesting — segmentation, rectification, classification — stays in
`commonMain`, which matches this repo's platform-boundary rules (§11 of
`CLAUDE.md`) and means the hard part is testable on the JVM without a device.

### 5.5 Practicalities

- `moko-permissions` is already wired (`PermissionsController` is a Koin
  singleton) — add `Permission.CAMERA`; the pattern already exists in
  `ServerDetailsViewModel` / `RaidFormViewModel`.
- Manifest: `CAMERA` permission plus
  `<uses-feature android:name="android.hardware.camera" android:required="false" />`.
- New dependencies go in `gradle/libs.versions.toml` (CameraX; there is currently
  no camera or ML dependency in the catalogue).
- **Cheaper input paths worth shipping first:** paste a `YGHWXG` string, and bulk
  import a list. Many players already have their genes as text, and this costs
  almost nothing.

---

## 6. Navigation restructure

### 6.1 The problem

`bottomNavItems` is already at the M3 ceiling:

```
Servers · Items · Monuments · Raids · Settings
```

Material 3 puts bottom navigation at **3–5 destinations**. Farming would be a
sixth. You are right that this has to change.

### 6.2 Options

| Option | Result | Assessment |
|---|---|---|
| **A. Settings out of the bar** | Servers · Items · Monuments · Raids · **Farming**; Settings via a top-bar icon | **Recommended.** Smallest diff, everything stays one tap away, and Settings is conventionally not a peer destination |
| B. Merge Items + Monuments + Farming into "Database" | Servers · Database · Raids · Settings | Fewer items, but buries three real features behind a hub |
| C. "More" overflow tab | — | Explicitly discouraged by M3 |
| D. Adaptive: more items on wide screens | — | `NavigationSuiteScaffold` already adapts; a good *addition*, not a fix for phones |

### 6.3 How to implement Option A safely

The subtlety: `NavigationState` requires every top-level key to own a sub-stack,
and `NavigationRoot` currently derives *two different things* from one value.

Keep **Settings as a top-level key** (so it retains its own back stack, and
About / Subscription / ChangePassword / DeleteAccount keep working unchanged) but
**remove it from `bottomNavItems`**. Reach it from a top-app-bar action calling
`navigator.navigate(Settings)`, which routes through the existing `goToTopLevel`.

This requires splitting one currently-conflated concept in `NavigationRoot.kt`:

```kotlin
// today — one value means both "is the shell visible" and "which tab is lit"
val currentBottomNav = navigationState.currentTopLevelKey.toBottomNavKey()
val isAuthenticatedShell = currentBottomNav != null
```

Split into:

- `isTopLevelShell: Boolean` — should the navigation suite render at all
  (**true** for Settings);
- `selectedBottomItem: BottomNavKey?` — which item is highlighted
  (**null** on Settings; nothing is lit, which is correct).

> **Do not miss this:** `isAuthenticatedShell` is what triggers
> `onEnterAuthenticatedShell`, which drives the **UMP consent form**. If Settings
> starts mapping to `null`, a user whose first post-login screen is Settings
> never gets the consent prompt. Keep `isTopLevelShell` true for Settings.

Also needed: a `Farming` top-level key with its own sub-stack, a new
`BottomNavKey.Farming` (icon, `SharedRes` label, `TestTags.NAV_FARMING` — the
macrobenchmark journeys navigate by test tag, not by content description), and
`toBottomNavKey` extended for the new destinations.

### 6.4 New destinations

Added to `presentation/navigation/Destination.kt`, plus `toAnalyticsScreenName`
entries (literal strings — R8 renames classes, which is why that function exists):

```kotlin
@Serializable @SerialName("FarmingCalculator") @Immutable
data object FarmingCalculator : AppDestination

@Serializable @SerialName("GeneScanner") @Immutable
data object GeneScanner : AppDestination

@Serializable @SerialName("BreedingPlan") @Immutable
data class BreedingPlan(val planId: String) : AppDestination
```

Plans are large and contain nested structures — pass a **`planId`** and read the
plan from a repository, rather than serialising it into the nav key.

---

## 7. Material 3 Expressive UI

### 7.1 Work with the existing design language, not against it

`Theme.kt` already uses `MaterialExpressiveTheme` with
`MotionScheme.expressive()`, and carries an explicit design decision:

```kotlin
/**
 * RustHub deliberately keeps its containers close to square. Expressiveness comes from motion and
 * state changes rather than permanently soft, oversized corners.
 */
```

Corner radii run 2 dp → 16 dp. So "cutting edge expressive" here means **motion,
shape morphing, and state transitions** — *not* pill-shaped blobs. A stock
expressive component set would look wrong in this app.

### 7.2 Screen-by-screen

**Clone library (root).** Each clone is a row of 6 gene chips, colour-coded
green/red, using existing `spacing` tokens. Entry via a 6-slot segmented input
(`ButtonGroup` for the 5 gene choices), a paste field, or the camera FAB.
Swipe-to-delete with the existing snackbar-undo pattern (`RaidSchedulerViewModel`
already does undo-after-delete).

**Target selector.** Composition steppers for G/Y/H summing to 6, with presets
(3G/3Y temperate, H-heavy cold biome, max-yield). Selecting a preset should
*morph* the steppers, not swap them.

**The solve.** This is the signature moment. Stream progress from the solver
`Flow` and let the best-so-far genome visibly improve — 6 gene chips **morphing**
as better solutions are found, settling with `MotionScheme.expressive()` spring
physics. `LoadingIndicator` (already used in `AppLoading.kt`) for indeterminate
phases. This turns a CPU-bound wait into the most satisfying screen in the app,
and it is only possible *because* the solver streams.

**The plan.** A vertical stepper of generations. Each step renders a **3×3
planter grid**: 8 donor cells + a highlighted centre, each cell showing its
genome. Below it: expected success probability and expected time. Shared-element
transition from the result chips into the plan (the app already has
`SharedTransitionLayout` and `LocalSharedTransitionScope` wired).

**Scanner.** Camera preview with a framing guide; detected genes animate in as
chips with confidence rings; low-confidence chips pulse until confirmed
(`PulsatingCircle` already exists).

Reuse `AppButtons`, `AppTextField`, `AppListItem`, `AppExpandable`,
`ShimmerEffect`, and the `spacing`/`RustHubShapes` tokens throughout. New
components (`GeneChip`, `GeneStringRow`, `PlanterGrid`) belong in
`androidApp/.../designsystem/`.

---

## 8. Where the code goes

Following the strict data → domain → presentation split:

```
shared/src/commonMain/kotlin/pl/cuyer/rusthub/
├── domain/model/farming/
│     Gene.kt              enum W,X,Y,G,H + integer weights
│     Genome.kt            6 slots; value class over a packed Int
│     GeneticsRules.kt     weights/threshold/maxDonors (RemoteConfig-backed)
│     CloneEntry.kt        genome + label + quantity + source
│     GeneTarget.kt        desired composition multiset
│     BreedingPlan.kt      steps, layouts, probabilities, expected time
├── domain/repository/farming/local/
│     CloneDataSource.kt   interface only
├── domain/usecase/farming/
│     SolveBreedingPlanUseCase.kt
│     ObserveClonesUseCase.kt / UpsertCloneUseCase.kt / DeleteCloneUseCase.kt
├── data/local/farming/
│     CloneDataSourceImpl.kt
├── data/farming/
│     CrossbreedSolver.kt  the branch & bound engine
│     GeneRecognizer.kt    shared CV pipeline
└── presentation/features/farming/
      FarmingViewModel.kt / FarmingState.kt / FarmingAction.kt
      GeneScannerViewModel.kt / State / Action
      BreedingPlanViewModel.kt / State / Action

androidApp/src/main/java/pl/cuyer/rusthub/android/feature/farming/
      FarmingScreen.kt, GeneScannerScreen.kt, BreedingPlanScreen.kt
```

Persistence: add `CloneEntity` (and optionally `BreedingPlanEntity`) to
`database/RoomEntities.kt`, register in `RustHubDatabase`, bump **29 → 30**, and
add `Room29To30Migration` to `RustHubMigrations.kt` (schemas export to
`shared/schemas/`).

DI: repositories/use cases into `appModule`; the three ViewModels into **both**
`KoinInitializer.android.kt` and `KoinInitializer.ios.kt` — registering iOS at
the same time is nearly free and avoids the gap that §9 of `CLAUDE.md` warns
about for the existing features.

Strings: all copy through `SharedRes`/`StringProvider`, added to
`moko-resources/base/strings.xml` and the 7 other locales. Gene letters
themselves (`G`, `Y`, `H`, `W`, `X`) are **game identifiers and must not be
translated** — worth a comment in the resource file.

iOS: the shared layers work as-is; only SwiftUI screens are missing, which is the
same position as the other nine blocks. A `blocks/10-farming.md` runbook should
be added to `.claude/skills/ios-migration/` when the Android side lands.

---

## 9. Suggested phasing

| Phase | Contents | Risk |
|---|---|---|
| 1 | Domain model + solver + unit tests (pruned == exhaustive, rule fixtures) | Low — pure logic, no UI |
| 2 | Room entities + migration + clone library CRUD | Low |
| 3 | Navigation restructure (Option A) | **Medium** — touches every screen's shell; watch the UMP coupling |
| 4 | Manual entry + paste/import + solve + plan UI | Medium |
| 5 | Multi-generation planning + expected-time ranking | Medium |
| 6 | Camera scanning | **High** — do last, behind a feature flag |

Phases 1–4 are a shippable product on their own.

---

## 10. Monetisation

### 10.1 Interstitial on solve completion

Farming is free. The single ad is an interstitial fired when a calculation
completes, at the transition where the plan is revealed — a natural transition
point, which is what Google's interstitial policy asks for.

`InterstitialAdManager`, `RewardedAdManager` and `RewardedInterstitialAdManager`
already exist with Android actuals, so this reuses existing plumbing:
`AdPlacement.FARMING_RESULT` plus a `FarmingInterstitialController`.

Guards, all of which must hold before an ad is shown:

- **never on the first completed solve** of the process lifetime — a user's first
  experience of the feature is uninterrupted;
- **3-minute cooldown**, so re-running a calculation after tweaking one clone
  does not produce a wall of ads;
- only when the solve actually produced a plan;
- consent and entitlement are decided by `AdPlacementViewModel`, not by the
  controller — eligibility is passed in.

The controlling invariant: **`onFinished()` fires exactly once on every path** —
ad shown, ad failed, ad not ready, or suppressed by a guard. The player's result
must never be withheld because an ad could not be delivered.

## 11. Open questions

1. **Rule validation.** Before advertising exactness, verify the 5 : 3 model
   against real in-game outcomes. Recommend logging anonymous
   predicted-vs-actual pairs (with consent) to tune the RemoteConfig weights.
2. **Small planter capacity.** Sources conflict (1 vs 3 slots). Only matters if
   we simulate small planters; the 8-donor large-planter model is unaffected.
3. **`CLAUDE.md` drift.** It states minSdk 30, Kotlin 2.3.21, Koin 4.2.1,
   Room 3.0.0, DB v28. Actual: minSdk **26**, Kotlin **2.4.10**, Koin **4.2.2**,
   Room **3.0.1**, DB **v29**. Unrelated to this feature, but worth a fix.

---

## 12. What shipped, and what did not

**Not in this change: camera gene scanning.** §5 designed the pipeline and it
still stands, but it is the one part that cannot be built responsibly without
real captures of the in-game gene row to calibrate colour segmentation and
validate the glyph classifier. Shipping an untested CV path would be worse than
shipping none — a misread gene silently produces a wrong breeding plan, which is
exactly the failure the confirmation UI in §5.2 exists to prevent. The manual and
paste-a-gene-string paths cover the same input need and are what most players
already have to hand.

Everything else from phases 1–4 of §9 is implemented: the domain model, the
solver, persistence, the clone library, target selection, the plan renderer, the
navigation restructure and the interstitial.

**Verification.** The crossbreed rules and the branch & bound were checked
against an independent implementation before the Kotlin was written: all eight
documented behaviours reproduce exactly, and the pruned optimum matched an
exhaustive search across randomised pools for four different target shapes —
including a partial target, which exercises the shortfall-only composition term.
`CrossbreedSolverTest` pins both of those in the repo. Nothing here was verified
by running a Gradle build; per `CLAUDE.md` §13 this change was checked by static
inspection and by mirroring adjacent features.

---

## Sources

- [wgn.si Rust Genetics Calculator](https://wgn.si/genetics/) — and its
  `genetics-worker.js`, the canonical open implementation of the crossbreed
  algorithm
- [rustgenetics.com — Genetics Guide](https://rustgenetics.com/en/rust-genetics-guide/)
- [rustgenes.gg — Planters Guide](https://rustgenes.gg/guides/rust-planters-guide)
- [Gamer Empire — Rust Farming Guide](https://gamerempire.net/rust-farming-guide/)
- [rust-survival.com — Horticulture: Gene Weights, Clones & God Plants](https://rust-survival.com/05_Horticulture)
- [timginter/rust-gene-calculator](https://github.com/timginter/rust-gene-calculator) — C# port of the wgn.si algorithm
- [Material 3 — Navigation bar](https://m3.material.io/components/navigation-bar/guidelines) (3–5 destinations)

Benchmarks in §4 are my own, measured on this machine; the prototypes are not
committed.
