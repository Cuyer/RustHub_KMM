# Block 06 — Raid (scheduler + form + detail + Steam search)

## Goal

Build the iOS UI for the raid feature, which currently has **no iOS placeholder
view at all** in `Navigation.swift`. Screens to add:

- `RaidSchedulerView` — list of upcoming raids.
- `RaidFormView` — create/edit a raid with Steam-user pickers.
- `RaidDetailView` — single raid view with presence timeline.
- `SteamUserSearchSheet` — modal Steam-user picker (used inside the form).

This is the heaviest block. Do it after settings/subscription so the lighter
features land first.

## Inputs

- `shared/.../presentation/features/raid/RaidSchedulerViewModel.kt`,
  `RaidSchedulerState.kt`, `RaidSchedulerAction.kt`
- `RaidFormViewModel.kt`, `RaidFormState.kt`, `RaidFormAction.kt`
- `RaidDetailViewModel.kt`, `RaidDetailState.kt`, `RaidDetailAction.kt`
- `domain/usecase/{Get,Create,Update,Delete,Observe}RaidUseCase.kt`
- `domain/usecase/{ObserveSteamUsers,ObserveSteamPresence,FetchSteamPresence,SearchSteamUser,PruneSteamPresence}UseCase.kt`
- `androidApp/.../feature/raid/RaidSchedulerScreen.kt`,
  `RaidFormScreen.kt`, `RaidDetailScreen.kt`,
  `SteamUserSearchDialog.kt`, `PresenceTimelineBar.kt`
- `Destination.kt` → `RaidScheduler`, `RaidForm(raid?)`, `RaidDetail(raid)`.
- `domain/model/Raid.kt` (data class shape).

## Preconditions

- Block 00 done.
- **Critical:** iOS Koin module is missing all three Raid VMs and the Steam
  use cases are registered globally in `appModule` ✅ but the VMs themselves
  are not in `KoinInitializer.ios.kt`. Block 06 adds them.

## Steps

1. **Add Koin factories.** Edit `KoinInitializer.ios.kt` and append:

   ```kotlin
   factory {
       RaidSchedulerViewModel(
           getRaidsUseCase = get(),
           observeRaidsUseCase = get(),
           deleteRaidUseCase = get(),
           snackbarController = get(),
           stringProvider = get(),
           // …mirror the Kotlin constructor
       )
   }
   factory { (raid: Raid?) ->
       RaidFormViewModel(
           raid = raid,
           createRaidUseCase = get(),
           updateRaidUseCase = get(),
           searchSteamUserUseCase = get(),
           observeSteamUsersUseCase = get(),
           snackbarController = get(),
           stringProvider = get(),
       )
   }
   factory { (raid: Raid) ->
       RaidDetailViewModel(
           raid = raid,
           observeSteamPresenceUseCase = get(),
           fetchSteamPresenceUseCase = get(),
           pruneSteamPresenceUseCase = get(),
           updateRaidUseCase = get(),
           deleteRaidUseCase = get(),
           snackbarController = get(),
           stringProvider = get(),
       )
   }
   ```

   **Always cross-check the constructor before stamping** — copy the
   parameter list verbatim from the source files in `:shared`.

2. **Create folder** `iosApp/iosApp/Features/Raid/`.

3. **Stamp** from `scaffolds/06-raid/`:
   - `ObservableRaidSchedulerViewModel.swift.template`
   - `ObservableRaidFormViewModel.swift.template`
   - `ObservableRaidDetailViewModel.swift.template`
   - `RaidSchedulerView.swift.template`
   - `RaidFormView.swift.template` (uses `SteamUserSearchSheet`)
   - `RaidDetailView.swift.template`
   - `SteamUserSearchSheet.swift.template`
   - `PresenceTimelineBar.swift.template` (Canvas-drawn timeline)

4. **Add a Raids entry** to `iosApp/iosApp/ContentView.swift` if you want a
   dedicated tab, e.g.:

   ```swift
   NavigationStack(path: $router.servers) { /* or a new `raids` path */
       RaidSchedulerView()
   }
   .tabItem { Label("Raids", systemImage: "calendar") }
   ```

   Otherwise expose it as an entry from the Settings or Servers stack.

5. **Wire `.navigationDestination`** for `.raidForm(raid:)` and
   `.raidDetail(raid:)`.

## Scaffolds

8 files under `iosApp/iosApp/Features/Raid/` (see step 3).

## Verification

- `KoinInitializer.ios.kt` references the three Raid VMs.
- Tapping "+" in `RaidSchedulerView` pushes `.raidForm(raid: nil)`.
- The form's Steam search modal triggers
  `vm.intent(.OnSearchSteamUser(q:))` and renders results from state.
- The detail view's `PresenceTimelineBar` redraws when presence updates
  arrive on the state flow.
- Editing an existing raid pre-fills the form via `.raidForm(raid: existing)`.

## Rollback

Revert the Koin edits. Delete `Features/Raid/`. Remove the tab/entry added
to `ContentView.swift`.
