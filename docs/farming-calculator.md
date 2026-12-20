# Farming (Genetics) Calculator — Implementation Analysis

Status: **implemented** — see §12 for what shipped and what did not.
Scope: a new tenth feature block — enter clone genes, solve for the fastest
breeding path to a target ("god") clone, render it as a step-by-step planter
plan.

Decisions taken since the first draft:

- Farming is **free** — no tier gating, no clone-library cap.
- Monetisation is a **frequency-capped interstitial** when a calculation
  completes (§10.1).
- Navigation takes **Option A**: Settings leaves the bottom bar (§6.2).
- **Android only** for this pass; no iOS actuals or SwiftUI screens.
- Camera scanning was built and then **removed** (§5).

This document answers four questions before any code is written:

1. What are the *exact* game rules we must model?
2. What solver do we need, how expensive is it, and in what language?
3. How do clone genes get into the app?
4. What has to change in navigation, and where does everything live?

---

## 1. Executive summary

| Decision | Recommendation | Why |
|---|---|---|
| Genetics model | Port the community-standard weighted model, **integer weights** (red = 5, green = 3, threshold = 3) | Reproduces every documented rule exactly; floats break it (§3.3) |
| Solver | Branch & bound DFS over donor multisets, incremental tally | ~1000× faster than exhaustive; N=60 in 23k nodes (§4) |
| Language | **Stay in Kotlin.** Do not add C/C++/Rust | Algorithm is worth ~1000×, language ~2–6×. Measured (§5) |
| Threading | `Dispatchers.Default`, cancellable, parallel over root branches | As requested; solver is pure CPU, zero I/O |
| Gene entry | Five-key gene pad, plus a `;`-separated paste for a batch | Six taps a genome, always right; camera scanning was tried and removed (§5) |
| Persistence | New Room entities, DB 29 → 30, hand-written migration | Matches existing pattern |
| Backend | **None required.** Fully offline, no API work | Nice property — ship independent of server |
| Navigation | Drop Settings from the *bottom bar* (keep it top-level), add Farming | Smallest change; matches M3 guidance (§8) |
| Gene weights | Put them behind `RemoteConfig` | A game patch shouldn't need an app release (§2.4) |

Sequencing was **manual entry + solver first, camera second** — and that
ordering is what made the camera cheap to drop when it did not work out. The
solver is the product.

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
- that tally must **strictly exceed the bar** to take the slot;
- the bar is **the weight of the gene the receiving plant already holds there**
  (`GeneticsRules.barFor`) — a plant defends what it has, so 3 to take a slot off
  a green and 5 to take one off a red;
- a tally **equal** to the current best is **ambiguous** — the outcome is a
  uniform random pick among the tied genes;
- if nothing clears the bar, **no crossbreed happens** at that slot and the plant
  keeps its own gene there. Since the middle plant is chosen, that gene is known
  and the slot resolves to it rather than to a `?`.

With `centreDefends` off the bar is instead a constant `threshold - 1`, which is
the older "reaching the threshold (3) is enough" reading, and a lone green lands
on 3 and takes the slot. See the note in §2.3 for which model ships and why.

The vectors below are the flat-bar family's, verified against
`wgn.si/genetics/genetics-worker.js`. Under the defended bar they depend on what
the receiving plant holds in that slot; against a plant holding a green there,
the last five come out the same and the first two do not, because one green (3)
no longer outweighs a green already in the slot:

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
- `X` is dominant and spreads, so do not plant an `X`-carrying genome next to one
  you care about. An *empty* cell is not the same thing: it holds no plant and so
  contributes no genes, which is what makes the layout below work at all.

This is why every calculator caps donors at **8**: the modelled plant is the
centre of a full large planter.

**Every plant crossbreeds, not only the centre** — each one resolves against its
own neighbours. Modelling the centre alone is therefore only honest if the donors
are placed so they do not touch each other, and in a 3×3 exactly one such
arrangement exists: the **four corners**, which each touch the centre
diagonally and nothing else. That is what the established calculators do, and it
is why `PlanterGrid` fills corners before edges.

Past four donors no such layout exists — the extras go on the edges, touch each
other, and come out changed. The plan costs each step assuming its donors survive
for the next one, so a step needing five or more says outright that those donors
will not, and the search breaks ties towards arrangements that strand none:
score first, then expected rounds, then stranded donors. Crowding ranks below
waiting time deliberately — a lost donor costs one plant, an extra expected round
costs twenty minutes.

> **The middle plant is a decision — twice retracted, and now settled by the
> game's own code.** An early draft said it was one, a later one said it was not,
> and `GrowableGenetics.cs` says it is. See §2.4 for the five lines that decide
> it; the history is kept only because the flag is what carries a weight change.
>
> The donors-only reading came from `crossbreed(parents)` in
> `wgn.si/genetics/genetics-worker.js`, which takes the donors alone against a
> flat bar. It was wrong. `rustbreeder.com` had it right all along — *"if
> Surrounding Plant genes don't outweigh the Center Plant gene on a given
> position, it remains unchanged"* — and its `centre.weight >= winnerTotal` is
> the same inequality as ours with the operands transposed.
>
> So `GeneticsRules.barFor(gene)` is the gene already in the slot, strictly
> exceeded, and `DEFAULT_CENTRE_DEFENDS = true`. One green donor (3) never takes
> a slot from anything, two greens (6) take it from anything, and one red (5)
> takes a green slot but not a red one. `crossbreed(donors, centre)` therefore
> takes the middle plant as an input, and a slot the donors cannot take resolves
> to the centre's own gene rather than a `?`. `CentrePlantTest` sweeps all 6,435
> per-slot situations — every donor multiset 0–8 against every gene the middle
> can hold. Cross-checked against the deployed `rustbreeder.com` worker over the
> same 6,435: zero divergences, including the exact-tie cases.
>
> Turning the flag off restores the flat-bar model exactly: `barFor` falls back
> to `threshold - 1`, a lone green lands on 3 and takes the slot. That path is
> pinned by `theOldFlatBarModelIsStillOneFlagAway` and kept as a config escape
> hatch for a weight retune, not as a live alternative.
>
> **The planner chooses the middle plant — or declines to.** `RoundSearch` takes
> a centre and the solver runs one search per (branch, middle plant) over the
> `CENTRE_CANDIDATES` clones that already serve the target best, plus one for
> "any plant". `BreedingStep.centre` carries the choice through to `PlanterGrid`,
> which spells it out in the highlighted cell, and the step card says why it has
> to be that plant.
>
> The "any plant" search is not a fifth clone: it bars every slot at
> `GeneticsRules.highestBar` and keeps only arrangements that settle all six
> outright. It exists because naming a centre costs the player twice when the
> centre cannot defend anything — it reads as a requirement the game does not
> impose, and it spends the library's best clone on the position that gets
> overwritten. `buildStep` drops a named centre for the same reason whenever the
> donors it settled on turn out to overwhelm every slot anyway.
>
> **The middle plant is also a copy.** `RoundSearch` withholds one copy of the
> centre's genome from the donor quantities. Without that a plan can name
> `GGGYYY` as the centre while listing `GGGYYY` twice among the donors, needing
> three of a clone the player has two of — which the player discovers at the
> planter. The "any plant" search is what keeps this from costing coverage:
> a library of single copies can still use all of them as donors, it just has to
> settle every slot to do it.
>
> **The middle is not free in a third sense.** The four-corner layout is costed
> on its donors surviving the round (`crowdedDonors`, and the note above). A
> corner's only planted neighbour is the middle, and one neighbour never
> outweighs a gene of equal class — so a green corner around a green middle does
> come back unchanged. It does not where the middle holds a `W` or `X`: that
> weighs 5 against the corner's 3, and the corner loses the slot. `centresFor`
> ranks red-heavy clones last, so the plan rarely puts one there, but "donors are
> reusable next generation" remains an assumption rather than a guarantee.
>
> **Order is a lever, not a coin flip.** There is no RNG in `GrowableGenetics`;
> a tie goes to whichever gene reached the winning total first in the neighbour
> walk. `PlantingOrderPlanner` searches the donor multiset exactly — at most
> `8! = 40320` orders, and far fewer once copies are folded — replaying every
> slot into the one genome each order produces and keeping the order whose genome
> lands on target, tie-breaking towards winning as early in the order as possible.
> "Lands on target" is read the same way the round's odds are: the whole
> composition on the round that finishes a plan, the one named genome on a round
> breeding a donor for the next — so the advice and the quoted chance never
> disagree about what counts.
>
> `PlanterGrid` numbers only the cells that decide something —
> `PlantingOrder.decisive`, one past the latest slot to settle. A tie is settled
> the moment its gene strictly exceeds every rival, and nothing planted afterwards
> can overturn it, so numbering all eight donors reads as an instruction where
> there is no decision left. This is what `rustbreeder.com` shows as "1st, 2nd,
> and so on before the others".
>
> Order still stays out of `successProbability`: the game gives us the walk
> order, not the claim that planting order determines it. What the odds *do* now
> account for is that there is only one walk — see below.

> **A round is one walk, not six rolls.** `GrowableGenetics` builds the neighbour
> list **once** and hands the same list to `GetDominantGeneWeighting` for every
> slot, so all six slots are settled by a single ordering and are perfectly
> correlated. `PredictedGenome.successProbability` multiplied them together as if
> each rolled alone, which is not a small error: two `GGGGGG` beside two `YYYYYY`
> read as `[GY]` six times over, so a 4G/2Y target looked like a 23% gamble when
> the round can only ever produce `GGGGGG` or `YYYYYY`. The planner then quoted an
> hour for it. `rustbreeder.com` reports no plan for the same pool, which is the
> right answer.
>
> `WalkOrderOutcomes` replaces the product with the real distribution: the
> genomes a round can reach, and how often. It is exact and cheap because only
> each donor's **last** copy can settle anything, and donors carrying no contested
> gene drop out entirely — eight plants drawn from three clones is `3!` orderings,
> not `8!`. Both reductions are pinned against brute force over every permutation
> in `WalkOrderOutcomesTest`. `buildStep` and `AdaptiveRounds.evaluate` both read
> it, so an arrangement that cannot reach the target is never proposed rather than
> merely re-labelled afterwards.
>
> The odds it produces stay order-agnostic — the share of walk orders that land
> on target. If planting order does drive the sphere query the player beats them
> by following the badges; if it does not, they are the odds.

> **Second differentiator.** The reference calculators enumerate *distinct*
> genomes only — they never consider planting **two clones of the same plant**,
> even though that is the standard way to reach weight 6 and overpower a red.
> Since clones are genetically identical and cheap, our solver should search
> **multisets** bounded by how many clones the player actually has.

### 2.4 Confidence, and why weights belong in RemoteConfig

> 2026-12-20: never built, and now ruled out. The owner removed every Remote Config parameter
> (none is needed); the weights stay in `GeneticsRules.kt` and change with a release.

This table used to be entirely reverse-engineering. It is not any more: the whole
mechanic is 87 lines of `Assembly-CSharp/GrowableGenetics.cs`, and every public
decompile of it agrees token for token.

```csharp
public static void CrossBreed(GrowableEntity growable) {
    Vis.Entities(growable.transform.position, 1.5f, list, 524288);
    for (int i = 0; i < 6; i++) {
        GrowableGene growableGene = growable.Genes.Genes[i];
        GeneWeighting dominantGeneWeighting = GetDominantGeneWeighting(growable, list, i);
        if (dominantGeneWeighting.Weighting >
            growable.Properties.Genes.Weights[(int)growableGene.Type].CrossBreedingWeight)
        { growableGene.Set(dominantGeneWeighting.GeneType); }
    }
}
```

…and inside `GetDominantGeneWeighting`, per neighbour:

```csharp
float num = (neighbourWeights[(int)type].Weighting += crossBreedingWeight);
if (num > dominant.Weighting) { dominant.Weighting = num; dominant.GeneType = type; }
```

| Claim | Confidence |
|---|---|
| 6 slots, 5 types, each resolved by its own tally | **Settled** — `for (int i = 0; i < 6; i++)`, one `GetDominantGeneWeighting` per slot |
| ~~The six slots roll independently~~ | **Refuted** — the neighbour list is built once, outside the loop, and every slot walks that same list in that same order. The slots share a walk, so their outcomes are correlated and the product of per-slot odds is a number for a round nobody plants. `WalkOrderOutcomes` is the correction |
| The crossbreed **mutates an existing plant**, never spawns into an empty slot | **Settled** — `growableGene.Set(...)` on `growable.Genes.Genes[i]`; the only call site is `GrowableEntity.ChangeState` on entry to `State.Crossbreed` |
| The receiver's own gene is the bar, at exactly one gene's weight | **Settled** — compared against `Weights[(int)growableGene.Type].CrossBreedingWeight`, and the receiver is excluded from the tally by `!(neighbour == crossBreedingGrowable)` |
| The comparison is strict, so a level score changes nothing | **Settled** — `>`, not `>=`, in both places |
| Only the **same species** crossbreeds | **Settled** — `neighbour.prefabID == crossBreedingGrowable.prefabID` |
| Reds outrank greens; 2 greens beat 1 red | **High** — follows from 0.6/1.0, which is not itself in code |
| The exact 5 : 3 weight ratio | **Medium** — `CrossBreedingWeight` is a Unity ScriptableObject field, so the numbers are asset data outside the decompiled C#. Community-derived, and shared by every calculator |
| Large planter = 9, centre sees 8 neighbours | **Medium** — the code does a 1.5 m `Vis.Entities` sphere; the socket spacing is prefab data, so the mapping onto "the 8 touching cells" is corroborated, not read off |
| ~~Ties are random~~ | **Refuted** — there is no RNG in the file. The running best only moves on a strict `>`, so of two genes finishing level the one that **reached that total first** wins, and the walk order is whatever `Vis.Entities` returned |

Consequences:

1. Keep every constant in one `GeneticsRules` object and **source it from
   `RemoteConfig`** (already wired in this repo). A Rust patch that retunes
   weights then becomes a config push, not an app release. This matters more
   than it did — the weights are the only part still unpinned.
2. Ties are a lever, not a coin flip. `PlantingOrderPlanner` searches the donor
   multiset for the order whose replayed genome lands on target — read the same
   way the round's odds are, the whole composition on a finishing round and one
   named genome on a donor round — and the planter numbers the donors that
   actually settle something, following `rustbreeder.com`'s reading that planting
   order is what the sphere query returns. It deliberately does **not** feed
   `successProbability`: tying planting *time* to query order is the one step the
   game's code does not hand us. If the reading holds the player beats the plan;
   if it does not, the plan was still honest.
3. But there is only **one** walk, and the odds have to know that. The neighbour
   list is built once and reused for all six slots, so the slots are correlated
   whether or not the player controls the order. `WalkOrderOutcomes` costs a
   round over walk orders instead of multiplying slots, and both `buildStep` and
   the valuation read it — so a target no ordering can reach is reported as
   unreachable rather than priced at 23% and an hour. This is a behaviour change
   with teeth: pools whose clones disagree in every slot (`GGGHHH` beside
   `HHHYYY`) used to get a plan and now correctly get none, because those two
   donors can only ever give back one of themselves.
4. The middle plant is chosen for **what only it can hold**. `centresFor` used to
   rank candidates by `scoreOf` — how close the plant is to the target on its own
   — which is the wrong question. A library of `GGHHHH`, `GGGGHH` and `YYYYYY`
   aimed at 2G/2Y/2H ranks `YYYYYY` last, four genes short, while it is the only
   source of `Y` in the library and therefore the only possible middle. Put it
   there and the two `G`/`H` clones disagree three-to-three in the slots it has to
   keep, clear nothing, and the round lands `GGYYHH` outright. Ranked by score the
   app planted it as a donor instead, where two copies weigh six and tie every
   slot, and quoted 50% for a certainty — `rustbreeder.com` gets this one right and
   the app did not. `centreValue` now ranks a middle by the target genes it holds
   that are scarce elsewhere in the pool, and that candidate is always tried.
   Relatedly, `AdaptiveRounds` no longer *returns* its plan: it prices only
   `ADAPTIVE_CENTRES` middles where the search tries `CENTRE_CANDIDATES`, so both
   run and `preferred` keeps the better on replant cost. The valuation is the cost
   model, not the planner.
5. A target is a **composition, and an at-least one**. `GeneTarget`'s KDoc always
   said a target of `2H` means "two hardiness and four of whatever else is
   good", but `isSatisfiedBy` demanded equality and `matching` counted down to
   an exact landing — so every target totalling less than six was unsatisfiable
   by construction while the screen's steppers happily dialled one in. Both now
   work in "at least" terms; a target totalling six is still exact, because six
   beneficial slots and six counts cannot come apart. The missed-target banner
   also renders the achieved genome through `Genome.sortedSymbols` and names the
   shortfall: slot order is meaningless to the comparison, and `YYGYGG` printed
   under a target of `GGGGYY` reads as a shuffle when the difference is one `G`.
6. A middle plant only has to be named when it can defend something. Donors
   clearing `GeneticsRules.highestBar` in all six slots resolve the round
   identically for every plant that could be standing there, so
   `BreedingStep.centre` is null and the planter says "any plant". Something
   still has to be in the middle — see the second row of the table.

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
slotValue(outcome) =                               // target-independent
    clean G or Y          -> +1.0
    clean H               -> +0.6
    ambiguous all-green   -> mean(above) - 0.4     // uncertainty costs
    '?' (no crossbreed)   ->  0.0
    clean red (W/X)       -> -5.0
    ambiguous with a red  -> -3.0
```

plus one non-separable **composition term** rewarding closeness to the target
multiset (`{G:3, Y:3}`) at `+2.5` per gene met. The composition term is bounded
by a constant, so the overall bound stays admissible.

Two things about this are load-bearing and were both wrong at first.

**The target is priced once.** `slotValue` used to pay `+2.0` for a gene the
target named and `+1.0` for any other green, *on top of* the composition term —
so a named gene was paid for in every slot it turned up in, uncapped, while the
composition term capped it at the requested count. Against a target of `2H`
that made a fourth, fifth and sixth `H` each worth as much as the two that were
asked for, and `HHHHHH` outranked `GGGGHH`. The desire reward now lives only in
the capped term, and the split was moved across at par (`2.0 + 1.5` became
`1.0 + 2.5`), so scores inside the requested count are unchanged to the decimal
and so is the bound's ceiling of 21.

**A target that names nothing is ranked as `GGGYYY`.** The composition term is
priced against `GeneTarget.ranking`, which is the target itself for everything
except the unconstrained one — that ranks as `Temperate`. Without it the term
vanishes for a target naming no gene, the ranking collapses to counting greens,
and `GGGGGG` is as good an answer to "give me a good clone" as `GGGYYY`. It is
not: six growth comes back fast and gives almost nothing, six yield is the
reverse, and the balanced clone is what a player who stated no preference wants.
This only ranks — `isSatisfiedBy` still uses the target the player set, so a god
clone already in hand is still a finished plan rather than a round of rearranging
a plant they own. `RoundSearch.compositionCeiling` has to follow the same
substitution: a ceiling computed from the target's own total would sit *below*
the real score of an unconstrained solve and prune the optimum away.

**The greens are not interchangeable.** `G` and `Y` scale what a plant is worth;
`H` only blunts the environment, and blunts it about as well at two copies as at
six. Scoring all three alike meant an unconstrained target — every count stepped
to zero, "six good genes, I do not mind which" — tied `GGGGGG`, `YYYYYY` and
`HHHHHH` outright, and `solve` then broke the tie by taking the *first* entry in
the library that satisfied the target. A player whose `HHHHHH` was typed in first
was told six hardiness was the best clone they could reach. Ranking `H` below the
other two fixes the tie; taking the best-scoring satisfying clone rather than the
first fixes the tiebreak, which mattered anyway — a target is an "at least", so
several clones clear one and library order should never decide between them.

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

**These are all best cases, and reading them as typical was a mistake.** Every
row above reaches its target, so the bound tightens almost immediately and the
solve returns at generation 1. Change nothing but reachability and the picture
inverts: a pool of mostly-`W`/`X` genomes carrying one green per slot keeps the
bound optimistic while never finding anything good enough to raise the cutoff,
so no pruning happens and all three generations run. Measured on a phone, at
quantity 3:

| distinct genomes | wall clock (sequential) |
|---|---|
| 16 | ~3.5 s |
| 24 | 20 s |
| 28 | 56 s |

Growth is ×1.29 per genome. §3.6 covers what was done about it; the standing
lesson is that a benchmark on the fast path says nothing about the slow one.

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

**What "succeeds" means, and the bug that came from getting it wrong.** The
target is a *composition*: `GGGYYY`, `GYGYGY` and `YYYGGG` are the same plant and
any of them ends the plan. But `P(step succeeds)` was read off
`PredictedGenome.successProbability`, which is the chance of rolling one *named*
genome — the one `bestCase()` picks, and `bestCase()` prefers `G` to `Y` to `H`
whatever the player asked for. So six `[GYH]` slots read as `GGGGGG` at 1 in 729,
when they finish a 3G/3Y plan 20 times in 729. Every other ordering was thrown
away. An exhaustive census over all 117,649 green-only outcomes put the loss at
**72.6% of reachable outcomes for Temperate, 93.7% for Cold, 98.4% for MaxYield**;
MaxGrowth is immune, because a pure-`G` target is the one that agrees with the
preference by accident.

Found by a player checking a real pool against a web calculator: the app quoted
1280 minutes for a pool it finishes in 729.

The fix is `PredictedGenome.matching(target)` — the odds of landing on *any*
arrangement of the target, plus one genome that is one. `buildStep` uses it when
the round can reach the target and falls back to `bestCase` when it cannot, which
is the right split rather than a blanket relaxation: a round that only feeds the
next one hands over a **donor**, and there slot order decides everything, since
slot 3 only ever fights slot 3. A round that *can* roll the target is always the
last one — `solve` returns as soon as a branch reaches it, and no genome outscores
one that does — so the looser reading never reaches a donor.
`TargetCompositionTest` pins both halves, and checks the counting against a
roll-by-roll enumeration over 4,096 outcomes.

**A plan is only offered when it ends above the library.** The beam ranks on
score alone, so on a library the search cannot improve it still finds a "best"
round — and used to hand it over as long as the genome was new. On
`GGYYWX` / `GGYYXW` / `WWWWGY` aimed at 3G/3Y that was one certain round to
`WWWWWX`: six genes short of a target the library was already within two of,
quoted as 20 minutes of progress. A bred genome now becomes the answer only if
it lands on target or outscores the best clone held; otherwise the plan is empty
and names that clone. Candidates under the bar still ride the beam, because a
genome that is no use on its own can be the donor a later round needs.
`CrossbreedSolverTest.aPlanNeverEndsBelowTheBestCloneAlreadyHeld` pins it.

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
- search a generation's branches concurrently with `async`.

Never `runBlocking`, and never touch this from `Dispatchers.Main`.

**On the last point — it shipped late.** The first implementation walked the
branches in a `for` loop, and the benchmark quoted in §3.4 hid it: a 60-genome
pool that *reaches* its target returns at generation 1, which is the one
generation that cannot be parallelised anyway. Pools that miss the target run
all three, and there the split is measured at **4% / 48% / 48%** — so 96% of a
hard solve was running on one core. 28 hostile genomes took **56 s on a phone**.

Branches are independent (each `RoundSearch` owns its tally, its chosen counts
and its result set; the solver holds only read-only rules), so the fix is
`map { async { … } }.awaitAll()`. Results are folded in list order rather than
completion order, which keeps `best` and the beam bit-identical to the
sequential search. `CrossbreedSolverTest` checks the answer is stable across
repeated solves, but it does **not** pin the fold-order invariant: scrambling
the fold on its fixture yields the same plan every time, because nothing there
ties on score, expected rounds *and* stranded donors at once. That invariant
rests on `awaitAll` alone.

Fan-out is capped at `SEARCH_PARALLELISM = 4` rather than the beam width.
`RoundSearch.run()` never suspends, so a branch holds its worker until it
finishes; eight of them take every CPU permit on `Dispatchers.Default`, and the
farming screen's own clone flow maps under `flowOn(Dispatchers.Default)` — so an
uncapped fan-out stalled pool edits, and the cancel path they trigger, until a
branch returned. Amdahl's ceiling is 6.2× on eight cores; with the cap and
big.LITTLE scheduling, expect 3–4×.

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

## 5. Camera input — built, then removed

Camera scanning was built and taken out again. What follows is the record, kept
because the failure is not obvious from the outside and someone will otherwise
rebuild it the same way.

**The plan.** The target looked unusually friendly: six uniform boxes in a
horizontal row, a fixed game font, and colour already encoding the class (green
= `G`/`Y`/`H`, red = `W`/`X`), which splits a 5-way glyph decision into a 2-way
and a 3-way one. Two routes were implemented — a colour route that segmented the
row into six coloured regions and classified each glyph inside it, and a text
route that ran ML Kit's on-device Latin recogniser over the frame and pulled out
anything shaped like a gene string.

**Why it failed.** The plant panel does not render six solid colour blocks. It
renders `GENETICS  G - Y - G - W - Y - W` — dash-separated single letters — so
the colour route never matched anything. The text route then had to read
letters that are simply too small: measured on a real capture, the gene row
occupies roughly a sixth of the frame, which puts each letter at about 12 px in
a preview frame and about 38 px in a full still. ML Kit needs 24 px or better.
Capturing a still instead of analysing the preview stream, cropping to the
centre and upscaling to 2600 px on the long side all helped, and it still only
worked sometimes.

**What replaced it.** A five-key gene pad. Naming a gene directly is one tap per
slot, so any genome is six taps — faster than lining up a camera at a row that
is barely legible, and right every time. Pasting several gene strings at once
covers the bulk case. Both are in §7.2.

The removal took out CameraX, ML Kit text recognition, `moko-permissions-camera`,
the `CAMERA` permission and its `uses-feature`, and the scanner's own
destination, ViewModel and Koin bindings. `CloneSource.SCANNED` went with them;
rows are read back leniently, so any left in the database now read as `MANUAL`
without a migration.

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
(`ButtonGroup` for the 5 gene choices) driven by a five-key gene pad, or a paste
field that takes several gene strings at once separated by `;`.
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
      BreedingPlanViewModel.kt / State / Action

androidApp/src/main/java/pl/cuyer/rusthub/android/feature/farming/
      FarmingScreen.kt, BreedingPlanScreen.kt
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

### 10.2 What is measured

Two events, because `screen_view` already answers "did anyone open Farming" and
the only things it cannot answer are whether they got past opening it and
whether the answer was any good.

| Event | Params | Answers |
|---|---|---|
| `farming_clones_added` | `method` (`keypad`/`paste`), `count` | Did anyone enter data, and which input do they reach for? A fifteen-genome paste is one event with `count=15`, not fifteen events. |
| `farming_plan_solved` | `pool_size`, `target`, `reached_target`, `generations`, `duration_ms` | Did anyone actually *use* it, and did it work? |

Together with `screen_view` that is a three-step funnel — opened → entered
clones → solved — and each drop-off means something different: no clones means
entry is the barrier, clones but no solve means the calculator is not worth the
tap.

`reached_target` is the quality signal; a plan can be complete and still miss the
requested composition. `duration_ms` is the only measurement of the solver on
real pools, since everything in §3 was benchmarked on synthetic ones.

Deliberately absent: nothing fires for a genome saved back off a finished plan
(that is the feature feeding itself, not a player entering data), and a solve
that was cancelled or superseded is not logged, so it cannot read as a plan
somebody was given. Gene strings themselves are never sent.

---

## 11. Open questions

1. **Rule validation.** Before advertising exactness, verify the 5 : 3 model
   against real in-game outcomes. Recommend logging anonymous
   predicted-vs-actual pairs (with consent) to tune the RemoteConfig weights.
2. **Small planter capacity.** Sources conflict (1 vs 3 slots). Only matters if
   we simulate small planters; the 8-donor large-planter model is unaffected.
5. **`CLAUDE.md` drift.** It states minSdk 30, Kotlin 2.3.21, Koin 4.2.1,
   Room 3.0.0, DB v28. Actual: minSdk **26**, Kotlin **2.4.10**, Koin **4.2.2**,
   Room **3.0.1**, DB **v29**. Unrelated to this feature, but worth a fix.

---

## 12. What shipped, and what did not

**Not in the app: camera gene scanning.** It was built and then removed; §5 is
the record of why, and what replaced it. The manual paths cover the same input
need — a five-key gene pad for one genome, a `;`-separated paste for a batch —
and are faster than aiming a camera at a row of 12-pixel letters.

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

**Primary.** The game's own code, which supersedes everything below it on the
algorithm itself (though not on the weights — see §2.4):

- `Assembly-CSharp/GrowableGenetics.cs` and `GrowableEntity.ChangeState` —
  [Ailtop/RustDocuments](https://github.com/Ailtop/RustDocuments/blob/master/Assembly-CSharp/GrowableGenetics.cs),
  corroborated token-for-token by
  [MillionthOdin16/RustChangelog](https://github.com/MillionthOdin16/RustChangelog),
  CodeWithBryan/rust-research and stevefan1999-personal/rustpseudo

**Community implementations**, useful for cross-checking and for the parts the
code does not settle:

- [rustbreeder.com](https://rustbreeder.com/) — source at
  [FlareFlo/rust-breeder](https://github.com/FlareFlo/rust-breeder); the model
  that matched the decompiled code, and the origin of the planting-order reading
- [wgn.si Rust Genetics Calculator](https://wgn.si/genetics/) — and its
  `genetics-worker.js`; the flat-bar, no-receiving-plant model, kept here as the
  one the game contradicts
- [rustgenetics.com — Genetics Guide](https://rustgenetics.com/en/rust-genetics-guide/)
- [rustgenes.gg — Planters Guide](https://rustgenes.gg/guides/rust-planters-guide)
- [Gamer Empire — Rust Farming Guide](https://gamerempire.net/rust-farming-guide/)
- [rust-survival.com — Horticulture: Gene Weights, Clones & God Plants](https://rust-survival.com/05_Horticulture)
- [timginter/rust-gene-calculator](https://github.com/timginter/rust-gene-calculator) — C# port of the wgn.si algorithm
- [Material 3 — Navigation bar](https://m3.material.io/components/navigation-bar/guidelines) (3–5 destinations)

Benchmarks in §4 are my own, measured on this machine; the prototypes are not
committed.
