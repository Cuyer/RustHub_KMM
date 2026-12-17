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
import argparse, difflib, json, os, re, subprocess, sys, unicodedata
from pathlib import Path
from PIL import Image

HERE = Path(__file__).resolve().parent
LOC_CAPS: dict = {}
UI_STRINGS: dict = {}
MUST_MAP: dict = {}
OCR_LANGS = ""
# Vision needs the language named or it reads nothing at all.
VISION_LANG = {"en": "en-US", "pl": "pl-PL", "de": "de-DE", "fr": "fr-FR",
               "es": "es-ES", "pt": "pt-BR", "ru": "ru-RU", "uk": "uk-UA"}
OCR = HERE / "tools" / "ocr"

def norm(s: str) -> str:
    """Comparison form for OCR text.

    Two things this has to survive that the English-only version did not:
    Vision drops diacritics fairly often ("roślin" comes back "roslin"), and
    the old rule deleted every non-ASCII character, which turned Cyrillic into
    a row of spaces and made every Russian and Ukrainian comparison vacuous.
    So fold combining marks rather than delete letters, and keep any script.
    """
    s = s.upper()
    s = s.replace("•", "·").replace("—", "-").replace("–", "-")
    # Apostrophes come in several shapes: the app renders Ukrainian
    # "Пам\u02bcятники" with U+02BC while the resource file uses U+0027, and
    # OCR returns a third variant. Fold them all before comparing.
    for ap in ("\u2019", "\u02bc", "\u2018", "\u00b4", "\u0060"):
        s = s.replace(ap, "'")
    s = unicodedata.normalize("NFKD", s)
    s = "".join(ch for ch in s if not unicodedata.combining(ch))
    s = re.sub(r"[^\w\s·'-]", " ", s, flags=re.UNICODE)
    s = re.sub(r"\s+", " ", s)
    return s.strip()

def legible(must: str, lines: list[str]) -> bool:
    """Whether OCR found `must` among a frame's text lines.

    Vision misreads a letter or splits a word now and then on text a person
    reads without trouble (Ukrainian "Усі" came back "У сі", "ідеальні" as
    "деальні"), so a near match counts: spaces ignored, then, for text of 12
    letters or more, 90% similar. Shorter text has to match exactly: one
    letter off is another word there.
    A line the UI cut short with an ellipsis counts when the part shown
    starts the text ("Rechercher des serveur..." in a narrow pane).
    """
    want = norm(must)
    flat = norm(" ".join(lines))
    if want in flat:
        return True
    tight, tight_flat = want.replace(" ", ""), flat.replace(" ", "")
    if tight in tight_flat:
        return True
    for line in lines:
        cut = re.match(r"^(.*?)\s*(?:\.\.\.|…)\s*$", line.strip())
        if cut:
            shown = norm(cut.group(1)).replace(" ", "")
            if len(shown) >= 8 and tight.startswith(shown):
                return True
    n = len(tight)
    if n < 12:
        return False
    for size in (n - 1, n, n + 1):
        for i in range(max(0, len(tight_flat) - size + 1)):
            window = tight_flat[i:i + size]
            if difflib.SequenceMatcher(None, tight, window).ratio() >= 0.9:
                return True
    return False

def ocr_many(paths: list[Path]) -> dict[str, list[dict]]:
    if not OCR.exists():
        subprocess.run(["swiftc", "-O", str(HERE / "tools" / "ocr.swift"), "-o", str(OCR)], check=True)
    out: dict[str, list[dict]] = {}
    if not paths:
        return out
    env = dict(os.environ)
    if OCR_LANGS:
        env["RUSTHUB_OCR_LANGS"] = OCR_LANGS
    r = subprocess.run([str(OCR), *map(str, paths)], capture_output=True,
                       text=True, errors="replace", env=env)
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
    global OCR_LANGS, UI_STRINGS, MUST_MAP
    loc = args.locale or "en"
    OCR_LANGS = ",".join(dict.fromkeys([VISION_LANG.get(loc, "en-US"), "en-US"]))
    for name, target in (("ui_strings.json", "UI_STRINGS"), ("ocr_must_map.json", "MUST_MAP")):
        f = HERE / name
        if f.exists():
            globals()[target] = json.loads(f.read_text(encoding="utf-8"))
    cap_file = HERE / "captions.json"
    global LOC_CAPS
    LOC_CAPS = json.loads(cap_file.read_text(encoding="utf-8")) if cap_file.exists() else {}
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

    def frame_path(set_name: str, file: str) -> Path:
        """Where this frame lives, localized set first.

        Both the OCR batch and the per-frame checks must resolve identically:
        when they disagreed, OCR ran on the English frames while the checks
        looked up the localized ones, so every localized caption came back
        "not legible" with nothing wrong with the frame.
        """
        base = root / set_name / f"{file}.png"
        if args.locale and args.locale != "en":
            loc = root / set_name / args.locale / f"{file}.png"
            if loc.exists():
                return loc
        return base

    ocr_paths = [frame_path(n, fr["file"])
                 for n, s in sets.items() for fr in s["frames"]
                 if frame_path(n, fr["file"]).exists()]
    texts = {} if args.no_ocr else ocr_many(ocr_paths)

    for name, s in sets.items():
        store = m["stores"][s["store"]]
        # The set's own folder and every locale folder in it: the publishers upload
        # every png of each.
        files = sorted((root / name).glob("*.png")) + sorted((root / name).glob("*/*.png"))
        named = {f"{fr['file']}.png" for fr in s["frames"]}
        checks += 1
        orphans = [str(f.relative_to(root / name)) for f in files if f.name not in named]
        if orphans and not args.raw:
            fail(name, "-", "orphan-frame",
                 f"{len(orphans)} file(s) the manifest does not name would upload anyway: {', '.join(orphans)}")
        if not args.raw:
            checks += 1
            if not (store["min_frames"] <= len(s["frames"]) <= store["max_frames"]):
                fail(name, "-", "frame-count",
                     f"{len(s['frames'])} frames; store allows {store['min_frames']}-{store['max_frames']}")
            # compose.py: eyebrow, then up to headLines lines at 1.12x the head size
            band = (s["pad"] + s["eyebrowPx"] + s["gap"]
                    + round(s["headPx"] * 1.12) * s.get("headLines", 1) + s["gap"])
            checks += 1
            if band / s["h"] > m["policy"]["tagline_max_fraction"]:
                fail(name, "-", "caption-band", f"band {band/s['h']:.1%} > {m['policy']['tagline_max_fraction']:.0%}")
        for fr in s["frames"]:
            t = m["templates"][fr["feature"]]
            file = fr["file"]
            p = frame_path(name, file)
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
                for label, text in (("head", head.replace("*", "")), ("eyebrow", eyebrow)):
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
            line_texts = [l.get("text", "") for l in lines]
            blob = norm(" | ".join(line_texts))
            musts = list(t.get("ocr_must", [])) + list(fr.get("ocr_must", []))
            if args.locale and args.locale != "en":
                # These assert app content ("Search servers", "Solar base"), which
                # every platform shoots in the locale's language (shoot.py
                # --locales). Swap in the app's own wording.
                strings = UI_STRINGS.get(args.locale, {})
                musts = [strings.get(MUST_MAP[x], x) if x in MUST_MAP else x
                         for x in musts]
            if not args.raw:
                # The caption itself must be legible — that is the point of it.
                # For a localized set the burned-in caption is the translated
                # one, so requiring the English head would fail every frame and
                # say the caption was unreadable when it is merely in Polish.
                head = fr["head"] if "head" in fr else t["head"]
                if args.locale and args.locale != "en":
                    head = LOC_CAPS.get(args.locale, {}).get(
                        fr["feature"], {}).get("head", head)
                musts += [head.replace("*", "")]  # *accent* markers are not drawn
            for must in musts:
                checks += 1
                if not legible(must, line_texts):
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
