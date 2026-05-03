# Block 03 — Server (list + details)

## Goal

Replace `ServerListView` (placeholder list) and `ServerDetailsView`
(placeholder text) with real SwiftUI screens backed by `ServerViewModel` and
`ServerDetailsViewModel`. This block sets the **list/detail pattern** that
blocks 04 (Item) and 05 (Monument) reuse.

## Inputs

- `shared/.../presentation/features/server/ServerViewModel.kt`
- `.../ServerState.kt`, `.../ServerAction.kt`
- `.../ServerDetailsViewModel.kt`, `.../ServerDetailsState.kt`,
  `.../ServerDetailsAction.kt`
- `androidApp/.../feature/server/ServerScreen.kt` (filters, search, paging UI)
- `androidApp/.../feature/server/ServerDetailsScreen.kt`
- `Destination.kt` → `ServerList`, `ServerDetails(id, name)`.
- `presentation/model/ServerListItemUi.kt` (the row model)
- `presentation/model/FilterUi.kt` and `domain/usecase/GetPagedServersUseCase.kt`

## Preconditions

- Block 00 done.
- **Critical:** `ServerViewModel` and `ServerDetailsViewModel` are NOT yet
  registered in `shared/src/iosMain/.../KoinInitializer.ios.kt`. Block 03
  adds them. Confirm by grepping that file for `ServerViewModel` — expect
  zero hits before this block.

## Steps

1. **Add Koin factories.** Edit `KoinInitializer.ios.kt` and append the two
   factories shown in `shared/koin-helpers.md` (Server section). Cross-check
   the `ServerViewModel` and `ServerDetailsViewModel` constructors in
   `shared/.../features/server/` first — copy parameter names verbatim.

2. **Create folder** `iosApp/iosApp/Features/Server/`.

3. **Stamp `Features/Server/ObservableServerViewModel.swift`** from
   `scaffolds/03-server/ObservableServerViewModel.swift.template`.

4. **Stamp `Features/Server/ObservableServerDetailsViewModel.swift`** from
   `scaffolds/03-server/ObservableServerDetailsViewModel.swift.template`
   (constructor takes `id: Int64, name: String`).

5. **Stamp `Features/Server/ServerListView.swift`** from
   `scaffolds/03-server/ServerListView.swift.template`.
   - Uses `.searchable(text:)`, a filter sheet (`.sheet`), and a
     `ScrollViewReader` to honour `UiEvent.OnScrollToIndex`.
   - Renders pages via the paginator pattern in
     `scaffolds/03-server/PagingSource.swift.template`.

6. **Stamp `Features/Server/ServerDetailsView.swift`** from
   `scaffolds/03-server/ServerDetailsView.swift.template`.
   - Headline (name, status), favourite toggle, subscribe toggle,
     wipe / next-wipe info, copy-to-clipboard for IP.

7. **Replace placeholders** in `iosApp/iosApp/Navigation.swift`: delete
   `struct ServerListView` and `struct ServerDetailsView`. The new files
   carry the same struct names.

8. **Register `.navigationDestination(for: AppRoute.self)`** in the Servers
   tab's `NavigationStack` so `.serverDetails(id:name:)` resolves to
   `ServerDetailsView(id: id, name: name)`.

## Scaffolds

- `iosApp/iosApp/Features/Server/ObservableServerViewModel.swift`
- `iosApp/iosApp/Features/Server/ObservableServerDetailsViewModel.swift`
- `iosApp/iosApp/Features/Server/PagingSource.swift`
- `iosApp/iosApp/Features/Server/ServerListView.swift`
- `iosApp/iosApp/Features/Server/ServerDetailsView.swift`

## Verification

- `KoinInitializer.ios.kt` now references both Server VMs.
- `ContentView.swift`'s Servers tab uses the real `ServerListView`, not the
  placeholder.
- Searching the list updates state via `vm.intent(.OnSearch(q))`.
- Tapping a row pushes a `.serverDetails(id:name:)` route. Server details
  loads, shows name, and supports favouriting (toggle calls
  `vm.intent(.OnToggleFavourite)`).
- A flaky network surfaces a snackbar via `SnackbarController` (visible from
  block 00's `SnackbarHostView`).
- No edits under `iosApp/Pods/`.

## Rollback

Revert the Koin edits in `KoinInitializer.ios.kt`. Delete `Features/Server/`.
Restore placeholders in `Navigation.swift` from git.
