# RustHub store screenshots — runbook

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

## Run it

```bash
cd store/screenshots
python3 manifest.py                                     # regenerate manifest.json
python3 capture_android.py --avd Pixel_9_Pro  --slot phone       --out raw --setup
python3 capture_android.py --avd Pixel_Tablet --slot tablet-7in  --out raw --setup
python3 capture_android.py --avd Pixel_Tablet --slot tablet-10in --out raw
python3 capture_ios.py --device "iPhone 16 Pro Max"     --set ios-phone  --out raw --app <path>.app --setup
python3 capture_ios.py --device "iPad Pro 13-inch (M4)" --set ios-tablet --out raw --app <path>.app --setup
python3 compose.py                                      # captions + brand frame -> upload/
python3 validate.py                                     # geometry, captions, OCR contract
```

`--only servers,items` re-shoots a subset. `--setup` = fresh install:
guest onboarding → UMP consent → rewarded remove-ads (so no test banner sits
in a frame). The Android driver refuses to touch a screen the app does not
own; the iOS driver is OCR-guided (Vision over simulator screenshots — what it
sees IS on screen) and relaunches the app if the tab bar stops being legible.

iOS `--app`: any built debug `iosApp.app` — `xcrun simctl get_app_container
<booted-udid> pl.cuyer.rusthub.ios app` hands you the one already installed.

## RustHub-specific traps (each produced a green run with wrong frames)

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

## What still needs a human / daylight

- **Paywall frame** (all sets): needs a confirmed, non-Pro account signed in
  on the capture device; then add `paywall` to the mission and the manifest.
- **Android status bar** shows the real clock and debug icons; a demo-mode
  pass (`sysui_demo_allowed`) would clean it to 12:00 like iOS's 9:41.
- **Farming frame is an empty calculator**; tapping G/G/Y/Y/H/H on the gene
  keypad before shooting would show it working.
- **iOS monuments** frames once the BGTask fix lands.
- Localized caption sets (manifest carries English only).
