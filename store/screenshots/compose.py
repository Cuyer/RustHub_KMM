#!/usr/bin/env python3
"""Render upload/ sets from raw/ frames + manifest.json captions.

Layout per frame: the RustHub dark ground, an eyebrow + headline caption band
at the top (Kanit, the app's own face), and the raw frame below it with softly
rounded corners. Output is the slot's exact geometry, 24-bit RGB. Captions are
burned in deliberately: App Store search OCRs screenshot text, and the listing
plan wants "Rust" legible on the frames themselves.

    python3 compose.py                 # all sets
    python3 compose.py --set ios-phone
"""
from __future__ import annotations
import argparse, json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
FONTS = HERE.parents[1] / "shared/src/commonMain/moko-resources/fonts"

GROUND = (18, 15, 11)          # app dark ground
CREAM = (235, 226, 202)        # primary text
CREAM_DIM = (167, 157, 137)    # eyebrow
ACCENT = (205, 65, 43)         # rust red
CORNER_FRAC = 0.035

def rounded(img: Image.Image, radius: int) -> Image.Image:
    mask = Image.new("L", img.size, 0)
    d = ImageDraw.Draw(mask)
    d.rounded_rectangle([0, 0, img.width - 1, img.height - 1], radius=radius, fill=255)
    out = Image.new("RGBA", img.size)
    out.paste(img, (0, 0), mask)
    return out

def compose_frame(raw: Path, slot: dict, tpl: dict) -> Image.Image:
    W, H = slot["w"], slot["h"]
    pad, gap = slot["pad"], slot["gap"]
    eb_px, hd_px = slot["eyebrowPx"], slot["headPx"]
    canvas = Image.new("RGB", (W, H), GROUND)
    d = ImageDraw.Draw(canvas)
    eb_font = ImageFont.truetype(str(FONTS / "kanit_medium.ttf"), eb_px)
    # shrink the head until it fits — a clipped caption is a caption the
    # store's OCR cannot read, which defeats its purpose
    size = hd_px
    while size > 20:
        hd_font = ImageFont.truetype(str(FONTS / "kanit_semibold.ttf"), size)
        if d.textlength(tpl["head"], font=hd_font) <= W - 2 * pad:
            break
        size -= 2

    y = pad
    # eyebrow with a rust-red tick, tracked uppercase
    tick_w = max(6, eb_px // 5)
    d.rectangle([pad, y + eb_px * 0.12, pad + tick_w, y + eb_px * 1.02], fill=ACCENT)
    eyebrow = " ".join(tpl["eyebrow"])  # cheap letter-spacing
    d.text((pad + tick_w + eb_px * 0.6, y), eyebrow, font=eb_font, fill=CREAM_DIM)
    y += eb_px + gap
    d.text((pad, y), tpl["head"], font=hd_font, fill=CREAM)
    y += int(hd_px * 1.25) + gap

    # the frame below, scaled to the remaining space, bottom-bleed
    img = Image.open(raw).convert("RGB")
    avail_h = H - y
    scale = min((W - 2 * pad) / img.width, avail_h / img.height)
    # prefer filling to the bottom edge: if the scaled frame is shorter than
    # avail_h, upscale to width and crop the frame's bottom overflow instead
    if img.height * (W - 2 * pad) / img.width > avail_h:
        nw = W - 2 * pad
        nh = int(img.height * nw / img.width)
        img = img.resize((nw, nh), Image.LANCZOS)
        img = img.crop((0, 0, nw, avail_h))
    else:
        nw, nh = int(img.width * scale), int(img.height * scale)
        img = img.resize((nw, nh), Image.LANCZOS)
    r = int(W * CORNER_FRAC)
    fr = rounded(img, r)
    x = (W - fr.width) // 2
    canvas.paste(fr, (x, y), fr)
    return canvas

def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--manifest", default=str(HERE / "manifest.json"))
    ap.add_argument("--raw", default=str(HERE / "raw"))
    ap.add_argument("--out", default=str(HERE / "upload"))
    ap.add_argument("--set", dest="sets", action="append")
    args = ap.parse_args()
    m = json.loads(Path(args.manifest).read_text())
    made = 0
    for name, s in m["sets"].items():
        if args.sets and name not in args.sets:
            continue
        for fr in s["frames"]:
            raw = Path(args.raw) / name / f"{fr['file']}.png"
            if not raw.exists():
                print(f"MISSING raw {raw}"); continue
            tpl = dict(m["templates"][fr["feature"]])
            tpl.update({k: v for k, v in fr.items() if k in ("eyebrow", "head")})
            img = compose_frame(raw, s, tpl)
            outp = Path(args.out) / name / f"{fr['file']}.png"
            outp.parent.mkdir(parents=True, exist_ok=True)
            img.save(outp, "PNG")
            made += 1
            print(f"  {name}/{outp.name}")
    print(f"{made} frames composed")
    return 0

if __name__ == "__main__":
    import sys; sys.exit(main())
