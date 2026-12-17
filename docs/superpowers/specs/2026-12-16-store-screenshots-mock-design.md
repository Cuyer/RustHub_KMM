# Store screenshots on mock data — design

Approved in conversation 2026-12-16.

## Intent

New Play and App Store screenshot sets that show the electricity planner and the
farming calculator. Every frame comes from the real app running against fixed mock
data, so two runs, and the two platforms, show the same thing. Capture is fully
scripted with speedrun: no sign-in, no App Check, no consent sheets, no hand steps.
The composed frames must read well at store-thumbnail size, which today's
64 px single-line captions and bottom-cropped screens do not.

## Goals

- One command per set produces raw frames, then `compose.py` and `validate.py`
  produce upload-ready frames for all five sets (Play phone / 7" / 10",
  iPhone 6.9", iPad 13") and all eight caption locales.
- Data is identical across runs and devices: same servers, items, monuments,
  plans, clones, raids. Times (wipes, raids) are stored as offsets from "now",
  so relative labels read the same on every run.
- Electricity (editor with a finished circuit) and farming (calculator with a
  result) are in the set.
- Captions: two lines, about twice today's size, high contrast; the screen sits
  whole inside a device frame with a clean status bar.

## Non-goals / anti-goals

- No change to what release builds do. A shipped app cannot be pointed at the
  mock; the mock URL exists only in a debug build made for screenshots.
- No fake repositories in shared code (they would ship in release).
- No real third-party server names in frames.

## Approaches

1. **Local mock API + screenshot build (chosen).** A Python stdlib server in
   `store/screenshots/mock/` serves recorded JSON fixtures and local copies of
   the CDN images. A debug build compiled with the mock base URL and an App
   Check bypass value talks to it. The whole app stack (Ktor, Room, sync, view
   models) runs unchanged.
2. Fake repositories swapped in through Koin under the automation flag. More
   Kotlin, and it ships in release. Rejected.
3. Keep capturing against production. Data drifts per run, needs App Check and
   a guest account, and the corporate firewall blocks the API. Rejected.

## Design

- **Fixtures.** `record.py` pulls the read-only endpoints once from
  `api.rusthub.me` (items, item details, monuments, `items/io`, filters, limits)
  plus every `cdn.rusthub.me` image they reference, into `mock/fixtures/` and
  `mock/cdn/`. Servers are authored by hand (fictional names, plausible
  numbers). Auth, `me`, raids, favourites, FCM and presence answers are
  synthesised by the server: a guest with a non-expiring JWT and Pro on, so no
  upsell bar shows.
- **Server.** `mock/server.py` routes by method and path, rewrites
  `https://cdn.rusthub.me/` to its own `/cdn/`, resolves `{"$now": "+2d"}`
  style offsets, and logs every unmatched request, so a missing fixture is
  visible instead of an empty screen.
- **Screenshot build.** Android: `-PRUSTHUB_SCREENSHOT_BASE_URL=...` makes the
  debug build type use that base URL and the debug signing key; a debug-only
  network security config allows cleartext to localhost only. iOS: the existing
  `RUSTHUB_BASE_URL` property; ATS already lets it reach http://127.0.0.1, so
  Info.plist is unchanged (built and checked without an exception).
  Both use `RUSTHUB_APPCHECK_BYPASS_TOKEN=mock`. Android reaches the host
  through `adb reverse`, so both platforms use `http://127.0.0.1:8787/`.
- **Seeds.** Under the existing automation flag, an empty electricity plan list
  gets one readable demo circuit and an empty farming calculator gets a set of
  clones, the same way the raid scheduler seeds demo raids today.
- **Capture.** speedrun flows in `store/screenshots/flows/` (one flow per
  frame, shared setup subflow) and `shoot.sh`, which starts the mock, installs
  the build, raises the automation flags, cleans the status bar and runs the
  flows into `raw/<set>/`.
- **Frames (Play max 8).** 01 servers, 02 electricity editor, 03 farming,
  04 server details, 05 item details, 06 monument details, 07 raids, 08 items.
- **Compose.** New `compose.py` layout: two-line headline at about 2x today's
  size, keyword in rust accent, brand gradient ground, screen inside a device
  frame with shadow, never cropped. Two or three variants are shown before one
  is picked.

## Left to the builder

Exact fixture contents, the demo circuit layout, device frame drawing,
per-set geometry, caption copy for the two new templates in all eight locales.
