# Play Store listing copy

The **text** half of the Main store listing: title, short description, full
description, and the keyword reasoning behind them. The Apple sibling — same
voice, Apple's indexing model — is [`APP_STORE_LISTING.md`](APP_STORE_LISTING.md).
The pipeline (what parses this file, what validates it, what is pasted where)
is in [`README.md`](README.md).

This file follows the listing pipeline proven on Scrubline
(`~/dev/Space/mobile/store/`): the fenced blocks below are the ONLY copies of
the live strings, `copy/build.py` parses and validates them, and every claim in
them is checked against the code before it ships. Never leave a stale string
inside a fence here.

Source constraints, all binding:

- **The non-affiliation disclaimer is policy armor, not copy.** RustHub's name,
  icon and every screen are about a Facepunch Studios trademark. Play's
  impersonation and misleading-claims policies are what the disclaimer answers,
  and it has survived review on the live listing — **never shorten or reword
  it.** It must keep saying that the app is independent and is not affiliated
  with, endorsed by, or supported by Facepunch Studios, and it is byte-identical
  on both stores (`copy/build.py` asserts this).
- **The "not a playable game" note is conversion armor, not filler.** "Rust
  Mobile" searchers arrive expecting a game (Level Infinite is shipping an
  actual licensed *Rust Mobile*); an install that expected a game is a 1-star
  review. The note stays near the top of the description on both stores.
- **No absolute delivery claims.** Never "never miss", "guaranteed", or a
  delivery percentage. Wipe alerts ride FCM plus whatever the OEM's battery
  manager decides; an absolute in a store field is a refund magnet and a
  Misleading Claims finding waiting to happen. The live 2026 description said
  "never miss" twice; this rewrite retires it.
- **Console claims stop where the console browser stops.** Until 2026-12-06
  there was no console server in the product and every console phrasing was
  cut. The app now lists Rust Console Edition servers (`ui/feature/console/`,
  `domain/model/ConsoleServer.kt`), so the listing names console — but only
  what that browser does: search and filters, server pages, and an alert
  *after* a detected wipe. Never a console player count (the source has none),
  a console map image, a "before the wipe" console alert, or the data source's
  name (mechanism constraint below). "Wiping soon" for console is built but
  hidden until forecasts exist; do not sell it until the tab shows itself.
- **No mechanism, only consequence.** Never name the upstream data providers or
  the scrape cadence — that is a build guide for a competitor. "Assembled from
  public sources and the game itself" carries the honesty without the map.
- **No third-party marks as keywords.** "Rust" itself is nominative use and
  covered by the disclaimer; "Rust+", "Facepunch" (outside the disclaimer),
  "Steam" (outside the literal SteamID feature description), "BattleMetrics"
  and vehicle-grade marks like map/creator names stay out of every field.
- **Play metadata policy** — no emoji, no ALL CAPS words (agency-style
  abbreviations CCTV/NPC/PC/BP excepted), no "best"/"#1"/"free" and no
  call-to-action in the **title**. The live description is emoji-headed
  throughout; this rewrite drops all of it.
- **Pro gating is disclosed where a gated feature is sold.** Free counts:
  1 scheduled raid (`schedule_raids_get_notified_and_track_targets_online_status`
  string), capped favourites and wipe notifications (server-enforced caps —
  never print a number for them, the cap is not ours to freeze in a listing).
  Presence alerts and raid start reminders are Pro
  (`benefit_raid_alarms_desc`). A sentence that sells a Pro behaviour without
  saying Pro is a 2.3.2-style honesty breach and gets cut.

---

## Title — 30 / 30 characters

```
RustHub: Rust Mobile Companion
```

**Incumbent, and it stays.** Measured against the store on 2026-08-30: this
title ranks **#2 for `rust companion`** on Play (behind only Facepunch's own
Rust+), and the brand line is established on the live listing since launch.
It carries `rust` (the head term, twice — brand + category), `companion`
(the category word Facepunch's own app taught the audience), and `mobile`.

**`mobile` is the one debatable token.** It buys the high-volume `rust mobile`
query — which is mostly people looking for a playable game. The description's
"not a playable game" note is what manages that misintent; the token stays
while the rank it participates in stays. If conversion-per-install ever needs
rescuing, this is the first token to spend differently:

```
RustHub: Rust Server Companion
```

30 / 30. Trades game-seeker volume for server intent (the product's actual #1
feature). Do not ship it blind — the incumbent has a measured rank and the
alternate has none. A Store Listing Experiment cannot test titles; a title
change is a live bet.

---

## Short description — 75 / 80 characters

```
Rust server browser & wipe alerts: maps, items, monuments, raid calculator.
```

Indexed, and it is the line under the title in search results. It names the
five things people actually type after "rust": `server browser`, `wipe`,
`maps`, `items`, `raid calculator` — each of them a screen the app really has,
no display verbs, no superlatives.

**Alternates, both measured:**

| Text | Chars | Trade |
|---|---|---|
| `Your mobile Rust companion: find servers, track wipes, craft & raid smarter!` | 76 | The live line. Warmer, but spends 27 chars on "Your mobile … smarter!" that index nothing |
| `Servers, wipes, raids, items, monuments and genes — the Rust companion app.` | 75 | Feature-sweep variant; `genes` is the only field that would carry it |

The live line is the incumbent; the recommended line above is the A-side for
the first **Store Listing Experiment** once install traffic exists — short
description is the cheapest field to test and the first one to.

---

## Full description — 3,908 / 4,000 characters

Google **does** index this field. Headers are Title Case on purpose: Play's
metadata policy treats excessive capitalisation as a violation, and the listing
renders in Google's typography anyway. No emoji — the live listing's
emoji headers went with this rewrite.

```text
RustHub is a companion app for the survival game Rust on PC and console: a server browser with wipe tracking, item and monument databases, a raid calculator, an electricity planner, a farming gene planner and a raid scheduler, together on your phone.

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

Look up an item mid-run: stats and attributes, crafting costs, research and tech tree costs, recycling yields, loot sources, where to find it, and mixing table recipes. The database is cached on your phone, so the answer is there even when your connection is not.

Raid Calculator

Open a wall, a door or any building block and see what it takes to get through: C4, rockets, explosive ammo, satchels and the rest.

Monuments, Puzzles And CCTV Codes

Monument pages cover the loot found there, keycard puzzle routes, NPC and enemy spawns, recyclers, mining and vending information, CCTV camera codes and a layout map, where the monument has them.

Base Electricity Planner

Lay out power, water and industrial circuits: solar panels, batteries, sprinklers, conveyors and furnaces. Simulate day and night to see what stays powered and where every item goes, or start from ready-made circuits such as a smelting line.

The Farming Gene Planner

Type in the gene strings from your planters (G, Y, H, W, X) and RustHub works out which clones to cross-breed toward your target — growth, yield or a balanced mix — with the odds shown before you spend seeds on a bad cycle.

Plan The Raid, Not Just The Fight

Schedule a raid and an alarm fires on your phone at the time you set. Add targets by their SteamID and check when they were last online. Three scheduled raids are free; RustHub Pro removes the cap.

RustHub Pro

Free gets everything above, with up to three scheduled raids, supported by ads — and you can switch ads off for a day at a time by watching a rewarded ad.

Pro removes the ads and unlocks the raid tools: unlimited scheduled raids, a reminder the moment a raid starts, and alerts when a tracked player comes online or goes offline. Following servers, wipe alerts and the force wipe countdown are free and stay free. Monthly, yearly, or a one-time lifetime purchase.

No sign-up is needed to browse. A free account syncs favourites, notifications and raids across devices, and you can delete it from inside the app at any time.
```

### What was kept out, and why

- **"Never miss a wipe" / "Never miss the perfect raid window".** Both were in
  the live description. Delivery of a push notification is not this app's to
  promise — see the constraint at the top. "Choose the notifications you want"
  and "an alarm fires on your phone at the time you set" describe what the
  product does control.
- **"PC and Console players" / "Rust Mobile & PC Servers".** Cut on
  2026-08-30 when no console servers existed; console returned on 2026-12-06
  as its own section with its own ledger rows (see constraints). The "Rust Mobile" phrasing
  was keyword bait for a game this is not; the not-a-game note earns that
  traffic honestly or not at all.
- **"The ultimate mobile companion" / "100% Ad-free" / "Raid Like a PRO!" /
  "dominate your next wipe".** Superlatives and percentages read as noise to a
  player and as flags to a policy reviewer. "Ad-free" carries the same fact
  without the number.
- **Emoji.** The live description used them as section headers. Play's own
  typography renders them inconsistently, the metadata policy side-eyes them,
  and the Apple sibling cannot use them — one voice, plain headers.
- **Prices.** They are localised by Play's own IAP display directly under the
  description; a stale number in indexed prose buys nothing.
- **Any count of servers, items or monuments.** A number in a store field is a
  claim someone will check against a database that has moved on.
- **Provider names for the data.** Mechanism constraint — see the top of this
  file.
- **"Instant" push notifications.** The live listing's word. Nothing about FCM
  plus OEM battery managers is instant; "choose the notifications you want" is
  what is true.

### Claim ledger — what each shipped sentence stands on

| Claim | Evidence |
|---|---|
| Filters: region, country, map, difficulty, wipe schedule, group limit, official, modded; sort by last/next wipe | `domain/model/ServerQuery.kt` — `ranking, modded, playerCount, map, flag, region, groupLimit, difficulty, wipeSchedule, official, orders` (`Order.WIPE` / `Order.NEXT_WIPE`) |
| Difficulty names: vanilla, softcore, hardcore, primitive | `domain/model/Difficulty.kt` |
| One alert before a followed server's next wipe, plus the monthly force-wipe reminder | **Verify on the SERVER, not the client.** thedome `domain/notification/NotificationType.kt` has one per-server wipe value, `Wipe`; `SendNotificationsUseCase.notifySubscribersIfDue` reads `details.rustNextWipe` and sends exactly that. The client enum still carries a dead `MapWipe` the server never emits — citing it is what let this listing claim map and full wipes as separate alerts, which was false. Force wipe stays a topic broadcast carrying "how long is left". |
| Blueprint wipes shown in the schedule | `domain/model/WipeType.kt` — `MAP, FULL, BP` |
| Server page: current map, wipe times, connection details, copy/share | `ServerDetailsScreen.kt`, `ServerInfo.mapImage`, `ClipboardHandler`/`ShareHandler` actuals |
| Item pages: attributes, crafting, research/tech tree, recycling, loot, where to find, mixing table | `ItemDetailsPageUi.{Attributes, Crafting, Looting, Recycling, TableRecipe, WhereToFind, Contents}` + `TechTreeCostDto`, `ResearchTableCostDto` |
| Raid calculator: explosives to break a building block | `ItemDetailsPageUi.Raiding` + `RaidingDto`, rendered by `RaidingContent` in `ItemDetailsScreen.kt` |
| Monument pages: loot, puzzles, spawns, recyclers, mining, vending, CCTV, map | `MonumentDetails` sub-pages (attributes, spawns, renting, npcs, vending, cctv, usable entities, mining, puzzles, map) — CLAUDE.md §4 block 5 |
| Electricity planner: power, water and industrial circuits (solar, batteries, sprinklers, conveyors, furnaces), a day-and-night simulation of what stays powered and where items go, ready-made circuits incl. a smelting line | `ui/feature/electricity/`, `data/electricity/engine/` (`Simulation`, `IndustrialConveyor`, `industrial/Oven.kt`), `presentation/features/electricity/circuits/ElectricityCircuits.kt` (`smelt_furnaces`, `loot_sorter`) |
| Gene planner: G/Y/H/W/X strings, cross-breed plan, odds, target choice | `FarmingCalculator` destination, `GeneComponents.kt`, `PlanterGrid.kt` |
| Raid alarm fires at the set time | `AlarmScheduler` actual (exact alarms on Android) |
| Targets by SteamID, last-online | Steam user search + presence timeline (CLAUDE.md §4 block 6, `FetchSteamPresenceUseCase`) |
| Three raids free; Pro = unlimited + start reminders + presence alerts | `FreeTierLimits.RAIDS = 3`, matching Heroku `RAIDS_LIMIT=3` on thedome — **the caps are config, not code defaults, so read `heroku config -a thedome` before trusting a constant.** Strings: `benefit_raid_planner_*`, `benefit_raid_alarms_*`, `raids_free_limit_reached` |
| Pro: no ads, unlimited raids, raid-start reminders, presence alerts | `no_ads_desc`, `benefit_raid_planner_*`, `benefit_raid_alarms_*`, `benefit_presence_alerts_*`. **Pro no longer lifts the favourite or notification caps** — both are 100 for everyone (`FreeTierLimits`, Heroku `FAVOURITES_LIMIT`/`SUBSCRIPTIONS_LIMIT`), so advertising them as Pro benefits was false. `subscription_free_note` is the in-app wording this mirrors. |
| Rewarded ad removes ads for 24 hours | `RewardedAdManager.AD_FREE_DURATION_MS = 24 * 60 * 60 * 1000L` (was 3 days); strings `remove_ads_for_duration`, `remove_ads_dialog_body` |
| Plans: monthly, yearly, lifetime one-time | `SubscriptionPlan.kt` — `MONTHLY/YEARLY ("rusthub_pro")`, `LIFETIME ("pro_lifetime", INAPP)` |
| Works without sign-up; account syncs; deletable in-app | anonymous-account strings (`anonymous_favourite_limit_reached`), `DeleteAccount` destination |
| Offline cache | Room + DataStore offline-first architecture (CLAUDE.md §1) |
| Console browser: official + community Rust Console Edition servers; region, platform (PlayStation/Xbox/crossplay), group limit, PvE filters; latest wipe first | `ui/feature/console/ServerPlatformSwitch.kt` (PC/Console switch), `ConsoleQuery` + `ConsolePlatform { PSN, XBL, CROSSPLAY }` in `domain/model/ConsoleServer.kt`; thedome `ConsoleOrder.DEFAULT` sorts `lastWipeAt` descending |
| Console server page: seed, world size, rates, monuments | `ConsoleServer.{seed, worldSize, gatherRate, lootRate, stackRate, monuments}`, `ConsoleServerDetailsScreen.kt` |
| Follow a console server → alert after a detected wipe | thedome console fetch records `lastWipeAt` on a seed/world-size change and alerts followers; string `console_following_detected_wipe` |

---

## Keyword coverage

| Term | Where it lands | Why it matters |
|---|---|---|
| rust companion | title, lede | The category word; measured rank #2 on Play 2026-08-30 |
| rust servers / server browser | short description, lede, body ×4 | The product's #1 feature and the competitor vocabulary (`RustDroid`, `Rust+`) |
| wipe / wipe alerts / wipe schedule / force wipe | short description, body ×8 | The audience's own word — a Rust player's calendar runs on wipes |
| raid calculator | short description, header, body | Head term with dedicated competitor apps (`Rust Raid Toolkit`, `Raidboi`) |
| rust items / item database | short description, header, body | Lookup intent |
| monuments / puzzles / CCTV codes | short description, header, body | Zero-competition long tail; CCTV codes is a chronically searched Rust fact |
| gene / farming / genes calculator | header, body | Dedicated-tool intent, few mobile competitors |
| raid scheduler / SteamID | body | Unique feature — no competitor schedules raids |
| rust map | body ×3 | High-volume; satisfied by the server map + monument maps |
| rust console servers / Rust Console Edition | lede, header, body | Since 2026-12-06 the console browser is real; console players search the edition's own name |

Not covered on purpose: `rust+`, `facepunch` (marks — disclaimer only),
`battlemetrics` (mechanism + mark), `skins` /
`trading` / `gambling` (features this app does not have and will not fake —
that traffic converts to uninstalls and policy risk).

### Measured 2026-08-30 — what was actually checked

- Play search `rust companion` (store front, PL storefront, EN): RustHub #2
  behind Rust+. Competitors on the page: `Rust Raid Toolkit`, `Ruster: Rust
  Guide Companion`, `Raidboi-1129: Rust Calculator`, `RustDroid: Rust Server
  Admin`.
- App Store search API `rust companion` (US): Rust+ (Utilities, 3.9★/1,233),
  `Rust Raid Toolkit` (4.7★/25), `Rust Notifications` (2.9★/20), `Help for
  Rust` (Reference), `Rust Admin Tool` — third-party apps carry "Rust" in
  App Store names today, which is the precedent the Apple listing leans on.
- No search-volume or difficulty figures — that needs a paid ASO tool
  (AppTweak/Sensor Tower). Everything above is category structure and
  competitor metadata, not measured demand. First measurable lever: a Store
  Listing Experiment on the short description.

---

## What's New — 358 / 500 characters

Play allows editing this per release. Never carry a claim the release does not
ship; never carry a number the board will outgrow. First-release-of-this-copy
version:

```text
• The server list now opens on the top 500 servers, latest wipe first. You can change that in the filters.
• The number on the filter button counts the top 500 too.
• New welcome screen with a short tour of the app. You can start without an account.
• Errors say what went wrong, and signing in can be cancelled.
• Fixed: a few server flags were drawn wrong.
```

---

## What could not be assessed here

- **Localised listings.** The app ships in 8 languages; the listing ships in
  English. Play indexes each locale separately — translating the short and full
  description into de/es/fr/pl/pt/ru/uk is the single largest untapped ASO
  lever this listing has, and the app's own translators (moko locales) already
  set the vocabulary. Do it after the EN copy stabilises.
- **Category.** The live listing sits in **Tools**, and Play's "Similar apps"
  rail shows Stripe, Pumble and Zoom — B2B utilities, worthless placement.
  Facepunch's Rust+ also sits in Tools, so the category is defensible; if the
  rail still looks like that in a month, test **Entertainment**.
- **Graphics.** Icon, feature graphic and screenshots are out of scope of this
  text pass — see `README.md` for the asset pipeline to build next.
