# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

One Material 3 Expressive UI, built once in Compose Multiplatform, ships to
both Android and iOS. Confirmed 2026-09-13: future design work is Android-led.
iPhone and iPad are shipped device classes that get verified, but there is no
per-OS design language; iOS deltas are limited to what App Store policy
requires (StoreKit review prompt, App Store cancellation-path copy).

## Users

**Primary (confirmed):** people who play Rust, Facepunch Studios' PC survival
game, using their phone *between sessions*: pick a server worth the next wipe,
follow it for wipe alerts, schedule raids and track targets. The solo player
is the default persona.

**Second job (confirmed):** quick lookups mid-run while the game runs on the
PC: item stats, crafting and recycling, the raid calculator, monument puzzles
and CCTV codes, gene planning from the planters.

**Audience facts:** eight languages (English, German, Spanish, French, Polish,
Portuguese, Russian, Ukrainian). The Russian-speaking audience is real: VK ID
sign-in exists and the Cyrillic query `раст` is among the top search terms
(owner data, 2026-08-30).

**Not the user:** someone looking for a playable mobile Rust game (a licensed
*Rust Mobile* exists and pulls that traffic), and console players (the browser
lists PC servers only).

## Product Purpose

RustHub is an independent companion and server-tracking utility for Rust on
PC: a server browser with wipe tracking, item and monument databases, a raid
calculator, a farming gene planner and a raid scheduler. It is not a game.

**Success (confirmed 2026-09-13), all four matter:**

1. Retention on the wipe cycle: people come back every wipe via followed
   servers, alerts, the force-wipe countdown and the widget.
2. Pro conversion and revenue (monthly, yearly, lifetime), plus ads revenue
   from the free tier.
3. Ratings and store rank for `rust companion` on both stores.
4. iOS parity with Android now that iOS is live on the App Store.

## Positioning

- **The between-sessions loop.** Rust+ (Facepunch's own app) owns the
  in-session loop: server pairing, smart alarms, teammate map. Raid
  calculators are commoditized. Wipe tracking is served by websites. RustHub
  is the app for *where do I play next wipe, who am I raiding, and when*.
- **Raid scheduling with Steam presence.** Targets by SteamID, last-online
  timeline, alerts when a tracked player comes online or goes offline. No
  competitor scheduled raids at the last scan (docs/plan-retention-tier0-tier1.md,
  2026-07-27).
- **Follow is the alert.** Following a server is one tap from the list and it
  *is* the wipe alert; there is no second switch. A followed server with no
  known schedule keeps being watched and alerts once one appears.
- **Reference that works offline.** Item and monument databases are cached on
  the device, so a mid-run answer does not depend on the connection.
- **Measured standing:** Play rank #2 for `rust companion` (2026-08-30),
  behind only Rust+. Store title is an established brand line.

## Operating Context

- **Where it is used:** phone or tablet in hand while the PC runs the game, or
  away from the PC between sessions. iPhone and iPad on iOS; phones and 7"/10"
  tablets on Android (store screenshots exist for all five classes).
- **The clock:** weekly server wipes and the monthly force wipe on the first
  Thursday. Engagement is periodic and predictable; force-wipe week is the
  natural campaign moment ("A fresh wipe is a fresh start").
- **Rituals and inputs:** the queue pops; boom farmed all wipe spent on the
  right wall; gene strings read off planters (G, Y, H, W, X) and typed on a
  five-key gene pad; SteamIDs for raid targets; server addresses copied or
  shared to the team in one tap.
- **Notifications:** wipe alerts and the force-wipe reminder via push (FCM on
  Android; APNs/FCM registration on iOS); raid alarms as exact alarms on
  Android and a local reminder on iOS; Pro presence alerts. Push rides OEM
  battery managers, so delivery is never promised.
- **Beyond the app:** an Android home-screen widget with the force-wipe
  countdown (Glance); `rusthub://` deep links on both platforms; the website
  at https://rusthub.me hosts privacy, terms, changelog, e-mail confirmation
  and password change (React Router on Cloudflare,
  ~/AndroidStudioProjects/rusthub-website); the backend `thedome`
  (Ktor/MongoDB, ~/Development/thedome) at api.rusthub.me.
- **Accounts:** no sign-up needed to browse. Guest (temporary, expiring)
  account, e-mail/password, Google, Apple, VK ID. A free account syncs
  favourites, notifications and raids across devices and can be deleted
  in-app.
- **Monetization plumbing:** AdMob banners and interstitials on the free tier
  with UMP consent; a rewarded ad switches ads off for 24 hours; the farming
  planner shows a frequency-capped interstitial when a calculation completes.
  RevenueCat on both platforms; the backend is the single source of truth for
  Pro entitlement. Store review prompts: Play In-App Review on Android,
  StoreKit on iOS, credited when a details screen is left.
- **Store presence:** `store/` holds the canonical listing copy with a claim
  ledger and policy gates (`store/copy/build.py`), per-locale listings, and
  the screenshot and feature-graphic pipelines. Play category is Tools.

## Capabilities and Constraints

**Shipped features.** Five bottom tabs: Servers, Items, Monuments, Raids,
Farming. Settings is a top-level destination reached from the top-bar gear.

- *Servers:* search and filter by region, country, map type, difficulty
  (vanilla, softcore, hardcore, primitive), wipe schedule, group limit,
  official or community, modded; sort by last or next wipe. Server page: map,
  wipe schedule (map, full, BP), player count, connection details, copy and
  share. Follow = wipe alert; force-wipe reminder for everyone.
- *Items:* attributes, crafting, research and tech-tree costs, recycling,
  loot sources, where to find, mixing-table recipes; raid calculator per
  building block (C4, rockets, explosive ammo, satchels and the rest).
- *Monuments:* ten sub-pages: attributes, spawns, renting, NPCs, vending
  machines, CCTV codes, usable entities, mining, puzzles, map.
- *Raids:* schedule a raid with an alarm; targets by SteamID with last-online
  presence timeline. Free: three scheduled raids. Pro: unlimited raids, a
  reminder the moment a raid starts, presence online/offline alerts.
- *Farming:* gene planner; branch-and-bound solver to a target composition
  (growth, yield or balanced), step-by-step planter plan with odds. Free,
  fully offline, no backend (docs/farming-calculator.md).
- *Settings:* theme (light, dark, system; dynamic color on Android 12+),
  language, account (change password, delete), Pro, about, privacy, terms.
- *Onboarding and auth:* get started as guest or with an account; confirm
  e-mail, reset password, upgrade a guest account.
- *RustHub Pro:* monthly and yearly (`rusthub_pro`) and a one-time lifetime
  purchase (`pro_lifetime`). Pro removes ads and unlocks the raid tools.
  Following servers, wipe alerts and the force-wipe countdown are free and
  stay free.

**Caps are server config, not product facts to print.** Raids: 3 free
(`FreeTierLimits`, mirrored by backend config; read the backend before
trusting a constant). Favourites and wipe notifications: capped for everyone,
not a Pro benefit; never print the number in copy. Guest accounts have lower
caps and cannot use raid reminders or presence alerts.

**Technical constraints.**

- Kotlin Multiplatform. The entire UI is Compose Multiplatform (Material 3
  Expressive, Navigation 3, `NavigationSuiteScaffold`) in
  `shared/src/commonMain/kotlin/pl/cuyer/rusthub/ui/`; the Swift app is a host
  shell (Firebase, bridges, one Compose view controller). CLAUDE.md §4 and
  §10 predate this port and still describe SwiftUI stubs.
- Android production, min SDK 30. iOS 16+, iPhone and iPad, live on the App
  Store (confirmed 2026-09-13). Window size classes drive navigation and
  several screens.
- Offline-first: Room and DataStore cache; Ktor to api.rusthub.me with
  Firebase App Check attestation (separate debug tokens per platform).
- Ads cannot be unified: next-gen ads SDK on Android, classic GMA on iOS,
  banner slot via expect/actual.
- All user-visible copy comes from moko `SharedRes`, literal UTF-8 with no
  `\u` escapes, in all eight locales.
- Performance is actively managed: baseline profiles, macrobenchmarks,
  Compose stability config. OS reduce-motion is respected.

**Terminology (the product's own vocabulary).** wipe, map wipe, full wipe, BP
(blueprint) wipe, force wipe; follow a server (the alert); favourites (British
spelling in-app); raid, target, SteamID, presence (online/offline); monument,
puzzle, keycard, CCTV code, recycler, vending machine, NPC; gene, clone,
planter, crossbreed, god clone, G/Y/H/W/X; boom, C4, rockets, satchels; Pro
(the product name; "Premium" survives only as a legacy string); guest or
temporary account; the queue pops.

**Undecided.**

- Play category: Tools today; Entertainment proposed as a test if the
  "Similar apps" rail stays B2B (store/LISTING.md). Not decided.
- Store title: `RustHub: Rust Mobile Companion` stays while its measured rank
  holds; `RustHub: Rust Server Companion` is the named alternate. A title
  change is a live bet, not an experiment.
- Dynamic type / font scaling has no explicit handling policy yet.

## Brand Commitments

- **Name:** RustHub, never translated (`app_name` is non-translatable). Store
  title on both stores: `RustHub: Rust Mobile Companion`.
- **The non-affiliation disclaimer is policy armor, binding and
  byte-identical on both stores; never shorten or reword it:** "RustHub is an
  independent companion app and is not affiliated with, endorsed by, or
  supported by Facepunch Studios. Rust is a trademark of Facepunch Studios."
  In-app: `disclaimer_facepunch`. The "not a playable game" note stays near
  the top of both store descriptions.
- **Voice, as shipped and gated by `store/copy/build.py`:** plain, in the
  player's vocabulary, consequence over mechanism. No superlatives, no emoji,
  no absolute delivery claims ("never miss", "instant", "guaranteed"), no
  counts of servers, items or monuments, no prices in prose, no upstream data
  provider names. Only nominative "Rust": no Rust+, no Facepunch outside the
  disclaimer, no Steam outside the literal "SteamID", no BattleMetrics. No
  "Android" or "Google Play" in Apple metadata. Pro gating is disclosed
  wherever a gated behaviour is sold.
- **Existing assets (paths, not a visual direction):** logo
  `shared/src/commonMain/moko-resources/images/icons/rusthub_logo.svg` and
  notification icon beside it; app icon set under `images/app_icon`; the
  Kanit font family (thin to black) under `moko-resources/fonts`; country
  flag SVGs under `images/flags`; illustrations under `images/ilustrations`
  (Pro, no-ads, not-found, unlimited-raids/alarms/favourites/notifications,
  support-development, legend); per-locale feature graphics under
  `store/feature-graphic/`.

## Evidence on Hand

- Canonical store copy with a claim ledger tying every sentence to code:
  `store/LISTING.md`, `store/APP_STORE_LISTING.md`, generated bodies in
  `store/copy/`, per-locale sources in `store/locales/`.
- Screenshot pipeline for five device classes (`store/screenshots/upload/`,
  `fastlane/screenshots/<locale>/`); drivers raise `rusthub_skip_consent` to
  seed demo raids and suppress consent.
- Measured store facts (2026-08-30): Play rank #2 for `rust companion`; the
  competitor set on that page (Rust Raid Toolkit, Ruster, Raidboi, RustDroid;
  on Apple: Rust+, Rust Raid Toolkit, Rust Notifications, Help for Rust, Rust
  Admin Tool). Owner search data: `Rust`, `Rust Mobile`, `раст` lead. No
  search-volume or difficulty figures exist.
- Competitive scan in `docs/plan-retention-tier0-tier1.md` (Rust+, RUSTalyzer,
  XGamingServer wipe tracker, RustKit).
- Legal pages: https://rusthub.me/privacy and https://rusthub.me/terms (behind
  Cloudflare bot protection; verify in a real browser, not curl).
- **Absences future work must not fabricate:** no testimonials, case studies
  or press; no install or user counts; no server, item or monument counts; no
  delivery percentages; no prices in prose. Store ratings exist but no figure
  is recorded here; read the consoles before citing one.

## Product Principles

1. **The wipe cycle is the product's clock.** Every surface should know when
   the next wipe and the force wipe are, and make the return trip worth it.
2. **Honest in the player's words.** Claim only what the product controls
   ("before the next wipe", "at the time you set"), in the vocabulary players
   use, with the disclaimer intact.
3. **Free stays useful; Pro sells raid tools and quiet.** Browsing, following,
   wipe alerts and the reference databases stay free; Pro removes ads and
   lifts the raid caps, and the gate is disclosed wherever it is sold.
4. **Answer mid-run in one tap, offline.** A lookup during play must not wait
   on the network or a sign-in.
5. **One UI, both stores' rules.** A single Compose Multiplatform tree ships
   to Android and iOS; per-OS differences are what store policy requires,
   never a second design language.

## Accessibility & Inclusion

No formal standard has been adopted. Practice to preserve in the shipped UI:
OS reduce-motion is honoured on both platforms (`prefersReducedMotion`);
interactive and image elements carry content descriptions and semantics;
light, dark and system themes; the 24-hour clock preference; eight locales
including two Cyrillic-script ones. Font scaling behaviour is an open item
(see Undecided).
