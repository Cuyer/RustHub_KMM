#!/usr/bin/env python3
"""Render upload/ sets from raw/ frames + manifest.json captions.

Layout per frame, built to read at store-thumbnail size:

* ground: the app's dark brown, lifted by a warm rust glow behind the device;
* caption band (top, inside Play's 20% tagline rule), centred: a rust eyebrow,
  then a headline of up to two lines at about 2x the old size, Kanit SemiBold
  (the app's own face). Words wrapped in *asterisks* render in rust accent
  (--style framed / band keep the two layouts it was chosen over);
* the raw frame inside a device frame with a soft shadow, scaled to fit the
  rest of the slot whole: nothing is cropped.

Output is the slot's exact geometry, 24-bit RGB. Captions are burned in on
purpose: App Store search OCRs screenshot text.

    python3 compose.py                 # all sets, English (raw/<set>/en/)
    python3 compose.py --set phone --locale pl     # raw/phone/pl/ -> upload/phone/pl/
"""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = Path(__file__).resolve().parent
FONTS = HERE.parents[1] / "shared/src/commonMain/moko-resources/fonts"
FALLBACK = HERE / "fonts" / "Roboto-Variable.ttf"

GROUND_TOP = (30, 25, 19)
GROUND_BOTTOM = (13, 11, 8)
GLOW = (205, 65, 43)            # rust red, the app's primary accent
CREAM = (244, 236, 214)         # headline
CREAM_DIM = (196, 184, 158)     # eyebrow
ACCENT = (236, 104, 72)         # highlighted words: rust, lifted for contrast on dark
INK = (28, 22, 16)              # headline on the cream band
INK_DIM = (96, 82, 64)
ACCENT_ON_LIGHT = (184, 52, 30)  # rust, darkened for contrast on cream
BEZEL = (10, 9, 8)
BEZEL_EDGE = (74, 66, 54)


def caption_font(text: str, size: int, weight: int, kanit: str) -> ImageFont.FreeTypeFont:
    """Kanit where it has glyphs; Roboto for Cyrillic, which Kanit lacks."""
    if any("Ѐ" <= ch <= "ӿ" for ch in text) and FALLBACK.exists():
        f = ImageFont.truetype(str(FALLBACK), size)
        try:
            f.set_variation_by_axes([weight, 100, 0])
        except Exception:
            pass
        return f
    return ImageFont.truetype(str(FONTS / kanit), size)


# -- headline ------------------------------------------------------------------

def words_of(head: str) -> list[tuple[str, bool]]:
    """Split "Plan *base power* fast" into (word, accent) pairs."""
    out: list[tuple[str, bool]] = []
    for part in re.split(r"(\*[^*]+\*)", head):
        accent = part.startswith("*") and part.endswith("*") and len(part) > 2
        for w in (part[1:-1] if accent else part).split():
            out.append((w, accent))
    return out


def plain(head: str) -> str:
    return head.replace("*", "")


def line_width(d: ImageDraw.ImageDraw, words: list[tuple[str, bool]], font) -> float:
    return d.textlength(" ".join(w for w, _ in words), font=font)


def wrap(d, words, font, max_w: float, max_lines: int):
    """Balanced wrap: of the splits that fit, the one with the most even lines."""
    if line_width(d, words, font) <= max_w:
        return [words]
    if max_lines < 2:
        return None
    best = None
    for i in range(1, len(words)):
        a, b = words[:i], words[i:]
        wa, wb = line_width(d, a, font), line_width(d, b, font)
        if wa <= max_w and wb <= max_w:
            score = abs(wa - wb) + (0.15 * max_w if wb > wa * 1.6 else 0)
            if best is None or score < best[0]:
                best = (score, [a, b])
    return best[1] if best else None


def fit_headline(d, head: str, max_w: float, size: int, lines: int):
    words = words_of(head)
    while size > 24:
        font = caption_font(plain(head), size, 600, "kanit_semibold.ttf")
        wrapped = wrap(d, words, font, max_w, lines)
        if wrapped:
            return font, size, wrapped
        size -= 2
    font = caption_font(plain(head), size, 600, "kanit_semibold.ttf")
    return font, size, [words]


def draw_line(d, x: float, y: float, words, font, space: float, ink=CREAM) -> None:
    for word, accent in words:
        d.text((x, y), word, font=font, fill=(ACCENT_ON_LIGHT if ink == INK else ACCENT)
               if accent else ink)
        x += d.textlength(word, font=font) + space


# -- device --------------------------------------------------------------------

def rounded_mask(size: tuple[int, int], radius: int) -> Image.Image:
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, size[0] - 1, size[1] - 1],
                                           radius=radius, fill=255)
    return mask


def device(screen: Image.Image, bezel: int, radius: int) -> Image.Image:
    """The screen inside a dark bezel with a thin lit edge."""
    w, h = screen.width + 2 * bezel, screen.height + 2 * bezel
    body = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(body)
    outer = radius + bezel
    d.rounded_rectangle([0, 0, w - 1, h - 1], radius=outer, fill=BEZEL + (255,))
    edge = max(2, bezel // 6)
    d.rounded_rectangle([0, 0, w - 1, h - 1], radius=outer, outline=BEZEL_EDGE + (255,),
                        width=edge)
    body.paste(screen, (bezel, bezel), rounded_mask(screen.size, radius))
    return body


def ground(W: int, H: int, glow_center: tuple[int, int], glow_r: int) -> Image.Image:
    grad = Image.linear_gradient("L").resize((W, H))
    top = Image.new("RGB", (W, H), GROUND_TOP)
    bottom = Image.new("RGB", (W, H), GROUND_BOTTOM)
    canvas = Image.composite(bottom, top, grad)
    glow = Image.new("L", (W, H), 0)
    cx, cy = glow_center
    ImageDraw.Draw(glow).ellipse([cx - glow_r, cy - glow_r, cx + glow_r, cy + glow_r], fill=70)
    glow = glow.filter(ImageFilter.GaussianBlur(glow_r * 0.45))
    canvas.paste(Image.new("RGB", (W, H), GLOW), (0, 0), glow)
    return canvas


# centered is the chosen store look (2026-12-16); the other two stay for comparison.
STYLES = ("centered", "framed", "band")


def compose_frame(raw: Path, slot: dict, tpl: dict, style: str = "centered") -> Image.Image:
    """style: centered (caption centred, rust eyebrow), framed (caption left with a
    rust tick), band (caption on a cream band, dark text)."""
    W, H = slot["w"], slot["h"]
    pad, gap = slot["pad"], slot["gap"]
    eb_px, hd_px = slot["eyebrowPx"], slot["headPx"]
    probe = ImageDraw.Draw(Image.new("RGB", (W, H)))

    # caption band
    eb_font = caption_font(tpl["eyebrow"], eb_px, 500, "kanit_medium.ttf")
    hd_font, hd_size, lines = fit_headline(probe, tpl["head"], W - 2 * pad, hd_px,
                                           slot.get("headLines", 2))
    line_h = int(hd_size * 1.12)
    band_bottom = pad + eb_px + gap + line_h * len(lines)
    band_fill = band_bottom + int(gap * 1.6) if style == "band" else 0

    # device: fit whole in what is left, centred
    img = Image.open(raw).convert("RGB")
    bezel_frac = slot.get("bezel", 0.022)
    top = band_bottom + int(gap * (3.6 if style == "band" else 2.2))
    avail_w = W - 2 * int(slot.get("sidePad", pad))
    avail_h = H - top - int(slot.get("bottomPad", pad * 0.9))
    scale = min(avail_w / (img.width * (1 + 2 * bezel_frac)),
                avail_h / (img.height * (1 + 2 * bezel_frac)))
    sw, sh = int(img.width * scale), int(img.height * scale)
    screen = img.resize((sw, sh), Image.LANCZOS)
    bezel = max(6, int(sw * bezel_frac))
    radius = int(sw * slot.get("cornerFrac", 0.075))
    dev = device(screen, bezel, radius)
    dx, dy = (W - dev.width) // 2, top + (avail_h - dev.height) // 2

    canvas = ground(W, H, (W // 2, dy + dev.height // 3), int(W * 0.55))
    # shadow
    shadow = Image.new("L", (W, H), 0)
    off = int(W * 0.012)
    ImageDraw.Draw(shadow).rounded_rectangle(
        [dx, dy + off, dx + dev.width, dy + dev.height + off], radius=radius + bezel, fill=170)
    shadow = shadow.filter(ImageFilter.GaussianBlur(W * 0.025))
    canvas.paste(Image.new("RGB", (W, H), (0, 0, 0)), (0, 0), shadow)
    canvas.paste(dev, (dx, dy), dev)

    d = ImageDraw.Draw(canvas)
    head_ink, eyebrow_ink = CREAM, CREAM_DIM
    if style == "band":
        d.rectangle([0, 0, W, band_fill], fill=CREAM)
        d.rectangle([0, band_fill, W, band_fill + max(4, gap // 3)], fill=GLOW)
        head_ink, eyebrow_ink = INK, INK_DIM
    y = pad
    eyebrow = " ".join(tpl["eyebrow"].upper())  # cheap letter-spacing
    space = d.textlength(" ", font=hd_font)
    if style == "centered":
        ew = d.textlength(eyebrow, font=eb_font)
        d.text(((W - ew) / 2, y - eb_px * 0.08), eyebrow, font=eb_font, fill=ACCENT)
        y += eb_px + gap
        for words in lines:
            lw = line_width(d, words, hd_font)
            draw_line(d, (W - lw) / 2, y - hd_size * 0.12, words, hd_font, space, head_ink)
            y += line_h
        return canvas
    tick_w = max(6, eb_px // 5)
    d.rectangle([pad, y + eb_px * 0.14, pad + tick_w, y + eb_px * 1.0], fill=GLOW)
    d.text((pad + tick_w + eb_px * 0.6, y - eb_px * 0.08), eyebrow, font=eb_font,
           fill=eyebrow_ink)
    y += eb_px + gap
    for words in lines:
        draw_line(d, pad, y - hd_size * 0.12, words, hd_font, space, head_ink)
        y += line_h
    return canvas


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--manifest", default=str(HERE / "manifest.json"))
    ap.add_argument("--raw", default=str(HERE / "raw"))
    ap.add_argument("--out", default=str(HERE / "upload"))
    ap.add_argument("--set", dest="sets", action="append")
    ap.add_argument("--locale", default="en",
                    help="caption language; writes upload/<set>/<locale>/ "
                         "(en writes upload/<set>/)")
    ap.add_argument("--style", choices=STYLES, default="centered")
    args = ap.parse_args()
    m = json.loads(Path(args.manifest).read_text())
    cap_path = HERE / "captions.json"
    captions = json.loads(cap_path.read_text(encoding="utf-8")) if cap_path.exists() else {}
    loc_caps = captions.get(args.locale, {})
    made = 0
    for name, s in m["sets"].items():
        if args.sets and name not in args.sets:
            continue
        # Raw frames are shot per app language (shoot.py --locales), so a locale's
        # captions sit on screens showing that language's UI and data.
        raw_dir = Path(args.raw) / s.get("raw", name) / args.locale
        out_dir = (Path(args.out) / name if args.locale == "en"
                   else Path(args.out) / name / args.locale)
        # The publishers upload every png in the folder: frames of an older layout
        # the manifest no longer names would go up beside the new ones.
        named = {f"{fr['file']}.png" for fr in s["frames"]}
        for old in sorted(out_dir.glob("*.png")):
            if old.name not in named:
                old.unlink()
                print(f"  removed {name}/{old.relative_to(Path(args.out) / name)}")
        for fr in s["frames"]:
            raw = raw_dir / f"{fr['file']}.png"
            if not raw.exists():
                print(f"MISSING raw {raw}")
                continue
            tpl = dict(m["templates"][fr["feature"]])
            tpl.update({k: v for k, v in fr.items() if k in ("eyebrow", "head")})
            tpl.update(loc_caps.get(fr["feature"], {}))
            img = compose_frame(raw, s, tpl, args.style)
            outp = out_dir / f"{fr['file']}.png"
            outp.parent.mkdir(parents=True, exist_ok=True)
            img.save(outp, "PNG", optimize=True)
            made += 1
            print(f"  {name}/{outp.relative_to(Path(args.out) / name)}")
    print(f"{made} frames composed")
    return 0


if __name__ == "__main__":
    import sys
    sys.exit(main())
