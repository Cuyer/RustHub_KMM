# Block 00 — Foundation

## Goal

Stamp the cross-cutting iOS scaffolding every other block depends on:

1. A Swift Koin resolver (`KoinDI`).
2. The `ObservableViewModel<S>` base class that bridges `StateFlow` → `@Published`.
3. A `NavigationRouter` that owns each tab's `NavigationPath`.
4. An `AppRoute` enum that mirrors `presentation/navigation/Destination.kt`.
5. A `SnackbarHost` overlay that consumes `SnackbarController.events`.
6. A SwiftUI extension surface for `SharedRes` strings and images.
7. A small Kotlin helper (`Flows.subscribe`) in `:shared/iosMain` if not present.

## Inputs

Read once:

- `/CLAUDE.md` (root) — architecture, Koin, navigation conventions.
- `shared/conventions.md` — Compose ↔ SwiftUI mapping.
- `shared/koin-helpers.md` — resolver pattern.
- `shared/viewmodel-bridge.md` — base class shape.
- `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/navigation/Destination.kt`
  (every `data object` / `data class` becomes an `AppRoute` case).
- `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/navigation/UiEvent.kt`.
- `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/snackbar/SnackbarController.kt`
  (signature of `events` flow).
- `iosApp/iosApp/iOSApp.swift`, `iosApp/iosApp/ContentView.swift`,
  `iosApp/iosApp/Navigation.swift`.

## Preconditions

- Xcode opens `iosApp/iosApp.xcworkspace` (the workspace, not the project).
- `Podfile` already includes `pod 'shared', :path => '../shared'`. ✅
- `KoinInitializerKt.doInitKoin` is called from `iOSApp.init()`. ✅

## Steps

1. **Create the Shared/ folder** under `iosApp/iosApp/Shared/`. This is where
   every cross-cutting Swift file lives.

2. **Stamp `Shared/KoinDI.swift`** from
   `scaffolds/_Common/KoinDI.swift.template`. Substitutions: none.

3. **Stamp `Shared/ObservableViewModel.swift`** from
   `scaffolds/_Common/ObservableViewModel.swift.template`. Substitutions: none.

4. **Stamp `Shared/NavigationRouter.swift`** from
   `scaffolds/_Common/NavigationRouter.swift.template`. Substitutions: none.

5. **Stamp `Shared/AppRoute.swift`** from
   `scaffolds/_Common/AppRoute.swift.template`. After stamping, walk
   `Destination.kt` line by line and confirm every destination is represented
   as an `AppRoute` case with matching parameters. Add any missing case before
   leaving this step.

6. **Stamp `Shared/UiEventHandler.swift`** from
   `scaffolds/_Common/UiEventHandler.swift.template`. This translates a
   `UiEvent` into a `NavigationRouter` mutation (`push`, `pop`, etc.).

7. **Stamp `Shared/SnackbarHost.swift`** from
   `scaffolds/_Common/SnackbarHost.swift.template`. Wire it into
   `ContentView.body` as an overlay (the template's header comment shows the
   one-line edit).

8. **Stamp `Shared/SharedRes+Swift.swift`** from
   `scaffolds/_Common/SharedRes+Swift.swift.template`. Adds:
   - `func localized(...) -> String` on Moko `StringResource`.
   - `func uiImage() -> UIImage` on Moko `ImageResource`.

9. **Add the Kotlin Flows helper** if it doesn't already exist:
   - Check `shared/src/iosMain/kotlin/pl/cuyer/rusthub/util/` for a `Flows.ios.kt`.
   - If absent, copy the body shown in `shared/viewmodel-bridge.md` into a new
     file at that path. Do not change the package name.

10. **Inject the router into the host.** Edit `iosApp/iosApp/ContentView.swift`:
    - Replace each `NavigationStack { ... }` with
      `NavigationStack(path: $router.<tab>) { ... }` where `<tab>` is one of
      `servers`, `items`, `monuments`, `settings`.
    - Add `.environmentObject(router)` on the outer `TabView`.
    - Add `@StateObject private var router = NavigationRouter()` at the top.
    - Add a `.snackbarHost()` overlay after the `TabView` (extension stamped in
      step 7).

## Scaffolds stamped by this block

- `iosApp/iosApp/Shared/KoinDI.swift`
- `iosApp/iosApp/Shared/ObservableViewModel.swift`
- `iosApp/iosApp/Shared/NavigationRouter.swift`
- `iosApp/iosApp/Shared/AppRoute.swift`
- `iosApp/iosApp/Shared/UiEventHandler.swift`
- `iosApp/iosApp/Shared/SnackbarHost.swift`
- `iosApp/iosApp/Shared/SharedRes+Swift.swift`
- `shared/src/iosMain/kotlin/pl/cuyer/rusthub/util/Flows.ios.kt` (only if missing)

## Verification

- `iosApp/iosApp/Shared/` contains all seven files above.
- `ContentView.swift` references `NavigationRouter` and `.environmentObject`.
- `AppRoute` enum has one case per `data object`/`data class` in
  `Destination.kt`.
- `KoinDI.shared.resolve()` returns a non-nil instance for at least one
  registered class (e.g. `StartupViewModel`) — verify by inspection in any
  later block's view init.
- No file under `iosApp/Pods/` was edited.

## Rollback

Delete the seven Swift files in `iosApp/iosApp/Shared/` and revert the changes
to `ContentView.swift`. The Kotlin `Flows.ios.kt` can stay; it is harmless if
unused.
