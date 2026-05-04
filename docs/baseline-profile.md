# Baseline + startup profile runbook

This is the operational guide for regenerating, verifying, and shipping the
production flavor's `baseline-prof.txt` and `startup-prof.txt`. The wiring
itself lives in:

- `:baselineprofile` — macrobenchmark + UiAutomator CUJ definitions.
- `androidApp/build.gradle.kts` — the `benchmark` build type and `baselineProfile {}` DSL.
- `gradle/libs.versions.toml` — pinned to `androidx.benchmark` / `androidx.baselineprofile` `1.5.0-alpha05` (the only line that supports AGP 9.x).

Generated profiles are committed under
`androidApp/src/production/generated/baselineProfiles/`.

---

## One-time setup

You only need to do this once per machine, then never again.

### 1. Pick a device

Either:

- A connected physical device, API 30+, with USB debugging on. Pixel 6 or newer is recommended; AOSP/ATD images are not supported on physical devices but they are not required either.
- The Gradle Managed Device declared in `:baselineprofile` (`pixel6Api35`, AOSP-ATD). Used by passing `-Pandroidx.baselineprofile.useConnectedDevices=false` (CI lane).

### 2. Get a Firebase App Check debug token that survives reinstalls

The previous pain point: `DebugAppCheckProviderFactory.getInstance()` reads its debug secret from `SharedPreferences`. SharedPreferences are wiped on uninstall, so every reinstall mints a fresh UUID and forces a manual paste into the Firebase Console.

The Firebase Android SDK exposes **no public "static debug token" API** ([firebase/firebase-android-sdk#5641](https://github.com/firebase/firebase-android-sdk/issues/5641)). What `RustHubApplication` does instead, when `BuildConfig.APP_CHECK_DEBUG_TOKEN` is non-empty:

1. Looks up `FirebaseApp.getInstance().persistenceKey` (the SDK's own per-app prefix).
2. Writes our static UUID into `SharedPreferences` named `com.google.firebase.appcheck.debug.store.<persistenceKey>` under key `com.google.firebase.appcheck.debug.DEBUG_SECRET` — the exact slot `DebugAppCheckProvider.determineDebugSecret(...)` reads.
3. Then calls `installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())`. The SDK reads the value we just wrote and skips the UUID generation branch.

Result: the same UUID is used on every install. The Firebase Console allowlist entry never needs to be re-paired.

The seeding code is in `shared/.../RustHubApplication.kt#seedAppCheckDebugSecret`; if Firebase ever changes the storage layout, that helper logs a warning and the SDK falls back to its default per-install UUID behavior — no crash, just back to manual pairing until we update the seeder.

Steps the first time. **The order matters:** generate a UUID locally first, register it with Firebase, then install. Don't rely on reading the SDK's debug log — `DebugAppCheckProvider` logs at `Log.d` with a long tag, which is frequently filtered out by default logcat configurations on `isDebuggable=false` builds.

1. Generate any UUID locally — Firebase only requires that the format is a UUID, the value itself is arbitrary:
   ```bash
   uuidgen                                # macOS / Linux
   # or
   python3 -c "import uuid; print(uuid.uuid4())"
   ```
2. Open the [Firebase Console](https://console.firebase.google.com/) → **Project settings → App Check → Apps tab → RustHub Android → ⋮ → Manage debug tokens → Add debug token**. Paste the UUID, give it a memorable name (e.g. `krystian-pixel6`), save.
3. Add the same UUID to your gradle properties:
   ```properties
   # ~/.gradle/gradle.properties  (NOT the repo's gradle.properties)
   FIREBASE_APP_CHECK_DEBUG_TOKEN=00000000-0000-0000-0000-000000000000
   ```
   Or export it in your shell:
   ```bash
   export FIREBASE_APP_CHECK_DEBUG_TOKEN=00000000-0000-0000-0000-000000000000
   ```
4. Build and install the benchmark APK. Our `seedAppCheckDebugSecret` writes the value into the SharedPreferences slot the SDK reads from:
   ```bash
   ./gradlew :androidApp:installProductionBenchmark
   adb shell am start -n pl.cuyer.rusthub.android/.MainActivity
   ```
5. Confirm the seeding happened. The seeder logs at INFO so it survives default logcat filters:
   ```bash
   adb logcat -d -s RustHubAppCheck:I
   # expected: I RustHubAppCheck: Seeded App Check debug secret for benchmark build (len=36)
   ```
   If you see the line, the static token is being applied on every install. If you don't, jump to **Troubleshooting** below.

The token is per-app and per-developer. It never expires until you manually revoke it. **Do not commit it.** It only needs to live on the developer machine that runs benchmark builds.

### 3. (Optional) Verify UMP is suppressed

The `benchmark` build type ships with `BuildConfig.SKIP_UMP_FOR_BENCHMARK = true`, which short-circuits `AdsSessionCoordinator.gatherConsent` so the UMP form never blocks the onboarding screen. If you ever see the UMP dialog cover the onboarding CTAs during a benchmark run, grep Logcat for `[app_launch] gatherConsent SKIPPED (benchmark)` — that line is the proof the flag plumbing is working.

---

## Regenerating profiles

Single command, once the prerequisites above are satisfied:

```bash
./gradlew :androidApp:generateProductionBenchmarkBaselineProfile
```

Behind the scenes this:

1. Builds the benchmark APK of `:androidApp` (production flavor, signed with debug key, R8 minified, profileable).
2. Builds the test APK of `:baselineprofile`.
3. Installs both on the device.
4. Runs `BaselineProfileGenerator#coldStartToOnboarding` and `#guestToServerList` until the rule set is stable across `stableIterations = 3`.
5. Pulls the generated rules and writes:
   - `androidApp/src/production/generated/baselineProfiles/baseline-prof.txt` — full rule set.
   - `androidApp/src/production/generated/baselineProfiles/startup-prof.txt` — startup-only subset (rules from CUJs tagged `includeInStartupProfile = true`).

Commit those two files. The next `bundleProductionRelease` automatically merges them into the AAB's `BUNDLE-METADATA/com.android.tools.build.profiles/baseline.prof{,m}`.

### Verifying the AAB shipped them

```bash
./gradlew :androidApp:bundleProductionRelease
unzip -l androidApp/build/outputs/bundle/productionRelease/*.aab | \
  grep -E "baseline\\.profm?$"
```

Expect to see:

```
BUNDLE-METADATA/com.android.tools.build.profiles/baseline.prof
BUNDLE-METADATA/com.android.tools.build.profiles/baseline.profm
```

If those entries are missing, AGP did not pick up the generated files — re-check `androidApp/src/production/generated/baselineProfiles/` exists and has non-empty content, and that `mergeIntoMain = false` is still set in the `baselineProfile {}` block.

---

## Measuring the speedup

```bash
./gradlew :baselineprofile:connectedProductionBenchmarkAndroidTest \
  --tests "pl.cuyer.rusthub.baselineprofile.StartupBenchmarks"
```

This runs three startup tests on the connected device and emits timing JSON
under `baselineprofile/build/outputs/connected_android_test_additional_output/`.
Compare:

| Test                            | CompilationMode                          | Expected (Pixel 6 AOSP-ATD) |
|---------------------------------|------------------------------------------|-----------------------------|
| `startupNoCompilation`          | `None`                                   | baseline                    |
| `startupBaselineProfile`        | `Partial(BaselineProfileMode.UseIfAvailable)` | 15–30 % faster               |
| `startupBaselineProfileRequired`| `Partial(BaselineProfileMode.Require)`   | same as above; fails if missing |

Time-to-initial-display is the metric to compare. If the gap is < 5 %, the
profile probably did not land — verify the AAB metadata as above.

---

## When to regenerate

Hand-tuned baseline profiles drift over time. ProfileVerifier silently drops
rules that no longer match the running APK, so a stale profile never causes
crashes — but it stops delivering the speedup. Trigger a regen when:

- Major Compose / AGP / Kotlin bumps land (anything that meaningfully changes
  emitted bytecode shapes).
- A feature on the cold-start path moves significantly — for example, the
  startup destination decision in `StartupViewModel` changes, or
  `RustHubApplication.onCreate` gains/loses initialization steps.
- `StartupBenchmarks` shows a regression vs. the last committed numbers.
- Roughly every 30 days of active development as a backstop.

The runbook is intentionally manual today (single command, take ~5 minutes on
a connected device). If the cadence proves painful, consider promoting it to
a scheduled GitHub Actions workflow that pushes a PR with the regenerated
files; the GMD `pixel6Api35` device is already declared in
`baselineprofile/build.gradle.kts` for exactly that purpose.

---

## Troubleshooting

**Logcat shows nothing — no `RustHubAppCheck` line, no debug-secret line.** The
benchmark APK probably hasn't been launched, or the process was killed before
`Application.onCreate` finished. Quick checks:

```bash
adb shell pm list packages | grep rusthub
# expect: package:pl.cuyer.rusthub.android   (no .development suffix on production benchmark)
adb shell am start -n pl.cuyer.rusthub.android/.MainActivity
adb logcat -d -s RustHubAppCheck:I
```

If the package is missing, `installProductionBenchmark` didn't run. If the
package exists but `RustHubAppCheck` never appears, confirm
`FIREBASE_APP_CHECK_DEBUG_TOKEN` is non-empty by inspecting the generated
BuildConfig (next entry).

The Firebase SDK's own `D DebugAppCheckProvider: Enter this debug secret …`
line is unreliable: `Log.d` with a 70-character tag often gets filtered out
on `isDebuggable=false` builds. Trust the `RustHubAppCheck` confirmation log
instead — that's why we added it.

**`App attestation failed` / `Network request failed: 403`** while the benchmark
runs the journey. The static App Check token isn't reaching the SDK. Check in
order:

1. `FIREBASE_APP_CHECK_DEBUG_TOKEN` is set — `./gradlew -q help` prints no error
   about the property.
2. The value baked into `BuildConfig` matches what's in Firebase Console:
   ```bash
   grep APP_CHECK_DEBUG_TOKEN \
       androidApp/build/generated/source/buildConfig/productionBenchmark/.../BuildConfig.java
   ```
3. The seeding succeeded — `adb logcat -d -s RustHubAppCheck:I` should show
   the `Seeded App Check debug secret for benchmark build (len=36)` line. If
   it shows `Failed to seed …` instead, `FirebaseApp.persistenceKey` likely
   changed shape; inspect `seedAppCheckDebugSecret` in `RustHubApplication.kt`.
4. The token is on the Firebase Console allowlist (Project settings → App
   Check → Apps → RustHub Android → ⋮ → Manage debug tokens).
5. As a sanity check, the value got persisted to disk:
   ```bash
   adb shell "run-as pl.cuyer.rusthub.android \
       cat /data/data/pl.cuyer.rusthub.android/shared_prefs/com.google.firebase.appcheck.debug.store.*.xml"
   ```
   should contain the same UUID under the
   `com.google.firebase.appcheck.debug.DEBUG_SECRET` key. Note: `run-as` only
   works on debuggable APKs — for the benchmark APK (`isDebuggable = false`),
   replace with `adb root && adb shell cat /data/data/...` on a userdebug
   build, or skip this check and rely on the `RustHubAppCheck` log.

**`Generated profile is empty` / 0 rules**. R8 isn't running on the benchmark
APK. Confirm `isMinifyEnabled = true` in the `benchmark { … }` block of
`androidApp/build.gradle.kts`, and that
`-dontobfuscate` is the only override in `proguard-benchmark.pro` (extra rules
that strip too much can lead to empty profiles).

**`UiObject2 not found: onboarding_continue_email`**. Either `testTagsAsResourceId`
isn't enabled at the Compose root (check `MainActivity.setContent` —
`Modifier.semantics { testTagsAsResourceId = true }` should still be on
`RustHubBackground`), or the test tag was renamed without updating
`OnboardingTestTags`. Both files form a contract; rename them together.

**UMP form covers the onboarding screen during the run**. The SDK-level skip
isn't taking effect. Confirm `BuildConfig.SKIP_UMP_FOR_BENCHMARK` is `true` in
the benchmark variant, and that `RustHubAndroidApplication` is reading the
field into `EnvironmentConfig.skipUmpForBenchmark`. The UiAutomator click-
through fallback in `BaselineProfileGenerator` (`device.findObject(By.text("Consent"))?.click()`)
exists as belt-and-suspenders but is timing-sensitive — fix the SDK-level
skip rather than relying on it.

**Benchmark build won't install: `Failure [INSTALL_FAILED_VERSION_DOWNGRADE]`**.
The `production` and `productionBenchmark` variants share an applicationId
(`pl.cuyer.rusthub.android`). Uninstall the existing release/debug build first,
or run `adb uninstall pl.cuyer.rusthub.android`.
