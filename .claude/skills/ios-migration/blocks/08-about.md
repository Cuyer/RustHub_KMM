# Block 08 — About

## Goal

Replace the `AboutView` placeholder with a real screen that mirrors the
Android `AboutScreen.kt`: app version, build info (`AppInfo` actual on iOS),
links to OSS licenses, social/support links, an Anthropic-style "send
feedback" entry that uses `EmailSender`.

## Inputs

- `androidApp/.../feature/about/AboutScreen.kt`
- `shared/src/iosMain/kotlin/pl/cuyer/rusthub/util/AppInfo.ios.kt`
- `shared/src/iosMain/kotlin/pl/cuyer/rusthub/util/EmailSender.ios.kt`
- `Destination.kt` → `About`.

## Preconditions

- Block 00 done.
- No VM exists for About (it's static + a few platform calls). No Koin work.

## Steps

1. **Create folder** `iosApp/iosApp/Features/About/`.
2. **Stamp `AboutView.swift`** from `scaffolds/08-about/AboutView.swift.template`.
3. **Replace** the `struct AboutView` placeholder in `Navigation.swift`.
4. **Wire `.navigationDestination`** in the Settings tab for `.about`.

## Scaffolds

- `iosApp/iosApp/Features/About/AboutView.swift`

## Verification

- Version + build number visible (read from `AppInfo` shared util).
- "Contact support" button opens the Mail composer using `EmailSender`.
- OSS licenses link opens a static page or external Safari URL.

## Rollback

Delete `Features/About/`; restore the `AboutView` placeholder.
