# Findings — iOS parity via Compose Multiplatform

Read this first on every loop tick. Verified facts only; add lessons as they land.

## Current understanding

The framing "build the iOS app" is misleading for this repo. A SwiftUI iOS app
already exists (5,902 LOC, ~50 files, ~15 commits). What does *not* exist is any
working platform implementation behind it — auth, billing, ads and push are all
stubs in `iosMain`. So iOS renders and navigates but cannot sign in, cannot pay,
shows no ads, and receives no notifications.

That reframes the project: the majority of remaining work is platform services +
backend, which is identical whether the UI ends up SwiftUI or Compose
Multiplatform. Only W7/W8 depend on the UI-toolkit choice.

## Constraints (verified 2026-08-26)

- **material3 gap is the main CMP risk.** Android is on Jetpack material3
  `1.5.0-alpha26`; CMP 1.10.3 ships `1.10.0-alpha05`, tracking Jetpack
  `1.5.0-alpha08`. M3 Expressive *is* reachable (`MaterialExpressiveTheme`,
  `@OptIn(ExperimentalMaterial3ExpressiveApi)`) but on an older component set.
  "Same result as Android" may require pinning Android back or vendoring
  components. **Measure this in the spike before committing.**
- **Nav3 works multiplatform** but destination keys need explicit polymorphic
  serialization on iOS — no reflection-based serialization off-JVM. The shared
  `AppDestination` sealed interface is already the right shape for this.
- **Ads cannot be unified.** Android is on the next-gen `ads-mobile-sdk` 1.4.0,
  which has no iOS build. iOS uses the classic GMA SDK (already in the Podfile).
  Ads stay expect/actual permanently; on CMP the banner is a `UIKitView`
  wrapping `GADBannerView`.
- **RevenueCat has a first-party KMP SDK** (`purchases-kmp-core` 3.x) that wraps
  Play Billing on Android and StoreKit on iOS. The existing `BillingRepository`
  interface maps onto it closely — `launchBillingFlow(activity: Any, ...)` is the
  one signature that needs rethinking, since `activity` is meaningless on iOS.
- **Backend has a clean seam for Apple auth**: `ExternalAuthorizer` with
  `GoogleAuthorizer` / `VkIdAuthorizer` siblings. Adding `AppleAuthorizer` is
  additive, not a refactor.
- **`AuthProvider` enum is duplicated** in client (`domain/model/AuthProvider.kt`)
  and backend (`domain/auth/AuthProvider.kt`). Both need `APPLE` added in lockstep.

## Lessons and constraints

- CLAUDE.md is stale — verify against source, not the guide. (Confirmed wrong on
  iOS status, minSdk, and four library versions.)
- Repo memory says builds/manual verification ARE wanted here, overriding
  CLAUDE.md §12's no-builds rule.

## Open questions

- Does CMP material3 `1.10.0-alpha05` cover the expressive components the Android
  UI actually uses? (Spike W7 answers this.)
- Can `androidApp` and `commonMain` share a single material3 during transition, or
  does the Android app have to drop to CMP's version for the port window?
- RevenueCat migration path for existing Play subscribers — does RevenueCat's
  historical-purchase import cover the current subscriber base cleanly?

## Backend auth — verified 2026-08-26 (W2 scoping)

Better news than expected. `User.authSubject` is **already** the generalized
provider-subject field, and the primary external-login lookup is
`(User::provider, User::authSubject)` — provider-agnostic. Every `User::googleId`
reference is a *legacy backfill path* for Google accounts predating `authSubject`.
Apple therefore needs **no** refactor of that logic; it is purely additive:

- `AppleAuthorizer : ExternalAuthorizer` mirroring `GoogleAuthorizer`
  (JWKS RS256 verify, `https://appleid.apple.com/auth/keys`,
   issuer `https://appleid.apple.com`, `aud` = bundle id `pl.cuyer.rusthub.ios`)
- `AuthProvider.APPLE` in **both** enums (client + backend, in lockstep)
- `POST /auth/apple` in `AuthEndpoint`, `loginWithApple` in `AuthService`
- Register in `di/KoinModules.kt:704` alongside Google/VK, and add to the
  `externalAuthorizers` map (currently defaulted to `emptyMap()` — check it is
  actually populated at the construction site)

### Two Apple-specific gotchas that change the contract

1. **The identity token carries no name.** Apple returns the user's name exactly
   once, client-side, in the first-authorization credential — never in the JWT.
   `AuthService` builds `name = "${identity.displayName}-$subject"`, which would
   yield a leading dash for Apple. So `AppleAuthRequest` needs an optional
   `displayName` the client sends on first sign-in only, with a sane fallback.
2. **Private relay emails.** With "Hide My Email" the token carries
   `xxx@privaterelay.appleid.com`. Consequences:
   - The `existingByEmail` linking path (AuthService ~line 333) will never match,
     so a user who signed up with Google and later uses Apple silently gets a
     **second account**. Needs an explicit decision.
   - Transactional mail to relay addresses requires registering the sending
     domain with Apple, or `EmailService` delivery to those users fails.

## Build environment — verified 2026-08-26

Xcode 27.0, CocoaPods 1.16.2, Pods vendored, simulators available (iPhone 16 et al).
**CORRECTED:** the Xcode project defines only `Debug` and `Release`. The
`CUSTOM_DEBUG` / `CUSTOM_RELEASE` names in `shared/build.gradle.kts`
(`xcodeConfigurationToNativeBuildType`) do **not** exist in the app project, so
that mapping is dead configuration and `-configuration CUSTOM_DEBUG` silently
falls back to Release. Worth either creating those configs or deleting the
mapping — right now it misleads.

Firebase pods are at **11.8.0** while Android is on firebase-bom **34.18.0**.
Large skew; check App Check / Messaging behaviour parity before trusting either.

## W0 — BLOCKER FOUND AND FIXED: iOS did not compile at all (2026-08-26)

Before any migration work is meaningful, the iOS app has to build. It did not.

```
xcodebuild -workspace iosApp.xcworkspace -scheme iosApp \
  -configuration CUSTOM_DEBUG -destination "id=<iPhone 16 udid>"
=> ** BUILD FAILED **, XCODEBUILD_EXIT=65
```

25 Pod targets declare `IPHONEOS_DEPLOYMENT_TARGET` between `9.0` and `13.0`
(GTMSessionFetcher 10.0, PromisesSwift privacy bundle 9.0, SwiftProtobuf 11.0,
AppAuth / nanopb / GoogleUtilities / Firebase* / Google-Mobile-Ads-SDK 12.0–13.0).
Xcode 27 rejects anything below `15.0`. The failure happens during workspace
config, **before Kotlin compiles**, so it masks every downstream problem.

**Fix applied:** `post_install` hook in `iosApp/Podfile` pinning every pod target
(and the Pods project itself) to `16.0`, matching `platform :ios, '16.0'` and the
`ios.deploymentTarget = "16.0"` in `shared/build.gradle.kts`. Original saved as
`Podfile.bak`. `pod install` regenerated cleanly: 11 direct, 32 total pods.
`Pods/` itself was never hand-edited (CLAUDE.md §12 respected).

### Two process lessons worth keeping

1. **`xcodebuild` exit code is not the shell's exit code.** A trailing `tail`/`grep`
   masks it — the harness reported "exit code 0" for a build that exited 70.
   Always append `echo "XCODEBUILD_EXIT=$?"` immediately after xcodebuild and grep
   for `BUILD SUCCEEDED` explicitly. Never trust the task-notification summary.
2. **`-destination 'platform=iOS Simulator,name=iPhone 16'` silently failed to
   resolve** and xcodebuild fell back to `platform:macOS` ("My Mac"), producing a
   confusing platform-mismatch error. Use `-destination "id=<udid>"` from
   `xcrun simctl list devices available`. iPhone 16 = `51C7C4F9-AF94-4AA7-8DB0-012447524B83`.

**Implication for the plan:** this pod staleness is a symptom — Firebase pods sit at
11.8.0 while Android runs firebase-bom 34.18.0. The iOS side has not been built
against a current toolchain in some time, so expect more latent breakage as each
stubbed subsystem is switched on. Budget for it.

## iosMain compile drift — found by building (2026-08-26)

With the pod blocker cleared, the build reached Kotlin and surfaced 7 errors, all
from `iosMain` having drifted while nobody compiled it. Both fixed:

1. **Room 3 package rename missed on iOS.** `DatabaseDriverFactory.ios.kt` imported
   `androidx.room.Room` / `androidx.room.RoomDatabase`; Room 3.x lives in
   `androidx.room3` (the catalog pulls `androidx.room3:room3-runtime:3.0.1`).
   The Android counterpart was already on `androidx.room3`. Five of the seven
   errors were this one root cause cascading. It was the *only* remaining
   `androidx.room.` reference in `shared/src`.
2. **`SubscriptionViewModel` signature drift.** The VM gained
   `reconcilePurchasesUseCase: ReconcilePurchasesUseCase` (commonMain line 80);
   `KoinInitializer.android.kt:459` passes it, `KoinInitializer.ios.kt` did not.

### Parity gap noticed while comparing the two registrations (NOT a compile error)

`SubscriptionViewModel` takes `source: AppDestination?`, used to attribute where an
upgrade came from. Android passes the real `source`; **iOS hardcodes `source = null`**
(`KoinInitializer.ios.kt`, Subscription factory). So iOS loses upgrade-source
attribution in analytics and any source-dependent copy. Left as-is for now —
behaviour change, not a build fix — but it belongs on the W9 parity checklist.

**Standing lesson:** `iosMain` has no CI gate, so it silently rots against
`commonMain`. Every shared-VM signature change must be mirrored in
`KoinInitializer.ios.kt`. Worth an actual CI job (`:shared:compileKotlinIosSimulatorArm64`)
as part of this project — cheap, and it prevents the whole class of failure.

## CORRECTION: Material 3 Expressive risk was overstated (2026-08-26)

Measured instead of assumed. `androidApp/src/main` uses only **four**
expressive-only components:

| Component | Uses |
|---|---|
| `LoadingIndicator` | 17 |
| `MediumFlexibleTopAppBar` | 13 |
| `ToggleButton` | 6 |
| `CircularWavyProgressIndicator` | 2 |

The 195 `ExperimentalMaterial3ExpressiveApi` hits are mostly `@OptIn`
annotations at call sites, not distinct API surface. Everything else is plain
material3 (`Text`, `Icon`, `Surface`, `Scaffold`, `IconButton`, `FilterChip`,
`ElevatedCard`, `pulltorefresh`, `windowsizeclass`) that CMP has carried for
releases. CMP 1.9.3+ ships `MaterialExpressiveTheme`.

**Revised assessment:** the alpha26-vs-alpha08 delta is a four-component
question, not a wholesale gap. W7 demoted from "the gate" to a spike checkbox —
confirm those four resolve on CMP's material3, then proceed. W8 planning no
longer needs to wait.

## NEW WORKSTREAM W10: CocoaPods -> Swift Package Manager

CocoaPods trunk goes read-only by end of 2026 and the Kotlin CocoaPods plugin is
being superseded by direct XCFramework/SPM export. JetBrains ships a migration
guide: https://kotlinlang.org/docs/multiplatform/multiplatform-cocoapods-spm-migration.html

This is worth doing early, not late — the W0 blocker (25 pod targets with stale
`IPHONEOS_DEPLOYMENT_TARGET`) is precisely the class of problem SPM removes, and
all 11 current pods ship SPM packages. It also composes with RevenueCat:
`purchases-kmp` 3.x builds its iOS target against the native `purchases-ios`
**Swift package** via cinterop.

Touches: `shared/build.gradle.kts` (`cocoapods {}` -> XCFramework export),
the Xcode project (package dependencies instead of a pods workspace), and the
moko-resources static-framework resource-copy phase, which needs rethinking
under SPM.

## Swift layer had drifted too — 5 distinct errors (2026-08-26)

Kotlin compiled and linked clean; the failure moved to Swift. All five fixed:

1. **`AnalyticsBridge.swift` existed on disk but was never added to the Xcode
   target** — hence "cannot find 'AnalyticsBridge' in scope". Added via the
   `xcodeproj` gem (reachable with
   `GEM_HOME=/opt/homebrew/Cellar/cocoapods/1.16.2_1/libexec` +
   `/opt/homebrew/opt/ruby/bin/ruby`; system Ruby 2.6 lacks it, and
   `/opt/homebrew/bin/pod` is a bash wrapper, not Ruby).
2. `ItemAction.OnItemClick` gained `image: String? = null`. **Kotlin default
   arguments do not survive Kotlin/Native -> Swift interop**, so Swift must pass
   all three explicitly.
3. `RaidDetailAction.OnRefresh` became a `data object` — Swift needs
   `.shared`, no `initial:` argument. Caller in `RaidDetailView.swift` updated.
4. `RaidFormAction.OnDateTimeChange` no longer exists; the date/time flow moved
   to a picker (`OnDateTimeFieldClick` / `OnDatePicked` / `OnTimePicked` /
   `OnDismissDateTimePicker`). Swift `setDateTime` replaced with
   `openDateTimePicker()`, and the `RaidFormView` text binding made read-only.
5. `ItemDetailsView.swift:152` was a cascading diagnostic from (2).

These SwiftUI fixes are **throwaway** if the CMP port lands — done only to get a
green baseline that proves the toolchain end to end.

## GREEN BUILD + RUNNING ON SIMULATOR (2026-08-26)

`** BUILD SUCCEEDED **`, 0 errors. Installed and launched on iPhone 16 simulator
(`51C7C4F9-AF94-4AA7-8DB0-012447524B83`); onboarding renders correctly.

Full chain from red to green, in order — each fix only revealed the next:

1. 25 pod targets below Xcode 27's minimum deployment target (Podfile post_install)
2. `androidx.room` -> `androidx.room3` in `DatabaseDriverFactory.ios.kt`
3. missing `reconcilePurchasesUseCase` in `KoinInitializer.ios.kt`
4. `AnalyticsBridge.swift` on disk but absent from the Xcode target
5. four Swift call sites drifted against shared VM actions
6. `ItemDetailsView` — `Attributes.details` and `TableRecipe.tableRecipe` were
   crossed, and `ImmutableList<T>` bridges as `[KotlinBase]` so every element
   needs an explicit cast
7. linking x86_64 while `shared.framework` is arm64 — the shared module declares
   only `iosArm64()` + `iosSimulatorArm64()`, so build simulator with
   `ONLY_ACTIVE_ARCH=YES` (project `Debug` has it; `Release` does not)

### Two interop rules this cost us, worth remembering

- **Kotlin default arguments do not survive Kotlin/Native -> Swift.** Swift must
  pass every parameter explicitly.
- **`kotlinx.collections.immutable.ImmutableList<T>` bridges as `[KotlinBase]`**,
  losing the element type. Every element needs `as? T`. The Swift type checker
  reports this as "failed to produce diagnostic for expression", pointing at the
  whole `body` rather than the offending line — so treat that error as
  "something inside lost its type", and bisect by splitting the builder.

### Observed on device
Onboarding shows email + **Continue with Google** + guest. No Sign in with Apple
(W1/W2 still open), and Google sign-in is inert because `GoogleAuthClient.ios`
returns `null`.

## Sign in with Apple — backend + shared client landed (2026-08-26)

Backend (`thedome`, branch `ios-parity-apple-auth`) and client shared layer
(`RustHub`, branch `ios-parity-migration`) both committed and compiling.

**Backend** — `AppleAuthorizer` verifies the identity token against
`https://appleid.apple.com/auth/keys`, checks issuer, and matches `aud` against
a configured set (`APPLE_CLIENT_IDS`, comma-separated) rather than pinning one,
so a Services ID can be added later for web without code change. With no
audiences configured it refuses to verify rather than trusting anything.
`POST /auth/apple`, plus an APPLE branch in `/auth/upgrade` placed *before* the
bare-token branch, which means Google. Backend test suite passes.

**Client** — `AppleAuthClient` expect/actual. iOS delegates to a new
`IosAppleAuthBridge` (same shape as `IosAppCheckBridge`), because
`ASAuthorizationController` needs a presentation anchor and delegate that are
far easier to provide from Swift. Android's actual is inert.

### What adding one enum constant actually cost

`AuthProvider.APPLE` broke **11 exhaustive `when` expressions** across
commonMain and androidApp — 3 ViewModels, `RemoteConfig`, and 4 Android UI
files. Worth knowing before touching that enum again: it is not a cheap change,
and the compiler is the only thing that finds them all.

### Still open on this workstream

- **Swift side of the bridge is not written.** `signIn()` reports
  "not configured" rather than hanging, so nothing breaks, but Apple sign-in
  does not work end to end yet. That is the next concrete step.
- `GoogleAuthClient.ios` still returns `null` — Google sign-in on iOS remains
  inert even though the pod is vendored.
- Apple private-relay duplicate accounts: unaddressed by design, flagged for the
  human. See the account-linking note in `AuthService`.

## Apple sign-in verified end to end on the simulator (2026-08-26)

Swift half of the bridge written and wired; observed working, not assumed.

`AppleSignInBridge.swift` runs `ASAuthorizationController` with a delegate and a
presentation anchor resolved from the foreground `UIWindowScene`, and
`iOSApp.init` installs it into `IosAppleAuthBridge` alongside the existing
AppCheck/Crashlytics/Analytics bridges. Added `iosApp.entitlements` with
`com.apple.developer.applesignin` and pointed `CODE_SIGN_ENTITLEMENTS` at it.

**Observed on iPhone 16 simulator:** "Continue with Apple" renders above Google
(the display order in `RemoteConfig` puts Apple first, and `RemoteConfig.ios`
returns `true` for every key except VK). Tapping it presents iOS's own
"Sign in to your Apple Account" dialog — the correct response on a simulator
with no Apple Account — with a spinner on the button. Dismissing clears the
spinner, raises no error snackbar, and leaves the app running.

That single dialog proves a lot at once: the entitlement is accepted (without
it `ASAuthorization` fails with error 1000 and no dialog appears at all), the
Kotlin↔Swift closure crossing works in both directions, the controller got a
valid anchor, and `updateLoadingAuthProvider` sets and clears correctly.
What is *not* proven is a real token round-trip — that needs an Apple Account
on a device or a simulator signed into one.

### Gotchas worth keeping

- **Add every new Swift file to the Xcode target.** `project.pbxproj` has no
  synchronized file groups (`objectVersion = 54`), so a file on disk is
  invisible to the compiler — exactly how `AnalyticsBridge.swift` was lost.
  Use the `xcodeproj` gem, reachable with
  `GEM_HOME=/opt/homebrew/Cellar/cocoapods/1.16.2_1/libexec` +
  `/opt/homebrew/opt/ruby/bin/ruby`.
- **A user-cancelled sheet is not an error.** `ASAuthorizationError.canceled`
  is reported to the shared layer as `(nil, nil, nil)` so no snackbar fires,
  but the completion still runs — otherwise the shared coroutine never resumes
  and the button spins forever.
- Adding entitlements did not break simulator signing.

## BLOCKED: Google sign-in on iOS needs console work (2026-08-26)

`iosApp/iosApp/GoogleService-Info.plist` contains **only** `ANDROID_CLIENT_ID`.
There is no `CLIENT_ID` and no `REVERSED_CLIENT_ID`, which means the iOS app was
registered in Firebase without an iOS OAuth client. `GIDSignIn` cannot run
without one, so no amount of Swift or Kotlin makes Google sign-in work on iOS.

`Info.plist` also has no `CFBundleURLTypes` and no `GIDClientID` — both required
for the OAuth callback — but those only become fillable once the client exists.

**Needs a human, in the Firebase / Google Cloud console:**
1. Add an iOS app / OAuth client for bundle id `pl.cuyer.rusthub.ios`.
2. Download the regenerated `GoogleService-Info.plist` (it will then carry
   `CLIENT_ID` and `REVERSED_CLIENT_ID`).
3. Add `GIDClientID` and a `CFBundleURLTypes` entry with the reversed client id
   to `Info.plist`.
4. Add the new iOS client id to the backend's `GOOGLE_CLIENT_IDS`.

Writing `GoogleSignInBridge.swift` before step 1 would be untestable, so it is
deliberately not written yet. `GoogleAuthClient.ios` stays a stub.

### Fixed while here: backend rejected every non-Android Google token

`GoogleAuthorizer` pinned `aud` to a single `googleClientId`. Android, iOS and
web each sign with their own client id, so an iOS token would have been rejected
even after the console work. Now checks `aud` against a set
(`GOOGLE_CLIENT_IDS`, defaulting to `googleClientId` so existing deployments are
unaffected) — the same shape as `AppleAuthorizer`. Backend tests pass.

This is the second time a single-audience assumption would have silently broken
iOS. Worth checking any other place that pins a platform-specific identifier.

## W7 ANSWERED: the Material 3 Expressive gap is not a blocker (2026-08-26)

Built `:cmpspike`, an iOS-only Gradle module on Compose Multiplatform 1.10.3
with `org.jetbrains.compose.material3:material3:1.10.0-alpha05`, containing one
composable that uses all four Expressive-only components `androidApp` actually
needs. Kept out of `:shared` and `:androidApp` so the spike cannot destabilise
either.

```
./gradlew :cmpspike:compileKotlinIosSimulatorArm64
BUILD SUCCESSFUL
```

`MediumFlexibleTopAppBar`, `LoadingIndicator`, `CircularWavyProgressIndicator`
and `ToggleButton` **all exist and compile for iOS**. The single failure on the
first attempt was an opt-in, not a missing API: `ToggleButton` is gated behind
`ExperimentalMaterial3Api`, not `ExperimentalMaterial3ExpressiveApi`. Widening
the opt-in fixed it.

**Conclusion: W8 (the full UI port) is unblocked, and my original risk
assessment was wrong.** The Jetpack-alpha26-vs-CMP-alpha08 version delta looked
alarming in the abstract, but the Android UI only touches four Expressive
components and CMP's alpha carries all of them. The human's pushback on this
was correct; measuring settled it in one small module.

### Caveat on what this does and does not prove

It proves the APIs **exist and compile**. It does not prove they **render
identically** to Jetpack alpha26, and it does not cover the rest of the port —
Navigation 3 destination-key serialisation on iOS, moko-resources under CMP,
paging, and Coil are all still unproven. Those are W8 work, not W7.

## W10 stage 1 done: Kotlin CocoaPods plugin removed (2026-08-26)

The `:shared` framework is no longer delivered as a pod. Xcode builds and embeds
it directly through an `embedAndSignAppleFrameworkForXcode` build phase.

What changed:
- `shared/build.gradle.kts`: `cocoapods { }` block and the
  `kotlinCocoapods` plugin removed; the framework is now declared on each iOS
  target via `binaries.framework { baseName = "shared"; isStatic = false }`.
  The root `build.gradle.kts` plugin alias went too.
- `iosApp/Podfile`: `pod 'shared'` removed (10 direct pods now, was 11).
- The Xcode build phase was added by
  `XCODEPROJ_PATH=... GRADLE_PROJECT_PATH=':shared' ./gradlew :shared:integrateEmbedAndSign`.

**Do not also run `:shared:integrateLinkagePackage`.** It wires a local SwiftPM
package at `iosApp/KotlinMultiplatformLinkedPackage` that only exists when the
build declares `swiftPMDependencies { }`. With none declared, nothing generates
it and every subsequent build dies at package resolution:
`the package at '.../KotlinMultiplatformLinkedPackage' cannot be accessed`.
The recovery is to reset `project.pbxproj` and re-run only `integrateEmbedAndSign`.

`isStatic = false` means moko-resources ride inside the framework, so the
`copyPodFrameworkResourcesToApp` phase the moko warning talks about is not
needed. That warning fires regardless and is noise here.

**Verified:** `BUILD SUCCEEDED`, installed and launched on the iPhone 16
simulator, onboarding renders with both Apple and Google buttons.

Stage 2 — moving the eleven third-party pods (Firebase, GoogleSignIn,
Google-Mobile-Ads-SDK, UMP, SwiftProtobuf) to SPM — is still open. CocoaPods
still works; it is the Kotlin plugin that was the urgent half.

## W8 started: :composeUi compiles for iOS (2026-08-26)

New `:composeUi` module holding shared Compose Multiplatform UI, with the first
real screen ported — Onboarding, rendering the actual `OnboardingState` and
emitting the actual `OnboardingAction`, so the shared `OnboardingViewModel`
drives it unchanged.

`./gradlew :composeUi:compileKotlinIosSimulatorArm64` → BUILD SUCCESSFUL, and
`:androidApp` and `:shared` still compile.

That clears three of the four unknowns findings.md flagged after W7:
- **moko-resources works under CMP** via `dev.icerock.moko:resources-compose`
  (`stringResource(SharedRes.strings.x)`), wrapped in one `stringRes` helper so
  the plumbing can change in one place.
- **koin-compose resolves** alongside the shared Koin graph.
- **Expressive components compose in real screen code**, not just the probe.

Navigation 3 destination-key serialisation on iOS, paging and Coil are still
unproven — they belong to the screens that use them.

Needed a new string: `continue_with_apple`. Android was unaffected because its
`AuthProviderButton` groups APPLE into the inert branch.

### Framework topology — decided, not yet applied

Hosting Compose on iOS needs a decision, because **two Kotlin frameworks in one
app means two copies of the Kotlin runtime and of `:shared`**. `:composeUi`
depends on `:shared`, so building both as frameworks duplicates everything.

Chosen: **one framework, produced by `:composeUi`, with
`baseName = "shared"` and `export(projects.shared)`**, and `:shared` stops
producing its own. Swift keeps writing `import shared` and sees both the
ViewModels and the Compose view controllers, so none of the ~50 existing Swift
files change. The Xcode embed phase then has to be re-pointed at `:composeUi`:

```
XCODEPROJ_PATH=... GRADLE_PROJECT_PATH=':composeUi' ./gradlew :composeUi:integrateEmbedAndSign
```

Rejected alternatives: two frameworks (duplicate runtime), and moving the UI
into `:shared` directly (applies the Compose plugin to the Android target too,
putting CMP's material3 on `androidApp`'s classpath next to its own alpha26 —
unnecessary risk to the shipping app while the port is incremental).

## W8: Compose renders on iOS, but the framework topology has to change (2026-08-26)

Got Compose Multiplatform running inside the iOS app and hit two runtime issues.
Both are now understood; the first is fixed, the second decides the module layout.

### 1. FIXED — CMP requires a plist key, and says so
```
kotlin.IllegalStateException: Error: `Info.plist` doesn't have a valid
`CADisableMinimumFrameDurationOnPhone` entry, or has it set to `false`.
```
Compose's own `PlistSanityCheck` throws at startup without it. Added
`CADisableMinimumFrameDurationOnPhone = true` to `iosApp/iosApp/Info.plist`.
Excellent error message — it names the exact key and the opt-out.

### 2. THE REAL CONSTRAINT — moko resources live in :shared's framework
With `:composeUi` producing the app's framework instead of `:shared`, Compose got
as far as calling `OnboardingScreen` and then died:
```
FileFailedToInitializeException ... at kfun:pl.cuyer.rusthub.SharedRes.strings
```
Cause, confirmed by inspecting both bundles: moko generates
`RustHub:shared.bundle` **inside `:shared`'s framework**
(`shared/build/bin/iosSimulatorArm64/debugFramework/shared.framework/`). When
`:shared` stops producing a framework, that bundle ships nowhere, and every
`SharedRes` access fails at class-init. With `:shared` producing the framework
again the bundle is present in `iosApp.app` and the app runs.

**So the "one framework from :composeUi exporting :shared" plan does not work as
drawn.** It is right about needing a single framework — two would duplicate the
Kotlin runtime — but the framework has to be the one moko puts resources in.

**Revised plan:** move the Compose UI *into* `:shared`, applying the Compose
Multiplatform plugin there but keeping the Compose dependencies in `iosMain`
only at first. `:shared` then keeps producing the single framework, resources
keep working, and `androidApp` sees no Compose dependency change until the port
is ready to switch it over. `:composeUi` becomes a staging area or goes away.

### State right now
Backed the topology change out rather than leave the app crashing:
`:shared` produces the framework again, Onboarding is SwiftUI again, and the app
builds, installs and runs. `:composeUi` still compiles and links on its own, so
the ported screen and the `ComposeUIViewController` entry point are kept.
The `CADisableMinimumFrameDurationOnPhone` key stays — it is needed either way
and harmless meanwhile.

Also worth noting: moko resource delivery on iOS used to come from the CocoaPods
integration (`copyPodFrameworkResourcesToApp`). After dropping that plugin it
works only because the bundle sits inside `:shared`'s dynamic framework. That is
a load-bearing detail for anything that changes which module ships the framework.

## W8: Compose Multiplatform renders on iOS, driven by the shared ViewModel (2026-08-26)

The Compose UI now lives in `shared/src/iosMain/kotlin/pl/cuyer/rusthub/ui/`, with
the Compose Multiplatform plugin applied to `:shared` and the Compose
dependencies scoped to `iosMain`. `:composeUi` is deleted — it existed only to
answer the topology question, and the answer was "put it in `:shared`".

Why this arrangement:
- `:shared` keeps producing the single framework, so moko's
  `RustHub:shared.bundle` still ships (the constraint found last tick).
- `androidApp` is untouched: it still resolves
  `androidx.compose.material3:material3:1.5.0-alpha26`, and CMP's material3
  does **not** appear on its classpath. Verified by reading the
  `developmentDebugRuntimeClasspath` dependency tree, not by assumption.
- Moving the composables to `commonMain` later is a file move plus widening the
  dependency scope, once androidApp is ready to switch.

### Verified on the iPhone 16 simulator
Onboarding is Compose, not SwiftUI. The screenshot shows Material 3 components
rendering on iOS with:
- "Welcome to RustHub" **resolved through moko `SharedRes`** — so resources work
  under Compose Multiplatform, on device, not just at compile time.
- "Continue with Apple" and "Continue with Google" rendered from
  `state.availableSocialAuthProviders`, which only populates after the shared VM
  runs `remoteConfig.fetchAndActivate()` and `updateAvailableSocialAuthProviders()`.
  That is the ViewModel driving the UI for real.
- "Continue" correctly disabled, matching `state.email` being blank.

### NOT verified
**Taps flowing back into the ViewModel.** The simulator input tool entered a
crash loop and stopped accepting `tap`, so the UI→VM direction is unproven. The
VM→UI direction is proven. Do not claim the loop is closed until a tap is
observed dispatching an `OnboardingAction`.

### Remaining parity gaps on this screen
- **No theme.** It renders with stock `MaterialExpressiveTheme` defaults —
  the purple accent is Material's, not RustHub's. The Android colour scheme,
  typography and shapes still need porting.
- The SwiftUI shell still owns navigation, UiEvent handling and the nav title.
  That is fine for now but is not the end state.
- Layout is close to but not identical with the Android screen (no hero image,
  no legal links row).

## Theme ported to iOS; moko fonts work under CMP (2026-08-26)

`shared/src/iosMain/.../ui/theme/` now carries `Color.kt` (copied verbatim from
androidApp — plain Compose `Color` values, nothing Android-specific),
`Theme.kt` (`RustHubTheme`) and `Typography.kt`.

Observed on the simulator: RustHub green replaces Material's purple, the
near-square `RustHubShapes` are visible on the text field, the pale-green
`BackgroundLight` fills the screen, and **Kanit renders** — so moko *fonts*
work under Compose Multiplatform on iOS as well as strings.

Three differences from the Android theme, all deliberate:
- **No dynamic colour.** It is an Android 12+ feature with no iOS equivalent, so
  `RustHubTheme` takes no `dynamicColor` parameter.
- **No `LocalSpacing`** until a ported screen needs it.
- **Typography is a `@Composable` function, not a top-level `val`.** moko exposes
  fonts to Compose via `asFont()`, which is itself composable and returns null
  until loaded; Android reaches the same files through `fontResourceId`, an
  Android resource id with no iOS equivalent. Empty families throw, so it falls
  back to `FontFamily.Default` while unresolved.

Two gotchas:
- The expressive `Shapes` slots (`largeIncreased`, `extraLargeIncreased`,
  `extraExtraLarge`) and `MotionScheme.expressive()` all need
  `ExperimentalMaterial3ExpressiveApi`; a file-level `@file:OptIn` is tidiest.
- **A Compose root with no `Surface` is transparent**, showing the host's white
  rather than the theme background. Wrap the content in
  `Surface(Modifier.fillMaxSize())`.

`Color.kt` is now duplicated between androidApp and shared. That is intentional
and temporary: the two collapse into one commonMain file when androidApp moves
to Compose Multiplatform, and until then a colour change must be made in both.

Remaining on this screen: no hero image, no legal links, and the SwiftUI
navigation bar still paints its own white strip above the Compose content — a
seam that disappears once navigation moves into Compose.

## Navigation 3 runs on iOS — last structural unknown cleared (2026-08-26)

`NavDisplay` renders on the simulator with `AppDestination` as a real Navigation
3 key. `NavKey.ios.kt` was a bare marker interface; it is now the same
`androidx.navigation3.runtime.NavKey` typealias Android uses.

Dependency shape, which cost a round trip:
- **`org.jetbrains.androidx.navigation3:navigation3-runtime` does not exist.**
  Only `navigation3-ui` has a separate JetBrains multiplatform build. The
  runtime comes from `androidx.navigation3:navigation3-runtime`, which is
  already multiplatform — the catalog entry `androidx-navigation` works on iOS
  unchanged.
- Published `navigation3-ui` versions top out at `1.2.0-alpha02`, not the
  `1.10.0-alpha06` the Compose Multiplatform 1.10 release notes mention. Check
  `maven-metadata.xml` rather than trusting the docs' version numbers.

Two API details in this version: `entry` is a scope member of
`entryProvider { }` and must not be imported, and `NavDisplay`'s `onBack` takes
`() -> Unit`, not `(Int) -> Unit`.

The back stack is a plain `mutableStateListOf` for now. `rememberNavBackStack`
would survive process death but needs polymorphic serializers for every
`AppDestination`; all 22 already carry `@SerialName`, so that is a small,
separate step.

### Where the port stands
- `:shared` builds the single iOS framework and carries the Compose UI in
  `iosMain`; `androidApp` is untouched and still on androidx material3 alpha26.
- Onboarding renders in Compose with RustHub's theme, Kanit, moko strings, and
  shared ViewModel state, inside a Compose-owned `NavDisplay`.
- Everything proven: material3 Expressive, moko strings, moko fonts,
  koin, theme, Navigation 3. Nothing structural is left unknown.
- Remaining is volume: 21 more destinations, plus paging and Coil, which appear
  first on the Server and Item lists.

## Paging, Coil and Koin-from-Compose on iOS (2026-08-26)

- **`androidx.paging:paging-compose` works on iOS.** `LazyPagingItems` and
  `collectAsLazyPagingItems()` compile against the existing catalog entry; no
  separate multiplatform artifact is needed. `ServerListScreen` is ported and
  consumes `ServerViewModel.paging` directly.
- **Coil 3 resolves** for the iOS target, but is *not yet exercised* — no ported
  screen loads a network image so far. Do not treat it as proven until one does.
- **`GlobalContext` does not resolve from a Kotlin/Native source set.**
  `org.koin.mp.KoinPlatform.getKoin()` is the multiplatform-safe accessor and
  works. This matters a lot: it means the nav display resolves its own
  ViewModels, instead of 22 destinations' worth being threaded across the Swift
  boundary.

`RustHubNavDisplay` now registers Onboarding and ServerList, resolves each
ViewModel through Koin, and routes `UiEvent.Navigate` / `NavigateUp` into the
back stack — so navigation stays where the shared ViewModels already put it.
Verified running on the simulator: Onboarding renders with Koin-resolved VMs.

**Not verified:** the ServerList entry itself. Reaching it needs a tap, and the
simulator input tool is still in its crash loop, so nothing has driven the app
past Onboarding. The entry compiles and its ViewModel resolves the same way
Onboarding's does, but it has not been seen on screen.

## ServerList renders; it is empty because App Check rejects the simulator (2026-08-26)

Verified the ServerList destination by temporarily launching straight into it
(`RustHubNavDisplay(startDestination = ServerList)`), since the simulator input
tool is still crash-looping and nothing can tap. The screen renders — themed
background, no crash, ViewModel resolved — but shows no rows.

The cause is **not** the port. From the device log:

```
AppCheckBridgeException: HTTP status code: 403
URL: https://firebaseappcheck.googleapis.com/v1/projects/rust-hub-a705d/
     apps/1:791569076001:ios:4baaf569f229564d17f860:exchangeDebugToken
```

`AppCheckDebugProviderFactory` mints a debug token on first launch and prints it,
but Firebase rejects it until it is registered. Every API request therefore
fails App Check, so the paging source has nothing to serve.

**Needs a human, in the Firebase console** — App Check → Apps → the iOS app →
Manage debug tokens → add:

```
2704627A-5890-426D-B134-ECC8B7F85D49
```

The token is per install on this simulator; wiping the app regenerates it, and
the new one is printed at launch under `[AppCheckCore][I-GAC004001]`.

There is an alternative for automated runs: `shared/build.gradle.kts` reads
`RUSTHUB_APPCHECK_BYPASS_TOKEN` into `SharedBuildConfig.APP_CHECK_BYPASS_TOKEN`,
which the client sends as `X-AppCheck-Bypass`. That needs the shared secret the
backend accepts, which is not in the repo.

**So: no networked screen can be verified on the simulator until App Check
passes.** Rendering, theming, navigation and ViewModel wiring are all
verifiable; anything that needs live data is not.

## Latent bug found: three iOS screens crashed on open (2026-08-26)

Porting Settings surfaced a pre-existing defect that has nothing to do with
Compose. Opening it crashed with:

```
InstanceCreationException: Could not create instance for
'[Factory: SettingsViewModel]'
Caused by: NoDefinitionFoundException: No definition found for type
'dev.icerock.moko.permissions.ios.PermissionsControllerProtocol'
```

`PermissionsController` was never registered in `KoinInitializer.ios.kt`.
**Three ViewModels take one** — `SettingsViewModel`, `ServerDetailsViewModel`
and `RaidFormViewModel` — so all three crashed the instant their screen opened,
**in the existing SwiftUI app too**. The SwiftUI Settings, server-details and
raid-form screens could never have worked.

The fix is not a one-liner: on iOS moko ships `PermissionsController` as a bare
`PermissionsControllerProtocol` typealias with **no implementation in the
published artifacts** (`permissions-compose` has no iOS variant). The app has to
provide one, so `IosPermissionsController` implements it against
`UNUserNotificationCenter`. RustHub only ever requests `REMOTE_NOTIFICATION`, so
that is what it implements; other permissions report granted rather than
blocking a caller on something the app never asks for.

It deliberately does **not** register for APNs — iOS push is not implemented
(`MessagingTokenManager.ios` still returns null) and Firebase Messaging owns
that registration when it is (W6).

**Verified:** Settings now resolves and renders instead of crashing. It sits on
its loading indicator because the user data behind it needs the API, which App
Check is still blocking — consistent with the known blocker, not a new fault.

## Item and Monument lists ported; Coil now actually used (2026-08-26)

Five destinations are registered in `RustHubNavDisplay` now: Onboarding,
ServerList, ItemList, MonumentList, Settings. Each resolves its own ViewModel
through `KoinPlatform` and routes `UiEvent` into the back stack.

`ItemListScreen` and `MonumentListScreen` render `coil3.compose.AsyncImage`
against `ItemSummary.image` and `Monument.iconUrl`, so Coil is no longer just a
resolved dependency — it is compiled into real screen code. It still has not
been seen *loading* an image, because the lists come from the API and App Check
blocks that; the images themselves are CDN URLs and should load as soon as a
list has rows.

Ported so far (5 of 22 destinations):

| Destination  | Renders | Live data |
|--------------|---------|-----------|
| Onboarding   | yes, observed | n/a |
| Settings     | yes, observed (stuck on loading) | blocked by App Check |
| ServerList   | yes, observed (empty) | blocked by App Check |
| ItemList     | compiles, not observed | blocked by App Check |
| MonumentList | compiles, not observed | blocked by App Check |

The pattern is now mechanical: read the feature's `State`/`Action`, write a
stateless composable, add an `entry<Destination>` that resolves the ViewModel
and wires `NavigateOnUiEvent`. Nothing structural remains.

## App Check is genuinely blocking, and iOS had no environment switch (2026-08-26)

Tested the assumption rather than carrying it: `AppCheckPlugin` **throws**
`AppCheckUnavailableException` when no token is available (line ~126), so the
request never leaves the device. The empty screens really are App Check, not a
paging or wiring fault.

Probed both backends directly:

```
prod  https://api.rusthub.me/servers      -> 403   (App Check enforced)
dev   https://api.dev.rusthub.me/servers  -> 503   (not running)
```

So pointing the app at dev would not have unblocked verification either.

### Parity gap found and fixed: iOS hardcoded production

`NetworkConstants.ios` returned a hardcoded `https://api.rusthub.me/`, while
Android resolves its base URL per product flavor via
`AndroidEnvironmentConfigHolder` (`development` -> api.dev, `production` -> api).
iOS had no equivalent at all. The leftover `@OptIn(ExperimentalNativeApi::class)`
on a constant suggests it once switched on build type and was simplified away.

The value now comes from BuildKonfig, **defaulting to production so nothing
changes**, overridable with `-PRUSTHUB_BASE_URL=...` or the env var.

Deliberately *not* keyed on `Platform.isDebugBinary`: a debug build silently
talking to a different backend than the developer expects is a nasty surprise,
and iOS splits on configuration rather than flavor, so mapping it onto Android's
flavors would not have been honest. I wrote that version first and backed it out.

## App Check bypass works — and it exposed a deeper failure (2026-08-26)

The human supplied the `RUSTHUB_APPCHECK_BYPASS_TOKEN` secret. Passing it as an
env var to `xcodebuild` reaches the Gradle build phase, lands in BuildKonfig and
is sent as `X-AppCheck-Bypass`. Confirmed on device:

```
method=GET  path=/config/limits    status=200  appCheck=bypass
method=POST path=/auth/anonymous   status=200  appCheck=bypass
```

Zero App Check 403s. **Do not commit this token** — it only ever lives in the
build environment and in `build/`, never in a tracked file.

### But the list is still empty, and the cause is NOT App Check

With the bypass in place:

```
method=GET path=/servers status=401
```

`/servers` needs a session, and launching the nav display straight at ServerList
skips the sign-in that creates one. So that particular emptiness was my test
method, not a defect.

Driving the real path instead — dispatching `OnContinueAsGuest` on launch —
`POST /auth/anonymous` returned **200**, yet:

- the app stayed on Onboarding,
- `continueAsGuestLoading` went back to false,
- and an instrumented collector on `viewModel.uiEvent` logged
  `collector attached` but **never received `Navigate(ServerList)`**.

So anonymous auth succeeds at the HTTP layer and then something between the
response and `Result.Success` fails. `AuthAnonymouslyUseCase` does more than the
call — it writes the user through `dataSource.insertUser` (Room) before emitting
Success, and `catchAndLog` turns any failure there into a **snackbar**.

**That is why it looked like nothing happened: the Compose nav display had no
snackbar host, so every shared-ViewModel error was silently swallowed.**

### Fixed as part of this: snackbars now have a host

`RustHubNavDisplay` is now a `Scaffold` with a `SnackbarHost` collecting
`SnackbarController.events`. This is required for parity regardless — every
shared ViewModel reports failures through that singleton — and it is what will
show the real error on the next run.

### Next step when work resumes
Run with the bypass and read the snackbar text on the Onboarding screen. The
prime suspect is Room on iOS: `DatabaseDriverFactory.ios.kt` had never compiled
before this migration (it still imported `androidx.room` instead of
`androidx.room3`), so the iOS database has almost certainly never been opened
successfully, and the legacy SQLDelight destructive-migration path has never run.

Verified state at stop: `:shared` compiles for iOS, `:androidApp` compiles, the
temporary sign-in harness and diagnostic logging are removed, and the snackbar
host is kept.

## ROOT CAUSE FIXED: Keychain bridging, not Room (2026-08-30)

The silent guest sign-in failure was `IosSecureTokenStorage`, not Room. It cast
`NSMutableDictionary as CFDictionaryRef` — Kotlin/Native rejects that at runtime
(`NSDictionaryAsKMap cannot be cast to CPointer`; toll-free bridging is not a
Kotlin cast). Every `save()` threw → `SessionPersistenceException` → generic
"auth error" snackbar. Session never persisted since the file was written.

Rewrote storage pure-CF (`CFDictionaryCreate` + `CFBridgingRetain`,
multiplatform-settings pattern). Also left a permanent `Napier.e` at the
persistence catch — the cause was invisible before because it only went to
Crashlytics.

**VERIFIED END TO END on simulator (2026-08-30):** guest sign-in → Keychain save
→ Room upsert → `Navigate(ServerList)` → Compose NavDisplay swap → ServerViewModel
paging → 4× `GET /servers 200` → real server rows rendered in themed Compose
LazyColumn (Kanit, RustHub green). **Room on iOS works** — paging reads it.

Merged main into both branches (clean; backend compiles, tests untouched).

## MILESTONE: app root is Compose; Swift is one host file (2026-08-30)

`iOSApp.swift` now embeds a single `ComposeRootView`
(`UIViewControllerRepresentable` → `RustHubRootViewController()`); everything
visible is Kotlin. New `RustHubRoot` composable mirrors Android's
`NavigationRoot` shape: StartupViewModel gate (LoadingIndicator → start
destination from state), snackbar host, theme, then `RustHubNavDisplay`.
SwiftUI RootView/ContentView/NavigationRouter are now dead code (left on disk,
unreferenced — deletion is a later cleanup).

Verified on simulator: cold start lands directly in Compose ServerList with
live rows (session persisted across relaunch — Keychain fix holds), safe-area
padding correct after applying Scaffold's padding (a Compose root ignores the
notch otherwise), Cyrillic server names render.

Still missing vs Android root: bottom tab bar, ad banner slot, rating prompt,
back-gesture polish. Next: bottom tabs in Compose + port remaining detail
screens (ServerDetails first — tap navigation already wired via
ServerAction.OnServerClick → UiEvent).

## SwiftUI deleted; Compose tabs live (2026-08-30)

36 SwiftUI files (all Features/*, ContentView, Navigation, Shared wrappers)
removed from disk and the Xcode target. Swift host is now 5 files: iOSApp.swift,
ComposeRootView.swift, CrashReporter.swift, AnalyticsBridge.swift,
AppleSignInBridge.swift — bridges only, zero screens.

Bottom bar (M3 NavigationBar, Compose) verified on simulator: Servers pill
selected, Items/Monuments/Settings alongside, live list behind it. Back stack
hoisted to RustHubRoot; tab switch swaps the single stack (Android keeps one
stack per tab — interim gap, per-tab state not preserved). Raids/Farming tabs
absent until those screens port; Settings holds a slot until a top bar exists.

Icons: `compose.materialIconsExtended` works on iOS via CMP plugin.

## PIVOT EXECUTED: androidApp Compose UI is moving to commonMain (2026-08-30)

Human directive: no new iOS-side UI — the Android Compose app IS the app; make
it multiplatform. Interim iosMain screens die as common ones replace them.

Done so far:
- Whole Compose stack commonMain as `api` (runtime/foundation/ui, CMP material3
  **1.12.0-alpha03** per human pointer, wsc, icons, moko-compose, koin-compose,
  Nav3, paging, coil+ktor3).
- Theme (8 files) + TestTags + **all 52 designsystem files** now commonMain
  (`pl.cuyer.rusthub.ui.*`). androidApp imports rewritten; compiles.
- iOS app builds & runs on the shared designsystem.

### Version truth (checked, not remembered — memory here goes stale fast)
- CMP material3 `1.12.0-alpha03` wraps **Jetpack 1.5.0-alpha22** (pom). Android
  app was alpha26 → residual gaps hit and patched:
  - `SearchBarScrollBehavior.scrollState` (alpha23+): alpha22 keeps direct
    `scrollOffset/contentOffset` members. Helpers use direct members.
  - non-interactive expressive `ListItem` overload (alpha23+): wrapper calls the
    interactive one with inert onClick for now.
- klib `strings` dump beats release notes for "does this API exist here".

### expect/actual seams added
- `platformDynamicColorScheme` (Android 12+ dynamic vs static)
- `rememberWindowSizeClass` (CMP wsc android target is an androidx passthrough
  that still demands an Activity; iOS has the 0-arg)
- Sheet reflection (`dispatchRawDeltaCompat` etc.) android actual = JVM
  reflection; iOS actual = no-op degrade
- `keyboardAsState` rewritten multiplatform via `WindowInsets.ime` bottom
- `rememberImageRequest` via coil `LocalPlatformContext`
- `Flag.toImageResource()` common; android-only `toDrawable()` stays for legacy

Gotcha: koin-compose had no version in the catalog (BOM-supplied) — the
embedAndSign Gradle invocation resolved it as `io.insert-koin:koin-compose:`
(empty) and failed; pinning version.ref fixed it.

Next: move feature screens + NavigationRoot/NavigationEntries to commonMain,
expect/actual the ad slots + platform utils they touch, delete interim iosMain
screens, wire iOS root to the real NavigationRoot.

## ALL 37 FEATURE SCREENS IN COMMONMAIN (2026-08-30)

Every androidApp screen (about/auth/farming/item/monument/onboarding/raid/
server/settings/subscription) now lives in `pl.cuyer.rusthub.ui.feature.*` in
commonMain. `:shared` compiles both targets, `:androidApp` compiles, iOS app
builds and runs. androidApp retains only: MainActivity, Application,
NavigationRoot/Entries, RustHubBackground, ads/, widgets, di.

New seams this pass: PlatformWebView (WebView / WKWebView via UIKitView),
platformUses24HourClock, rememberScreenHeightDp, platformPackageName,
platformVersionCode, rememberOssLicensesOpener + ossLicensesAvailable (gated
row on iOS), openAdInspector + adInspectorAvailable, ReportFirstDrawWhen,
BackHandler → org.jetbrains.compose.ui:ui-backhandler:1.10.3.

### Portability gotchas (session-hardened)
- **BSD sed has no `\b`** — patterns with it match nothing, silently. Use perl.
- CMP m3 1.12.0-alpha03 = Jetpack alpha22 exactly; two alpha23+ APIs shimmed.
- `String.format` JVM-only → `format1()` helper / padStart.
- moko accessors `.resourceId`/`.drawableResId` are androidMain-only — moko
  compose functions take the resource objects directly.
- oss-licenses class needed as dep of :shared androidMain once AboutScreen moved.
- NSDateFormatter.dateFormatFromTemplate accepts null locale = current.

### Still androidApp-only (next)
NavigationRoot + NavigationEntries + BottomNavItem + NavigationState +
ObserveAsEvents + RustHubBackground + ads composables. Move next with:
explicit NavDisplay enter/exit transitions (human: current default switch looks
wrong) + iOS swipe-back wrapper, AdBannerSlot expect/actual, RatingPromptHost
expect/actual. Then iOS root uses the real NavigationRoot and interim iosMain
screens (OnboardingScreen etc. in ui/) get deleted.

## MILESTONE: real NavigationRoot runs on iOS (2026-08-30)

iOS now boots RustHubTheme → startup gate → RustHubBackground → the SAME
NavigationRoot/NavigationEntries/NavigationState as Android. All interim iOS
screens deleted. Observed on simulator: full ServerScreen (search bar + gear,
force-wipe countdown card, filter chips, flag icons, status/cycle/players/
ranking rows, scroll-to-top FAB) and Android's five-tab bar
(Servers/Items/Monuments/Raids/Farming).

What it took, in order — each one found by crash, all now permanent:
1. **`expect interface NavKey` was the entry<K> blocker** — opaque in
   commonMain. Replaced with a plain typealias to androidx NavKey (runtime is
   multiplatform); actuals deleted.
2. **BaseViewModel iOS actual never extended ViewModel** → every
   koinViewModel<T> bound failed. Collapsed expect/actual into one commonMain
   `abstract class BaseViewModel : ViewModel()` (also fixes the iOS scope
   leak — MainScope with no clear()).
3. Lifecycle family unified (substitution org.jetbrains.androidx.lifecycle →
   androidx.lifecycle 2.10.0); vm-navigation3 switched to the jetbrains
   artifact; runtime resolves 1.2.0-beta01 → rememberNavBackStack now takes
   SavedStateConfiguration first.
4. **NavKey polymorphism at runtime**: rememberNavBackStack throws on iOS
   without a SavedStateConfiguration whose serializersModule registers every
   destination — appDestinationSavedStateConfiguration registers all 22.
5. **moko-resources-compose painterResource crashes on iOS under CMP 1.10**
   (`skiko.SystemTheme → compose.ui.SystemTheme` cast; 0.26.4 is latest).
   Own expect/actual painterResource: Android delegates to moko, iOS decodes
   via UIImagePNGRepresentation → skia Image → BitmapPainter. All commonMain
   imports swapped.
6. Ads composables moved androidApp → shared androidMain; navigation move
   also carried BottomNavItem/NavigationState/ObserveAsEvents/
   RustHubBackground/Entries; GlobalBottomBannerAdSlot + isAutomatedRun +
   exposeTestTagsAsResourceIds seams.
7. Explicit push/pop slide transitions (NavTransitions.kt) wired into
   NavDisplay incl. predictivePopTransitionSpec — replaces the default
   cross-fade the human flagged; pop spec doubles as the iOS swipe-back
   animation.

Not yet verified: taps (input tool still dead), Raids/Farming tabs on iOS
(RaidScheduler VM registered; Farming VM iOS Koin registration UNCHECKED),
swipe-back gesture behaviour.

## Scrubline transitions + UX theming pass (2026-08-30)

**Transitions**: copied scrubline's exact scheme (~/dev/Space/mobile Shell.kt) —
fade-through: fadeIn on `motionScheme.defaultEffectsSpec()`, fadeOut on
`fastEffectsSpec()`, push zIndex +1 / pop −1, predictivePop = pop. One explicit
transform for both platforms because NavDisplay defaults differ per platform.
`NavTransitions.kt` rewritten; the slide pair is gone.

**Theming (ui-ux skill audit + measured contrast)**:
- Real cause of "washed out" lists was NOT contrast ratios (secondary text
  measured 4.9–5.5:1, passing) but **font weight metadata**: `asFont()` tags
  every Kanit file Normal, so Medium/SemiBold requests fell back to the first
  file. Fonts now registered with explicit `FontWeight` per file — this one
  change transformed readability (before/after shots 37→38).
- Typography: body+label → Medium, titles → SemiBold (Kanit renders lighter
  than system faces at equal weight).
- Palette (hue kept): OnSurfaceVariantLight 49673F→3E5233 (6.6:1),
  OutlineLight 648358→4F6B44 (chip affordance), OutlineVariant →7FA271;
  dark: OnSurfaceVariantDark →9DB292 (6.7:1), OutlineDark →7B9470.
- FarmingViewModel registered in iOS Koin (was the only VM missing).

Verified iOS simulator: live list, crisp text, bolder chips. Android: compiles;
visual re-check pending (same commonMain code renders both).

## Rust-game rebrand, both themes verified (2026-08-30)

Owner directive: theme the app like Rust the game. Full palette replacement
(token names untouched, values only):
- **Dark = the in-game night**: warm charcoal ladder (#12100D bg → #2A2519
  highest card), bone text #E8E0D0, rust glow primary #FFB4A0 / container
  #7A2917, weathered olive secondary, torchlight amber tertiary #F2C14B.
- **Light = sun-bleached wasteland** (game has no light mode, so: same world at
  noon): sand #F5EFE4, canvas cards, charcoal text, deep rust primary #8F2D1A.
- Seed/PaletteKey = Rust logo red #CE422B. Status colors re-tuned per theme
  (composable statusOnline/OfflineColor(); legacy consts kept for
  non-composable callers). All key pairs measured ≥4.5:1.
- Dynamic-color question answered: **iOS has no Material You equivalent** (no
  wallpaper/accent API; iOS 18 tinted icons are icon-only). iOS always gets the
  brand scheme; the Settings dynamic toggle is already hidden there via
  `supportsDynamicColor`. Note: Android dynamic color, when ON, replaces this
  whole identity with wallpaper colours — worth flipping its default to off so
  the Rust look is what users see (left for owner call).

Verified on simulator, dark AND light, live data. Android compiles (same
commonMain tokens).

## W3 RevenueCat — recon done, plan locked (2026-08-30)

Live facts (checked, not remembered):
- `purchases-kmp-core` latest **3.6.0** (kotlin-stdlib 2.3.20 — fine under 2.4.20-RC).
- iOS artifact ships **cinterop klibs only** — the native RevenueCat SDK is NOT
  bundled; the iOS app must link `purchases-ios` itself (SPM package
  RevenueCat, added to iosApp.xcodeproj — xcodeproj gem can add
  XCRemoteSwiftPackageReference).
- Docs require `optIn("kotlinx.cinterop.ExperimentalForeignApi")` in ios source
  sets and say `isStatic = true` "may be required". **Conflict**: our framework
  is dynamic BECAUSE moko packages its resource bundle inside it. Order of
  attack: try dynamic first (link errors will say), only then flip to static +
  solve moko copy (moko has a copy-resources-to-app path for static; needs the
  direct-integration variant since CocoaPods plugin is gone).
- `Purchases.configure(apiKey) { appUserId = ... }` in common startup; skip
  when key blank (BuildKonfig) so builds work before keys exist.

Execution order: deps+optin → RevenueCatBillingRepository (commonMain, maps to
existing BillingRepository iface) → SPM package into iosApp → link → configure
wiring → swap Koin binding (both platforms) → THEN backend W4 webhooks.

### NEEDS HUMAN
1. **RevenueCat account artifacts**: Apple API key + Google API key, project
   with products/entitlements mirroring current Play SKUs.
2. **CLT update for idb** (`xcode-select --install`): simulator tap automation
   (idb) refuses to install on outdated Command Line Tools; until then taps on
   the headless sim are unverifiable (no Simulator.app exists on this machine;
   panel MCP input is broken).

## W3 RevenueCat — key facts (2026-08-30)
- purchases-kmp 3.6.0 pins purchases-ios **5.86.0** via git submodule; cinterop modules = `RevenueCat` + `AdditionalSwift`.
- **No SPM package needed**: kn-core klib bundles purchases-ios as prebuilt static archives (`libcom.revenuecat...RevenueCat-cache.a`); symbols resolve at shared.framework link.
- Klib bakes `-L/Applications/Xcode-16.4.app/...` (builder's machine) → Undefined `__swift_FORCE_LOAD_$_swiftCompatibility56`/`Concurrency`/`GlobalActorBackDeploy`. Fix: framework `linkerOpts("-L<local Xcode>/Toolchains/XcodeDefault.xctoolchain/usr/lib/swift/<iphoneos|iphonesimulator>/")` in shared/build.gradle.kts.
- Android context: purchases-kmp auto-grabs Application via androidx.startup `PurchasesApplicationProvider` — common `Purchases.configure` OK on both.
- Wiring: BuildKonfig `REVENUECAT_API_KEY` (default = RUSTHUB_RC_GOOGLE_KEY env, ios targets = RUSTHUB_RC_APPLE_KEY); `initKoin` → `configureRevenueCat()` no-op on blank key; `RevenueCatBillingRepository` (commonMain) skeleton maps offerings→BillingProduct, DEVELOPER_ERROR on launch until RC project exists. Koin still binds Play/stub impls — swap after keys.
- Dynamic framework worked fine (no isStatic needed).

## Theme default flip (2026-08-30, user directive)
- Brand (Rust) theme is now DEFAULT; Material You = manual opt-in on Android. Flipped: proto `useDynamicColor=false`, domain UserPreferences, SettingsState, StartupState, MainActivity seed, RustHubTheme param. `useSystemColors` (= follow system light/dark) untouched.

## Session 2026-08-30 — user-driven fixes (all verified on device)
- **Theme default**: brand Rust theme default on BOTH platforms; Material You = manual Settings opt-in (verified live on emulator: toggle ON instantly re-seeds from wallpaper, OFF returns to brand).
- **iOS theme-select bug**: RustHubRoot ignored StartupState.theme (bare `RustHubTheme {}`); now maps SYSTEM/LIGHT/DARK same as MainActivity. Dark verified on sim via trait; in-app path shares the exact Android-verified flow (prefs → StartupViewModel → state.theme).
- **Splash**: Android light #EDFFE1→#F5EFE4, dark #071105→#12100D; v31 variants dropped Material You system colors (system_accent1_100/neutral1_900 → @color/splash_background). iOS UILaunchScreen now uses LaunchBackground colorset (sand/charcoal). Android light splash verified on emulator.
- **Bottom bar vs cards**: bar stays surfaceContainer (M3 spec); AppCardDefaults + AppListItemDefaults containers → surfaceContainerHigh. Separation verified on emulator.
- **CRITICAL runtime-skew fix**: catalog compose-material3 1.5.0-alpha27 made androidApp resolve newer Jetpack material3 than CMP 1.12.0-alpha03 wraps (alpha22) → NoSuchMethodError SearchBarScrollBehavior.searchBarScrollBehavior → ServerScreen crash-loop. Pinned catalog to 1.5.0-alpha22. RULE: androidx material3 version on Android MUST equal the version CMP wraps.
- **Env-var trap**: RUSTHUB_APPCHECK_BYPASS_TOKEN vanished from shell mid-session → BuildKonfig silently baked blank token → Android guest auth blocked (reason=configuration). Secret now persisted at ~/.rusthub-secrets.env (chmod 600, outside repo); `source ~/.rusthub-secrets.env` before every build.
- **Android E2E now verified on emulator (Pixel 9 Pro, prod flavor + bypass)**: splash → onboarding → guest auth → live server list (paging + ads test banner) → settings → theme sheet dark switch → dynamic-color opt-in round-trip.
- Emulator input works via adb (`input tap/swipe`, `uiautomator dump` for bounds; wm override 1080x1920 so screenshot coords == input coords). iOS sim input still blocked (no CLT for idb).

## W4 RevenueCat webhook — design (2026-08-30, from scrubline recon)
Scrubline reference: ~/dev/Space/backend/entitlement/src/scrubline_entitlement/{server,claim,rc,subjects}.py.
Their shape: POST endpoint, Authorization = literal configured secret checked with hmac.compare_digest; handle_event → decide_all(event) → idempotent claim writes (equal timestamps re-apply identically, so 500→redelivery is safe); TRANSFER touches several accounts, worst outcome wins; separate PULL path (GET /v1/subscribers/{id}) because their installs are anonymous ($RCAnonymousID) and need a subject→uid mapping recorded by /refresh.
RustHub adaptation (thedome, Kotlin):
- Client calls Purchases.logIn(rusthubUserId) after auth (and logOut on sign-out) → webhook app_user_id IS our user id. Scrubline's whole subjects.py resolution layer becomes unnecessary.
- Endpoint /billing/revenuecat/webhook; Authorization literal secret via constant-time compare; 200 = applied/skip, 500 = retryable (RC redelivers).
- Events: INITIAL_PURCHASE, RENEWAL, UNCANCELLATION → grant; CANCELLATION (auto_renew off, keep until expiry), EXPIRATION, BILLING_ISSUE grace handling; PRODUCT_CHANGE tier swap; TRANSFER = revoke old app_user_id, grant new.
- Idempotency: store last event id+timestamp per user; equal/older timestamps re-apply (never refuse) so redelivery converges.
- Keep pull-reconcile: existing client reconcilePurchases → backend GET /v1/subscribers/{app_user_id} as backstop (scrubline: webhook alone cannot cover restores).
- Keep client-facing entitlement contract (subscription status endpoint) unchanged.
- RC keys received (2026-08-30): goog_ prod + test-store key (in ~/.rusthub-secrets.env as RUSTHUB_RC_GOOGLE_KEY / RUSTHUB_RC_APPLE_KEY placeholder); appl_ key still pending human.

## Session 2026-08-30 (part 2, autonomous run) — all verified on device
- **iOS banner ad LIVE**: UMP consent → MobileAds.start → gate → UIKitView test creative above tab bar. GDPR form itself renders (verified in Poland geo before adding the simulator-only DebugGeography.other override; real devices keep the real form).
- **W6 push registration WORKS**: MessagingBridge + AppDelegate APNs plumbing + aps-environment entitlement; POST /fcm/installation → 201 on iOS sim. Real delivery still needs the APNs key in Firebase (human) + real device.
- **RC both platforms**: iOS "RevenueCat configured (key test_…)"; Android "…(key goog_…)". Android blocker named by SDK: "no Play Store products registered in the RevenueCat dashboard for your offerings" — dashboard task.
- **iOS icon + name + launch**: AppIcon 1024 (flattened, no alpha), springboard shows RustHub; LaunchLogo imageset + UILaunchScreen UIImageName (logo render pending sim-reboot cache flush check).
- cmpspike module deleted.
- MCP simulator input tool crashed permanently ("re-open the simulator panel") — taps remain impossible headless; DebugGeography.other is the sanctioned workaround for consent, everything else verified via logs/screenshots.

## Session 2026-08-30 evening — consoles wired, idb unlocked, E2E sweep
- **idb WORKS** after human CLT reinstall (brew idb-companion 1.5.1 + pip fb-idb; client at ~/Library/Python/3.12/bin/idb). `idb ui tap/swipe --udid …` drives the sim. Edge swipe-back does NOT trigger the predictive-pop recognizer via synthetic touches (known limitation) — verify on a real thumb; back arrow pops fine.
- **RC project rebuilt correctly by human** (separate RustHub project; keys goog_UUsIl…/appl_hXMJi… in ~/.rusthub-secrets.env; scrubline project untouched again). REST verify: default offering → 3 packages on BOTH stores (Play: rusthub_pro base plans + pro_lifetime; App Store: pro_monthly_rusthub/pro_yearly_rusthub/pro_lifetime_rusthub). Android SDK boot: offerings error GONE. iOS boots "RevenueCat configured (key appl_…)".
- **Rewarded remove-ads E2E VERIFIED on iOS sim**: chrome pill → dialog → GMA test rewarded fullscreen → "Reward granted" → banner gone (3-day suppression).
- **In-app theme selector VERIFIED on iOS**: Settings → Theme → Dark flips instantly (bg sampled #0E0C09); Dynamic-colors row correctly absent on iOS.
- **Google sign-in wiring VERIFIED to the system consent dialog** (ASWebAuthenticationSession "Wants to Use google.com") — valid GIDClientID + URL scheme; full login needs real credentials (user-only). GoogleService-Info.plist refreshed (iOS client a3fc…); CFBundleName → RustHub so the dialog names the app right.
- **Heroku**: GOOGLE_CLIENT_IDS was iOS-only (would break Android on deploy of the branch); set to web(2ujk…)+iOS(a3fc…) on app thedome (v518). Running build ignores it until branch deploys.
- Real iOS ad units received; wired behind BuildType release gate (debug keeps Google test units). FilterBottomSheet, ServerDetails push, logout→onboarding all exercised live via idb.
- APNs: user ticked Push capability on the App ID (certificates 0 = fine, .p8 auth).

## 2026-08-30 night — RC pipeline PROVEN IN PRODUCTION (Android)
- Sandbox purchase initially went through the LEGACY path (Play build had no RC key) and succeeded — key-gate behaved as designed.
- RC keys added to ~/.gradle/gradle.properties → every local/Studio build keyed from now on.
- Paywall bug found on device: RC storeProduct ids (rusthub_pro:pro-monthly, pro_monthly_rusthub) never matched SubscriptionPlan keys → subs missing. Fixed by resolving RC PACKAGE ids to store-agnostic plan keys ($rc_monthly→pro-monthly, $rc_annual→pro-yearly, $rc_lifetime→pro_lifetime).
- getOwnedPurchases → awaitSyncPurchases: reconcile pushes store-owned tokens into RC; legacy confirm loop stays empty. This is the migration bridge for existing subscribers.
- v309 uploaded to internal testing by human; on first launch: RC synced the existing sandbox sub → webhook INITIAL_PURCHASE → thedome "Applied … subscribed=true" → 200 (21:08:23Z). Deprecated-billing suspicion resolved: first purchase = legacy (expected), migration bridge then carried it into RC.
- Debug-signed sideload cannot Google-sign-in (SHA-1 not an OAuth client) — release signing passwords live only in CI; internal-testing upload is the loop for on-phone tests.

## Overnight run 2026-08-31 (00:30–02:10) — subscriptions hardening
VERIFIED END-TO-END (Android emulator, production backend, licence-tester Play account rusthubapp@gmail.com):
- Fresh e2e account rusthub_night (in-app email registration → REAL Gmail confirm loop → rusthub.me confirm page).
- Favourites limit (free=1) → 409 → limit snackbar → Subscription action → paywall lists Monthly 1,29 / Yearly 13,99 / Lifetime 17,99 PLN (RC offerings, planKey fix live).
- Purchase: Play test sheet ("Test card, always approves") → INITIAL_PURCHASE webhook → subscribed=true in ~1s → ads vanish instantly (entitlement stream) → favourite retry 201 → Settings: PRO chip, "Plan Monthly", expiry from RC customerInfo.
- SETTINGS-FROZEN BUG (user-reported) REPRODUCED + FIXED: updateLoading(false) sat after a never-completing collect; now clears on first emission (commit 61729ab9). Raid/Delete VMs audited — safe.
- Android UMP GDPR form (Publisher Test Ads debug) renders; Consent → ads.
- Email-confirm gate: unconfirmed accounts get client-side block on favourites (snackbar, no network call) — by design.
- Sandbox lifecycle live: RENEWAL webhooks applied; CANCELLATION → keep-until-expiry branch exercised; Play "Canceled" mail at 01:42; EXPIRATION monitor armed (rusthub_night) for the downgrade proof.
- Password-reset E2E: forgot → 204 → Resend mail → branded rusthub.me reset page opens (completion skipped — see tooling).
- Deep-link task-affinity: app opened from Chrome (confirm/reset pages) roots its task in Chrome's; back walks out to Chrome. Expected Android semantics; caused most navigation chaos tonight.
- CLIENT BUG FILED: email login POSTs twice per submit (two /auth/login within ~1s — debounce missing in CredentialsViewModel submit).
- TOOLING (not product): adb/HID typing into CMP text fields is unreliable (stray chars, caret-at-start deletes, uiautomator dump appends a phantom trailing space to password nodes; on iOS, taps don't focus CMP TextFields — Tab does — and HID Return wipes the field instead of submitting: investigate CMP hardware-key handling for iPad keyboards). The night's 401s were these artifacts: same credentials succeed via curl.
- night2 account: API-registered (works, curl login 200); night3: in-app registration captured a mangled email (edit collision) — confirm undeliverable; both parked.
iOS: overnight build green (billing purge + entitlement stream compile+boot); RC configured (appl_) verified earlier; purchase-UI drive blocked on the text-input tooling above.


## Overnight run 2026-08-31 (05:00–06:40) — store screenshot pipeline DELIVERED
- store/screenshots/: manifest.py→manifest.json (captions+OCR contracts), capture_android.py (trap-hardened adb driver), capture_ios.py (OCR-guided: Vision reads sim frames, idb taps text boxes — immune to CMP a11y gaps), compose.py (Kanit caption band, brand ground, shrink-to-fit heads), validate.py (geometry/captions/OCR; 861 checks 0 failures), RUNBOOK.md (12 RustHub traps).
- Sets in store/screenshots/upload/ (committed): phone 8 (night3 dark, ad-free 68h), tablet-7in 8 + tablet-10in 8 (guest, rail + two-pane), ios-phone 7 + ios-tablet 7 (guest, 9:41 bar, ad-free). Captions carry "Rust" for App Store OCR keyword indexing.
- PRODUCT BUG (task chip spawned): iOS monuments NEVER sync — MonumentsScheduler.ios startNow() submits BGProcessingTask "pl.cuyer.rusthub.monumentsProcessing" that nothing registers and Info.plist doesn't permit; Monuments tab = "No monuments available" forever on iOS (device too, not just sim). Android does expedited WorkManager inline. Fix = run sync inline on iOS. iOS sets ship without monument frames until then.
- Paywall frame impossible without confirmed email (Subscription row no-ops for unconfirmed/guest — same gate as favourites); rusthub_night password lost (401 both candidates) so its post-EXPIRATION downgrade unverified; heroku logs rolled past the window. RENEWAL/CANCELLATION/TRANSFER remain the proven set.
- Capture traps worth keeping (full list in store/screenshots/RUNBOOK.md): review-ask dialog over details; "All" chip vs first row; substring tab match loses to "Search servers…"; tablet nav rail; gesture-band taps swallowed; rewarded end-card → App Store URL → Safari + recurring "Sign in to Apple Account" dialog; identical byte sizes = stuck frame; Pixel_Tablet stale snapshot killed DNS (cold boot + wifi toggle).

## 2026-08-31 07:10–07:40 — iOS monuments fix + final frame polish
- FIXED + VERIFIED: MonumentsScheduler.ios runs sync inline (Android MonumentsWorker mirror; Main-scope guard, PENDING→DONE, error also DONE to un-stick the spinner — enum has no ERROR). Monuments populate on iPhone 16 Pro Max + iPad Pro 13" sims on startup and Refresh. Koin: MonumentsScheduler(get()×4).
- NOTE: the "fix iOS monuments" task chip was already started by the user's click before my in-session fix landed on main — that worktree session may produce a duplicate fix; main already has it (commit "Fix: iOS monuments never synced").
- Store sets final: 42 frames / 5 slots / 943 validator checks green. Phone frames re-shot with SystemUI demo bar (12:00), farming populated with a real clone on all five sets (iPad keypad "Y" invisible to Vision — position interpolated between G and H).
- rusthub_night login 401 with both candidate passwords — its post-EXPIRATION downgrade stays unverified; heroku log window rolled. RENEWAL/CANCELLATION/TRANSFER remain the proven webhook set.

## 2026-08-31 07:30 — items paging offline/search sweep (owed from paging work) DONE
- Offline cold start (wifi+data off, force-stop, relaunch): Items renders cached catalog from the top, 4+ screens of cached pages scroll, no error state.
- Offline search "ak" over cache: rifle.ak + cakefiveyear ("cake" contains ak) — token-contains semantics identical to backend regex.
- Back online, same query: same head + rows beyond the cached slice (connected.speaker, snakemeat.cooked). RemoteMediator + local filter parity confirmed.
- Both emulators found dead at 07:24 (host cleanup or resource kill); Pixel_9_Pro relaunched, night3 session intact.

## 2026-08-31 07:55 — daylight-bug fixes
- Login double-POST FIXED: submit() ignores re-entry while in flight (was cancel-and-restart; IME action + button both dispatch OnSubmit). Compile-verified both targets; behavioral repro skipped (device typing swamp) — guard correct by construction.
- Force-wipe widget blue FIXED: GlanceTheme with no colors = dynamic wallpaper palette; widget now uses explicit day/night ColorProviders from brand tokens (Primary/Surface/OnSurfaceVariant). Built + installed on emulator; visual check needs manual widget placement.
- Paywall "blue/purple" re-checked: SubscriptionScreen carries no literal colors — the blue came from the pre-brand-default build (v310); current builds inherit Rust tokens. Resolved by inspection.
- Emulator reinstalled with fresh prod-debug APK; night3 session intact (Account/Free rows verified).
- Remaining open: CMP iOS hardware-keyboard text input (upstream-flavored, needs focused investigation).
