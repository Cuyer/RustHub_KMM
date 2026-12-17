# Store screenshots on mock data — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Scripted, deterministic store screenshots (incl. electricity + farming) from the
real app on a local mock API, composed into legible store frames.

**Architecture:** Python stdlib mock API serves recorded fixtures + CDN images; a debug
"screenshot build" points at it; speedrun flows drive the app and take raw frames;
`compose.py` renders upload frames; `validate.py` gates them.

**Tech Stack:** Python 3 stdlib, speedrun 0.4.x (Maestro flow YAML), Gradle/AGP, Xcode,
Pillow, Compose Multiplatform (app side).

**Spec:** `docs/superpowers/specs/2026-12-16-store-screenshots-mock-design.md`

## Global Constraints

- Release builds unchanged: mock base URL only when `RUSTHUB_SCREENSHOT_BASE_URL` (Android)
  / `RUSTHUB_BASE_URL` (iOS) is passed at build time.
- Mock base URL: `http://127.0.0.1:8787/` on both platforms (Android via `adb reverse`).
- App Check: `RUSTHUB_APPCHECK_BYPASS_TOKEN=mock` for screenshot builds.
- Play max 8 frames: 01 servers, 02 electricity, 03 farming, 04 server-details,
  05 item-details, 06 monument-details, 07 raids, 08 items.
- Captions: no superlatives, percentages, CTAs or third-party marks (manifest policy).
- No real third-party server names in fixtures.
- Code style: 4-space indent, lines ≤ 100 chars; user-visible strings in shared code via
  `SharedRes` (demo plan names count as data, like `DemoPlans.STRESS_PLAN_NAME`).

## Review Focus

- Unmatched request in mock → logged `MISS <method> <path>` and 404 JSON, never a hang.
- Relative times: `{"$now": "-3d"}` offsets resolve per request, so a long run stays stable.
- CDN image referenced by a fixture but not recorded → `record.py` reports it, mock 404s.
- Seed must never run for a real user: gated by `isAutomatedRun()` and an empty plan list.
- Frame is the wrong screen (dialog, keyboard, toast) → `validate.py` OCR contract fails.

---

### Task 1: Mock API + recorder

**Files:**
- Create: `store/screenshots/mock/server.py`, `store/screenshots/mock/record.py`,
  `store/screenshots/mock/fixtures/*.json`, `store/screenshots/mock/cdn/*`

**Interfaces:**
- Produces: `python3 mock/server.py --port 8787` (logs `MISS` lines);
  `python3 mock/record.py` (writes fixtures + cdn, prints missing images).

- [ ] Recorder pulls `items?…`, `items/details?…`, `monuments?…`, `items/io`,
  `filters/options`, `config/limits` (language `en`) and every `cdn.rusthub.me` URL found.
- [ ] Hand-author `servers.json` (12 fictional servers, offsets for wipes).
- [ ] Server: synthesise `auth/*` (JWT exp +10y, `subscribed: true`), `me`, `raids`,
  `favourites/*`, `fcm/installation`, `steam/*`, `subscriptions/*`; rewrite CDN host
  to `http://<Host>/cdn/`; resolve `$now` offsets.
- [ ] Verify: `curl 127.0.0.1:8787/items/io | head`, `curl -X POST …/auth/anonymous`.

### Task 2: Screenshot build

**Files:**
- Modify: `androidApp/build.gradle.kts` (debug: base URL + debug signing when property set)
- Create: `androidApp/src/debug/res/xml/network_security_config.xml` (cleartext localhost)
- Modify: `iosApp/iosApp/Info.plist` (`NSAllowsLocalNetworking`)

- [ ] Verify: `./gradlew :androidApp:assembleProductionDebug -PRUSTHUB_SCREENSHOT_BASE_URL=…`
  installs and lists mock servers.

### Task 3: Electricity demo seed

**Files:**
- Modify: `presentation/features/electricity/plans/DemoPlans.kt`
  (`fun showcasePlan(catalog, id, nowMs, name): ElectricityPlan`)
- Modify: `ElectricityPlansAction.kt` (`data object SeedDemoPlans`),
  `ElectricityPlansViewModel.kt`, `ui/feature/electricity/ElectricityPlansScreen.kt`

- [ ] Screen sends `SeedDemoPlans` when `isAutomatedRun() && plansLoaded && plans.isEmpty()
  && catalog == READY`; VM creates one plan via `createPlan` + `savePlan`.
- [ ] Verify on device: plan list shows the demo plan; editor shows a wired circuit.

### Task 4: speedrun flows + shoot.sh

**Files:**
- Create: `store/screenshots/flows/_setup.yaml`, `flows/<frame>.yaml` (one per frame),
  `store/screenshots/shoot.sh`

- [ ] `shoot.sh --platform android|ios --set <set>`: starts mock, `adb reverse`, sets
  automation flags, demo status bar, dark mode, runs flows to `raw/<set>/`.
- [ ] Farming flow types clone genes into the raw input and runs Calculate.
- [ ] Verify: all 8 raw frames exist, none duplicate (md5).

### Task 5: Frame design

**Files:**
- Modify: `store/screenshots/compose.py`, `manifest.py` (+ `manifest.json`),
  `captions.json` (new `electricity` template in 8 locales), `validate.py` if geometry rules change

- [ ] Render 2–3 variants on real raw frames; user picks; finalise.
- [ ] Verify: `python3 compose.py && python3 validate.py` → 0 failures.

### Task 6: Full capture

- [ ] Shoot all five sets, compose all locales, validate, review frames by eye.
