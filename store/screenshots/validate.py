#!/usr/bin/env python3
"""Validate composed store sets (or raw captures) against manifest.json.

Every check is a trap turned into a failing exit code — the harness failure
mode is a green run with wrong frames, and a directory listing does not
object. Ported from the Scrubline validator:

  geometry   exact slot size (Play), accepted App Store sizes (Apple),
             Play's 2:1 ratio and px bounds, byte cap, no alpha
  counts     frames per set within store limits; orphan files that would
             upload anyway; required sets present
  captions   banned regex (CTA/superlative/percentage), third-party marks,
             caption band <= 20% of height
  ocr        macOS Vision over every frame: template must/must-not strings,
             the global frame_must_not list (ad furniture, floating dialogs,
             Safari), and for composed frames the caption text itself

    python3 validate.py                    # upload/, all sets
    python3 validate.py --dir raw --raw    # raw captures: OCR only
"""
from __future__ import annotations
import argparse, json, re, subprocess, sys
from pathlib import Path
from PIL import Image

HERE = Path(__file__).resolve().parent
OCR = HERE / "tools" / "ocr"

def norm(s: str) -> str:
    s = s.upper()
    s = s.replace("•", "·").replace("—", "-").replace("–", "-").replace("’", "'")
    s = re.sub(r"[^\x20-\x7E·]", " ", s)
    s = re.sub(r"\s+", " ", s)
    return s.strip()

def ocr_many(paths: list[Path]) -> dict[str, list[dict]]:
    if not OCR.exists():
        subprocess.run(["swiftc", "-O", str(HERE / "tools" / "ocr.swift"), "-o", str(OCR)], check=True)
    out: dict[str, list[dict]] = {}
    if not paths:
        return out
    r = subprocess.run([str(OCR), *map(str, paths)], capture_output=True, text=True, errors="replace")
    for line in r.stdout.splitlines():
        try:
            d = json.loads(line)
        except json.JSONDecodeError:
            continue
        out[d["file"]] = d.get("lines", [])
    return out

def has_alpha(img: Image.Image) -> bool:
    return img.mode in ("RGBA", "LA", "PA") or (img.mode == "P" and "transparency" in img.info)

def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--manifest", default=str(HERE / "manifest.json"))
    ap.add_argument("--dir", default=str(HERE / "upload"))
    ap.add_argument("--set", dest="sets", action="append")
    ap.add_argument("--raw", action="store_true", help="raw captures: OCR contract only")
    ap.add_argument("--no-ocr", action="store_true")
    ap.add_argument("--locale", default="",
                    help="validate the per-locale frames at <dir>/<set>/<locale>/")
    args = ap.parse_args()
    m = json.loads(Path(args.manifest).read_text())
    root = Path(args.dir)
    failures: list[dict] = []
    checks = 0

    def fail(set_, file, rule, detail):
        failures.append({"set": set_, "file": file, "rule": rule, "detail": detail})

    sets = {k: v for k, v in m["sets"].items() if not args.sets or k in args.sets}
    if not args.sets and not args.raw:
        for store, rules in m["stores"].items():
            for req in rules["required_sets"]:
                checks += 1
                if not (root / req).is_dir():
                    fail(req, "-", "required-set-missing", f"{store} requires set {req}")

    ocr_paths = [root / n / f"{fr['file']}.png"
                 for n, s in sets.items() for fr in s["frames"]
                 if (root / n / f"{fr['file']}.png").exists()]
    texts = {} if args.no_ocr else ocr_many(ocr_paths)

    for name, s in sets.items():
        store = m["stores"][s["store"]]
        files = list((root / name).glob("*.png")) if (root / name).is_dir() else []
        named = {f"{fr['file']}.png" for fr in s["frames"]}
        checks += 1
        orphans = sorted(f.name for f in files if f.name not in named)
        if orphans and not args.raw:
            fail(name, "-", "orphan-frame",
                 f"{len(orphans)} file(s) the manifest does not name would upload anyway: {', '.join(orphans)}")
        if not args.raw:
            checks += 1
            if not (store["min_frames"] <= len(s["frames"]) <= store["max_frames"]):
                fail(name, "-", "frame-count",
                     f"{len(s['frames'])} frames; store allows {store['min_frames']}-{store['max_frames']}")
            band = s["pad"] + s["eyebrowPx"] + s["gap"] + round(s["headPx"] * 1.25) + s["gap"]
            checks += 1
            if band / s["h"] > m["policy"]["tagline_max_fraction"]:
                fail(name, "-", "caption-band", f"band {band/s['h']:.1%} > {m['policy']['tagline_max_fraction']:.0%}")
        for fr in s["frames"]:
            t = m["templates"][fr["feature"]]
            file = fr["file"]
            p = root / name / f"{file}.png"
            if args.locale and args.locale != "en":
                loc_p = root / name / args.locale / f"{file}.png"
                if loc_p.exists():
                    p = loc_p
            checks += 1
            if not p.exists():
                fail(name, file, "missing", f"{p} does not exist"); continue
            if not args.raw:
                img = Image.open(p)
                w, h = img.size
                checks += 1
                if s["store"] == "apple":
                    if [w, h] not in store["accepted_sizes"][s["slot"]]:
                        fail(name, file, "size", f"{w}x{h} not accepted for {s['slot']}")
                else:
                    if (w, h) != (s["w"], s["h"]):
                        fail(name, file, "size", f"{w}x{h} != slot {s['w']}x{s['h']}")
                    ratio = max(w, h) / min(w, h)
                    checks += 1
                    if ratio > store["max_ratio"]:
                        fail(name, file, "ratio", f"{ratio:.2f}:1 > {store['max_ratio']}:1")
                    checks += 1
                    if not (store["min_px"] <= min(w, h) and max(w, h) <= store["max_px"]):
                        fail(name, file, "bounds", f"{w}x{h} outside {store['min_px']}-{store['max_px']}")
                checks += 1
                if p.stat().st_size > store["max_bytes"]:
                    fail(name, file, "bytes", f"{p.stat().st_size} > {store['max_bytes']}")
                checks += 1
                if not store["alpha"] and has_alpha(img):
                    fail(name, file, "alpha", f"mode {img.mode}: stores want 24-bit PNG")
                head = fr.get("head") or t["head"]
                eyebrow = fr.get("eyebrow") or t["eyebrow"]
                for label, text in (("head", head), ("eyebrow", eyebrow)):
                    checks += 1
                    for rx in m["policy"]["caption_banned_regex"]:
                        if re.search(rx, text, re.I):
                            fail(name, file, "caption-policy", f"{label} {text!r} matches /{rx}/")
                    for mk in m["policy"]["caption_marks"]:
                        if re.search(r"\b" + re.escape(mk) + r"\b", text, re.I):
                            fail(name, file, "caption-mark", f"{label} names {mk}")
            if args.no_ocr:
                continue
            lines = texts.get(str(p), [])
            blob = norm(" | ".join(l.get("text", "") for l in lines))
            flat = norm(" ".join(l.get("text", "") for l in lines))
            musts = list(t.get("ocr_must", [])) + list(fr.get("ocr_must", []))
            if not args.raw:
                # the caption itself must be legible — that is the point of it
                musts += [t["head"] if "head" not in fr else fr["head"]]
            for must in musts:
                checks += 1
                if norm(must) not in blob and norm(must) not in flat:
                    fail(name, file, "ocr-must", f"{must!r} not legible")
            for mn in list(t.get("ocr_must_not", [])) + list(fr.get("ocr_must_not", [])) + m["policy"]["frame_must_not"]:
                checks += 1
                if norm(mn) in blob:
                    fail(name, file, "ocr-must-not", f"{mn!r} appears in the frame")

    report = {"dir": str(root), "checks": checks, "failures": failures}
    (root / "validate-report.json").write_text(json.dumps(report, indent=1))
    print(f"{checks} checks over {len(ocr_paths)} frames in {len(sets)} set(s); {len(failures)} failure(s)")
    for f in failures:
        print(f"  FAIL {f['set']}/{f['file']}  [{f['rule']}]  {f['detail']}")
    return 1 if failures else 0

if __name__ == "__main__":
    sys.exit(main())
