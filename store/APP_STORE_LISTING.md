# App Store listing copy

The Apple sibling of [`LISTING.md`](LISTING.md). Same product, same voice, a
different indexing model — so the same strategy lands in different fields.
Entered by hand in App Store Connect → the app → the platform version page;
nothing here ships in the binary. **The iOS app is not on the App Store yet:**
this file is the first-release listing, written now so the copy is ready the
day the `ios-parity-migration` work ships, with every not-yet-true sentence
gated in the table at the bottom.

Source constraints, all binding:

- **The non-affiliation disclaimer is byte-identical to Play's** — one voice
  across two stores, and a reviewer comparing them should find no
  store-specific version of a compliance claim. Never shorten or reword it.
  `copy/build.py` asserts both bodies carry the same block.
- **Apple 2.3.7 — third-party marks.** "Rust" in the name is nominative use
  with live precedent: `Rust Raid Toolkit`, `Rust Notifications`, `Help for
  Rust` and `Rust Admin Tool` all carry it in App Store names today (checked
  via the search API, 2026-08-30). The disclaimer plus "companion" framing is
  the defence. No other mark enters any field: no `rust+`, no `facepunch`
  outside the disclaimer, no `steam` in name/subtitle/keywords ("SteamID"
  survives only inside the description, where it literally names the input
  field).
- **Apple 2.3.10 — no other-platform references.** The word "Android" and the
  words "Google Play" may not appear anywhere in Apple metadata.
  `copy/build.py` enforces it.
- **Apple 2.3.2 — IAP disclosed.** Any sentence that sells a Pro behaviour
  says Pro; the free tier's caps are stated in the same paragraph that states
  the offer.
- **Apple 3.1.2 — auto-renewable subscription needs a functional Terms of Use
  link in the metadata.** The description ends with the two legal links; they
  are the ONLY URLs allowed in either body (rusthub.me sits behind Cloudflare
  bot protection — verify the two pages in a real browser before every
  Console edit, not with curl).
- **No absolute delivery claims, no console claim, no mechanism, no counts** —
  identical rules to `LISTING.md`, same reasoning.

**How Apple indexes, and why this file is shaped differently from Play's:**
the **description is NOT indexed for search** — it is conversion copy only.
Search runs on **name (30) + subtitle (30) + the hidden keyword field
(100 bytes)**, plus text extracted from screenshots. Apple matches a query
against the **union** of name + subtitle + keyword tokens; a word indexed once
is indexed — **never repeat a word across the three fields.** The repeat buys
nothing and the byte does.

---

## Name — 30 / 30 characters

```
RustHub: Rust Mobile Companion
```

**Cross-store parity, and the owner's demand data decides it.** Owner-supplied
search data (2026-08-30): `Rust`, `Rust Mobile` and Cyrillic `раст` are the
most-searched terms in this category — and the store's own results agree
(`Rust Mobile` ranks #1 for `раст` on Play's RU storefront; a licensed *Rust
Mobile* game exists and pulls that volume). The name therefore keeps `mobile`
in the highest-weighted field on both stores, and the "not a playable game"
note near the top of the description is what turns game-seeker taps into
informed installs instead of 1-star reviews. `RustHub` is the recall anchor,
byte-identical everywhere.

**The misintent cost is real and stays named:** a `rust mobile` searcher wants
a game; a launch listing has no ratings buffer. If post-launch reviews show
game-expectation 1-stars, this alternate spends the slot on the product's
first tab instead:

| Text | Chars | Trade |
|---|---|---|
| `RustHub: Rust Server Companion` | 30 | Server intent over game-seeker volume; composes `rust server`, `server companion` |
| `RustHub: Rust Companion` | 23 | Cleanest brand line; wastes 7 chars of the highest-weighted field |

## Subtitle — 29 / 30 characters

```
Wipe alerts & raid calculator
```

The two features with dedicated competitor apps, visible under the name in
every search result. Four fresh indexed tokens (`wipe`, `alerts`, `raid`,
`calculator`) with **zero overlap** against the name — together the union
composes `rust wipe alerts`, `rust raid calculator`, `wipe tracker` (with
`tracker` from the keyword field), `raid companion`.

**Alternates:**

| Text | Chars | Trade |
|---|---|---|
| `Wipes, raids, items and maps` | 28 | Wider sweep, but `items`/`maps` are cheaper to carry in the keyword field than here |
| `Track wipes, plan the raid` | 26 | Verb-led, warmer; drops `calculator`, the term with dedicated competitors |

## Keyword field — 98 / 100 bytes

```
map,item,monument,craft,recycle,gene,farm,tracker,schedule,loot,puzzle,browser,cctv,server,console
```

Commas, no spaces, no plurals, 15 terms, 98 bytes. Zero repeats against name
(`rusthub rust mobile companion`) or subtitle (`wipe alerts raid calculator`).
The union composes the phrases the category actually runs on: `rust server`,
`server browser`, `server tracker`, `rust map`, `rust item`, `rust monument`,
`rust crafting`, `recycler`, `gene calculator` (via the subtitle's
`calculator`), `farming`, `wipe schedule`, `monument loot`, `puzzle`,
`cctv codes`, `rust console`, `console server`.

- **`server` moved here from the name** when the name took `mobile` (owner's
  demand data) — the phrase family survives in the union, which is the whole
  trick of the field.
- **`cctv` is the audience's own shorthand** and costs 5 bytes for a
  zero-competition, exactly-on-product query.
- **Excluded on purpose:** `stack` (cut for `server` — `stack size` is the
  weakest phrase in the old set), `base` (composes `base design`, a feature
  this app does not have — off-product traffic is uninstalls), `vanilla`
  (does not fit; the description carries it), and
  every mark: `rust+`, `facepunch`, `steam`, `battlemetrics`.
- **`console` replaced `scrap` and `bp` on 2026-12-06**, when the console
  browser shipped: `rust console` / `console server` is a whole product
  surface, `scrap` and `bp wipe` were the two weakest phrases in the set.
- 2 bytes spare; do not pad with an off-product token to reach 100.

## Promotional text — 135 / 170 characters

Not indexed, updatable without a release — the one field to rewrite freely
around a force-wipe week.

```
A fresh wipe is a fresh start. Your favourite servers, wipe alerts, raid plans and the item database, one tap away when the queue pops.
```

## Description — 3,966 / 4,000 characters

Not indexed. Pure conversion: the Play description with the platform deltas
below, not a keyword pass.

```text
RustHub is a companion app for the survival game Rust on PC and console: a server browser with wipe tracking, item and monument databases, a raid calculator, an electricity planner, a farming gene planner and a raid scheduler, together on your iPhone and iPad.

One thing it is not: RustHub is a companion and server-tracking utility for people who play Rust on PC or console. It is not a playable mobile version of the game.

Not An Official App

RustHub is an independent companion app and is not affiliated with, endorsed by, or supported by Facepunch Studios. Rust is a trademark of Facepunch Studios. Server, item and monument information is assembled from public sources and the game itself, and can lag behind a game update.

Find A Server Worth Your Next Wipe

Search Rust servers and filter by region, country, map type, difficulty (vanilla, softcore, hardcore, primitive), wipe schedule, group limit, official or community, modded or not — then sort by last wipe or next wipe to land on a fresh map. Server pages show the current map, wipe times, player count and connection details, and you can copy or share the address with your team in one tap.

Wipe Alerts For Servers You Actually Play

Follow a server and RustHub alerts you before its next wipe, plus a reminder ahead of the monthly force wipe that resets every server. The wipe schedule on the server page shows what is coming, map and blueprint wipes included.

Rust Console Edition Servers

Switch the server browser to console to search official and community Rust Console Edition servers by region, platform (PlayStation, Xbox or crossplay), group limit and PvE, the most recently wiped first. Server pages show the seed, world size, rates and monuments. Follow one and RustHub alerts you after it detects a wipe.

The Item Database

Look up an item mid-run: stats and attributes, crafting costs, research and tech tree costs, recycling yields, loot sources, where to find it, and mixing table recipes. The database is cached on your device, so the answer is there even when your connection is not.

Raid Calculator

Open a wall, a door or any building block and see what it takes to get through: C4, rockets, explosive ammo, satchels and the rest.

Monuments, Puzzles And CCTV Codes

Monument pages cover the loot found there, keycard puzzle routes, NPC and enemy spawns, recyclers, mining and vending information, CCTV camera codes and a layout map, where the monument has them.

Base Electricity Planner

Lay out power, water and industrial circuits: solar panels, batteries, sprinklers, conveyors and furnaces. Simulate day and night to see what stays powered and where every item goes, or start from ready-made circuits such as a smelting line.

The Farming Gene Planner

Type in the gene strings from your planters (G, Y, H, W, X) and RustHub works out which clones to cross-breed toward your target — growth, yield or a balanced mix — with the odds shown before you spend seeds on a bad cycle.

Plan The Raid, Not Just The Fight

Schedule a raid and a reminder is created on this device for the time you set. Add targets by their SteamID and check when they were last online. Three scheduled raids are free; RustHub Pro removes the cap.

RustHub Pro

Free gets everything above, with up to three scheduled raids, supported by ads — and you can switch ads off for 24 hours at a time by watching a rewarded ad.

Pro removes the ads and unlocks the raid tools: unlimited scheduled raids, a reminder the moment a raid starts, and alerts when a tracked player comes online or goes offline. Following servers, wipe alerts and the force wipe countdown are free and stay free. Monthly, yearly, or a one-time lifetime purchase, billed by the App Store and restored from it.

No sign-up is needed to browse. A free account syncs favourites, notifications and raids across devices, and you can delete it from inside the app at any time.

Terms of Use: https://rusthub.me/terms
Privacy Policy: https://rusthub.me/privacy
```

### The deltas from the Play description, each with its reason

- **"on your iPhone and iPad"**, not "on your phone" — the target is
  `TARGETED_DEVICE_FAMILY "1,2"` (`iosApp.xcodeproj`), and naming both is what
  earns the iPad screenshot slots the binary will require.
- **"a reminder is created on this device"**, not "an alarm fires on your
  phone". On iOS the raid reminder is a local notification
  (`AlarmScheduler.ios.kt`, `UNCalendarNotificationTrigger`), not an alarm;
  the copy stops exactly where the platform does.
- **"billed by the App Store and restored from it"** — the Play body leaves
  billing implicit because Play renders its own IAP block under the
  description; Apple wants the disclosure in the body (2.3.2).
- **The two legal links at the end, Apple-only** — 3.1.2 wants a functional
  Terms of Use link beside an auto-renewable subscription. Play carries the
  privacy policy in its own console field, so its body stays URL-free.
- **Everything else is word-for-word Play** — one voice; a reviewer diffing
  the stores should see platform truth as the only difference.

## What's New — 385 / 4,000 characters

```text
• The server list now opens on the top 500 servers, latest wipe first. You can change that in the filters.
• New welcome screen with a short tour of the app. You can start without an account.
• Errors say what went wrong, and signing in can be cancelled.
• Fixed: many server flags were drawn wrong.
• The electricity board follows the light theme, with better contrast across the app.
```

---

## Submission gates — do not paste until these are true

The copy above describes the **intended parity launch**. Three subsystems are
staged (their pods are in `iosApp/Podfile`) but stubbed in code today. Each
gate names its tripwire file and the sentences that must be cut or changed if
the gate has not landed by submission. Cutting is mandatory: shipping a
described feature that does not exist is a 2.3.1 rejection at best.

| Gate | Tripwire — gate is OPEN while this is true | If shipping without it |
|---|---|---|
| **Push wipe alerts** | `MessagingRegistrationManager.ios.kt` returns `false`/`null` unconditionally (FCM never registers) | Cut the whole "Wipe Alerts For Servers You Actually Play" section; cut "wipe alerts" from the lede list, promo text and What's New; change subtitle to the `Track wipes, plan the raid` alternate reworded without alerts — or hold the submission, because wipe alerts are half the listing |
| **StoreKit billing** | `BillingRepositoryImpl.ios.kt` `queryProducts` returns `emptyList()` | Cut the whole "RustHub Pro" section and the two legal links' Terms-of-Use framing (keep the privacy link), cut "with an optional Pro tier" from What's New, and cut "One scheduled raid is free; RustHub Pro removes the cap…" down to the free behaviour only |
| **AdMob** | `InterstitialAdManager.ios.kt` and the other `*AdManager.ios.kt` actuals are stubs ("not implemented on iOS yet") | Cut "supported by ads — and you can switch ads off…" and the word "ad-free" from the Pro paragraph; the free tier is then simply free |
| **Screenshots** | none exist | App Store Connect requires 6.9" iPhone and 13" iPad sets before submission (`TARGETED_DEVICE_FAMILY "1,2"`) — see `README.md` for the pipeline to build |

Alert Health-style honesty note: if push lands close to the deadline, remember
iOS runs no app code at delivery time — never add a freshness or "instant"
claim to the alerts section on this store.

## Console fields that are not copy

- **Primary category: Utilities** — Facepunch's own Rust+ sits there, and so
  do `Rust Raid Toolkit` and `Rust Admin Tool`. Secondary: **Reference**
  (the item/monument database is literally reference material; `Help for
  Rust` ships there).
- **Age rating:** answer Apple's questionnaire honestly — item and monument
  artwork depicts weapons from a survival game; expect the questionnaire to
  land at 12+ on "infrequent/mild realistic violence" style answers. Do not
  copy another app's rating; the questionnaire's answers are the app's own.
- **Support URL / Marketing URL:** `https://rusthub.me` (also what makes
  `app-ads.txt` resolve for AdMob on iOS). **Privacy Policy URL:**
  `https://rusthub.me/privacy`.
- **App Privacy (nutrition labels):** mirror the Play Data Safety form the
  live listing already declares — location, personal info, app activity
  collected; location and app activity shared (ads) — and re-derive it from
  the SDK list at submission, not from this file.

## What could not be assessed here

No search-volume figures (paid ASO tool territory) and no conversion baseline
— the listing is unpublished. When there is traffic: Apple's Product Page
Optimization tests icons/screenshots only, so the text lever to iterate first
is **promotional text** (updatable without a release), then the keyword field
with each version. Localised App Store listings (the app ships 8 languages)
are the same untapped lever as on Play.
