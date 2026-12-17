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
    # head: up to two lines; *words* render in the rust accent (compose.py).
    "servers": {
        "eyebrow": "SERVER BROWSER",
        "head": "Find your next *Rust server*",
        "ocr_must": ["Search servers"],
        "ocr_must_not": [],
    },
    "electricity": {
        "eyebrow": "ELECTRICITY PLANNER",
        "head": "Wire your base *before you build*",
        # the seeded showcase plan's name heads the editor (electricity_showcase_plan_name)
        "ocr_must": ["Solar base"],
        "ocr_must_not": [],
    },
    "farming": {
        "eyebrow": "FARMING CALCULATOR",
        "head": "Breed the *perfect crop genes*",
        # the frame opens on the seeded library's solved plan (FarmingViewModel.seedDemoClones)
        "ocr_must": ["Breeding plan"],
        "ocr_must_not": [],
    },
    "server-details": {
        "eyebrow": "WIPE TRACKER",
        "head": "Wipes, map and ranking *at a glance*",
        "ocr_must": [],
        "ocr_must_not": [],
    },
    "item-details": {
        "eyebrow": "LOOT AND CRAFTING",
        "head": "Where it drops, *what it makes*",
        "ocr_must": [],
        "ocr_must_not": [],
    },
    "monument-details": {
        "eyebrow": "MONUMENT GUIDE",
        "head": "Know every monument *inside out*",
        "ocr_must": [],
        "ocr_must_not": [],
    },
    "raids": {
        "eyebrow": "RAID PLANNER",
        "head": "Plan raids *with your team*",
        "ocr_must": ["Raids"],
        "ocr_must_not": [],
    },
    "items": {
        "eyebrow": "ITEM DATABASE",
        "head": "Every Rust item *in your pocket*",
        "ocr_must": ["Search items"],
        "ocr_must_not": [],
    },
}

FRAMES = (
    ("01-servers", "servers"), ("02-electricity", "electricity"), ("03-farming", "farming"),
    ("04-server-details", "server-details"), ("05-item-details", "item-details"),
    ("06-monument-details", "monument-details"), ("07-raids", "raids"), ("08-items", "items"),
)


def frames(*specs):
    return [{"file": f, "feature": t} for f, t in specs]


# Every frame is shot on mock data by shoot.py (store/screenshots/mock). `raw` names the
# raw/<dir>/ a set is composed from: both Play tablet slots share one tablet capture.
SETS = {
    "phone": {"store": "play", "slot": "phone", "w": 1080, "h": 1920, "raw": "phone",
              "frames": frames(*FRAMES)},
    "tablet-7in": {"store": "play", "slot": "tablet-7in", "w": 1200, "h": 1920,
                   "raw": "tablet", "frames": frames(*FRAMES)},
    "tablet-10in": {"store": "play", "slot": "tablet-10in", "w": 1600, "h": 2560,
                    "raw": "tablet", "frames": frames(*FRAMES)},
    "ios-phone": {"store": "apple", "slot": "iphone-69", "w": 1320, "h": 2868,
                  "raw": "ios-phone", "frames": frames(*FRAMES)},
    "ios-tablet": {"store": "apple", "slot": "ipad-13", "w": 2064, "h": 2752,
                   "raw": "ios-tablet", "frames": frames(*FRAMES)},
}

# Device frame per set: bezel and screen corner as fractions of the screen width.
DEVICE = {
    "phone": {"bezel": 0.024, "cornerFrac": 0.075},
    "tablet-7in": {"bezel": 0.02, "cornerFrac": 0.035},
    "tablet-10in": {"bezel": 0.02, "cornerFrac": 0.035},
    "ios-phone": {"bezel": 0.026, "cornerFrac": 0.13},
    "ios-tablet": {"bezel": 0.022, "cornerFrac": 0.035},
}

# caption band layout per set (pixels), scaled from the 1080x1920 phone by height so
# the two-line band stays under Play's 20% tagline rule on every slot
for name, s in SETS.items():
    k = s["h"] / 1920
    s.update(pad=int(56 * k), eyebrowPx=int(34 * k), headPx=int(112 * k),
             gap=int(20 * k), headLines=2, **DEVICE[name])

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
