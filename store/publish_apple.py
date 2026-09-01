#!/usr/bin/env python3
"""Assemble the `fastlane deliver` tree from this pipeline's own artifacts.

The Apple twin of publish_play.py. Canonical copy stays in APP_STORE_LISTING.md
(English) and locales/<loc>.md; the description bodies are the ones
store/copy/build.py already generated and gated, so nothing is authored here.
This only arranges them the way `deliver` expects:

    fastlane/metadata/ios/<apple-locale>/
        name.txt  subtitle.txt  description.txt
        keywords.txt  promotional_text.txt  release_notes.txt
        support_url.txt  marketing_url.txt  privacy_url.txt
    fastlane/screenshots/<apple-locale>/
        <the composed 6.9" iPhone and 13" iPad frames>

Apple's locale codes are NOT Play's. Polish is `pl`, Russian `ru`, Ukrainian
`uk` — no regional suffix — while German, Spanish, French and Portuguese keep
theirs. Guessing here is how the Play upload died on `uk-UA`; the list below is
checked against fastlane_core's ALL_LANGUAGES.

    python3 store/publish_apple.py            # build the tree
    python3 store/publish_apple.py --check    # build, then report what is missing
"""
from __future__ import annotations

import argparse
import re
import shutil
import sys
from pathlib import Path

STORE = Path(__file__).resolve().parent
REPO = STORE.parent
META = REPO / "fastlane" / "metadata" / "ios"
SHOTS = REPO / "fastlane" / "screenshots"

# locale file stem -> App Store locale (fastlane_core::Languages::ALL_LANGUAGES)
APPLE_LOCALE = {
    "en": "en-US", "de": "de-DE", "es": "es-ES", "fr": "fr-FR",
    "pl": "pl", "pt": "pt-PT", "ru": "ru", "uk": "uk",
}

# Screenshot sets deliver should carry. Apple infers the device class from the
# pixel size, so the set name only decides which directory we read.
SCREENSHOT_SETS = ("ios-phone", "ios-tablet")

LIMITS = {"name": 30, "subtitle": 30, "description": 4000,
          "promotional_text": 170, "release_notes": 4000}
KEYWORD_BYTES = 100

# Every one of these is checked for reachability by --check. Apple's precheck
# fails the listing on an unreachable URL, and /support did not exist — it was
# invented here and shipped a 404 into the metadata before this gate existed.
URLS = {
    "support_url": "https://rusthub.me",
    "marketing_url": "https://rusthub.me",
    "privacy_url": "https://rusthub.me/privacy",
}


def fence(path: Path, heading: str) -> str:
    """First fenced block after `heading` — same contract as copy/build.py."""
    text = path.read_text(encoding="utf-8")
    i = text.index(heading)
    m = re.search(r"```(?:text)?\n(.*?)\n```", text[i:], re.S)
    if not m:
        raise SystemExit(f"no fence under {heading!r} in {path}")
    return m.group(1)


def listing_for(loc: str) -> dict[str, str]:
    """Name, subtitle, keywords, promo, description and release notes."""
    if loc == "en":
        src = STORE / "APP_STORE_LISTING.md"
        heads = ("## Name", "## Subtitle", "## Keyword field",
                 "## Promotional text", "## What's New")
        body = (STORE / "copy" / "apple_description.txt")
    else:
        src = STORE / "locales" / f"{loc}.md"
        heads = ("## Apple name", "## Apple subtitle", "## Apple keywords",
                 "## Apple promotional text", "## What's New")
        body = (STORE / "copy" / "locales" / f"{loc}_apple.txt")

    keys = ("name", "subtitle", "keywords", "promotional_text", "release_notes")
    out = {k: fence(src, h) for k, h in zip(keys, heads)}
    # The description is the gated, trimmed artifact build.py wrote — never the
    # raw fence, which for locales is assembled rather than authored.
    out["description"] = body.read_text(encoding="utf-8").rstrip("\n")
    return out


def copy_frames(dst: Path, loc: str) -> int:
    """Both iOS sets into one directory; Apple sorts them by pixel size.

    Prefers upload/<set>/<locale>/ — the frames captured with the app in that
    language — and falls back to the English set at upload/<set>/ so a locale
    that has not been re-captured still ships something rather than nothing.
    """
    dst.mkdir(parents=True, exist_ok=True)
    for old in dst.glob("*.png"):
        old.unlink()
    n = 0
    for name in SCREENSHOT_SETS:
        base = STORE / "screenshots" / "upload" / name
        localized = base / loc
        src = localized if localized.is_dir() else base
        if not src.is_dir():
            continue
        for f in sorted(src.glob("*.png")):
            # Prefix keeps the two device sets from colliding on frame numbers
            # and preserves display order within each.
            shutil.copy2(f, dst / f"{name}-{f.name}")
            n += 1
    return n


def build(check: bool) -> int:
    problems: list[str] = []
    for loc, apple in APPLE_LOCALE.items():
        try:
            copy = listing_for(loc)
        except (FileNotFoundError, ValueError) as exc:
            problems.append(f"{apple}: cannot read copy ({exc})")
            continue

        root = META / apple
        root.mkdir(parents=True, exist_ok=True)

        for key, limit in LIMITS.items():
            value = copy[key]
            if len(value) > limit:
                problems.append(f"{apple}/{key}: {len(value)} > {limit}")
            (root / f"{key}.txt").write_text(value.rstrip() + "\n", encoding="utf-8")

        kw = copy["keywords"]
        if len(kw.encode()) > KEYWORD_BYTES:
            problems.append(f"{apple}/keywords: {len(kw.encode())} bytes > {KEYWORD_BYTES}")
        if " " in kw:
            problems.append(f"{apple}/keywords: contains a space (costs a byte per term)")
        (root / "keywords.txt").write_text(kw.rstrip() + "\n", encoding="utf-8")

        for key, url in URLS.items():
            (root / f"{key}.txt").write_text(url + "\n", encoding="utf-8")

        shots = copy_frames(SHOTS / apple, loc)
        if shots == 0:
            problems.append(f"{apple}: no screenshots")
        print(f"{apple}: name={len(copy['name'])} subtitle={len(copy['subtitle'])} "
              f"desc={len(copy['description'])} kw={len(kw.encode())}b shots={shots}")

    for key, url in URLS.items():
        try:
            import urllib.request
            req = urllib.request.Request(url, headers={"User-Agent": "rusthub-store-check"})
            code = urllib.request.urlopen(req, timeout=20).status
            if code >= 400:
                problems.append(f"{key}: {url} returned {code}")
        except Exception as exc:                     # noqa: BLE001 - report, don't raise
            problems.append(f"{key}: {url} unreachable ({exc})")

    if problems:
        print("\n" + "\n".join(f"  - {p}" for p in problems), file=sys.stderr)
        print(f"\n{len(problems)} issue(s)", file=sys.stderr)
        return 1 if check else 0
    print("\nfastlane/metadata/ios is ready to upload")
    return 0


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true",
                    help="exit non-zero when anything is missing or over a limit")
    raise SystemExit(build(ap.parse_args().check))
