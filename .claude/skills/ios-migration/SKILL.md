---
name: ios-migration
description: Migrate one feature block of RustHub from the Android-only host to a real SwiftUI screen on iOS. Use this skill any time the user asks to "build the iOS version of <feature>", "migrate <feature> to iOS", "wire <feature> on iOS", "replace the iOS placeholder for <feature>", or otherwise produce SwiftUI screens that consume an existing shared `:shared` Kotlin Multiplatform ViewModel. The skill ships per-feature runbooks and stamp-out SwiftUI scaffolds for the nine feature blocks: Onboarding, Auth, Server, Item, Monument, Raid, Settings, About, Subscription. Do NOT use this skill for Android-only changes, for shared-layer refactors, or for build/CI work.
---

# iOS Migration Skill — RustHub

## Purpose

RustHub is a Kotlin Multiplatform Mobile (KMM) app. All business logic, data,
and view models already live in `:shared`. The iOS host today
(`iosApp/iosApp/`) is a SwiftUI shell with placeholder views (`Text("Onboarding")`,
`List { NavigationLink(...) }`, etc.). This skill turns those placeholders into
real screens, **one feature block at a time**, by:

1. Picking the right block runbook from `blocks/`.
2. Reading the shared inputs the runbook calls out (so the work is grounded).
3. Following the step-by-step actions in the runbook.
4. Stamping out the matching scaffold from `scaffolds/<block>/` and customizing
   it.
5. Walking the verification checklist before declaring the block done.

Read the high-level project map in `/CLAUDE.md` (root of the repo) once before
running any block — it explains the architecture, conventions, and where shared
code lives.

## When to use

Trigger this skill when the user says any of:

- "Migrate / port / build the iOS version of `<feature>`."
- "Replace the iOS stub for `<feature>`."
- "Wire `<feature>` on iOS."
- "Make the SwiftUI screen for `<feature>`."
- "Set up the foundation for the iOS migration."

Do **not** trigger for:

- Android-only feature work.
- Shared-layer (data / domain / use case / ViewModel) changes — those belong in
  `:shared` and follow the rules in `CLAUDE.md`.
- Build, CI, signing, or fastlane changes.
- Refactors that span multiple blocks at once. Always do one block per skill
  invocation.

## Block index

| # | Block        | Runbook                          | Notes |
|---|--------------|----------------------------------|-------|
| 0 | Foundation   | `blocks/00-foundation.md`        | Run **once** before any other block. Stamps shared bridge files. |
| 1 | Onboarding   | `blocks/01-onboarding.md`        | First-launch flow + auth gate. |
| 2 | Auth         | `blocks/02-auth.md`              | Credentials, Confirm/Reset/Change/Delete/Upgrade. |
| 3 | Server       | `blocks/03-server.md`            | List + Details. **Adds `ServerViewModel` + `ServerDetailsViewModel` to iOS Koin module.** |
| 4 | Item         | `blocks/04-item.md`              | List + Details. Koin VMs already registered. |
| 5 | Monument     | `blocks/05-monument.md`          | List + Details (7 sub-pages). Koin VMs already registered. |
| 6 | Raid         | `blocks/06-raid.md`              | Scheduler + Form + Detail + Steam search. **Adds 3 VMs + use cases to iOS Koin module.** |
| 7 | Settings     | `blocks/07-settings.md`          | Settings + theme/language sheets. |
| 8 | About        | `blocks/08-about.md`             | Static content + privacy/terms web view. |
| 9 | Subscription | `blocks/09-subscription.md`      | Depends on iOS `BillingRepositoryImpl` (currently a stub). |

## Recommended invocation order

1. **`00-foundation`** (mandatory once).
2. **`03-server`** (sets the list/detail pattern).
3. **`04-item`**, **`05-monument`** (apply the same pattern).
4. **`02-auth`** (Credentials → Confirm/Reset/Change/Delete/Upgrade).
5. **`01-onboarding`** (now that auth works).
6. **`07-settings`**.
7. **`09-subscription`**.
8. **`06-raid`** (heaviest).
9. **`08-about`** (smallest; can be done any time after 00).

## How to run a block

1. **Open** the runbook for the block (`blocks/<NN>-<block>.md`).
2. **Read** all files listed under "Inputs". Do not skip — most runbooks expect
   you to mirror naming and shape from the Android side.
3. **Verify preconditions** (Koin registration present, dependencies in
   `Podfile`, etc.). If a precondition is unmet, the runbook tells you the
   exact file to edit before continuing.
4. **Walk the steps** in order. Each step touches one file. If a step says
   "stamp out scaffold X", read the matching `scaffolds/<block>/X.swift.template`
   and copy it into the iOS host with the placeholder substitutions described
   in the template's header comment.
5. **Run the verification checklist** at the bottom of the runbook. Do not
   declare the block done until every item is checked off.
6. **Stop.** Do not bleed into the next block in the same invocation.

## Shared docs

Read these before your first block (and any time you forget the convention):

- `shared/conventions.md` — Compose ↔ SwiftUI translation cheat sheet for this
  project (Navigation 3 ↔ NavigationStack, `koinViewModel` ↔ `KoinDI.resolve`,
  `StateFlow` ↔ `@Published`, `Channel<UiEvent>` ↔ `@Published navigationEvent`,
  `MR.strings.foo` ↔ `SharedRes`).
- `shared/koin-helpers.md` — How parameterized factories (e.g.
  `ServerDetails(id, name)`) are exposed to Swift and resolved from
  `KoinDI.resolveParametrized`.
- `shared/viewmodel-bridge.md` — The `ObservableViewModel` Swift wrapper that
  collects `StateFlow` into `@Published`, cancels on `deinit`, and surfaces
  `UiEvent` as a `PassthroughSubject`. **All SwiftUI screens use this.**

## What this skill produces

For every block:

- A step-by-step runbook tailored to this codebase (file paths, exact symbols,
  Koin parameter shapes, navigation contract references).
- One or more `.swift` scaffold files dropped under `iosApp/iosApp/Features/<Block>/`
  (and shared bridge files under `iosApp/iosApp/Shared/` for block 00).
- Where required, edits to
  `shared/src/iosMain/kotlin/pl/cuyer/rusthub/presentation/di/KoinInitializer.ios.kt`
  to register a missing ViewModel factory (currently needed for Server and
  Raid blocks).

## What this skill does NOT do

- Run Gradle or Xcode builds. Verification is by static inspection.
- Modify Android code, shared business logic, schemas, or use cases.
- Touch `iosApp/Pods/`, keystores, or release configuration.
- Bridge custom Compose-only libraries (Coil, Moko Permissions UI). Where the
  Android screen uses one of these, the iOS scaffold uses the platform-native
  equivalent (AsyncImage, AVCaptureDevice / PHPhotoLibrary auth flows).
