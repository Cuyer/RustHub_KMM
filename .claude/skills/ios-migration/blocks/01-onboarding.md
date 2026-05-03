# Block 01 — Onboarding

## Goal

Replace `iosApp/iosApp/Navigation.swift` → `OnboardingView` with a real screen
backed by `OnboardingViewModel`. The screen handles:

- First-launch intro pager (carousel from Android).
- Email check + provider routing (Google / VK / classic).
- Anonymous auth bootstrap.
- Push-to-`Credentials(email, exists, provider)` on continue.

## Inputs

- `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/onboarding/OnboardingViewModel.kt`
- `.../OnboardingState.kt`, `.../OnboardingAction.kt`
- `androidApp/src/main/java/pl/cuyer/rusthub/android/feature/onboarding/OnboardingScreen.kt` (reference UI)
- `shared/.../presentation/navigation/Destination.kt` (`Onboarding`, `Credentials`)
- iOS Koin registration: `KoinInitializer.ios.kt` already registers
  `OnboardingViewModel` ✅

## Preconditions

- Block 00 done.
- `GoogleAuthClient.ios.kt` and `VkAuthClient.ios.kt` are present (they are).
  These are largely no-op shells today; the iOS screen still surfaces the
  buttons and routes through the VM.

## Steps

1. **Create folder** `iosApp/iosApp/Features/Onboarding/`.
2. **Stamp `Features/Onboarding/ObservableOnboardingViewModel.swift`** from
   `scaffolds/01-onboarding/ObservableOnboardingViewModel.swift.template`.
3. **Stamp `Features/Onboarding/OnboardingView.swift`** from
   `scaffolds/01-onboarding/OnboardingView.swift.template`.
4. **Hook into the host:**
   - In `iosApp/iosApp/Navigation.swift`, replace the body of the existing
     `struct OnboardingView` placeholder with `RealOnboardingView()` or rename
     the new file's struct to `OnboardingView` and delete the placeholder.
   - In `iosApp/iosApp/ContentView.swift`, gate the TabView behind
     `if vm.state.isAuthenticated { TabView { … } } else { OnboardingView() }`
     by introducing a tiny `RootViewModel` that watches `StartupViewModel`
     (out of scope for this block — track in `TODO.md`; for now show
     onboarding via a settings toggle or a manual launch button on first run).
5. **Wire navigation:** on `.onReceive(vm.uiEvents)`, call `handle(_, on:
   .servers, with: router)`. The VM emits
   `Navigate(Credentials(email, exists, provider))`.

## Scaffolds

- `iosApp/iosApp/Features/Onboarding/ObservableOnboardingViewModel.swift`
- `iosApp/iosApp/Features/Onboarding/OnboardingView.swift`

## Verification

- Tapping "Continue" with a valid email pushes a `.credentials(...)` route
  onto `router.servers` (or whatever tab hosts onboarding).
- Snackbar errors from invalid emails appear via the host (block 00 added it).
- The Kotlin VM's `coroutineScope` is not leaked when the view disappears —
  the `ObservableOnboardingViewModel.deinit` closes both subscriptions.
- No edits to `iosApp/Pods/`.

## Rollback

Delete `Features/Onboarding/`; restore the placeholder `OnboardingView` in
`Navigation.swift`.
