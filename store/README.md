# Store listings — the pipeline

RustHub's store presence run through the same pipeline as Scrubline's
(`~/dev/Space/mobile/store/`): canonical copy in markdown, a script that
parses and gates it, generated paste-ready bodies, and a claim ledger that
ties every shipped sentence to the code that makes it true.

```
store/
├── README.md               ← you are here
├── LISTING.md              Play EN: title, short + full description, keyword
│                           reasoning, claim ledger, what was kept out
├── APP_STORE_LISTING.md    Apple EN: name, subtitle, keyword field, promo
│                           text, description, submission gates for iOS launch
├── locales/                One file per app locale (ru, uk, pl, de, fr, es,
│   └── <locale>.md         pt): incumbent live listing, extracted store data,
│                           Play fields + Apple fields + the sentence deltas
│                           build.py uses to CONSTRUCT the Apple body
├── copy/
│   ├── build.py            Parses every fence (EN + locales), builds each
│   │                       locale's Apple body from its Play body + deltas,
│   │                       runs every policy gate, writes the .txt bodies.
│   │                       Non-zero exit = the listing does not ship.
│   ├── fields.py           Drafting calculator for candidate short fields
│   ├── play_description.txt      GENERATED — paste into Play Console (EN)
│   ├── apple_description.txt     GENERATED — paste into App Store Connect (EN)
│   └── locales/<loc>_{play,apple}.txt   GENERATED — paste per locale
├── feature_graphic.py      Draws the Play feature graphic per locale from the
│                           composed phone frames + that locale's own short
│                           description, so banner and listing cannot drift
├── feature-graphic/<loc>.png     GENERATED — 1024×500, 24-bit, no alpha
└── publish_play.py         Arranges the canonical copy + screenshots/upload +
                            feature-graphic into fastlane/metadata/android so
                            `fastlane publish_listing` can push the listing
                            instead of it being pasted. Authors nothing.
```

**Locale files carry limits, not counts, in their headings** — `build.py`
prints the live numbers, so seven files cannot drift stale the way a written
count can. Localized listings exist live today (checked per storefront
2026-08-30): ru/uk/fr/es carry localized titles, pl/de/pt carry the EN title
over a localized body, and the live pt body is European Portuguese even on the
Brazil storefront — `locales/pt.md` is deliberately pt-BR. Owner-supplied
demand data (2026-08-30): `Rust`, `Rust Mobile` and Cyrillic `раст` are the
top queries, which is why every title keeps `Rust Mobile` (or its Cyrillic
`Раст Мобайл` in ru/uk) and the ru/uk files carry Cyrillic in the strongest
fields.

## The rules that make it a pipeline

1. **The fenced blocks in the two `.md` files are the only copies of the live
   strings.** Prose around a fence can argue; the fence is what ships. Never
   leave a stale string inside one.
2. **Every edit runs the gates:**

   ```bash
   python3 store/copy/build.py
   ```

   Length limits per field, the banned-token sweep ("never miss",
   "guaranteed", superlatives, "console", marks, emoji), the shared
   non-affiliation disclaimer byte-identical on both stores, Apple's
   no-repeat rule across name/subtitle/keywords, the URL allowlist (the two
   legal links on Apple, none on Play), and Apple 2.3.10 (no
   "Android"/"Google" in Apple metadata).
3. **Every claim gets a ledger row.** A sentence that sells a behaviour cites
   the file that implements it (`LISTING.md` → "Claim ledger"). When a claim's
   evidence disappears — a feature moves behind Pro, a cap changes, a screen
   is cut — the sentence is edited in the same change, not discovered stale
   by a reviewer.
4. **Where it gets pasted.** Play Console → Store presence → Main store
   listing (title, short, full description; What's New rides each release).
   App Store Connect → the app → platform version page (name, subtitle and
   keywords are version-locked; promotional text is not).

## What this pass produced (2026-08-30)

- The live Play description (emoji headers, "never miss" ×2, "ultimate",
  "PC and Console players", "Rust Mobile & PC Servers") rewritten under the
  gates; the reasoning and every cut are recorded in `LISTING.md`.
- A first-release Apple listing, ready except for the **submission gates**
  table in `APP_STORE_LISTING.md`: push (FCM), StoreKit billing and AdMob are
  stubs on iOS today, and each gate names the sentences to cut if it has not
  landed by submission.

## Shipping the listing

Copy and screenshots are generated separately, then arranged and pushed:

```bash
python3 store/copy/build.py            # gate the copy, write the .txt bodies
cd store/screenshots && python3 compose.py && python3 validate.py   # frames
python3 store/feature_graphic.py       # 1024×500 banner per locale
python3 store/publish_play.py --check  # -> fastlane/metadata/android

bundle exec fastlane validate_listing  # Play validates, commits nothing
bundle exec fastlane publish_listing   # push copy + graphics + screenshots
```

`publish_listing` uploads no binary, so it is safe to run between releases and
will not collide with the `publish` lane's release edit. `fastlane/metadata/` is
generated and gitignored — `store/` stays the only source of truth.

**Screenshots are English-only today.** Every locale receives the same frames.
`publish_play.py` picks up `screenshots/upload/<set>/<locale>/` automatically if
localized frames ever land there.

## Not built yet — the asset half

The screenshot and feature-graphic generators now exist (above); the icon does
not. What remains, and the shape the rest should keep:

- **Play:** icon 512×512 (32-bit PNG with alpha) is still hand-made. The feature
  graphic is generated at 1024×500 (24-bit, no alpha) but has not been checked
  for legibility downscaled to the ~292 px "similar apps" carousel.
- **App Store:** 6.9" iPhone (1260×2736) and 13" iPad (2064×2752) sets — both
  required, the binary declares `TARGETED_DEVICE_FAMILY "1,2"`.
- Captions are indexed on Apple (OCR since 2025) — when the screenshot
  generator exists, its captions carry the term families the 100-byte keyword
  field could not, and never a number that can go stale.
- A `validate_brand.py`-style checker (geometry, alpha rules per store, byte
  ceilings, OCR legibility at carousel size) belongs next to the generator.

## Localisation — the biggest untapped lever

The app ships in 8 languages (moko locales: en, de, es, fr, pl, pt, ru, uk);
both listings ship in English only. Each store indexes every locale
separately. Translate `LISTING.md`'s fences first (Play indexes descriptions;
Apple only name/subtitle/keywords per locale), reusing the app's own
translated vocabulary so the listing and the UI agree on terms.
