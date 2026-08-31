"""Regenerate the paste-ready listing bodies from the canonical markdown.

The fenced blocks in LISTING.md and APP_STORE_LISTING.md are the ONLY copies
of the live strings — Scrubline's lesson applies verbatim: a generator holding
its own text is a third listing nobody reads until it overwrites the other
two. This script parses those fences, sweeps every field against the policy
gates, and writes `play_description.txt` / `apple_description.txt` for
pasting into the consoles.

Run after every edit:

    python3 store/copy/build.py

A non-zero exit means a gate failed; the listing does not ship until it exits
clean.
"""

import pathlib
import re
import sys

STORE = pathlib.Path(__file__).resolve().parent.parent

DISCLAIMER = (
    "RustHub is an independent companion app and is not affiliated with, "
    "endorsed by, or supported by Facepunch Studios. Rust is a trademark of "
    "Facepunch Studios."
)

# Absolute-claim and mark tokens banned in every field (case-insensitive).
# "never miss" and "ultimate" shipped in the 2026 live description and were
# retired by this pipeline — see LISTING.md "What was kept out".
BANNED = [
    "never miss", "guaranteed", "guarantee", "#1", "the best", "ultimate",
    "100%", "instant", "console", "battlemetrics", "rust+", "rustplus",
]
# Apple 2.3.10: no references to other mobile platforms anywhere in Apple
# metadata. "google" also catches "Google Play" and sign-in mentions.
APPLE_BANNED = ["android", "google"]
CAPS_OK = {"CCTV", "NPC"}  # 4+ letter all-caps tokens that are legitimate


def fence(path: str, heading: str) -> str:
    """First fenced block after `heading` — the string that gets pasted."""
    text = (STORE / path).read_text()
    i = text.index(heading)
    m = re.search(r"```(?:text)?\n(.*?)\n```", text[i:], re.S)
    if not m:
        raise SystemExit(f"no fence under {heading!r} in {path}")
    return m.group(1)


failures: list[str] = []


def gate(ok: bool, msg: str) -> None:
    if not ok:
        failures.append(msg)


def sweep(label: str, value: str, apple: bool = False) -> None:
    low = value.lower()
    for token in BANNED:
        gate(token not in low, f"{label}: banned token {token!r}")
    if apple:
        for token in APPLE_BANNED:
            gate(token not in low, f"{label}: banned on Apple {token!r} (2.3.10)")
    for ch in value:
        gate(not (0x1F000 <= ord(ch) <= 0x1FAFF or 0x2600 <= ord(ch) <= 0x27BF),
             f"{label}: emoji {ch!r}")
    caps = [w for w in re.findall(r"\b[A-Z]{4,}\b", value) if w not in CAPS_OK]
    gate(not caps, f"{label}: all-caps tokens {caps}")


play_title = fence("LISTING.md", "## Title")
play_short = fence("LISTING.md", "## Short description")
play_body = fence("LISTING.md", "## Full description")
play_wn = fence("LISTING.md", "## What's New")

name = fence("APP_STORE_LISTING.md", "## Name")
subtitle = fence("APP_STORE_LISTING.md", "## Subtitle")
keywords = fence("APP_STORE_LISTING.md", "## Keyword field")
promo = fence("APP_STORE_LISTING.md", "## Promotional text")
def apple_trim(body: str, limit: int = 4000) -> str:
    """Shorten a body for the App Store.

    Apple's description limit is the same 4000 as Play's, but Apple also wants
    the legal links inside the description (3.1.2), and that block costs ~170
    characters the translations do not have — every localized body ran 46-147
    over. Two cuts, applied to the Apple path only so the Play copy is
    untouched:

      * the "Eight Languages" paragraph — App Store Connect lists an app's
        localizations natively, so repeating them in prose buys nothing;
      * the longest em-dash aside — a descriptive flourish, not a claim.

    Deliberately NOT cut: the "not a playable mobile version of the game"
    paragraph. The title targets "Rust Mobile" searches, so that sentence is
    what stops a reviewer reading the listing as an unauthorised game client.
    """
    blocks = body.split("\n\n")
    drop = set()
    for i, b in enumerate(blocks):
        if b.count(",") >= 6 and len(b) < 130:      # the language list
            drop.add(i)
            if i and len(blocks[i - 1]) < 30:        # its heading
                drop.add(i - 1)
    body = "\n\n".join(b for i, b in enumerate(blocks) if i not in drop)

    # Drop asides longest-first until the body fits its budget. One is enough
    # for six locales; French needed a second. Bounded so a runaway pattern
    # cannot strip the body to nothing.
    for _ in range(3):
        if len(body) <= limit:
            break
        asides = re.findall(r"\s*—[^—]{10,90}—", body)
        if not asides:
            break
        body = body.replace(max(asides, key=len), "", 1)
    return body


apple_body = fence("APP_STORE_LISTING.md", "## Description")
apple_body = apple_trim(apple_body)
apple_wn = fence("APP_STORE_LISTING.md", "## What's New")

# --- lengths -------------------------------------------------------------
for label, value, limit in (
    ("Play title", play_title, 30),
    ("Play short description", play_short, 80),
    ("Play full description", play_body, 4000),
    ("Play What's New", play_wn, 500),
    ("Apple name", name, 30),
    ("Apple subtitle", subtitle, 30),
    ("Apple promotional text", promo, 170),
    ("Apple description", apple_body, 4000),
    ("Apple What's New", apple_wn, 4000),
):
    gate(len(value) <= limit, f"{label}: {len(value)} > {limit}")

kw_bytes = len(keywords.encode())
gate(kw_bytes <= 100, f"Apple keywords: {kw_bytes} bytes > 100")
gate(" " not in keywords, "Apple keywords: contains a space")

# --- Apple no-repeat rule ------------------------------------------------
indexed = set(re.findall(r"[a-z]+", (name + " " + subtitle).lower()))
repeats = [k for k in keywords.split(",") if k in indexed]
gate(not repeats, f"Apple keywords repeat name/subtitle tokens: {repeats}")

# --- the disclaimer, byte-identical on both stores -----------------------
for label, body in (("Play", play_body), ("Apple", apple_body)):
    gate(DISCLAIMER in body, f"{label} body: disclaimer block missing or reworded")
    gate(body.count("Facepunch") == 2,
         f"{label} body: 'Facepunch' outside the disclaimer")

# --- URLs ----------------------------------------------------------------
LEGAL = {"https://rusthub.me/terms", "https://rusthub.me/privacy"}
gate(not re.findall(r"https?://\S+", play_body),
     "Play body: URLs are not allowed (privacy policy lives in its console field)")
for url in re.findall(r"https?://\S+", apple_body):
    gate(url in LEGAL, f"Apple body: non-legal URL {url!r}")
for url in LEGAL:
    gate(url in apple_body, f"Apple body: missing required legal link {url} (3.1.2)")

# --- token sweeps --------------------------------------------------------
sweep("Play title", play_title)
sweep("Play short description", play_short)
sweep("Play full description", play_body)
sweep("Play What's New", play_wn)
sweep("Apple name", name, apple=True)
sweep("Apple subtitle", subtitle, apple=True)
sweep("Apple keywords", keywords, apple=True)
sweep("Apple promotional text", promo, apple=True)
sweep("Apple description", apple_body, apple=True)
sweep("Apple What's New", apple_wn, apple=True)

# --- write the paste-ready bodies ---------------------------------------
(STORE / "copy" / "play_description.txt").write_text(play_body + "\n")
(STORE / "copy" / "apple_description.txt").write_text(apple_body + "\n")

# --- locales -------------------------------------------------------------
# One file per app locale under store/locales/. Each carries the Play fields
# plus three sentence deltas and a legal-links block; the Apple body is
# CONSTRUCTED here (Play body + deltas + links), so the two can never drift.
LOCALES = {
    "ru": {
        "disclaimer": "RustHub — независимое приложение-компаньон, никак не "
                      "связанное с Facepunch Studios, не поддерживаемое и не "
                      "одобренное ею. Rust — товарный знак Facepunch Studios.",
        "banned": ["никогда не пропус", "не пропускай", "лучший", "незаменим",
                   "мгновенн", "консол", "гарантир"],
    },
    "uk": {
        "disclaimer": "RustHub — незалежний застосунок-компаньйон, який жодним "
                      "чином не пов'язаний із Facepunch Studios, не підтримується "
                      "та не схвалений нею. Rust — торговельна марка Facepunch "
                      "Studios.",
        "banned": ["ніколи не пропускай", "не пропускай", "найкращ", "незамінн",
                   "миттєв", "консол", "гарант"],
    },
    "pl": {
        "disclaimer": "RustHub jest niezależną aplikacją pomocniczą i nie jest "
                      "w żaden sposób powiązany z Facepunch Studios ani przez "
                      "nie wspierany czy sponsorowany. Rust jest znakiem "
                      "towarowym Facepunch Studios.",
        "banned": ["nigdy nie przegap", "nie przegap", "najlepsz",
                   "błyskawiczn", "natychmiast", "konsol", "gwarant"],
    },
    "de": {
        "disclaimer": "RustHub ist eine unabhängige Begleiter-App und steht in "
                      "keiner Verbindung zu Facepunch Studios, wird von diesen "
                      "weder unterstützt noch gebilligt. Rust ist eine Marke "
                      "von Facepunch Studios.",
        "banned": ["verpasse nie", "nie wieder", "ultimativ", "sofortige",
                   "konsole", "garantiert"],
    },
    "fr": {
        "disclaimer": "RustHub est une application compagnon indépendante et "
                      "n'est en aucun cas affiliée à Facepunch Studios, ni "
                      "soutenue ou approuvée par eux. Rust est une marque de "
                      "Facepunch Studios.",
        "banned": ["ne manquez plus jamais", "ne ratez plus", "ultime",
                   "instantané", "console", "garanti"],
    },
    "es": {
        "disclaimer": "RustHub es una aplicación compañera independiente y no "
                      "está afiliada, respaldada ni patrocinada por Facepunch "
                      "Studios. Rust es una marca registrada de Facepunch "
                      "Studios.",
        "banned": ["nunca te pierdas", "no vuelvas a perder", "definitivo",
                   "instantáne", "consola", "garantiza"],
    },
    "pt": {
        "disclaimer": "O RustHub é um aplicativo companheiro independente e "
                      "não é afiliado, apoiado ou patrocinado pela Facepunch "
                      "Studios. Rust é uma marca registrada da Facepunch "
                      "Studios.",
        "banned": ["nunca mais perca", "definitivo", "instantâne", "console",
                   "consolas", "garantid"],
    },
}
UNIVERSAL_BANNED = ["never miss", "100%", "#1", "rust+", "rustplus",
                    "battlemetrics"]


def sweep_locale(label: str, value: str, extra: list[str],
                 apple: bool = False) -> None:
    low = value.lower()
    for token in UNIVERSAL_BANNED + extra:
        gate(token not in low, f"{label}: banned token {token!r}")
    if apple:
        for token in APPLE_BANNED:
            gate(token not in low, f"{label}: banned on Apple {token!r} (2.3.10)")
    for ch in value:
        gate(not (0x1F000 <= ord(ch) <= 0x1FAFF or 0x2600 <= ord(ch) <= 0x27BF),
             f"{label}: emoji {ch!r}")
    caps = [w for w in re.findall(r"\b[A-Z]{4,}\b", value) if w not in CAPS_OK]
    gate(not caps, f"{label}: all-caps tokens {caps}")


locale_sizes: list[tuple[str, int, int, int]] = []
(STORE / "copy" / "locales").mkdir(exist_ok=True)
for loc, cfg in LOCALES.items():
    lp = f"locales/{loc}.md"
    if not (STORE / lp).exists():
        gate(False, f"{loc}: missing {lp}")
        continue
    l_title = fence(lp, "## Play title")
    l_short = fence(lp, "## Play short description")
    l_body = fence(lp, "## Play full description")
    l_wn = fence(lp, "## What's New")
    l_name = fence(lp, "## Apple name")
    l_sub = fence(lp, "## Apple subtitle")
    l_kw = fence(lp, "## Apple keywords")
    l_promo = fence(lp, "## Apple promotional text")
    legal_block = fence(lp, "### Legal links")

    l_apple = l_body
    for i in (1, 2, 3):
        d_play = fence(lp, f"### Delta {i} — Play")
        d_apple = fence(lp, f"### Delta {i} — Apple")
        gate(l_apple.count(d_play) == 1,
             f"{loc}: delta {i} Play sentence not found exactly once")
        l_apple = l_apple.replace(d_play, d_apple)
    l_apple = apple_trim(l_apple, 4000 - len(legal_block) - 2) + "\n\n" + legal_block

    for label, value, limit in (
        (f"{loc} Play title", l_title, 30),
        (f"{loc} Play short", l_short, 80),
        (f"{loc} Play body", l_body, 4000),
        (f"{loc} What's New", l_wn, 500),
        (f"{loc} Apple name", l_name, 30),
        (f"{loc} Apple subtitle", l_sub, 30),
        (f"{loc} Apple promo", l_promo, 170),
        (f"{loc} Apple body", l_apple, 4000),
    ):
        gate(len(value) <= limit, f"{label}: {len(value)} > {limit}")
    l_kw_bytes = len(l_kw.encode())
    gate(l_kw_bytes <= 100, f"{loc} Apple keywords: {l_kw_bytes} bytes > 100")
    gate(" " not in l_kw, f"{loc} Apple keywords: contains a space")
    l_indexed = set(re.findall(r"\w+", (l_name + " " + l_sub).lower(), re.UNICODE))
    l_repeats = [k for k in l_kw.split(",") if k in l_indexed]
    gate(not l_repeats, f"{loc} Apple keywords repeat name/subtitle: {l_repeats}")

    for body_label, body in ((f"{loc} Play body", l_body),
                             (f"{loc} Apple body", l_apple)):
        gate(cfg["disclaimer"] in body,
             f"{body_label}: localized disclaimer missing or reworded")
        gate(body.count("Facepunch") == 2,
             f"{body_label}: 'Facepunch' outside the disclaimer")
    gate(not re.findall(r"https?://\S+", l_body),
         f"{loc} Play body: URLs are not allowed")
    for url in LEGAL:
        gate(url in l_apple, f"{loc} Apple body: missing legal link {url}")
    for url in re.findall(r"https?://\S+", l_apple):
        gate(url in LEGAL, f"{loc} Apple body: non-legal URL {url!r}")

    sweep_locale(f"{loc} Play title", l_title, cfg["banned"])
    sweep_locale(f"{loc} Play short", l_short, cfg["banned"])
    sweep_locale(f"{loc} Play body", l_body, cfg["banned"])
    sweep_locale(f"{loc} What's New", l_wn, cfg["banned"])
    sweep_locale(f"{loc} Apple name", l_name, cfg["banned"], apple=True)
    sweep_locale(f"{loc} Apple subtitle", l_sub, cfg["banned"], apple=True)
    sweep_locale(f"{loc} Apple keywords", l_kw, cfg["banned"], apple=True)
    sweep_locale(f"{loc} Apple promo", l_promo, cfg["banned"], apple=True)
    sweep_locale(f"{loc} Apple body", l_apple, cfg["banned"], apple=True)

    (STORE / "copy" / "locales" / f"{loc}_play.txt").write_text(l_body + "\n")
    (STORE / "copy" / "locales" / f"{loc}_apple.txt").write_text(l_apple + "\n")
    locale_sizes.append((loc, len(l_body), len(l_apple), l_kw_bytes))

# --- report --------------------------------------------------------------
print("== field sizes ==")
for label, value, limit in (
    ("Play title", play_title, 30),
    ("Play short description", play_short, 80),
    ("Play full description", play_body, 4000),
    ("Play What's New", play_wn, 500),
    ("Apple name", name, 30),
    ("Apple subtitle", subtitle, 30),
    ("Apple promotional text", promo, 170),
    ("Apple description", apple_body, 4000),
    ("Apple What's New", apple_wn, 4000),
):
    print(f"  {label:<24} {len(value):>5} / {limit}  (headroom {limit - len(value)})")
print(f"  {'Apple keywords':<24} {kw_bytes:>5} / 100 bytes, "
      f"{len(keywords.split(','))} terms")

nonascii = sorted({c for c in play_body + apple_body if ord(c) > 127})
print("  non-ascii in EN bodies:", nonascii or "none")

print("\n== locales (play body / apple body / keyword bytes) ==")
for loc, pb, ab, kwb in locale_sizes:
    print(f"  {loc}: {pb:>5} / 4000 · {ab:>5} / 4000 · {kwb:>3} / 100 bytes")

if failures:
    print("\n== GATES FAILED ==")
    for f in failures:
        print("  !!", f)
    sys.exit(1)
print("\nall gates clean; play_description.txt and apple_description.txt written")
