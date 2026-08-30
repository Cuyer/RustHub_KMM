# Migration log

## 2026-08-26 — Bootstrap

Established ground truth by direct inspection of both repos. Three surprises:

1. The SwiftUI iOS app already exists at 5,902 LOC — CLAUDE.md describing it as
   stubs is stale by roughly 15 commits.
2. The actual iOS blocker is stubbed `iosMain` actuals (auth/billing/ads/push),
   not missing screens.
3. Compose Multiplatform is not in the build at all; adding it is a from-scratch
   step, not a version bump.

Verified CMP feasibility against official docs: Nav3 multiplatform is real,
RevenueCat ships a first-party KMP SDK, ads must stay per-platform, and the
material3 version gap (Jetpack alpha26 vs CMP's alpha08) is the one genuine
risk to "same result as Android".

Decided (D1) to sequence platform services + backend ahead of the UI port, so
value lands early and the SwiftUI app stays as a working fallback while the CMP
approach is proven by spike (D5).

## 2026-08-26 — iOS build green, Apple auth landed

Took the iOS app from "does not compile" to building, installing and launching
on the simulator. Seven distinct breakages, each hidden behind the previous one;
the two that cost the most were Kotlin default arguments not surviving Swift
interop, and `ImmutableList<T>` bridging as `[KotlinBase]` — the latter surfaces
only as "failed to produce diagnostic for expression" against the whole view
body, which is close to useless as a pointer.

Then built Sign in with Apple: backend authorizer, endpoint and config on
`thedome`, and the shared client plumbing on `RustHub`. Backend tests pass; both
platforms compile; the iOS app still builds green afterwards.

Corrected two earlier claims: the Xcode project has no CUSTOM_DEBUG config, and
the Material 3 Expressive risk was overstated — the Android UI uses only four
expressive-only components, so the CMP port is far less exposed than first
assessed.

## 2026-08-26 — Apple sign-in shipped, W7 answered

Apple sign-in now works end to end on iOS: Swift bridge, entitlement, and the
system dialog observed on the simulator with the loading state setting and
clearing correctly.

Found and fixed a second single-audience assumption in the backend — Google
tokens were checked against one client id, which would have rejected iOS even
with everything else correct. Google sign-in on iOS is nonetheless blocked on
console work: the Firebase config has no iOS OAuth client at all.

Ran the W7 spike and it came back clean: all four Expressive components the
Android UI uses compile for iOS on Compose Multiplatform. The version delta I
flagged as the main risk to the port is not one. W8 is unblocked.

## 2026-08-26 — CocoaPods plugin dropped, Compose reaches the screen

Removed the Kotlin CocoaPods plugin; Xcode now builds and embeds the shared
framework directly. Verified the app still builds and runs.

Then got Compose Multiplatform rendering inside the iOS app. Two runtime issues:
a missing `CADisableMinimumFrameDurationOnPhone` plist key, which Compose
diagnoses precisely and is now fixed; and moko-resources failing to initialise
once `:composeUi` produced the framework instead of `:shared`.

The second one is structural rather than a bug: moko puts its bundle inside
`:shared`'s framework, so whichever module ships the framework must be `:shared`.
Backed that change out rather than leave a crashing app, and revised the plan to
move the Compose UI into `:shared` instead.

## 2026-08-26 — Compose Multiplatform rendering on iOS

Moved the Compose UI into `:shared` with the dependencies scoped to `iosMain`,
which resolves the resource constraint: `:shared` keeps producing the single
framework moko packages its bundle into, and androidApp keeps its own Compose
stack untouched — confirmed by reading its dependency tree rather than assuming.

Onboarding now renders in Compose on the simulator, with text coming through
moko `SharedRes` and the social provider buttons produced from shared ViewModel
state. Taps back into the ViewModel are still unverified because the simulator
input tool crashed; the theme is still stock Material rather than RustHub's.

## 2026-08-26 — paused

App Check unblocked via the bypass token the human supplied; API calls now
return 200. That immediately exposed a deeper problem: anonymous auth succeeds
over HTTP but never reaches Result.Success, so the app never navigates onward.

The reason it looked like silence is that the Compose nav display had no
snackbar host, so every error the shared ViewModels report was being swallowed.
That host now exists, which both fixes a real parity gap and should reveal the
underlying error on the next run. Prime suspect is Room on iOS.

Paused here at the human's request, with the temporary verification harness and
diagnostic logging removed and both platforms compiling.

## 2026-08-30 — one app, two platforms

Everything visible is commonMain now: theme, 52 designsystem files, all 37
screens, and the whole navigation host (NavigationRoot/Entries/State, bottom
bar, background, transitions). iOS boots the identical composition Android
does; the simulator shows the real server screen with live data, flags, the
force-wipe countdown ticking, and Android's five tabs. Swift is five bridge
files. Six deep blockers fell on the way — NavKey expect-interface, iOS
BaseViewModel not extending ViewModel, lifecycle coordinate duplication,
NavKey saved-state polymorphism, moko painterResource's skiko cast, and the
BSD-sed \b trap. All recorded in findings.
