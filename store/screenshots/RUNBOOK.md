# RustHub store screenshots — runbook

## Current pipeline (2026-12-16): mock API, speedrun, direct screens

Every frame is shot from a debug "screenshot build" that talks to a local mock
API, on the same data every run, in each store language. No sign-in, no App
Check, no live backend, and no taps: the app opens each frame's screen itself.

| Set | Slot | Raw | Shot on |
|---|---|---|---|
| phone | 1080×1920 | raw/phone | RustHub_Shots_Phone AVD (wm 1080x1920, 420 dpi) |
| tablet-7in | 1200×1920 | raw/tablet | RustHub_Shots_Tablet AVD (wm 1600x2560, 240 dpi) |
| tablet-10in | 1600×2560 | raw/tablet | same raw as 7-in; compose.py fits it |
| ios-phone | 1320×2868 | raw/ios-phone | "RustHub iPhone 17 Pro Max" simulator |
| ios-tablet | 2064×2752 | raw/ios-tablet | "RustHub iPad Pro 13" simulator |

Frames, in store order: 01 servers, 02 electricity, 03 farming,
04 server details, 05 item details, 06 monument details, 07 raids, 08 items.
Locales: en, pl, de, fr, es, pt, ru, uk (captions.json; raw/<set>/<locale>/).

### Run it

```bash
cd store/screenshots
python3 mock/server.py --record &        # :8787; --record fetches missing public fixtures
# Android screenshot build: debug-signed, base URL = the mock, App Check bypassed
(cd ../.. && ./gradlew :androidApp:assembleProductionDebug \
    -PRUSTHUB_SCREENSHOT_BASE_URL=http://127.0.0.1:8787/ -PRUSTHUB_APPCHECK_BYPASS_TOKEN=mock)
# iOS screenshot build for the simulator
(cd ../.. && RUSTHUB_BASE_URL=http://127.0.0.1:8787/ RUSTHUB_APPCHECK_BYPASS_TOKEN=mock \
    xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
    -sdk iphonesimulator -derivedDataPath <dd> build)
APK=../../androidApp/build/outputs/apk/production/debug/androidApp-production-debug.apk
python3 shoot.py android --set phone  --serial emulator-5554 --apk $APK
python3 shoot.py android --set tablet --serial emulator-5556 --apk $APK
python3 shoot.py ios --set ios-phone  --device "RustHub iPhone 17 Pro Max" --app <dd>/Build/Products/Debug-iphonesimulator/iosApp.app
python3 shoot.py ios --set ios-tablet --device "RustHub iPad Pro 13" --app <same .app>
python3 manifest.py                      # captions and layout -> manifest.json
for l in en pl de fr es pt ru uk; do python3 compose.py --locale $l; done   # -> upload/
for l in en pl de fr es pt ru uk; do python3 validate.py --locale $l; done
```

Another local server on 8787 (a gateway, say) would answer as the mock: export
`RUSTHUB_SHOTS_PORT=8797` for shoot.py and build the app with that port in
`RUSTHUB_SCREENSHOT_BASE_URL` / `RUSTHUB_BASE_URL`.

`shoot.py --locales en,pl` shoots a subset, `--only 03-farming` re-shoots
frames, `--record` lets the mock fetch a fixture it lacks (items, item details,
monuments, CDN images) from production and keep it under `mock/fixtures/recorded`.
Without `--record` the run is fully offline once the fixtures exist.

shoot.py drives Android only on a `RustHub_Shots_*` emulator (it uninstalls the
app, resizes the screen and turns off network validation), never a phone on USB,
and puts the screen setting and size back when it ends. compose.py deletes any
png in an output folder the manifest does not name, since the publishers upload
every png there. validate.py reads OCR loosely enough for Vision's slips (a
split word, one misread letter in text of 12 letters or more, a placeholder the
UI cut with an ellipsis) and exactly for anything shorter.

### The data

* `mock/fixtures/servers.json`: the real top official servers, imported from a
  thedome Mongo export by `mock/import_servers.py --count 25` (banners and maps
  copied into `mock/cdn/`). Times are `{"$now": ...}` offsets, so wipes stay
  "in 22 days" whenever you shoot. The first two are favourites, the first one
  subscribed.
* `mock/fixtures/raids.json`: three raids, names and descriptions in all eight
  languages (`{"$i18n": ...}`, picked by the request's Accept-Language).
* Items, item details, monuments and the industrial storage lists (`items/storage`, the
  planner's boxes and furnaces) are recorded from production per language.
  Polish item and monument text comes back in English: the backend maps pl to
  en, which is what the real app shows too.
* The electricity plan and the farming clones are seeded by the app itself
  under the automation flag (`ElectricityPlansViewModel.seedDemoPlan`,
  `FarmingViewModel.seedDemoClones`). The plan's name is a string resource
  (`electricity_showcase_plan_name`), so each locale shows its own; that is why
  shoot.py installs the app fresh per locale.

### How a frame opens its screen

shoot.py writes the frame's screen into the automation settings before each
flow (`rusthub_screen`: `settings put system` on Android, `defaults write
pl.cuyer.rusthub.ios` on iOS; values in `SCREENS`). Under the automation flag
`AutomationScreenEffect` (shared, `ui/navigation/AutomationScreen.kt`) signs in
as a guest on the mock when the app starts at onboarding, then navigates
straight to that screen. The electricity plans list opens the showcase plan,
and farming scrolls its plan to the top. A flow only launches the app, waits for
the screen's content and takes the screenshot.

### Traps this pipeline hit

1. **Android's first launch after install clears the per-app language.**
   AppCompat's `autoStoreLocales` pushes its empty store to the framework, so a
   language set before that launch is gone and the frames come out in English.
   shoot.py launches the app once, clears its data (`pm clear`: that launch
   signed in and synced catalogues in the system language), then sets the
   language and checks it took.
2. **The iOS notification sheet covers frames.** The raid alarms ask for
   permission. speedrun's `launchApp: permissions: notifications: allow` allows
   it by its English text, so shoot.py keeps the simulator's system language
   en-US (rebooting it once if needed); the app's language is set separately.
3. **iOS keeps animations on** (speedrun turns them off only on Android). A
   frame taken on "root visible" caught the push half-way or a loading
   skeleton. The flows wait for loaded content: the editor's clock, the item's
   short name, the monument's name, a raid row, the list rows gone.
4. **Corporate TLS inspection breaks `--record`** (CERTIFICATE_VERIFY_FAILED).
   Wait for it to pass; never turn certificate checks off. Recorded fixtures
   replay without the network.
5. **speedrun refuses a test while a `speedrun session` holds the device.**
   `speedrun session stop` first.
6. **An Android emulator behind TLS inspection loses its validated network.**
   The app takes a network for up only once Android validated it, so it went
   offline: an offline banner over the lists, no monument details. shoot.py
   sets `captive_portal_mode 0` on the emulator (no validation probe, every
   network validated), reconnects and waits for VALIDATED.
7. **A list refreshing on open shows its loading indicator**, and on iOS it
   keeps moving, so `waitForAnimationToEnd` timed out with it in the frame.
   `AppPullToRefreshBox` tags the indicator `pull_refresh_indicator` while it
   refreshes; every flow waits for it to go.

## Legacy drivers (capture_android.py / capture_ios.py, 2026-08-31)

The first pass, below, drove the production app on a signed-in account by OCR
and taps. It is kept for reference; the pipeline above replaces it.

First full pass 2026-08-31, overnight. All five sets captured, composed and
validated (`861 checks, 0 failures`): Play phone / 7-in / 10-in, App Store
iPhone 6.9" / iPad 13". Modeled on the Scrubline harness
(`~/dev/Space/mobile/store/screenshots`); its RUNBOOK traps are baked into
these drivers as refusals, and the pass added RustHub-specific ones below.

| Set | Slot | Frames | Captured from |
|---|---|---|---|
| phone | 1080×1920 | 8 | Pixel_9_Pro AVD, prod Play build, rusthub_night3 |
| tablet-7in | 1200×1920 | 8 | Pixel_Tablet AVD, prod-debug APK, guest |
| tablet-10in | 1600×2560 | 8 | same, re-geometried |
| ios-phone | 1320×2868 | 7 | iPhone 16 Pro Max sim, debug build, guest |
| ios-tablet | 2064×2752 | 7 | iPad Pro 13" (M4) sim — two-pane + rail |

### Run it

```bash
cd store/screenshots
python3 manifest.py                                     # regenerate manifest.json
python3 capture_android.py --avd Pixel_10_Pro --slot phone       --out raw --setup
python3 capture_android.py --avd Pixel_Tablet --slot tablet-7in  --out raw --setup
python3 capture_android.py --avd Pixel_Tablet --slot tablet-10in --out raw
python3 capture_ios.py --device "iPhone 17 Pro Max"     --set ios-phone  --out raw --app <path>.app --setup
python3 capture_ios.py --device "iPad Pro 13-inch (M5)" --set ios-tablet --out raw --app <path>.app --setup
python3 compose.py                                      # captions + brand frame -> upload/
python3 validate.py                                     # geometry, captions, OCR contract
```

**Device names drift and the drivers fail closed.** The names above are the
ones installed as of 2026-08-31 evening; the first pass used `Pixel_9_Pro`,
`iPhone 16 Pro Max` and `iPad Pro 13-inch (M4)`, none of which still exist
locally. `capture_android.py` resolves the device by `ro.boot.qemu.avd_name`
and exits with *"no running emulator is X"* rather than shooting the wrong one
(trap 4), so a stale name costs you an error, not a bad set. Check
`emulator -list-avds` and `xcrun simctl list devices available` before a run
and substitute freely — the driver forces `wm size`/`wm density` per slot, so
the device's own resolution never reaches the frames.

**The app must already be installed; the drivers never install it.** `--setup`
only drives onboarding → consent → remove-ads. Install the build you want to
shoot first. A debug build needs App Check working or every list comes up empty
and the frames are worthless — bake in the backend bypass with
`-PRUSTHUB_APPCHECK_BYPASS_TOKEN=<thedome's APP_CHECK_BYPASS_TOKEN>`, which
needs nothing registered in the Firebase Console (see
`docs/baseline-profiles-runbook.md` §3 for the same trick).

`--only servers,items` re-shoots a subset. `--setup` = fresh install:
guest onboarding → UMP consent → rewarded remove-ads (so no test banner sits
in a frame). The Android driver refuses to touch a screen the app does not
own; the iOS driver is OCR-guided (Vision over simulator screenshots — what it
sees IS on screen) and relaunches the app if the tab bar stops being legible.

iOS `--app`: any built debug `iosApp.app` — `xcrun simctl get_app_container
<booted-udid> pl.cuyer.rusthub.ios app` hands you the one already installed.

### What the drivers switch on before launch

Both drivers raise the app's own automation flag before every launch
(`rusthub_skip_consent`: `settings put system` on Android, `simctl spawn
defaults write pl.cuyer.rusthub.ios` on iOS, read by `AutomationFlags` on each
platform) and clear `rusthub_automation_ads`. Under it the app shows no UMP or
ATT sheet, requests no ads (so no banner, no "Remove ads" row, and the rewarded
flow is skipped), shows no update or review prompt, and the raid scheduler
seeds three demo raids into an empty list (`RaidSchedulerAction.OnSeedDemoRaids`).
Frames are captured in dark mode unless `--light` is passed to the Android
driver; the iOS driver forces dark through `simctl ui appearance`.
The store review ask (Play In-App Review, StoreKit) is gated off under the
same flag; before that gate the StoreKit sheet landed on the monuments list
after the third details screen and the farming frame was shot through it.
The iOS driver also taps "Not Now" if it sees the sheet.

Simulator notes (2026-09-02): the iOS 17.5 "iPad Pro 13-inch (M4)" swallows
every idb tap, so the ios-tablet set runs on the iOS 18.0 twin; the driver
prefers the BOOTED device of a name. An app language override
(`AppleLanguages`, `RustHubLanguage` in the app's defaults domain) survives
`simctl uninstall`; the driver clears both before launch, since the iOS sets
must be English. A fresh install mints an unregistered App Check debug
token: export `RUSTHUB_APPCHECK_DEBUG_TOKEN_IOS=<registered token>` and the
driver hands it to the app as `FIRAAppCheckDebugToken`.

### RustHub-specific traps (each produced a green run with wrong frames)

1. **The review ask floats over details.** "Enjoying RustHub?" appeared over
   the first server-details frame after a few navigations. `settle()` answers
   "No, thanks" before every shot.
2. **The "All" chip is not a list row.** Every list opens with filter chips;
   the topmost-text heuristic tapped "All", re-filtered, pushed nothing — and
   the following `back()` walked out of the app from the home shell.
   `first_row()` starts below the "All" chip.
3. **"Search servers…" beats the Servers tab on substring match.** Tab taps
   match exact labels only, bounded to where the bar/rail actually is.
4. **Tablets swap the bottom bar for a left rail** (Android ≥ ~840dp width,
   iPad always). Tab lookup accepts both bands; anything that assumes a bottom
   bar silently no-ops on tablets.
5. **A row in the gesture-bar band swallows its tap.** Settings → Subscription
   sat at y≈0.9h; the tap navigated nowhere and the "paywall" frame was
   Settings again. `tap_text` scrolls a low target into the middle first.
6. **Subscription needs a confirmed email.** For an unconfirmed account the
   row no-ops by design (same client gate as favourites) — a guest or
   unconfirmed session cannot shoot the paywall. Use a confirmed account or
   drop the frame.
7. **The rewarded ad outlives its reward.** The reward lands at video end,
   but the end card (Flood-It!, GET) stays; a GET tap opens an invalid App
   Store URL and hands the run to Safari, and iOS then re-prompts "Sign in to
   Apple Account" at its own rhythm for minutes. Close via the ✕ beside the
   "Reward granted" pill; `ensure_app()` cancels the sign-in dialog and
   relaunches when the tab bar is gone. Never enter anything into that dialog.
8. **iOS monuments cannot sync.** `MonumentsScheduler.ios.kt` submits a
   BGProcessingTask that nothing registers and Info.plist does not permit —
   the Monuments tab stays "No monuments available" forever (simulator AND
   device; refresh only spins). Filed as a fix task; iOS sets ship without
   monument frames until it lands. (`lldb … _simulateLaunchForTaskWithIdentifier`
   fires the task by hand, but with no registered handler even that is a no-op.)
9. **A stray tap opens search with the IME up** and every later frame carries
   the keyboard. `settle()` checks `mInputShown` and backs out (Android).
10. **`svc wifi disable` kills DNS for good on API 34 tablets.** The
    Pixel_Tablet AVD restored an old quick-boot snapshot (wrong clock, dead
    DNS). Cold boot (`-no-snapshot`) plus a wifi toggle fixed it; `-dns-server
    8.8.8.8` alone did not.
11. **Identical byte sizes are the tell.** Two frames at exactly the same KB
    are almost always the same stuck screen. Both drivers md5 consecutive
    frames and say DUPLICATE; validate.py's OCR contract catches the rest.
12. **Long captions clip and clipped captions defeat their purpose** (App
    Store OCR indexes screenshot text). compose.py shrinks the head until it
    fits; validate.py requires the head to be OCR-legible on every composed
    frame.

### What still needs a human / daylight

- **Paywall frame** (all sets): needs a confirmed, non-Pro account signed in
  on the capture device; then add `paywall` to the mission and the manifest.
- **Android status bar** shows the real clock and debug icons; a demo-mode
  pass (`sysui_demo_allowed`) would clean it to 12:00 like iOS's 9:41.
- **Farming frame is an empty calculator**; tapping G/G/Y/Y/H/H on the gene
  keypad before shooting would show it working.
- **iOS monuments** frames once the BGTask fix lands.
- Localized caption sets (manifest carries English only).
