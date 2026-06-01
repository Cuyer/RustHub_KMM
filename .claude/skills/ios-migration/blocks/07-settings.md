# Block 07 — Settings

## Goal

Replace `SettingsView` (placeholder NavigationLink list) with a real screen
backed by `SettingsViewModel`. Exposes:

- Theme picker bottom sheet (light / dark / system).
- Language picker bottom sheet.
- Account section: email, change password, upgrade, delete account, logout.
- Notifications toggles.
- Subscription state + entry to subscription screen.
- Ads consent privacy options (forwarded to `AdsConsentManager`).
- Connectivity banner.

## Inputs

- `shared/.../presentation/features/settings/SettingsViewModel.kt`,
  `SettingsState.kt`, `SettingsAction.kt`
- `androidApp/.../feature/settings/SettingsScreen.kt`,
  `ThemeBottomSheet.kt`, `LanguageBottomSheet.kt`,
  `PrivacyPolicyScreen.kt`
- `Destination.kt` → `Settings`, `ChangePassword`, `DeleteAccount`,
  `UpgradeAccount`, `PrivacyPolicy`, `Terms`, `About`, `Subscription`.

## Preconditions

- Block 00 done.
- Block 02 done (Settings pushes change/delete/upgrade screens).
- iOS Koin already registers `SettingsViewModel` ✅.

## Steps

1. **Create folder** `iosApp/iosApp/Features/Settings/`.
2. **Stamp** from `scaffolds/07-settings/`:
   - `ObservableSettingsViewModel.swift.template`
   - `SettingsView.swift.template`
   - `ThemeSheet.swift.template`
   - `LanguageSheet.swift.template`
   - `PrivacyPolicyView.swift.template` (a wrapper over `WKWebView`
     loading `Urls.privacyPolicyUrl`)
   - `TermsView.swift.template` (same pattern, `Urls.termsUrl`)
3. **Replace placeholders** in `Navigation.swift`: delete `struct SettingsView`,
   `struct PrivacyPolicyView`, `struct TermsView`. (Keep `AboutView` and
   `SubscriptionView` for blocks 08 and 09.)
4. **Wire `.navigationDestination`** in the Settings tab for `.changePassword`,
   `.deleteAccount`, `.upgradeAccount(...)`, `.privacyPolicy`, `.terms`,
   `.about`, `.subscription(...)`.

## Scaffolds

6 files under `iosApp/iosApp/Features/Settings/`.

## Verification

- Toggling theme calls `vm.intent(.OnSetTheme(...))` and the iOS host updates
  preferred color scheme via `@AppStorage` or by reading from
  `SettingsState.themeConfig`.
- Language picker shows `pl, en, de, fr, ru, es, uk, pt` (matches
  `androidApp/build.gradle.kts` `localeFilters`).
- Privacy/Terms buttons open a real WKWebView, not a placeholder.
- Logout pushes back to onboarding (or whatever the `UserEventController`
  emits on logout).

## Rollback

Delete `Features/Settings/`; restore deleted placeholders in `Navigation.swift`.
