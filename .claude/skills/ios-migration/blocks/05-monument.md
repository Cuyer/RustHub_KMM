# Block 05 — Monument (list + details with 7 sub-pages)

## Goal

Replace `MonumentListView` and `MonumentDetailsView` placeholders. The detail
screen is paged: Attributes, Mining, Puzzles, Spawns, Map, Usable Entities,
CCTV — see `androidApp/.../feature/monument/Monument*Page.kt`.

## Inputs

- `shared/.../presentation/features/monument/MonumentViewModel.kt`,
  `MonumentState.kt`, `MonumentAction.kt`,
  `MonumentDetailsViewModel.kt`, `MonumentDetailsState.kt`
- `androidApp/.../feature/monument/MonumentScreen.kt`,
  `MonumentDetailsScreen.kt`,
  `MonumentAttributesPage.kt`, `MonumentMiningPage.kt`,
  `MonumentPuzzlesPage.kt`, `MonumentSpawnsPage.kt`,
  `MonumentMapPage.kt`, `MonumentUsableEntitiesPage.kt`,
  `MonumentCctvPage.kt`
- `Destination.kt` → `MonumentList`, `MonumentDetails(slug)`.

## Preconditions

- Block 00 done.
- Blocks 03 and 04 done (paging + list patterns reused).
- iOS Koin already registers `MonumentViewModel` and
  `MonumentDetailsViewModel(slug)` ✅. No Koin edits.

## Steps

1. **Create folder** `iosApp/iosApp/Features/Monument/`.
2. **Stamp** from `scaffolds/05-monument/`:
   - `ObservableMonumentViewModel.swift.template`
   - `ObservableMonumentDetailsViewModel.swift.template`
   - `MonumentListView.swift.template`
   - `MonumentDetailsView.swift.template` (TabView for the 7 pages)
   - `MonumentAttributesPage.swift.template`
   - `MonumentMiningPage.swift.template`
   - `MonumentPuzzlesPage.swift.template`
   - `MonumentSpawnsPage.swift.template`
   - `MonumentMapPage.swift.template`
   - `MonumentUsableEntitiesPage.swift.template`
   - `MonumentCctvPage.swift.template`
3. **Replace placeholders** in `Navigation.swift`: delete
   `struct MonumentListView` and `struct MonumentDetailsView`.
4. **Wire `.navigationDestination`** in the Monuments tab for
   `.monumentDetails(slug:)`.

## Scaffolds

11 files under `iosApp/iosApp/Features/Monument/` (see step 2).

## Verification

- Each of the 7 sub-pages renders without crashing for a representative
  monument (e.g. slug `launch-site`).
- The detail TabView header label tracks the current page.
- Map page uses MapKit with the monument's coordinates if present in state.
- Paging in the list works as in Servers/Items.

## Rollback

Delete `Features/Monument/`; restore the two placeholder structs in
`Navigation.swift`.
