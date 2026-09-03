#!/usr/bin/env python3
"""Writes manifest.json — the source of record for RustHub's store screenshot
sets: store rules, slot geometry, per-frame feature templates, captions, and
the OCR contract each frame must meet. compose.py renders from it; validate.py
checks against it. Modeled on the Scrubline harness.

Caption policy: no CTA, no superlative, no percentage, no competitor mark.
"Rust" appears naturally — App Store OCR indexes screenshot text, and the
top search queries for this listing are "Rust" / "Rust Mobile" / "раст"
(store/copy notes), so captions carry the keyword honestly.
"""
from __future__ import annotations
import json
from pathlib import Path

HERE = Path(__file__).resolve().parent

FRAME_MUST_NOT = [
    # ad furniture and reward flow
    "Test Ad",
        "Ad inspector", "Test mode", "Remove ads", "Reward granted",
    # dialogs that float over frames
    "Enjoying RustHub", "No, thanks", "Sign in to Apple Account",
    # error and empty states that read as broken
    "Something went wrong", "No internet", "isn't responding",
    "No monuments available", "No servers found", "No raids available",
    # not our app at all
    "Search or enter website",
]

TEMPLATES = {
    "onboarding": {
        "eyebrow": "RUST COMPANION",
        "head": "Servers, items and monuments in one app",
        "ocr_must": ["Welcome to RustHub"],
        "ocr_must_not": [],
    },
    "servers": {
        "eyebrow": "SERVER BROWSER",
        "head": "Find your next Rust server",
        "ocr_must": ["Search servers", "Online"],
        "ocr_must_not": [],
    },
    "server-details": {
        "eyebrow": "WIPE TRACKER",
        "head": "Wipes, map and ranking at a glance",
        "ocr_must": [],
        "ocr_must_not": [],
    },
    "items": {
        "eyebrow": "ITEM DATABASE",
        "head": "Every Rust item in your pocket",
        "ocr_must": ["Search items"],
        "ocr_must_not": [],
    },
    "item-details": {
        "eyebrow": "LOOT AND CRAFTING",
        "head": "Where it drops, what it makes",
        "ocr_must": [],
        "ocr_must_not": [],
    },
    "monuments": {
        "eyebrow": "MONUMENT GUIDE",
        "head": "Loot, puzzles and keycards mapped",
        "ocr_must": ["Search monuments"],
        "ocr_must_not": [],
    },
    "monument-details": {
        "eyebrow": "MONUMENT GUIDE",
        "head": "Know every monument inside out",
        "ocr_must": [],
        "ocr_must_not": [],
    },
    "farming": {
        "eyebrow": "FARMING CALCULATOR",
        "head": "Breed the perfect crop genes",
        # "Add clone" is the intro card, which only the tablets have room for:
        # the phone scrolls it off so the clone card and its quantity stepper
        # land whole in frame. "My clones" heads that card and is on every
        # farming frame, so it identifies the screen on both.
        "ocr_must": ["My clones"],
        "ocr_must_not": [],
    },
    "raids": {
        "eyebrow": "RAID PLANNER",
        "head": "Plan raids with your team",
        "ocr_must": ["Raids"],
        "ocr_must_not": [],
    },
    "settings": {
        "eyebrow": "MADE FOR RUST PLAYERS",
        "head": "Dark theme and eight languages",
        "ocr_must": ["Preferences"],
        "ocr_must_not": [],
    },
}

def frames(*specs):
    return [{"file": f, "feature": t} for f, t in specs]

SETS = {
    "phone": {
        "store": "play", "slot": "phone", "w": 1080, "h": 1920,
        "frames": frames(
            ("01-servers", "servers"), ("02-server-details", "server-details"),
            ("03-items", "items"), ("04-item-details", "item-details"),
            ("05-monuments", "monuments"), ("06-monument-details", "monument-details"),
            ("07-farming", "farming"), ("08-raids", "raids"),
        ),
    },
    "tablet-7in": {
        "store": "play", "slot": "tablet-7in", "w": 1200, "h": 1920,
        "frames": frames(
            ("01-servers", "servers"), ("02-server-details", "server-details"),
            ("03-items", "items"), ("04-item-details", "item-details"),
            ("05-monuments", "monuments"),
            ("06-monument-details", "monument-details"),
            ("07-farming", "farming"), ("08-raids", "raids"),
        ),
    },
    "tablet-10in": {
        "store": "play", "slot": "tablet-10in", "w": 1600, "h": 2560,
        "frames": frames(
            ("01-servers", "servers"), ("02-server-details", "server-details"),
            ("03-items", "items"), ("04-item-details", "item-details"),
            ("05-monuments", "monuments"),
            ("06-monument-details", "monument-details"),
            ("07-farming", "farming"), ("08-raids", "raids"),
        ),
    },
    "ios-phone": {
        "store": "apple", "slot": "iphone-69", "w": 1320, "h": 2868,
        "frames": frames(
            ("01-servers", "servers"), ("02-server-details", "server-details"),
            ("03-items", "items"), ("04-item-details", "item-details"),
            ("05-monuments", "monuments"), ("06-monument-details", "monument-details"),
            # Raids is dropped: for a guest the list is empty and the screen
            # carries a "Free plan: 3 raids. Tap to unlock… with Pro" upsell
            # bar, so the frame sells nothing and shows a paywall. The Android
            # tablet sets dropped it for the same reason.
            ("07-farming", "farming"), ("08-raids", "raids"),
        ),
    },
    "ios-tablet": {
        "store": "apple", "slot": "ipad-13", "w": 2064, "h": 2752,
        "frames": frames(
            ("01-servers", "servers"), ("02-server-details", "server-details"),
            ("03-items", "items"), ("04-item-details", "item-details"),
            ("05-monuments", "monuments"), ("06-monument-details", "monument-details"),
            # Raids is dropped: for a guest the list is empty and the screen
            # carries a "Free plan: 3 raids. Tap to unlock… with Pro" upsell
            # bar, so the frame sells nothing and shows a paywall. The Android
            # tablet sets dropped it for the same reason.
            ("07-farming", "farming"), ("08-raids", "raids"),
        ),
    },
}

# caption band layout per set (pixels), kept under Play's 20% tagline rule
for name, s in SETS.items():
    scale = s["w"] / 1080
    s.update(pad=int(56 * scale), eyebrowPx=int(34 * scale), headPx=int(64 * scale),
             gap=int(18 * scale), headLines=1)

MANIFEST = {
    "policy": {
        "tagline_max_fraction": 0.20,
        "frame_must_not": FRAME_MUST_NOT,
        "caption_banned_regex": [
            r"\b(best|#1|number one|guaranteed|never miss)\b",
            r"\b\d+(\.\d+)?\s*%",
            r"\b(download|install|subscribe|buy)\b",
        ],
        "caption_marks": ["Facepunch", "Steam", "Google", "Apple", "Rustafied", "Battlemetrics"],
    },
    "stores": {
        "play": {
            "required_sets": ["phone", "tablet-7in", "tablet-10in"],
            "min_frames": 2, "max_frames": 8,
            "max_ratio": 2.0, "min_px": 320, "max_px": 3840,
            "max_bytes": 8 * 1024 * 1024, "alpha": False,
        },
        "apple": {
            "required_sets": ["ios-phone", "ios-tablet"],
            "min_frames": 1, "max_frames": 10,
            "accepted_sizes": {
                "iphone-69": [[1320, 2868], [2868, 1320], [1290, 2796], [2796, 1290]],
                "ipad-13": [[2064, 2752], [2752, 2064]],
            },
            "max_bytes": 8 * 1024 * 1024, "alpha": False,
        },
    },
    "templates": TEMPLATES,
    "sets": SETS,
}

if __name__ == "__main__":
    out = HERE / "manifest.json"
    out.write_text(json.dumps(MANIFEST, indent=1))
    print(f"wrote {out}")
