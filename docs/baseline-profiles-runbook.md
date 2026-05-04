# Baseline-profile + macrobenchmark runbook

Day-to-day reference for anyone running, regenerating, or debugging the
baseline-profile / macrobenchmark setup. Strategy and rationale live in
`docs/plan-baseline-profiles-and-macrobenchmarks.md`; this file is the
"how do I push the buttons" companion.

---

## TL;DR

```bash
# One-time per developer: register a fixed App Check debug token (§3).

# Profile generation (commit the result):
./gradlew :androidApp:generateProductionReleaseBaselineProfile

# Macrobenchmark suite (do NOT commit the JSON):
./gradlew :baselineprofile:pixel6Api34ProductionBenchmarkAndroidTest
```

Both tasks pass through the registered debug token if you have
`RUSTHUB_APPCHECK_DEBUG_TOKEN` set in `local.properties` or in the
environment. Without it the journeys still run but every backend call inside
the journey 401s — the recorded profile will be smaller than it should be
and the macrobenchmark numbers more variable.

---

## 1. Layout

* `:baselineprofile` — `com.android.test` module that owns the generators
  and the macrobenchmarks. Single source for shared journey helpers in
  `Journeys.kt`.
* `androidApp/src/main/java/pl/cuyer/rusthub/android/testing/TestTags.kt`
  is the test-tag dictionary the screens reference. The `Tag.*` mirror
  inside `Journeys.kt` must stay in sync — any drift surfaces as
  "Timed out waiting for tag '…'" failures during profile collection.
* `RustHubBackground` sets `Modifier.semantics { testTagsAsResourceId =
  true }` on the host so every Compose `Modifier.testTag(...)` flows
  through to the Android view-id surface that UIAutomator queries.

The plugin auto-generates two derived build types from `release`:

| Build type           | Used by                              | Notes                                                   |
|----------------------|--------------------------------------|---------------------------------------------------------|
| `nonMinifiedRelease` | profile generation (BaselineProfileRule) | minify off so the recorded class signatures resolve     |
| `benchmarkRelease`   | macrobenchmarks (MacrobenchmarkRule)     | release-equivalent, `<profileable android:shell="true"/>` injected automatically |

We do **not** declare a custom `benchmark` build type — see
[Configure Baseline Profiles] for why.

[Configure Baseline Profiles]: https://developer.android.com/topic/performance/baselineprofiles/configure-baselineprofiles

---

## 2. Critical user journeys

| ID                    | Generator                          | Macrobenchmark                  |
|-----------------------|------------------------------------|---------------------------------|
| `cuj_startup_guest`   | `StartupBaselineProfile`           | `StartupBenchmarks`             |
| `cuj_server_scroll`   | `MainJourneysBaselineProfile`      | `ServerListScrollBenchmark`     |
| `cuj_server_details`  | `MainJourneysBaselineProfile`      | `ServerDetailsBenchmark`        |
| `cuj_server_filter`   | `MainJourneysBaselineProfile`      | —                               |
| `cuj_item_scroll`     | `MainJourneysBaselineProfile`      | `ItemListScrollBenchmark`       |
| `cuj_item_details`    | `MainJourneysBaselineProfile`      | —                               |
| `cuj_monument_details`| `MainJourneysBaselineProfile`      | `MonumentDetailsBenchmark`      |
| `cuj_settings_open`   | `MainJourneysBaselineProfile`      | —                               |
| `cuj_subscription_open`| `MainJourneysBaselineProfile`     | —                               |
| `cuj_about_open`      | `MainJourneysBaselineProfile` (placeholder) | —                       |
| `cuj_raid_open`       | `RaidsBaselineProfile`             | —                               |

`StartupBaselineProfile` is the only generator that sets
`includeInStartupProfile = true`. Its output also flows into the *startup
profile* file used to optimise dex layout for cold start.

---

## 3. App Check debug token (one-time setup)

Both generation and benchmark runs reinstall the app on every iteration.
Without a fixed token the debug provider regenerates a UUID each time and
backend calls 401. Fix it once per developer:

1. **Bring up a debug build and copy the UUID Firebase logs.** Run the
   debug variant once on the same device family you'll benchmark on. In
   Logcat watch for:

   ```
   D/AppCheckDebugStore: Enter this debug secret into the Firebase console …: <UUID>
   ```

2. **Register it in Firebase Console** → App Check → Apps → Android app →
   ⋮ → Manage debug tokens → Add debug token. Paste the UUID, give it a
   memorable name.

3. **Save the UUID locally.** Add to `local.properties`:

   ```properties
   RUSTHUB_APPCHECK_DEBUG_TOKEN=00000000-0000-0000-0000-000000000000
   ```

   (or export the same name as an env var — the gradle property takes
   precedence). It is read by `:baselineprofile/build.gradle.kts` and
   plumbed to the test process as the `appCheckDebugToken`
   instrumentation arg.

4. **CI:** add the same UUID as a CI secret. Macrobenchmark setup writes
   it into `Settings.System.rusthub_appcheck_debug_token` via
   `adb shell settings put system …`, which `RustHubApplication` then
   copies into the debug provider's SharedPreferences before the first
   App Check call.

**Never commit the UUID to git.** It is treated as credential-grade. The
debug provider class itself ships in every variant via `:shared`'s
`implementation(libs.firebase.appcheck.debug)`, but
`RustHubApplication` only *installs* it when either `BuildConfig.DEBUG`
is true or `Settings.System.rusthub_skip_consent == "1"` — neither
condition is reachable from a production release build.

---

## 4. UMP automation

The macrobenchmark `setupBlock` writes
`Settings.System.rusthub_skip_consent = "1"` before the first
`startActivityAndWait()`. Two hooks observe it:

* `AdsConsentManager.android.kt` calls `consentInformation.reset()` and
  forces `DebugGeography.DEBUG_GEOGRAPHY_NOT_EEA`, so
  `loadAndShowConsentFormIfRequired` becomes a no-op.
* `MainActivity.onCreate` short-circuits both
  `AdsSessionCoordinator.gatherConsent(...)` and the in-app update
  prompt, so neither races the journey UI.

If a UMP form ever appears mid-run anyway (e.g. after a Firebase project
config change), the test will fail at `waitForTag(SERVER_LIST)` and the
saved hierarchy dump in `bp_failures/` will show the consent dialog. Add
the dialog's text to the journey's fallback click handler — but first
investigate why the SDK no longer honours `DEBUG_GEOGRAPHY_NOT_EEA`.

---

## 5. Running the generators

```bash
./gradlew :androidApp:generateProductionReleaseBaselineProfile
```

This runs all three generator classes in sequence on the GMD configured
in `:baselineprofile/build.gradle.kts` (`pixel6Api34`). Outputs land at:

* `androidApp/src/productionRelease/generated/baselineProfiles/baseline-prof.txt`
* `androidApp/src/productionRelease/generated/baselineProfiles/startup-prof.txt`

Both files are **committed** to git. Subsequent
`:androidApp:assembleProductionRelease` consumes them via the plugin.

To regenerate against a connected physical device instead of the GMD:

```bash
./gradlew :androidApp:generateProductionReleaseBaselineProfile \
    -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=DEBUGGABLE,EMULATOR
```

(though baseline profile generation does NOT require the suppression — that
flag is for macrobenchmarks).

---

## 6. Running the macrobenchmarks

```bash
./gradlew :baselineprofile:pixel6Api34ProductionBenchmarkAndroidTest
```

Outputs land under
`baselineprofile/build/outputs/connected_android_test_additional_output/<variant>/`
as JSON + perfetto traces. Per Android's macrobenchmark guidance, run on a
**physical device** for trustworthy numbers — the GMD shares CPU governor
and host I/O, which makes its numbers a regression detector at best.

When running on a connected device:

```bash
./gradlew :baselineprofile:connectedProductionBenchmarkReleaseAndroidTest
```

---

## 7. Debugging a failed run

Every interaction logs to Logcat under three tags:

| Tag             | When                                                          |
|-----------------|---------------------------------------------------------------|
| `bp_journey`    | Journey envelope — `CUJ_START` / `CUJ_END` lines.             |
| `bp_step`       | Per-step entry/exit with elapsed ms.                          |
| `bp_step_fail`  | Step that threw — exception included.                         |
| `rusthub_ump`   | UMP bypass decisions inside `AdsConsentManager`.              |
| `rusthub_appcheck` | App Check provider installation + token seeding.            |

When a step fails, `Journeys.step(...)` also writes a UI hierarchy XML to
`/sdcard/Android/media/<pkg>/bp_failures/<step>-<elapsed>.xml`. Pull it
together with the perfetto trace via:

```bash
adb pull /sdcard/Android/media/pl.cuyer.rusthub.android/bp_failures/ ./bp-failures
```

Common failure modes:

* **`Timed out waiting for tag '…'`** — the screen the journey expects to
  see did not paint. Either the test tag is missing on a screen that was
  recently refactored (re-add the tag), or backend data is empty (check
  Charles / `bp_step` lines for which step landed on an empty list).
* **`List '…' contains no items tagged '…'`** — explicit assertion from
  `openFirstItem`. Same root cause as above; deliberately surfaced so
  empty backends don't silently pass.
* **App Check `401` on the first network call** — the debug token isn't
  registered or `RUSTHUB_APPCHECK_DEBUG_TOKEN` isn't reaching the
  process. Check `rusthub_appcheck` Logcat to confirm which factory was
  installed and whether the token was seeded.

---

## 8. Refreshing profiles after a UI rewrite

Baseline profiles drift whenever the Compose tree rearranges substantially
(new screens, large refactors of an existing screen, dependency bumps that
change codegen). Smoke test: regenerate, diff the two `*.txt` files in git;
substantial changes are normal. Commit the regenerated files.

For CI, add a weekly job that re-runs
`generateProductionReleaseBaselineProfile` against `main` and opens a PR
if the recorded profile drifts beyond a threshold. The plugin's stability
check exits early when iterations agree, so the wall-clock cost is a few
minutes per run.

---

## 9. Adding a new journey

1. Add the test tag to `TestTags.kt` and apply it on the screen.
2. Add the same tag to `Journeys.kt`'s `Tag` mirror.
3. Add the journey to whichever generator file owns the feature (or split
   into a new generator if it has heavyweight dependencies).
4. Add a macrobenchmark only if the journey has a measurable user-facing
   surface (scroll, transition, page swap). Don't benchmark journeys that
   are pure navigation — class loading is already covered by the
   generator.
5. Regenerate the profile; commit the diff.
