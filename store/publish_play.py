#!/usr/bin/env python3
"""Assemble the `fastlane supply` tree from this pipeline's own artifacts.

The canonical copy stays in LISTING.md / locales/<loc>.md and the frames stay
in screenshots/upload/ — nothing is authored here. This only arranges them the
way `fastlane supply` expects, so the listing can be pushed instead of pasted:

    fastlane/metadata/android/<play-locale>/
        title.txt  short_description.txt  full_description.txt
        changelogs/default.txt
        images/featureGraphic.png
        images/phoneScreenshots/ sevenInchScreenshots/ tenInchScreenshots/

Screenshots are English-only today (screenshots/upload/ has no per-locale sets),
so every locale receives the same frames. Drop per-locale frames into
screenshots/upload/<set>/<locale>/ and they are picked up automatically.

    python3 store/publish_play.py            # build the tree
    python3 store/publish_play.py --check    # build, then report what is missing
"""
from __future__ import annotations

import argparse
import re
import shutil
import sys
from pathlib import Path

STORE = Path(__file__).resolve().parent
REPO = STORE.parent
META = REPO / "fastlane" / "metadata" / "android"

# locale file stem -> Play Console locale. `en` is authored in LISTING.md.
PLAY_LOCALE = {
    "en": "en-US", "de": "de-DE", "es": "es-ES", "fr": "fr-FR",
    # Ukrainian is plain "uk" on Play, not "uk-UA" — the regional form is
    # rejected outright ("The requested language is not currently supported"),
    # which failed the whole listing upload after every other locale had gone up.
    "pl": "pl-PL", "pt": "pt-PT", "ru": "ru-RU", "uk": "uk",
}

# screenshots/upload/<dir> -> fastlane images/<dir>
SETS = {
    "phone": "phoneScreenshots",
    "tablet-7in": "sevenInchScreenshots",
    "tablet-10in": "tenInchScreenshots",
}

LIMITS = {"title": 30, "short_description": 80,
          "full_description": 4000, "changelog": 500}


def fence(path: Path, heading: str) -> str:
    """First fenced block after `heading` — same contract as copy/build.py."""
    text = path.read_text(encoding="utf-8")
    i = text.index(heading)
    m = re.search(r"```(?:text)?\n(.*?)\n```", text[i:], re.S)
    if not m:
        raise SystemExit(f"no fence under {heading!r} in {path}")
    return m.group(1)


def listing_for(loc: str) -> dict[str, str]:
    """Title, short description, body and What's New for one locale."""
    if loc == "en":
        src, headings = STORE / "LISTING.md", (
            "## Title", "## Short description", "## Full description", "## What's New")
    else:
        src, headings = STORE / "locales" / f"{loc}.md", (
            "## Play title", "## Play short description",
            "## Play full description", "## What's New")
    keys = ("title", "short_description", "full_description", "changelog")
    return {k: fence(src, h) for k, h in zip(keys, headings)}


def copy_frames(src: Path, dst: Path) -> int:
    if not src.is_dir():
        return 0
    dst.mkdir(parents=True, exist_ok=True)
    for old in dst.glob("*.png"):
        old.unlink()
    frames = sorted(p for p in src.glob("*.png"))
    for f in frames:
        shutil.copy2(f, dst / f.name)
    return len(frames)


def build(check: bool) -> int:
    problems: list[str] = []
    for loc, play in PLAY_LOCALE.items():
        try:
            copy = listing_for(loc)
        except (FileNotFoundError, ValueError) as exc:
            problems.append(f"{play}: cannot read copy ({exc})")
            continue

        root = META / play
        images = root / "images"
        images.mkdir(parents=True, exist_ok=True)

        for key in ("title", "short_description", "full_description"):
            value = copy[key]
            if len(value) > LIMITS[key]:
                problems.append(f"{play}/{key}: {len(value)} > {LIMITS[key]}")
            (root / f"{key}.txt").write_text(value.rstrip() + "\n", encoding="utf-8")

        # supply keys changelogs by versionCode; `default` applies to any code.
        changelog = copy["changelog"]
        if len(changelog) > LIMITS["changelog"]:
            problems.append(f"{play}/changelog: {len(changelog)} > {LIMITS['changelog']}")
        (root / "changelogs").mkdir(exist_ok=True)
        (root / "changelogs" / "default.txt").write_text(
            changelog.rstrip() + "\n", encoding="utf-8")

        counts = {}
        for src_dir, fl in SETS.items():
            base = STORE / "screenshots" / "upload" / src_dir
            localized = base / loc                    # per-locale frames if present
            counts[fl] = copy_frames(localized if localized.is_dir() else base,
                                     images / fl)
            if counts[fl] == 0:
                problems.append(f"{play}/{fl}: no frames")

        fg = STORE / "feature-graphic" / f"{loc}.png"
        if fg.exists():
            shutil.copy2(fg, images / "featureGraphic.png")
        else:
            problems.append(f"{play}: no feature graphic ({fg.relative_to(REPO)})")

        icon = REPO / "androidApp" / "src" / "main" / "ic_launcher-playstore.png"
        if icon.exists():
            shutil.copy2(icon, images / "icon.png")

        print(f"{play}: " + "  ".join(f"{k}={v}" for k, v in counts.items()))

    if problems:
        print("\n" + "\n".join(f"  - {p}" for p in problems), file=sys.stderr)
        print(f"\n{len(problems)} issue(s)", file=sys.stderr)
        return 1 if check else 0
    print("\nfastlane/metadata/android is ready to upload")
    return 0


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true",
                    help="exit non-zero when anything is missing or over a limit")
    raise SystemExit(build(ap.parse_args().check))
