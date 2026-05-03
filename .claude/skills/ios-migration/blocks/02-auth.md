# Block 02 — Auth

## Goal

Replace the placeholder `CredentialsView`, `ChangePasswordView`,
`ResetPasswordView`, `DeleteAccountView`, `UpgradeAccountView`, and
`ConfirmEmailView` with real SwiftUI screens backed by their shared VMs.

## Inputs

For each VM, read its file in `shared/.../presentation/features/auth/<sub>/`:

- `auth/credentials/CredentialsViewModel.kt` (+ State, Action)
- `auth/confirm/ConfirmEmailViewModel.kt`
- `auth/password/ChangePasswordViewModel.kt`
- `auth/password/ResetPasswordViewModel.kt`
- `auth/delete/DeleteAccountViewModel.kt`
- `auth/upgrade/UpgradeViewModel.kt`

Reference Android UI for shape & input layout:
`androidApp/.../feature/auth/{Credentials,ResetPassword,Upgrade,ConfirmEmail}Screen.kt`
and `androidApp/.../feature/settings/{ChangePassword,DeleteAccount}Screen.kt`.

Navigation contract: `Credentials(email, exists, provider)`,
`ConfirmEmail(source?)`, `ResetPassword(email)`, `ChangePassword`,
`DeleteAccount`, `UpgradeAccount(source?)` in `Destination.kt`.

## Preconditions

- Block 00 done.
- iOS Koin registers all 6 auth VMs ✅ (see `KoinInitializer.ios.kt`).
- Block 01 (Onboarding) sends users to `Credentials(...)` — not strictly
  required to start this block, but the screens stay placeholders until 01.

## Steps

1. **Create folder** `iosApp/iosApp/Features/Auth/` with sub-files per screen.
2. **Stamp screens from** `scaffolds/02-auth/`:
   - `CredentialsView.swift.template`
   - `ConfirmEmailView.swift.template`
   - `ChangePasswordView.swift.template`
   - `ResetPasswordView.swift.template`
   - `DeleteAccountView.swift.template`
   - `UpgradeAccountView.swift.template`
   Each stamps both an `Observable<Vm>` wrapper and the SwiftUI struct.
3. **Replace placeholders** in `iosApp/iosApp/Navigation.swift`:
   - Delete `struct CredentialsView`, `ChangePasswordView`, `ResetPasswordView`,
     `DeleteAccountView`, `UpgradeAccountView`, `ConfirmEmailView`.
   - Add `import` lines or rely on same-target file resolution.
4. **Wire `.navigationDestination(for: AppRoute.self)`** in each tab's
   `NavigationStack` (Settings stack hosts ChangePassword/Delete/Upgrade;
   Servers stack typically hosts Credentials/Confirm via push from
   Onboarding).

## Scaffolds

Six files under `iosApp/iosApp/Features/Auth/`. Each follows the pattern:

```swift
final class ObservableXxxViewModel: ObservableViewModel<XxxState> {
    private let vm: XxxViewModel
    init(<params>) {
        let resolved: XxxViewModel = KoinDI.shared.resolveParametrized(parameters: [<...>])
        self.vm = resolved
        super.init(initialState: resolved.state.value as! XxxState,
                   stateFlow: resolved.state, eventsFlow: resolved.uiEvent)
    }
    func intent(_ a: XxxAction) { vm.onAction(action: a) }
}
```

For `Credentials(email, exists, provider)` use `resolveParametrized(parameters: [email, exists, provider])`.
For `ResetPassword(email)` pass `[email]`. For the rest use `resolve()`.

## Verification

- `Navigation.swift` no longer contains the six placeholder structs.
- Each new view compiles against its VM's State property names (verified by
  reading `XxxState.kt`).
- Submitting Credentials → emits `Navigate(ConfirmEmail(source = ...))` or
  pops back into the post-login flow; verified by `.onReceive(vm.uiEvents)`.
- Snackbars surface from the global `SnackbarHostView`.

## Rollback

Delete `Features/Auth/`; restore the deleted placeholders in `Navigation.swift`
from git.
