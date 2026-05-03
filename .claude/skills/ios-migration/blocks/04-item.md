# Block 04 — Item (list + details)

## Goal

Replace `ItemListView` and `ItemDetailsView` placeholders with real screens
backed by `ItemViewModel` and `ItemDetailsViewModel`. Mirror the pattern set
by block 03.

## Inputs

- `shared/.../presentation/features/item/ItemViewModel.kt`,
  `ItemState.kt`, `ItemAction.kt`, `ItemDetailsViewModel.kt`,
  `ItemDetailsState.kt`
- `androidApp/.../feature/item/ItemScreen.kt`,
  `androidApp/.../feature/item/ItemDetailsScreen.kt`
- `Destination.kt` → `ItemList`, `ItemDetails(id, name?)`.

## Preconditions

- Block 00 done.
- Block 03 done (you'll reuse the paginator and list patterns).
- iOS Koin already registers `ItemViewModel` and `ItemDetailsViewModel(id, name?)` ✅
  (see `KoinInitializer.ios.kt`). No Koin edits needed.

## Steps

1. **Create folder** `iosApp/iosApp/Features/Item/`.
2. **Stamp** the four files from `scaffolds/04-item/`:
   - `ObservableItemViewModel.swift.template`
   - `ObservableItemDetailsViewModel.swift.template`
   - `ItemListView.swift.template` (uses Block 03's `PagingSource`)
   - `ItemDetailsView.swift.template`
3. **Replace placeholders** in `Navigation.swift`: delete `struct ItemListView`
   and `struct ItemDetailsView`.
4. **Wire `.navigationDestination`** in the Items tab's `NavigationStack` for
   `.itemDetails(id:, name:)`.

## Scaffolds

- `iosApp/iosApp/Features/Item/ObservableItemViewModel.swift`
- `iosApp/iosApp/Features/Item/ObservableItemDetailsViewModel.swift`
- `iosApp/iosApp/Features/Item/ItemListView.swift`
- `iosApp/iosApp/Features/Item/ItemDetailsView.swift`

## Verification

- ContentView's Items tab shows `ItemListView`.
- Tapping a row pushes `.itemDetails(id:, name:)`; details renders the item
  name, image (`AsyncImage` from item URL), categories, recipes, and
  spawn/cost info as in the Android screen.
- Search and pagination behave like Servers.

## Rollback

Delete `Features/Item/`; restore placeholders in `Navigation.swift`.
