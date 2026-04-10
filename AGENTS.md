# RustHub Agent Guide

This repository is a Kotlin Multiplatform Mobile app.

- `androidApp/` owns the Android app, Compose UI, resources, theme, and navigation wiring.
- `shared/` owns shared business logic, data, DI, navigation contracts, and most view models.
- `iosApp/` hosts the shared framework through CocoaPods and should stay a thin integration layer.

Use this file as a decision aid for where code belongs, which repo patterns are authoritative,
and which areas are off-limits unless the user asks for them.

## Project Snapshot

- Android uses Jetpack Compose, Material 3 Expressive, and Navigation 3 list/detail scenes.
- Dependency injection is wired with Koin.
- Networking uses Ktor.
- Persistence uses SQLDelight, with shared queries and platform-specific drivers.
- Shared resources live in `shared/src/commonMain/moko-resources`.
- Shared schemas and generated inputs live in `shared/src/commonMain/sqldelight` and
  `shared/src/commonMain/proto`.

## Repo Map

- `androidApp/src/main/java/pl/cuyer/rusthub/android/feature/`
  Compose screens and Android-only feature UI.
- `androidApp/src/main/java/pl/cuyer/rusthub/android/designsystem/`
  reusable Android UI components.
- `androidApp/src/main/java/pl/cuyer/rusthub/android/NavigationEntries.kt`
  destination registration and `koinViewModel` wiring.
- `androidApp/src/main/java/pl/cuyer/rusthub/android/NavigationRoot.kt`
  top-level Navigation 3 setup.
- `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/`
  network clients, local data sources, and mappers.
- `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/`
  models, repository contracts, and use cases.
- `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/`
  shared view models, UI models, navigation contracts, and snackbar logic.
- `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/`
  feature view models and screen state classes.
- `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/navigation/`
  shared destinations, `NavKey`, and `UiEvent`.
- `shared/src/androidMain` and `shared/src/iosMain`
  platform-specific `actual` implementations and Koin modules.
- `shared/src/*Main/kotlin/pl/cuyer/rusthub/presentation/di/`
  the main DI entrypoints for shared and platform services.
- `gradle/libs.versions.toml`
  the source of truth for dependency versions.

## Architecture Rules

- Follow the existing data/domain/presentation split. Do not skip layers just because a direct
  call is faster to add.
- Feature work usually spans shared layers in this order:
  DTO/client or local source -> repository -> use case -> UI model/view model -> Android screen.
- Keep Android screens in `androidApp/.../feature`, but keep screen state and view models in
  `shared/.../presentation/features` unless the logic is Android-only.
- Prefer extending an existing sibling feature over inventing a new package structure.
- Keep DTO-to-domain and domain-to-UI mapping explicit. Do not leak network models into UI code.
- Use injected abstractions or `expect`/`actual` boundaries for platform-specific behavior.
- Coding style:
  four spaces for indentation, braces on the same line, and try to keep lines under 100 chars.
- If you create commits, use a short summary prefix such as `Refactor:` or `Fix:`.

## Platform Boundaries

- `shared/src/commonMain` is the source of truth for shared logic, use cases, navigation keys,
  and most view models.
- `shared/src/androidMain` and `shared/src/iosMain` provide platform services, drivers, and
  `actual` implementations.
- Before adding new platform logic, inspect existing `expect`/`actual` pairs such as
  `HttpClientFactory`, `DatabaseDriverFactory`, `StringProvider`, and utility wrappers.
- Android-specific services, manifest changes, and app resources belong in `androidApp/`.
- iOS host-app changes belong in `iosApp/iosApp` or related project files only when required.
- Never treat `iosApp/Pods` as source code. It is third-party generated content.

## UI And Navigation Patterns

- Follow the existing Navigation 3 pattern instead of introducing a different navigation system.
- Shared navigation contracts live in `shared/.../presentation/navigation`.
- Android entry registration lives in `androidApp/.../NavigationEntries.kt`.
- When adding a destination, update the shared navigation contract first, then wire the Android
  entry.
- Use `koinViewModel()` to obtain view models in Compose.
- Use `parametersOf(...)` and stable keys for detail screens and parameterized destinations, just
  like the existing server, item, monument, and auth flows.
- Reuse `androidApp/.../designsystem` and `androidApp/.../theme` before adding new one-off UI
  components.
- Use `SharedRes` and `StringProvider` for user-visible strings coming from shared code.
- Match a nearby sibling screen before introducing new UI state or navigation conventions.

## State And ViewModel Conventions

- Derive all shared view models from `BaseViewModel`.
- Back screen state with a private `MutableStateFlow`.
- Expose immutable `state` with `stateIn(...)` and
  `SharingStarted.WhileSubscribed(5_000L)`.
- Keep screen state in a dedicated data class and update it with `_state.update { ... }`.
- Use `Channel` plus `receiveAsFlow()` for one-off events such as navigation and snackbars.
- When invoking use cases, prefer `.onStart { ... }` for loading flags and
  `.onCompletion { ... }` to clear them.
- Handle failures with `.catch { ... }` or shared helpers such as `catchAndLog`.
- Use `collectLatest` when newer user actions should cancel older work.
- Cache paging flows in `coroutineScope` and keep reactive work in the shared layer when possible.

## Safe Editing Rules

- Do not run builds in this repository unless the user explicitly asks for it.
- Do not run tests in this repository unless the user explicitly asks for it.
- Do not edit generated, third-party, or risky files unless the user explicitly asks for it:
  `iosApp/Pods/`, `androidApp/production/`, `.DS_Store`, keystore files, and build outputs.
- Treat the current git worktree as user-owned. Ignore unrelated dirty files and do not clean them
  up on your own.
- Keep changes tightly scoped to the feature at hand and the smallest required shared layers.
- Before adding new abstractions, inspect:
  an existing sibling feature, the relevant Koin module, navigation registration, and any related
  `expect`/`actual` pair.
- Use `gradle/libs.versions.toml` for dependency or version updates.

## Verification Expectations

- Prefer verification by static inspection, targeted searches, and consistency with adjacent
  features instead of builds or tests.
- Cross-check repo facts against:
  `shared/build.gradle.kts`,
  `androidApp/build.gradle.kts`,
  `shared/.../presentation/di/`,
  and `androidApp/.../NavigationEntries.kt`.
- When changing a feature, verify that all required layers are covered before stopping:
  data source or client, repository, use case, view model, navigation, UI, and resources.
- If you are unsure where code belongs, follow the closest existing feature rather than creating a
  brand-new pattern.
