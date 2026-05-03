# Compose → SwiftUI Convention Cheat Sheet (RustHub-specific)

This sheet only covers the patterns this codebase actually uses. When in doubt,
look at how a sibling Android screen does it and translate.

## Navigation

| Compose / Android (Navigation 3)                                                    | SwiftUI                                              |
|-------------------------------------------------------------------------------------|------------------------------------------------------|
| `NavBackStack` + `entryProvider { entry<ServerList> { … } }` (NavigationEntries.kt) | Root `NavigationStack(path: $path)` per tab          |
| `Navigator.navigate(ServerDetails(id = 1, name = "x"))`                             | `path.append(AppRoute.serverDetails(id: 1, name: "x"))` |
| `Navigator.popBackStack()`                                                          | `path.removeLast()`                                  |
| `koinViewModel<ServerViewModel>()`                                                  | `@StateObject var vm = ObservableServerViewModel()`  |
| Parameterised: `koinViewModel<ServerDetailsViewModel> { parametersOf(id, name) }`   | `ObservableServerDetailsViewModel(id: id, name: name)` (constructor calls `KoinDI.resolveParametrized`) |
| `ListDetailSceneStrategy` (adaptive nav3)                                           | `NavigationSplitView` for iPad / Mac Catalyst        |

The shared destination contract (`presentation/navigation/Destination.kt`) is the
spec. Mirror its `data class` parameters in your Swift `AppRoute` enum
(see `scaffolds/_Common/AppRoute.swift.template`).

## State

| Compose                                              | SwiftUI                                              |
|------------------------------------------------------|------------------------------------------------------|
| `val state by vm.state.collectAsStateWithLifecycle()`| `@StateObject var vm: ObservableXxxViewModel` + read `vm.state` (already `@Published`) |
| `LaunchedEffect(Unit) { vm.uiEvent.collect { … } }`  | `.onReceive(vm.uiEvents) { event in … }`             |
| `remember { … }` / `rememberSaveable`                | `@State` / `@SceneStorage`                           |
| `LazyColumn { items(list) { … } }`                   | `List(list) { … }` or `ScrollView { LazyVStack { … } }` |
| Paging 3 (`LazyPagingItems`)                         | iOS uses an `@MainActor` paginator that walks `getPagedXxxUseCase().invoke(...)` and pushes pages into `@Published items` (see `scaffolds/03-server/PagingSource.swift.template`) |

## Resources

| Compose                                              | SwiftUI                                              |
|------------------------------------------------------|------------------------------------------------------|
| `stringResource(SharedRes.strings.server_list_title)`| `SharedRes.strings().server_list_title.localized()` (extension defined in `00-foundation`) — bridges to Moko's iOS `String` getter |
| `painterResource(SharedRes.images.flags.de)`         | `Image(uiImage: SharedRes.images().flags_de.toUIImage())` (extension in `00-foundation`) |
| `MaterialTheme.colorScheme.primary`                  | `Color.colorBackground` etc. (Asset catalog `Assets.xcassets`) — keep names aligned with Android theme tokens |

## ViewModel events

ViewModels expose:

```kotlin
private val _uiEvent = Channel<UiEvent>(UNLIMITED)
val uiEvent = _uiEvent.receiveAsFlow()
```

`UiEvent` is `Navigate(NavKey) | NavigateUp | OnScrollToIndex(Int)`.

The Swift `ObservableViewModel` (`scaffolds/_Common/ObservableViewModel.swift.template`)
collects this flow into a `PassthroughSubject<UiEvent, Never>` exposed as
`vm.uiEvents`. Screens map each event to a navigation effect (path append, pop)
or to a `ScrollViewReader.scrollTo`.

## Snackbars

`SnackbarController` is a shared singleton (`object SnackbarController`). On
iOS we surface its events via a small `SnackbarHost` SwiftUI overlay that
collects `SnackbarController.events` (Flow) and animates a transient banner.
The scaffold lives in `scaffolds/_Common/SnackbarHost.swift.template`.

## Validators

`EmailValidator`, `PasswordValidator`, `UsernameValidator` are shared. Call them
inline in the SwiftUI form (or trust the ViewModel's own validation, which
already runs them and surfaces errors via state).

## Async / coroutines

- ViewModels run their own `coroutineScope` (MainScope). Do not start coroutines
  from Swift.
- For one-off use cases you do call from Swift (rare, mostly DI bootstrap),
  wrap with `Task {}` and convert via the Kotlin/Native `KotlinSuspendFunction`
  Swift extensions Kotlin generates.

## Theming

The iOS host uses `Color.colorBackground` (defined in `Assets.xcassets`). When
adding new tokens, add them as named colors in the asset catalog and reference
by name. Keep dark/light variants in the same color set.

## Don'ts

- Do not import `androidx.*` from Swift code (won't exist).
- Do not call `runBlocking` from Swift.
- Do not store `KoinComponent` references in Swift singletons — use the
  `KoinDI` helper (block 00) instead.
- Do not duplicate strings between Moko and `Localizable.strings`. Moko is the
  source of truth.
