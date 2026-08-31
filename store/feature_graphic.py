#!/usr/bin/env python3
"""Generate the Play feature graphic (1024x500, RGB, no alpha) per locale.

The rest of the pipeline treats graphics as out of scope (LISTING.md, "What was
kept out"), so this is the one place that draws one. It reuses the composed
frames from screenshots/upload/phone/ and the locale's own Play title, so the
banner cannot drift from the listing it sits above.

    python3 store/feature_graphic.py           # all locales
    python3 store/feature_graphic.py de ru     # a subset
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

STORE = Path(__file__).resolve().parent
REPO = STORE.parent
FONTS = REPO / "shared/src/commonMain/moko-resources/fonts"
FRAMES = STORE / "screenshots" / "upload" / "phone"
OUT = STORE / "feature-graphic"

W, H = 1024, 500
BG = (0x12, 0x10, 0x0D)
SURFACE = (0x1C, 0x19, 0x13)
ON_SURFACE = (0xE8, 0xE0, 0xD0)
PRIMARY = (0xFF, 0xB4, 0xA0)
SEED_RED = (0xCE, 0x42, 0x2B)
BORDER = (0x4A, 0x42, 0x36)

LOCALES = ["en", "de", "es", "fr", "pl", "pt", "ru", "uk"]

# Kanit carries no Cyrillic. The app falls back to a system face there; without
# the same fallback here every ru/uk glyph renders as tofu.
SFNS = Path("/System/Library/Fonts/SFNS.ttf")
SF_WEIGHT = {"kanit_black.ttf": "Black", "kanit_semibold.ttf": "Semibold",
             "kanit_medium.ttf": "Medium"}
CYRILLIC = {"ru", "uk"}


def load_copy(loc: str) -> tuple[str, str]:
    """(short description, nav labels) for this locale, from the canonical copy."""
    sys.path.insert(0, str(STORE))
    from publish_play import listing_for  # noqa: E402 - same-dir helper

    copy = listing_for(loc)
    return copy["title"], copy["short_description"]


def font(name: str, size: int, cyrillic: bool) -> ImageFont.FreeTypeFont:
    if cyrillic and name in SF_WEIGHT and SFNS.exists():
        f = ImageFont.truetype(str(SFNS), size)
        try:
            f.set_variation_by_name(SF_WEIGHT[name])
        except Exception:
            pass
        return f
    return ImageFont.truetype(str(FONTS / name), size)


def wrap(draw, text, fnt, max_w):
    lines, cur = [], ""
    for word in text.split():
        trial = f"{cur} {word}".strip()
        if draw.textlength(trial, font=fnt) <= max_w or not cur:
            cur = trial
        else:
            lines.append(cur)
            cur = word
    if cur:
        lines.append(cur)
    return lines


def build(loc: str) -> Path:
    cyr = loc in CYRILLIC
    _, tagline = load_copy(loc)

    img = Image.new("RGB", (W, H), BG)
    glow = Image.new("RGB", (W, H), BG)
    gd = ImageDraw.Draw(glow)
    gd.ellipse([-160, 40, 560, 760], fill=(0x2A, 0x1C, 0x16))
    gd.ellipse([-40, 150, 360, 550], fill=(0x3A, 0x23, 0x1A))
    img = Image.blend(img, glow.filter(ImageFilter.GaussianBlur(120)), 0.85)
    d = ImageDraw.Draw(img)
    for x in range(-H, W, 46):
        d.line([(x, H), (x + H, 0)], fill=(0x18, 0x15, 0x11), width=1)

    card_h = 412
    for name, (cx, cy) in zip(("06-monument-details.png", "01-servers.png"),
                              ((604, 72), (778, 44))):
        path = FRAMES / name
        if not path.exists():
            continue
        sc = Image.open(path).convert("RGB")
        sc = sc.resize((int(sc.width * card_h / sc.height), card_h), Image.LANCZOS)
        shadow = Image.new("L", img.size, 0)
        ImageDraw.Draw(shadow).rounded_rectangle(
            [cx - 8, cy + 10, cx + sc.width + 8, cy + sc.height + 18], 30, fill=150)
        img.paste(Image.new("RGB", img.size, (0, 0, 0)), (0, 0),
                  shadow.filter(ImageFilter.GaussianBlur(18)))
        mask = Image.new("L", sc.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle([0, 0, sc.width, sc.height], 22, fill=255)
        img.paste(sc, (cx, cy), mask)
        edge = Image.new("L", img.size, 0)
        ImageDraw.Draw(edge).rounded_rectangle(
            [cx, cy, cx + sc.width, cy + sc.height], 22, outline=255, width=2)
        img.paste(Image.new("RGB", img.size, BORDER), (0, 0), edge)

    d = ImageDraw.Draw(img)
    icon = REPO / "androidApp/src/main/ic_launcher-playstore.png"
    if icon.exists():
        ic = Image.open(icon).convert("RGB").resize((96, 96), Image.LANCZOS)
        m = Image.new("L", (96, 96), 0)
        ImageDraw.Draw(m).rounded_rectangle([0, 0, 96, 96], 22, fill=255)
        img.paste(ic, (64, 74), m)

    # Wordmark stays Kanit in every locale: it is the brand lockup, not copy.
    d.text((180, 92), "RustHub",
           font=ImageFont.truetype(str(FONTS / "kanit_black.ttf"), 68), fill=ON_SURFACE)
    d.rounded_rectangle([64, 186, 138, 191], 3, fill=SEED_RED)

    for size in (34, 31, 28, 26, 24):
        tf = font("kanit_semibold.ttf", size, cyr)
        lines = wrap(d, tagline, tf, 470)
        if len(lines) <= 3:
            break
    y = 208
    for line in lines[:3]:
        d.text((64, y), line, font=tf, fill=PRIMARY)
        y += size + 8

    OUT.mkdir(parents=True, exist_ok=True)
    out = OUT / f"{loc}.png"
    img.save(out, "PNG")
    return out


if __name__ == "__main__":
    for loc in (sys.argv[1:] or LOCALES):
        p = build(loc)
        print(f"{loc}: {p.relative_to(REPO)} {Image.open(p).size}")
