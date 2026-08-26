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
iOS build config is `CUSTOM_DEBUG`/`CUSTOM_RELEASE` (mapped in
`shared/build.gradle.kts` via `xcodeConfigurationToNativeBuildType`) — **not**
Debug/Release; using the wrong config silently skips the Kotlin framework mapping.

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
