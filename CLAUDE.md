# RustHub — Claude / Agent Guide

This is the single source of truth for any agent or LLM working in this repository.
It supersedes the prior `AGENTS.md`. Read this file first; it answers the four
questions every change has to answer:

1. What is this app?
2. Where does my code belong?
3. What pattern do I follow?
4. What must I not touch without permission?

---

## 1. App Snapshot

RustHub is a companion app for Rust (the survival video game) players. It surfaces
server browsing, item & monument lookups, raid scheduling, and account / billing
flows. It is built as a **Kotlin Multiplatform Mobile (KMM)** project that ships
to both Android and iOS from one shared codebase.

- **Platforms shipped:** Android (production), iOS (skeleton — see §10).
- **Languages:** Kotlin (shared + Android), Swift (iOS host).
- **Min Android SDK:** 26 · **Compile SDK:** 37.1 · **iOS deployment target:** 16.6
- **Kotlin:** 2.4.21 · **Koin:** 4.2.2 · **Ktor:** 3.6.1 · **Room:** 3.0.3 (KMP)
- **AGP:** 9.5.2 · **Gradle:** 9.9.2 · **JVM toolchain:** 17

The app is offline-first: Room + DataStore back the cache, Ktor talks to
`api.rusthub.me`, and per-feature sync coordinators reconcile in the background.

---

## 2. Module Graph

```
RustHub (root Gradle)
├── :shared           Kotlin Multiplatform — business logic, data, DI, view models, navigation contracts
│     ├── commonMain        Source of truth for everything portable
│     ├── androidMain       Android-only `actual` implementations + Koin platformModule
│     ├── iosMain           iOS-only `actual` implementations + Koin platformModule
│     └── androidUnitTest   Lightweight tests
│
├── :androidApp       Android host — Compose UI, Material 3 Expressive, Navigation 3, app resources
│
└── iosApp/           iOS host (NOT a Gradle module) — Xcode project, SwiftUI shell,
                       consumes :shared as a directly-embedded framework
```

The shared framework is built and embedded directly by Xcode: the app target's
"Compile Kotlin Framework" script phase runs
`./gradlew :shared:embedAndSignAppleFrameworkForXcode`, which drops `shared.framework`
into `BUILT_PRODUCTS_DIR` and signs it. Swift auto-links it on `import shared`.
There is no CocoaPods anywhere in the project — third-party Swift dependencies
(Firebase, GoogleSignIn, Google Mobile Ads, UMP) come from Swift Package Manager,
pinned in `iosApp/iosApp.xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved`.

---

## 3. Layered Architecture

The shared module follows a strict **data → domain → presentation** split. Do
not skip layers, even when a direct call is faster.

### 3.1 Data layer  (`shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/`)

| Subpackage    | Responsibility |
|---------------|----------------|
| `network/…`   | Ktor clients per feature (`ServerClientImpl`, `ItemsClientImpl`, `RaidClientImpl`, `AuthRepositoryImpl`, etc.) plus DTOs and DTO↔domain mappers. |
| `local/…`     | Room-backed data sources, DataStore preferences, secure token storage. One package per feature: `server`, `item`, `monument`, `raid`, `presence`, `steam`, `subscription`, `purchase`, `favourite`, `filter`, `filtersOptions`, `search`, `auth`, `secure`, `user`, `cache`. |
| `sync/…`      | Coordinators that reconcile remote ↔ local for paged or syncable feature sets (`ServerQuerySyncCoordinatorImpl`, `ItemCatalogSyncCoordinatorImpl`). |
| `ads/…`       | Native ad repository implementation (placement-aware). |
| `billing/…`   | Platform billing impls (Google Play on Android, StoreKit-shaped stub on iOS). |

Network DTOs live next to their client under `network/<feature>/model` and map
to domain via `network/<feature>/mapper`. Never leak DTOs out of `data/`.

### 3.2 Domain layer  (`shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/`)

| Subpackage     | Responsibility |
|----------------|----------------|
| `model/`       | Pure Kotlin domain models (`Server`, `Item`, `Monument`, `Raid`, `User`, `Subscription`, `AuthProvider`, `Flag`, `Region`, etc.). `model/ads/` holds ad-domain shapes. |
| `repository/`  | Interfaces only. One package per feature mirrors `data/`. Local-only repos live under `<feature>/local/`. |
| `usecase/`     | One class per use case, `operator fun invoke(...)` pattern, e.g. `GetPagedServersUseCase`, `LoginWithGoogleUseCase`, `CreateRaidUseCase`, `FetchSteamPresenceUseCase`. |
| `exception/`   | Domain exceptions surfaced through `toUserMessage` / `catchAndLog`. |

### 3.3 Presentation layer  (`shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/`)

| Subpackage     | Responsibility |
|----------------|----------------|
| `features/<f>/`| **ViewModel + State + Action** triples per screen. `<f>ViewModel`, `<f>State`, `<f>Action`. ViewModels live here so iOS and Android share them. |
| `navigation/`  | `AppDestination` sealed interface, all `data object` / `data class` destinations, `NavKey` (`expect interface`), `UiEvent`. |
| `model/`       | UI models that screens render directly (`ServerListItemUi`, `FilterUi`, `SearchQueryUi`, `SubscriptionPlan`). Mappers from domain models live alongside. |
| `snackbar/`    | `SnackbarController` (singleton object), `SnackbarEvent`, `SnackbarAction`, `Duration`. |
| `di/`          | `KoinInitializer.kt` defines the cross-platform `appModule` and the `expect fun platformModule(passphrase: String): Module`. |
| `ui/`          | A handful of shared composable helpers (used only by Compose hosts today). |

### 3.4 Platform layer  (`shared/src/{android,ios}Main/kotlin/.../util/`)

`expect`/`actual` lives here. Always check for an existing pair before adding a
new platform service. Common pairs already wired:

```
HttpClientFactory          DatabaseDriverFactory      StringProvider
ClipboardHandler           ShareHandler               UrlOpener
EmailSender                StoreNavigator             AppCheckTokenProvider
GoogleAuthClient           VkAuthClient               CrashReporter
RemoteConfig               MonetizationAnalytics      InAppUpdateManager
SystemDarkThemeObserver    ConnectivityObserver       LanguageUtil
DateFormatter              CopyToClipboard            BuildType
NotificationPresenter      MessagingTokenManager      TopicSubscriber
SyncScheduler              SubscriptionSyncScheduler  PurchaseSyncScheduler
UserSyncScheduler          MonumentsScheduler         AlarmScheduler
AdsConsentManager          AdsSessionCoordinator      AppInfo
StoreReviewRequester
```

---

## 4. Feature Inventory & iOS Migration Status

Nine feature blocks ship today. Their shared layers (data, domain, view models)
are already cross-platform; only the iOS host UI is missing for most of them.

| # | Block         | Shared VMs                                                  | Android UI | iOS UI status |
|---|---------------|-------------------------------------------------------------|-----------|---------------|
| 1 | Onboarding    | `OnboardingViewModel`                                       | ✅ done   | ⚠️ stub `Text("Onboarding")` |
| 2 | Auth          | `CredentialsViewModel`, `ConfirmEmailViewModel`, `ChangePasswordViewModel`, `ResetPasswordViewModel`, `DeleteAccountViewModel`, `UpgradeViewModel` | ✅ done | ⚠️ stubs only |
| 3 | Server        | `ServerViewModel`, `ServerDetailsViewModel`                 | ✅ done   | ⚠️ SwiftUI stubs only — Koin VMs **are** registered |
| 4 | Item          | `ItemViewModel`, `ItemDetailsViewModel`                     | ✅ done   | ⚠️ stubs (Koin VMs registered) |
| 5 | Monument      | `MonumentViewModel`, `MonumentDetailsViewModel` (+ 10 sub-pages: attributes, spawns, renting, npcs, vending machines, cctv, usable entities, mining, puzzles, map) | ✅ done | ⚠️ stubs (Koin VMs registered) |
| 6 | Raid          | `RaidSchedulerViewModel`, `RaidFormViewModel`, `RaidDetailViewModel` (+ Steam user search, presence timeline) | ✅ done | ⚠️ no SwiftUI stub — Koin VMs **are** registered |
| 7 | Settings      | `SettingsViewModel` (+ theme/language sheets)               | ✅ done   | ⚠️ stubs |
| 8 | About         | (no VM — static content)                                    | ✅ done   | ⚠️ stub |
| 9 | Subscription  | `SubscriptionViewModel`                                     | ✅ done   | ⚠️ stub |

Cross-cutting: `StartupViewModel` (pre-flight checks), `AdPlacementViewModel`
(per-placement banner ads + rewarded "remove ads" offer), `SnackbarController`, `UserEventController`.

> **iOS migration is broken into 9 blocks.** Each has a runbook under
> `.claude/skills/ios-migration/blocks/`. See §10 and the skill's `SKILL.md`.

---

## 5. Repo Map (most useful paths)

### Android host
- `androidApp/src/main/java/pl/cuyer/rusthub/android/feature/<feature>/` — Compose screens.
- `androidApp/src/main/java/pl/cuyer/rusthub/android/designsystem/` — shared Compose components.
- `androidApp/src/main/java/pl/cuyer/rusthub/android/theme/` — Material 3 Expressive theme.
- `androidApp/src/main/java/pl/cuyer/rusthub/android/NavigationRoot.kt` — top-level Navigation 3 setup.
- `androidApp/src/main/java/pl/cuyer/rusthub/android/NavigationEntries.kt` — destination registration + `koinViewModel` wiring.
- `androidApp/src/main/AndroidManifest.xml`, signing, flavors, AdMob/VKID config in `androidApp/build.gradle.kts`.

### Shared
- `shared/src/commonMain/kotlin/pl/cuyer/rusthub/` — see §3.
- `shared/src/commonMain/moko-resources/` — strings, images, fonts (locales: `base, de, es, fr, pl, pt, ru, uk`; flag SVGs).
  Every SVG root carries `width`/`height` just above its rendered dp size: iOS
  rasterises SVGs at 1x/2x/3x of that size into the asset catalog (see the
  comment above `multiplatformResources` in `shared/build.gradle.kts`).
- `shared/src/commonMain/kotlin/database/RoomEntities.kt` — Room `@Entity` definitions.
- `shared/src/commonMain/kotlin/pl/cuyer/rusthub/database/` — `RustHubDatabase` (hand-written `@Database`, currently version 28) and `RustHubDaos.kt`. Schema history is hand-written migrations; see `DatabaseDriverFactory.android.kt`.
- `shared/src/commonMain/proto/` — DataStore proto schema (`UserPreferencesProto`).
- `shared/src/{android,ios}Main/kotlin/pl/cuyer/rusthub/` — platform actuals + per-platform Koin module.
- `shared/src/{android,ios}Main/kotlin/pl/cuyer/rusthub/presentation/di/KoinInitializer.{android,ios}.kt` — `actual fun platformModule(...)`.

### iOS host
- `iosApp/iosApp/iOSApp.swift` — `@main`, configures Firebase + calls `KoinInitializerKt.doInitKoin`.
- `iosApp/iosApp/ContentView.swift` — root TabView (Servers, Items, Monuments, Settings).
- `iosApp/iosApp/Navigation.swift` — placeholder SwiftUI views for all destinations (this is what the migration replaces).
- `iosApp/iosApp/CrashReporter.swift` — Crashlytics bridge.
- `iosApp/iosApp.xcodeproj` — open this in Xcode. There is no workspace any more.
- `.../project.xcworkspace/xcshareddata/swiftpm/Package.resolved` — SPM pins. Commit changes to it.
- `.../xcshareddata/xcschemes/iosApp.xcscheme` — the shared scheme. Xcode Cloud needs it shared.

### Build / config
- `gradle/libs.versions.toml` — single source of truth for dependencies.
- `build.gradle.kts` (root) — plugin aliases, VKID manifest placeholders.
- `settings.gradle.kts` — modules, Maven repos (Google, Maven Central, VK Artifactory).
- `shared/build.gradle.kts` — KMP targets, Room (KSP), Moko, BuildKonfig.
- `androidApp/build.gradle.kts` — Compose config, AdMob ids, signing configs, flavors (`development`, `production`).
- `gradle.properties`, `local.properties`, `stability_config.conf`.
- `fastlane/` — release automation.
- `.github/` — CI workflows.
- `docs/refactor-server-storage.md` — single living refactor note.

---

## 6. Architecture Rules

- Follow the existing **data → domain → presentation** split. Do not skip layers
  just because a direct call is faster to add.
- A new feature usually spans the shared layers in this order:
  DTO/client or local source → repository → use case → UI model / view model →
  Android (or iOS) screen → navigation entry.
- Keep Android screens in `androidApp/.../feature/`; keep state and view models
  in `shared/.../presentation/features/` unless the logic is genuinely Android-only.
- Mapping is explicit at every boundary. Never let a network DTO reach UI code.
- Use injected abstractions or `expect`/`actual` for platform behavior — never
  branch on platform inside common code.
- Coding style: 4-space indent, braces on the same line, lines ≤ 100 chars.
- Commit prefixes: `Refactor:`, `Fix:`, `Feat:`, `Chore:`, `Docs:`.

---

## 7. State & ViewModel Conventions

All shared view models extend `BaseViewModel` (`shared/src/commonMain/kotlin/pl/cuyer/rusthub/common/BaseViewModel.kt`),
which provides a `viewModelScope + exceptionHandler` `coroutineScope` that reports
to `CrashReporter`; it is cancelled when the ViewModel is cleared (for a screen,
when its navigation entry is popped), so work that must outlive the screen, such
as logging a purchase, belongs in a repository or coordinator.

Boilerplate every screen follows:

```kotlin
class FooViewModel(
    private val useCase: DoSomethingUseCase,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
) : BaseViewModel() {

    private val _uiEvent = Channel<UiEvent>(Channel.UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(FooState())
    val state = _state
        .stateIn(coroutineScope, SharingStarted.WhileSubscribed(5_000L), _state.value)

    fun onAction(action: FooAction) { /* update _state, emit _uiEvent */ }
}
```

- Back screen state with a private `MutableStateFlow`; expose immutable `state`
  via `stateIn(..., SharingStarted.WhileSubscribed(5_000L))`.
- One-off events (navigation, snackbars) go through a `Channel<UiEvent>` exposed
  as `receiveAsFlow()`.
- Wrap use case invocations with `.onStart { /* loading=true */ }` /
  `.onCompletion { /* loading=false */ }` and handle failures with
  `.catch { ... }` or the shared `catchAndLog` helper.
- Use `collectLatest` when newer user actions should cancel older work.
- Cache paging flows with `cachedIn(coroutineScope)` and keep reactive work in
  the shared layer when possible.
- All user-visible strings come from `SharedRes` via `StringProvider`. Never
  hard-code copy in shared code.

---

## 8. Navigation Patterns

- Navigation contract is **shared**: `presentation/navigation/Destination.kt`
  defines every `AppDestination` (e.g. `Onboarding`, `ServerList`, `ServerDetails(id, name)`,
  `Credentials(email, exists, provider)`, `RaidDetail(raid)`, `UpgradeAccount(source)`).
- `NavKey` is `expect interface` — Android implements it via `androidx.navigation3.runtime.NavKey`;
  iOS provides its own `actual` (today: a marker interface).
- Android consumes destinations via `androidx.navigation3` in `NavigationRoot.kt`
  / `NavigationEntries.kt` with `koinViewModel()` and `parametersOf(...)` for
  parameterized destinations.
- iOS consumes destinations via `NavigationStack` + `.navigationDestination(for:)`
  in `iosApp/iosApp/Navigation.swift` (today still placeholder).
- When adding a destination: update `Destination.kt` first, then wire the host
  (Android entry registration, iOS navigation destination).

---

## 9. Dependency Injection (Koin)

- Cross-platform graph is in `shared/.../presentation/di/KoinInitializer.kt`
  → `appModule` (repositories, use cases, validators, snackbar controller).
- Per-platform graph is `expect fun platformModule(passphrase: String): Module`
  with `actual` in `KoinInitializer.{android,ios}.kt`. Per-platform module owns
  the database driver, secure storage, HttpClient, schedulers, billing repo,
  ads/coordinators, **and ViewModels** that need platform-only collaborators.
- `userPreferencesModule` is also `expect val` (DataStore wiring differs).
- Bootstrap entry point: `fun initKoin(passphrase, appDeclaration)` in
  `KoinInitializer.kt`. Android calls it from `RustHubApp` / `Application.onCreate`;
  iOS calls it from `iOSApp.init` via `KoinInitializerKt.doInitKoin { _ in }`.
- VMs taking constructor params (`ServerDetailsViewModel(id, name)`,
  `Credentials(email, exists, provider)`, `MonumentDetails(slug)`,
  `Subscription(plan, source)`, `RaidForm(raid?)`, `RaidDetail(raid)`) are
  registered with a `parametersOf(...)`-style factory.

> **Watch out:** iOS DI is *not* the gap it used to be — `ServerViewModel`,
> `ServerDetailsViewModel`, `RaidFormViewModel`, `RaidDetailViewModel` and
> `RaidSchedulerViewModel` are all registered in `KoinInitializer.ios.kt`.
> The iOS UI is the same Compose Multiplatform code as Android; `iosApp/iosApp`
> holds only Swift bridges.
>
> Push on iOS: the backend attaches an APNs alert (localization keys resolved from
> `iosApp/iosApp/Localizable.xcstrings`) to every FCM send, and
> `MessagingBridge.swift` registers a `UNUserNotificationCenterDelegate` that shows
> alerts in the foreground and hands taps to `IosNotificationTapHandler`, which
> routes the deep link and logs `push_opened`. Per-server wipe and raid alerts are
> addressed by Firebase Installation ID, which Firebase Apple supports from 12.16.0
> with `FirebaseMessagingInstallationIdEnabled` (on in `Info.plist`), so they reach
> iOS like the force-wipe topic broadcasts. `push_received` is Android-only
> (iOS would need a Notification Service Extension).
>
> Deep links route on both platforms: `Info.plist` registers the `rusthub`
> scheme, `iOSApp.onOpenURL` and the notification delegate feed
> `IosDeepLinkBridge`, and `RustHubRoot` hands that to `NavigationRoot` as its
> `deepLinks` flow. On Android, `NotificationIntentHandler` reads a launch or
> `onNewIntent` link exactly once (`MainActivity` is `singleTop`).

---

## 10. iOS Migration — How To Use The Skill

Today's iOS host (`iosApp/iosApp/`) is a SwiftUI shell with placeholder views
(`Text("Onboarding")`, `List { NavigationLink("…") }`, etc.). All real logic
already lives in `:shared`, so a migration block = "wire shared VM to a real
SwiftUI screen" plus, for some blocks, "register the VM in the iOS Koin module".

**Skill location:** `.claude/skills/ios-migration/`

```
.claude/skills/ios-migration/
├── SKILL.md                      Entry point; describes inputs and outputs.
├── README.md                     Block index + recommended order.
├── shared/
│   ├── conventions.md            Compose → SwiftUI translation cheat sheet (this project's idioms).
│   ├── koin-helpers.md           How to expose parameterized factories to Swift.
│   └── viewmodel-bridge.md       StateFlow → @StateObject / @Observable bridge pattern.
├── blocks/
│   ├── 01-onboarding.md
│   ├── 02-auth.md
│   ├── 03-server.md
│   ├── 04-item.md
│   ├── 05-monument.md
│   ├── 06-raid.md
│   ├── 07-settings.md
│   ├── 08-about.md
│   └── 09-subscription.md
└── scaffolds/                    Stamp-out templates per block.
    ├── _Common/
    │   ├── ObservableViewModel.swift.template
    │   └── KoinDI.swift.template
    ├── 01-onboarding/...
    ├── 02-auth/...
    ├── 03-server/...
    ├── 04-item/...
    ├── 05-monument/...
    ├── 06-raid/...
    ├── 07-settings/...
    ├── 08-about/...
    └── 09-subscription/...
```

**Recommended invocation order (each block builds on the previous):**

1. **Foundation** (read once before any block): `shared/conventions.md`,
   `shared/koin-helpers.md`, `shared/viewmodel-bridge.md`. Stamps
   `iosApp/iosApp/Shared/ObservableViewModel.swift` and
   `iosApp/iosApp/Shared/KoinDI.swift` from `_Common/`.
2. **Block 03 – Server** (most complex list/detail; sets the pattern for 04 & 05).
3. **Blocks 04 & 05** (Item, Monument) — apply the same pattern.
4. **Block 02 – Auth** (Credentials → Confirm/Reset/Change/Delete/Upgrade).
5. **Block 01 – Onboarding** (gates Auth on first launch).
6. **Block 07 – Settings**.
7. **Block 09 – Subscription** (depends on StoreKit-shaped `BillingRepositoryImpl`).
8. **Block 06 – Raid** (heaviest; needs `RaidForm`/`Detail`/`Scheduler` VMs added to iOS Koin module first).
9. **Block 08 – About** (static content, smallest).

Every runbook has the same shape:

- **Goal** — one-paragraph summary.
- **Inputs** — files in `:shared` to read first (with line ranges where useful).
- **Preconditions** — what must already exist (e.g., Koin registration).
- **Step-by-step** — numbered actions, each touching one file.
- **Scaffolds** — list of templates this block stamps out.
- **Verification** — what to look for in Xcode and at runtime.
- **Rollback** — how to revert cleanly if you abandon mid-block.

---

## 11. Platform Boundaries

- `commonMain` is the source of truth for shared logic, navigation contracts,
  use cases, and most view models.
- `androidMain` / `iosMain` provide platform services, drivers, and `actual`s.
- Before adding new platform logic, inspect the existing `expect`/`actual`
  pairs listed in §3.4.
- Android-only services, manifest changes, and app resources belong in
  `androidApp/`.
- iOS host changes belong in `iosApp/iosApp/` only.
- **Background work is written once.** The job lives in a `BackgroundWork` class in
  `shared/.../data/sync/background/`; Android hosts it in a `CoroutineWorker`
  (`androidMain/.../work/`), iOS in `IosBackgroundWorkRunner` (`iosMain/.../work/`),
  which every iOS `*Scheduler` actual enqueues into. It persists the queue, runs work
  while the app is open, and hands the rest to BGTaskScheduler. New background work
  means a new `IosBackgroundWorkKind`, never a new BGTask identifier: iOS keeps one
  pending refresh request per app, and an identifier needs an Info.plist
  `BGTaskSchedulerPermittedIdentifiers` entry plus a handler registered before launch
  finishes (`IosBackgroundTasks.register`, called from `iOSApp.init`).
- **Swift dependencies are managed in Xcode via SPM.** Add or bump them through the
  Xcode UI (or `project.pbxproj` package references), never by reintroducing CocoaPods.

---

## 12. Safe-Editing Rules

Do not run builds or tests in this repository unless the user explicitly asks.

Do not edit the following without an explicit request:

- `androidApp/production/`
- Build outputs (`build/`, `.gradle/`, `.kotlin/`)
- Keystore files (`keystore-*.jks`, `keystore-*.gpg`)
- `.DS_Store`, `local.properties`
- Generated Room, Moko, BuildKonfig outputs

Treat the current git worktree as user-owned. Ignore unrelated dirty files and
do not clean them up on your own. Keep changes tightly scoped to the feature
at hand and the smallest required shared layers. Use `gradle/libs.versions.toml`
for any dependency or version bump.

---

## 13. Verification Expectations

Prefer verification by static inspection, targeted searches, and consistency
with adjacent features instead of running builds or tests. Cross-check repo
facts against:

- `shared/build.gradle.kts`
- `androidApp/build.gradle.kts`
- `shared/.../presentation/di/KoinInitializer.kt` and its `.android.kt` /
  `.ios.kt` actuals
- `androidApp/.../NavigationEntries.kt`
- `iosApp/iosApp/ContentView.swift` and `Navigation.swift`

When changing a feature, verify all required layers are covered before
stopping: data source or client → repository → use case → view model →
navigation → UI → resources. If you are unsure where code belongs, mirror the
closest existing feature rather than inventing a new pattern.
