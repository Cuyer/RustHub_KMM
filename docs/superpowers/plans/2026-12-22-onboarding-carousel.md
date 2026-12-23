# Onboarding Carousel Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** A first screen that shows what RustHub does in five swipeable pages, keeps "Enter without an account" on screen at every size, and opens a list worth looking at.

**Architecture:** The screen stays one shared Compose screen over `OnboardingViewModel`. The view model holds one sign-in job, so two sign-ins cannot run at once and either can be cancelled. The pages are drawn from the app's own components, bundled pictures and strings, so they work offline and before an account exists. The default server query becomes rank ≤ 500; the backend already sorts by last wipe.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform (Material 3 Expressive), moko-resources, Koin, Room, mockk.

**Spec:** the approved mocks, https://claude.ai/artifact/VfHQrvsBD8FJf4bZ2ner7s (20 boards), and the findings of the 2026-12-22 onboarding audit.

## Global Constraints

- Copy comes from `SharedRes` in all eight locales, as literal UTF-8 (no `\uXXXX`: iOS renders it verbatim).
- Colours come from `MaterialTheme`; the board and the gene chips use the app's own `BoardColors` / gene tokens. Both themes.
- Facts on the pages must be true in Rust: components go into a recycler, not guns; a conveyor moves items and never powers a light.
- Test tags `onboarding_root`, `onboarding_continue_guest`, `onboarding_email_field`, `onboarding_continue_email` stay: baseline profiles and Robo scripts use them.
- Analytics `auth_started` / `auth_completed` / `auth_failed` keep their names, methods and reasons.
- No backend change. No Remote Config key.

## Review Focus

- Cancel lands just as the account is stored: the session must not be left behind an onboarding screen. Expected: the app goes to the list.
- The phone is offline and the failure arrives as an App Check error. Expected: "No internet connection", not "device could not be verified".
- A player searches for a server ranked below 500, or opens Favourites with one. Expected: it is found.
- An existing install that never touched the filters. Expected: it gets the new default; an install with saved filters keeps them.
- 360 x 640 dp, landscape, 130 % font, German and Russian. Expected: the button is on screen without scrolling.

---

### Task 1: Sign-in does not wait for push

**Files:** `util/MessagingRegistrationManager.kt` (+ `.android`, `.ios`), ten use cases in `domain/usecase/` that call `currentInstallationId()`. Test: `androidHostTest/.../domain/usecase/SignInWithoutPushTest.kt`.

**Produces:** `fun MessagingRegistrationManager.registerInBackground()`: starts `currentInstallationId()` in the manager's own scope and returns at once.

- [x] Test: with a registration that never finishes, `AuthAnonymouslyUseCase()` still emits `Success`, and registration starts after `insertUser`.
- [x] Replace the awaited call in all ten use cases.
- [x] In the four that onboarding can cancel (guest, Google, Apple, VK), store the session and start registration under `NonCancellable`.

### Task 2: One sign-in at a time, with cancel and a named cause

**Files:** `presentation/features/onboarding/{OnboardingViewModel,OnboardingState,OnboardingAction}.kt`, new `OnboardingError.kt`, Koin modules of both platforms. Test: `androidHostTest/.../features/onboarding/OnboardingViewModelTest.kt`.

**Produces:**
- `OnboardingState(email, emailError, isCheckingEmail, loadingAuthProvider, availableSocialAuthProviders, isEntering, isVerifyingDevice, error: OnboardingError?, signIn: SignInStep?)`
- `sealed interface SignInStep { Methods; OtherPlatformAccount(email, provider) }`
- `data class OnboardingError(kind: Kind, title: String?, message: String)`, `Kind { OFFLINE, DEVICE, OTHER }`
- Actions `OnCancel`, `OnShowSignIn`, `OnDismissSignIn`, `OnUseAnotherEmail` next to the existing ones.

- [x] Tests: a second sign-in is ignored while one runs; cancel returns the screen to idle; cancel after the account was stored navigates to `ServerList`; offline beats an App Check reason; a retry clears the error; an Apple account on Android gives `OtherPlatformAccount` and does not navigate.
- [x] Implement with a single `signInJob`.

### Task 3: Copy and pictures

**Files:** `moko-resources/*/strings.xml`, `moko-resources/images/onboarding/*@3x.png`, `store/screenshots/ui_strings.json` and its readers.

- [x] Add the new strings to all eight locales; add the missing Apple sign-in strings; remove strings nothing reads any more.
- [x] Bundle the pictures at 3x of their largest size on screen.

### Task 4: The screen

**Files:** `ui/feature/onboarding/`: `OnboardingScreen.kt` (layout, brand, strip, footer), `OnboardingPages.kt` (pager page), `OnboardingPictures.kt` (servers, items, monument, genes), `OnboardingBoard.kt` (circuit), `SignInSheet.kt`.

- [x] Compact: brand, pager, strip, footer pinned at the bottom. Wide or short windows: page on the left, the rest on the right.
- [x] A page that does not fit scrolls inside itself; the footer never moves.
- [x] Waiting and error states use the footer's own space.

### Task 5: An account of the other platform

**Files:** `ui/feature/auth/CredentialsScreen.kt`.

- [x] The upgrade flow can still open Credentials for an Apple account on Android: say why it cannot sign in there and offer another e-mail, instead of an empty card.

### Task 6: Top 500 by last wipe

**Files:** `domain/model/{ServerQuery,Order}.kt`, `data/local/payload/FiltersPayload.kt`, `data/local/mapper/EntityMappers.kt`, `data/local/filter/FiltersDataSourceImpl.kt`, `domain/usecase/ClearFiltersUseCase.kt`, `presentation/model/{FilterUi,FilterUiMapper,FilterOptionModels}.kt`, `presentation/features/server/ServerViewModel.kt`, `ui/designsystem/FilterBottomSheet.kt`. Tests next to the existing ones.

**Produces:** `ServerQuery.Default`, `ServerQuery.effectiveFor(searchQuery: String?): ServerQuery`.

- [x] Tests: the default is rank 500 with no order; the cap is lifted for a phrase, Favourites and Subscribed, and an explicit Top 100 is not; an untouched old row reads as the default, a row with a filter is kept; the default counts as no active filter; "Last wipe" is selected when no other sort is, and picking another replaces it.

### Task 7: Look at it

- [x] `:shared:testAndroidHostTest`; Android and iOS builds.
- [x] Android: 360x640, 360x800, landscape, 130 % font, German, Russian, tablet, both themes, reduced motion; slow, offline and failing entry; the sheet with the keyboard up; TalkBack order.
- [x] iPhone 17 (Simulator): five pages, waiting, cancel, offline, slow and failing entry, the sheet, a VK account, both themes.

## What the build settled

- Two panes when the window is at least 840 dp wide, or under 480 dp high and at least 600 dp wide; else one column.
  The brand row gives way on a column under 600 dp high.
- One title size for all five pages, picked with a `TextMeasurer`: the largest that fits every page wins. A page short
  of room shows its picture without a row or two; the sentence goes last. Above 110 % font a page scrolls instead.
- Picture heights are measured on a device, full/compact in dp: servers 260/203, items 293/237, monuments 298/228,
  genetics 293/233; the board takes what is left, 224 to 300. **Change a picture and these have to be measured again.**
- The waiting text lies over the note, the link and the consent line, which stay laid out, so nothing moves.
- `ServerQuery.Default` is the one place for "top 500, last wipe first". `asRequestedFor` lifts the cap for Favourites,
  Subscribed and a search; `FiltersPayload.defaultsVersion` moves old rows over only when nothing was picked in them.
- A 5xx whose body names no cause now becomes `InternalServerErrorException`, so no screen shows the backend's own
  English sentence any more.
- iOS drew the EU flag on the first page wrong, and 78 of the server flags too. They are rewritten, and `SvgResourcesTest`
  lists what CoreSVG cannot draw. An empty text field stood 3 dp taller than a
  filled one there; `AppTextField` drops the line height of a single line.
