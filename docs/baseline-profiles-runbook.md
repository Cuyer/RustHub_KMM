# Baseline-profile + macrobenchmark runbook

Day-to-day reference for running, regenerating, or debugging baseline-profile
generation and the macrobenchmark suite.

Everything below is verified against the artifacts in this repo (AGP 9.3.1,
`androidx.benchmark` 1.5.0-beta01, `firebase-appcheck-debug` 19.4.0) and
against the Android documentation linked inline — not against how the setup
used to work.

---

## TL;DR

```bash
./gradlew :androidApp:generateProductionReleaseBaselineProfile
```

That runs every generator on the **connected device** and rewrites the two
committed profile files. It only produces a useful profile if
`RUSTHUB_APPCHECK_DEBUG_TOKEN` is set and registered — see §3. Without it the
run **fails loudly** at `onboarding.wait_server_list` rather than quietly
recording a splash-screen-only profile.

Add `-Pbaselineprofile.gmd=true` to run on the Gradle Managed Device instead.

---

## 1. Layout

* `:baselineprofile` — `com.android.test` module owning the generators, the
  macrobenchmarks, and the shared journey helpers in `Journeys.kt`.
* `androidApp/.../android/testing/TestTags.kt` is the test-tag dictionary the
  screens reference. The `Tag.*` mirror inside `Journeys.kt` must stay in sync;
  drift surfaces as `Timed out waiting for tag '…'`.
* `RustHubBackground` sets `Modifier.semantics { testTagsAsResourceId = true }`
  so Compose `Modifier.testTag(...)` reaches the resource-id surface
  UIAutomator queries with `By.res(...)`.

The `androidx.baselineprofile` plugin derives two build types from `release`:

| Build type           | Used by                                    | Notes                                                              |
|----------------------|--------------------------------------------|--------------------------------------------------------------------|
| `nonMinifiedRelease` | profile generation (`BaselineProfileRule`) | R8 off, so recorded class/method signatures resolve                |
| `benchmarkRelease`   | macrobenchmarks (`MacrobenchmarkRule`)     | release-equivalent, `<profileable android:shell="true"/>` injected |

The plugin also swaps the **debug signing config** into both, which is why
generation works without `PROD_STORE_PASSWORD` and friends in the environment.
Confirmed by `apksigner verify --print-certs` on the generated APK:
`CN=Android Debug`. The consequence is in §3 — a debug-signed APK can never
pass Play Integrity.

We do not declare a custom `benchmark` build type; see
[Configure Baseline Profiles].

[Configure Baseline Profiles]: https://developer.android.com/topic/performance/baselineprofiles/configure-baselineprofiles

### Version pinning

`benchmarkMacroJunit4` and `baselineprofile` in `gradle/libs.versions.toml` are
both `1.5.0-beta01` and must move together — same androidx.benchmark release
train. 1.5.x is also the first line that works with AGP 9 without setting
`android.newDsl=false`
([release notes](https://developer.android.com/jetpack/androidx/releases/benchmark)).

---

## 2. Critical user journeys

| ID                       | Generator                     | Macrobenchmark              |
|--------------------------|-------------------------------|-----------------------------|
| `cuj_startup_guest`      | `StartupBaselineProfile`      | `StartupBenchmarks`         |
| `cuj_server_scroll`      | —                             | `ServerListScrollBenchmark` |
| `cuj_server_details`     | `MainJourneysBaselineProfile` | `ServerDetailsBenchmark`    |
| `cuj_server_filter`      | `MainJourneysBaselineProfile` | —                           |
| `cuj_item_scroll`        | —                             | `ItemListScrollBenchmark`   |
| `cuj_item_details`       | `MainJourneysBaselineProfile` | —                           |
| `cuj_monument_details`   | `MainJourneysBaselineProfile` | `MonumentDetailsBenchmark`  |
| `cuj_settings_open`      | `MainJourneysBaselineProfile` | —                           |
| `cuj_farming_calculator` | `MainJourneysBaselineProfile` | —                           |
| `cuj_banner_ad`          | `MainJourneysBaselineProfile` | —                           |
| `cuj_raid_open`          | `RaidsBaselineProfile`        | —                           |

`StartupBaselineProfile` is the **only** generator with
`includeInStartupProfile = true`, and it stays deliberately narrow: launch,
reach the server list, stop. The startup profile drives dex layout, and the
payoff depends on startup code *fitting* into the primary `classes.dex` — so
adding navigation there actively costs performance. See
[Startup profiles and dex layout optimizations](https://developer.android.com/topic/performance/startupprofiles/dex-layout-optimizations).

Generators do not scroll: UIAutomator flings are unreliable enough on emulators
that they were a recurring source of false failures. Scrolling lives in the
macrobenchmarks, where a bad fling shows up as a number rather than a broken
profile.

---

## 3. App Check (required, one-time setup)

**This is the gate that decides whether the whole exercise is worth anything.**
Every backend call goes through `AppCheckPlugin`, which *throws* when it cannot
mint a token. Guest sign-in is a backend call, so with App Check broken the
journey never gets past onboarding and the recorded profile covers the splash
screen and nothing else.

Generation APKs are debug-signed (§1), so **Play Integrity cannot work** — the
app therefore installs Firebase's *debug* App Check provider whenever
`Settings.System.rusthub_skip_consent == "1"`
(`RustHubApplication.installAppCheckProvider`). The debug provider needs a
secret that is on the project's allow list.

### Setup

1. Pick a UUID (any v4 UUID).

2. Register it: Firebase Console → project `rust-hub-a705d` → App Check → Apps
   → the Android app → ⋮ → **Manage debug tokens** → Add debug token.

3. Put it in `~/.gradle/gradle.properties` — **not** `local.properties`, which
   Gradle does not expose to `providers.gradleProperty(...)`:

   ```properties
   RUSTHUB_APPCHECK_DEBUG_TOKEN=00000000-0000-0000-0000-000000000000
   ```

   An environment variable of the same name works too.

4. CI: same value as a secret; `:baselineprofile` reads the Gradle property or
   the env var of that name.

**Never commit the UUID.** It is credential-grade. The debug provider ships in
every variant via `:shared`'s `implementation(libs.firebase.appcheck.debug)`,
but it is only *installed* when `BuildConfig.DEBUG` is true or the
`rusthub_skip_consent` flag is set — neither is reachable in a shipped release.

### How the value reaches the app

```
RUSTHUB_APPCHECK_DEBUG_TOKEN            (Gradle property / env var)
  → instrumentationRunnerArguments["appCheckDebugToken"]   (:baselineprofile)
  → Journeys.applyBenchmarkBypass()
  → adb settings put system rusthub_appcheck_debug_token <uuid>
  → RustHubApplication.seedAppCheckDebugTokenIfRequested()
  → SharedPreferences "com.google.firebase.appcheck.debug.store.<persistenceKey>"
    key "com.google.firebase.appcheck.debug.DEBUG_SECRET"
```

Those last two strings are `StorageHelper.PREFS_TEMPLATE` and
`DEBUG_SECRET_KEY` inside `firebase-appcheck-debug`, and `<persistenceKey>` is
`FirebaseApp.getInstance().persistenceKey`. They are SDK internals — verify
them against the artifact before changing them, don't guess. Getting them wrong
is silent: the seed goes to a file nobody reads, the provider generates a fresh
UUID per install, and every run fails the same way with a different token.

### Verifying it works

```bash
adb logcat -s rusthub_appcheck com.google.firebase.appcheck.debug.internal.DebugAppCheckProvider
```

Healthy:

```
D/rusthub_appcheck: Seeded fixed App Check debug token <your-uuid> into '…store.<key>' (committed=true)
D/…DebugAppCheckProvider: Enter this debug secret (<your-uuid>) into the allow list…
```

and **no** `Failed to exchange debug token` line.

Two distinct failures worth telling apart:

* `Enter this debug secret (<some other uuid>)` — the seed did not land. The
  store name or key is wrong, or the seeding ran after the provider was
  installed.
* `Failed to exchange debug token (<your-uuid>)` — the seed landed, but the
  UUID is not on the Firebase allow list. Do step 2 above.

### Alternative: backend bypass

`:shared` also supports a shared-secret header. Setting
`RUSTHUB_APPCHECK_BYPASS_TOKEN` at build time bakes it into
`SharedBuildConfig.APP_CHECK_BYPASS_TOKEN`, and `AppCheckPlugin` then sends
`X-AppCheck-Bypass` instead of talking to Firebase at all. Requires the
backend's configured `appCheckBypassToken`. Must be empty in shipped builds.

---

## 4. UMP automation

`Journeys.applyBenchmarkBypass()` writes
`Settings.System.rusthub_skip_consent = "1"` before the first launch. Three
hooks observe it:

* `MainActivity.onCreate` skips both `AdsSessionCoordinator.gatherConsent(...)`
  and the in-app update prompt, so neither can drop a dialog mid-journey.
* `AdsConsentManager.android.kt` additionally calls `consentInformation.reset()`
  and forces `DebugGeography.DEBUG_GEOGRAPHY_OTHER`, so
  `loadAndShowConsentFormIfRequired` is a no-op on any path that still reaches
  the SDK.
* `RustHubApplication` switches to the debug App Check provider (§3).

Confirmed working — a cold launch under the flag logs:

```
D/MainActivity: rusthub_skip_consent=1 → benchmark/profile mode, skipping UMP + IAU
```

If a consent form ever does appear mid-run, the journey fails at a
`waitForTag` and the hierarchy dump in `bp_failures/` will show the dialog.
Investigate why the SDK stopped honouring the forced geography before adding a
dismiss-the-dialog workaround.

`POST_NOTIFICATIONS` is pre-granted by `applyBenchmarkBypass()` for the same
reason: a runtime-permission dialog is a system window that no journey expects.
The rating dialog is answered as `LATER` instead of being shown, because three
details screens earn a prompt and a generator iteration opens exactly three.

---

## 4a. Ads

Suppressing the consent **form** and suppressing **ads** are different
decisions, and conflating them cost the baseline profile the entire ad stack:
with consent never gathered, `canRequestAds` stayed false, the GMA SDK never
initialised, and ~9.5k ad-SDK rules were simply not there to record — while
production users pay to JIT them on every session.

`applyBenchmarkBypass(enableAds = true)` sets a second flag,
`Settings.System.rusthub_automation_ads`, which:

* lets `MainActivity.requestAdsConsent()` run the consent flow for real. The
  form still cannot appear — `AdsConsentManager` forces
  `DEBUG_GEOGRAPHY_OTHER` under the skip flag, so the SDK reports consent as
  not required and `loadAndShowConsentFormIfRequired` is a no-op.
* swaps **every ad unit** onto Google's demo units in
  `RustHubAndroidApplication.withDemoAdUnits()`.

That second part is not optional. A generation run loads ads on a loop from an
emulator; pointed at our own units that is the exact shape of traffic AdMob
flags as invalid. The demo units always fill (so the journey is
deterministic), never bill, and exercise the same SDK code paths. The AdMob
*app* ID is deliberately left alone — it is baked into the manifest for UMP and
passed to `MobileAds.initialize`; the
[Enable test ads](https://developers.google.com/admob/android/test-ads) guide
prescribes swapping only the unit IDs.

Verify no production unit was touched:

```bash
adb logcat -d | grep -oE "ca-app-pub-[0-9]+/[0-9]+" | sort | uniq -c
```

Every line should be `ca-app-pub-3940256099942544/…`. A
`ca-app-pub-4286204280518303/…` in that output means the swap did not apply —
stop and fix it before running again.

**Only `MainJourneysBaselineProfile` enables ads.** `StartupBaselineProfile`
leaves the flag off on purpose: the banner loads asynchronously after consent
resolves, well after first frame, so its classes belong in the baseline profile
but not in the dex-layout budget. Measured, that split holds — turning ads on
added 19.5k rules to the baseline profile and 81 to the startup profile.

The macrobenchmarks also leave ads off, so frame timings are not measuring ad
rendering. Turn them on deliberately if that is what you want to measure.

### Cleaning up afterwards

Both flags persist on the device after a run. A manual launch on the same
emulator will therefore still use demo ad units and the debug App Check
provider, which is confusing when you are trying to test the real thing:

```bash
adb shell settings delete system rusthub_skip_consent
adb shell settings delete system rusthub_automation_ads
adb shell settings delete system rusthub_appcheck_debug_token
```

---

## 5. Running the generators

```bash
./gradlew :androidApp:generateProductionReleaseBaselineProfile
```

Runs `StartupBaselineProfile`, `MainJourneysBaselineProfile` and
`RaidsBaselineProfile` against the connected device. Outputs, both **committed**:

* `androidApp/src/productionRelease/generated/baselineProfiles/baseline-prof.txt`
* `androidApp/src/productionRelease/generated/baselineProfiles/startup-prof.txt`

Subsequent `:androidApp:assembleProductionRelease` consumes them; the compiled
form lands at `assets/dexopt/baseline.prof` (APK) and must stay under 1.5 MB.

Device selection lives in `:baselineprofile/build.gradle.kts`:

| Invocation                   | Runs on                                  |
|------------------------------|------------------------------------------|
| *(default)*                  | connected device (`useConnectedDevices`) |
| `-Pbaselineprofile.gmd=true` | Gradle Managed Device `pixel6Api34`      |

Generation needs root **or** API 33+; both options clear that bar, so no rooted
image is required
([Create Baseline Profiles](https://developer.android.com/topic/performance/baselineprofiles/create-baselineprofile)).

---

## 6. Running the macrobenchmarks

```bash
./gradlew :baselineprofile:connectedProductionBenchmarkReleaseAndroidTest
# or, on the managed device:
./gradlew :baselineprofile:pixel6Api34ProductionBenchmarkAndroidTest
```

On an emulator the harness refuses to measure until you say you know better:

```bash
./gradlew :baselineprofile:connectedProductionBenchmarkReleaseAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR,LOW-BATTERY
```

Output lands under
`baselineprofile/build/outputs/connected_android_test_additional_output/<variant>/`
as JSON plus perfetto traces.

Run these on a **physical device**. Emulator numbers share the host CPU
governor and I/O and are a regression detector at best — Android's
macrobenchmark guidance says the same. Note also that the benchmarks are
declared with `iterations = 1`, which makes every reported "median" a single
sample: fine for proving the wiring works, useless for comparing two numbers.
Raise it before drawing any conclusion from a delta.

`startupColdBaseline` uses `CompilationMode.Partial(BaselineProfileMode.Require)`,
which **throws when no baseline profile is installed**. That makes it the
cheapest end-to-end check that the committed profile actually reaches ART: if
it produces numbers at all, the profile is installed and in use.

### Minification and the debug App Check provider

`benchmarkRelease` is minified, and R8 renames the static factory method that
`RustHubApplication.installAppCheckProvider` looks up reflectively. Without the
`-keep` rule in `androidApp/proguard-rules.pro` the lookup fails with
`NoSuchMethodException: <obfuscated>.getInstance`, the app falls back to Play
Integrity, the debug-signed APK fails attestation, and **every** benchmark dies
at guest sign-in. Generation is unaffected because `nonMinifiedRelease` has R8
off — so this failure mode only ever shows up in the benchmark suite.

`StartupBenchmarks.setupBlock` also calls `killProcess()` after `pressHome()`.
`StartupMode.COLD` asserts the process is dead before measuring, and this app's
WorkManager sync can resurrect it after the harness's own kill.

---

## 7. Debugging a failed run

| Logcat tag         | What it covers                                   |
|--------------------|--------------------------------------------------|
| `bp_journey`       | Journey envelope — `CUJ_START` / `CUJ_END`.      |
| `bp_step`          | Per-step entry/exit with elapsed ms.             |
| `bp_step_fail`     | Step that threw, with the exception.             |
| `rusthub_ump`      | UMP bypass decisions in `AdsConsentManager`.     |
| `rusthub_appcheck` | App Check provider installation + token seeding. |

A failing step also writes a UI hierarchy XML next to the perfetto trace:

```bash
adb pull /sdcard/Android/media/pl.cuyer.rusthub.android/bp_failures/ ./bp-failures
```

Common failures:

* **`Timed out waiting for tag 'server_list'` right after onboarding** — almost
  always App Check. Check `rusthub_appcheck` before suspecting the UI.
* **`Timed out waiting for tag '…'` elsewhere** — a tag was dropped in a
  refactor, or the backend returned an empty list.
* **`List '…' contains no items tagged '…'`** — explicit assertion from
  `openFirstItem`, surfaced so an empty backend cannot silently pass.

---

## 8. Refreshing profiles

Profiles drift when the Compose tree rearranges substantially or dependencies
change codegen. Regenerate, diff the two `*.txt` files, commit. Large diffs are
normal.

Watch the size of `startup-prof.txt` specifically. It is not a "bigger is
better" file — every rule in it competes for space in the primary dex. If it
grows sharply after a change, check what got pulled onto the startup path
rather than accepting it.

---

## 9. Adding a new journey

1. Add the tag to `TestTags.kt` and apply it on the screen.
2. Add the same tag to the `Tag` mirror in `Journeys.kt`.
3. Add the journey to the generator that owns the feature — **not** to
   `StartupBaselineProfile` unless it is genuinely part of cold start.
4. Add a macrobenchmark only if the journey has a measurable surface (scroll,
   transition, page swap). Pure navigation is already covered by class loading.
5. Regenerate and commit the diff.
