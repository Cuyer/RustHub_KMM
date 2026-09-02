#!/usr/bin/env python3
"""RustHub store screenshot driver — iOS simulators.

The app is Compose Multiplatform inside a SwiftUI shell, and XCUITest sees
little of it — so this driver is OCR-guided instead: every step screenshots
the simulator, reads it with the same macOS Vision tool the validator uses
(tools/ocr.swift), and taps text by its recognized box via idb. Slower than an
accessibility tree, immune to the bridge's labeling gaps (and to Scrubline
trap 9: what OCR sees IS on screen, by construction).

Coordinates: Vision boxes are normalized with origin bottom-left; screenshots
are device pixels; idb taps take points = pixels / scale.

  python3 capture_ios.py --device "iPhone 16 Pro Max" --set ios-phone  --out raw --setup
  python3 capture_ios.py --device "iPad Pro 13-inch (M4)" --set ios-tablet --out raw --setup
"""
from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
OCR = HERE / "tools" / "ocr"
IDB = str(Path.home() / "Library/Python/3.12/bin/idb")
BUNDLE = "pl.cuyer.rusthub.ios"
TAB_KEYS = ["servers", "items", "monuments", "raids", "farming"]

# The iOS driver is OCR-only: unlike Android it cannot read testTags, so every
# anchor is a visible word and every one of them is translated. These come from
# the app's own moko-resources rather than being written here, so a copy change
# cannot silently desync the driver.
UI = json.loads((HERE / "ui_strings.json").read_text(encoding="utf-8"))
ENDONYMS = {"en": "English", "pl": "Polski", "de": "Deutsch", "fr": "Français",
            "ru": "Русский", "pt": "Português", "es": "Español",
            "uk": "Українська"}

def sh(*a: str, timeout: int = 120) -> subprocess.CompletedProcess:
    return subprocess.run(a, capture_output=True, text=True, timeout=timeout)

class Sim:
    def __init__(self, device: str, locale: str = "en"):
        self.udid = self._resolve(device)
        self.name = device
        self.locale = locale
        self.s = UI.get(locale, UI["en"])
        out = sh("xcrun", "simctl", "list", "devices", "-j").stdout
        self.scale = 3 if "iPhone" in device else 2
        # Per-device: two sim lanes run concurrently and a single shared
        # scratch path would have each reading the other's screenshot.
        self._shot = HERE / f".step-{self.udid[:8]}.png"

    @staticmethod
    def _resolve(device: str) -> str:
        """A udid is taken as is. A name prefers the BOOTED device of that
        name: the same name can exist under several runtimes, and the first
        match in the listing was once a shut-down twin with no registered App
        Check token and no idb companion, so the run booted it and every tap
        went nowhere."""
        data = json.loads(sh("xcrun", "simctl", "list", "devices", "-j").stdout)
        matches = [d for devs in data["devices"].values() for d in devs
                   if (d["udid"] == device or d["name"] == device) and d.get("isAvailable")]
        for d in matches:
            if d.get("state") == "Booted":
                return d["udid"]
        if matches:
            return matches[0]["udid"]
        raise SystemExit(f"no available simulator named {device!r}")

    def require_companion(self) -> None:
        """Refuse to run without a reachable idb companion.

        `idb` exits 0 when it cannot reach its companion, so every tap becomes a
        silent no-op: frames still save, the app never leaves onboarding, and the
        run reads as a UI problem for as long as you care to stare at it. The
        companion has to listen on the domain socket the CLI defaults to, which
        is not what a bare `idb_companion --udid` gives you.
        """
        r = sh(IDB, "describe", "--udid", self.udid, timeout=60)
        if "TargetDescription" not in (r.stdout or ""):
            detail = ((r.stdout or "") + (r.stderr or "")).strip().splitlines()
            raise SystemExit(
                f"REFUSED: no idb companion for {self.udid}"
                + (f"\n  {detail[0]}" if detail else "")
                + "\n  start one with:\n"
                f"    mkdir -p /tmp/idb && idb_companion --udid {self.udid} "
                f"--grpc-domain-sock /tmp/idb/{self.udid}_companion.sock &"
            )

    def boot(self) -> None:
        state = sh("xcrun", "simctl", "list", "devices").stdout
        if not re.search(re.escape(self.name) + r" \(" + self.udid + r"\) \(Booted\)", state):
            sh("xcrun", "simctl", "boot", self.udid)
            time.sleep(15)
        sh("xcrun", "simctl", "bootstatus", self.udid, "-b", timeout=180)

    def prepare(self) -> None:
        sh("xcrun", "simctl", "ui", self.udid, "appearance", "dark")
        sh("xcrun", "simctl", "status_bar", self.udid, "override",
           "--time", "9:41", "--batteryState", "charged", "--batteryLevel", "100",
           "--wifiBars", "3", "--cellularBars", "4")

    def install(self, app: str) -> None:
        # `simctl install` over a RUNNING app leaves the old process alive, and
        # `simctl launch` then just fronts it: a whole run shot the previous
        # build once. Stop it first so the launch below starts the new binary.
        self.terminate()
        r = sh("xcrun", "simctl", "install", self.udid, app)
        if r.returncode != 0:
            raise SystemExit(f"install failed: {r.stderr.strip()}")

    def automation(self) -> None:
        """Raise the app's automation flag (shared/src/iosMain/.../AutomationFlags.kt):
        no ATT sheet, no ads (the ads key is removed on purpose), no update or
        review prompts, and demo raids seeded into an empty raid list. Written
        into the app's defaults domain, so the app must already be installed."""
        sh("xcrun", "simctl", "spawn", self.udid, "defaults", "write", BUNDLE,
           "rusthub_skip_consent", "-bool", "YES")
        sh("xcrun", "simctl", "spawn", self.udid, "defaults", "delete", BUNDLE,
           "rusthub_automation_ads")
        # The store frames are English. The app's language override lives in
        # its defaults domain and SURVIVES an uninstall on the simulator (a
        # Polish test run left one behind, and every English label the OCR
        # looks for was then missing), so clear it before every launch.
        for key in ("AppleLanguages", "RustHubLanguage"):
            sh("xcrun", "simctl", "spawn", self.udid, "defaults", "delete", BUNDLE, key)

    def launch(self) -> None:
        self.automation()
        # A fresh install mints a new App Check debug token that nobody has
        # registered; RUSTHUB_APPCHECK_DEBUG_TOKEN_IOS in the driver's
        # environment hands the app a registered one (the Firebase SDK reads
        # FIRAAppCheckDebugToken from the process environment first).
        token = os.environ.get("RUSTHUB_APPCHECK_DEBUG_TOKEN_IOS")
        if token:
            os.environ["SIMCTL_CHILD_FIRAAppCheckDebugToken"] = token
        sh("xcrun", "simctl", "launch", self.udid, BUNDLE)
        time.sleep(6)

    def terminate(self) -> None:
        sh("xcrun", "simctl", "terminate", self.udid, BUNDLE)

    # ── seeing ──
    def shot(self, path: Path | None = None) -> Path:
        p = path or self._shot
        sh("xcrun", "simctl", "io", self.udid, "screenshot", str(p))
        return p

    def size(self) -> tuple[int, int]:
        import struct
        data = self.shot().read_bytes()
        w, h = struct.unpack(">II", data[16:24])
        return w, h

    def ocr(self, path: Path | None = None) -> list[dict]:
        p = path or self.shot()
        if not OCR.exists():
            subprocess.run(["swiftc", "-O", str(HERE / "tools" / "ocr.swift"), "-o", str(OCR)], check=True)
        out = sh(str(OCR), str(p)).stdout
        for line in out.splitlines():
            try:
                d = json.loads(line)
            except json.JSONDecodeError:
                continue
            return d.get("lines", [])
        return []

    def find(self, needle: str, lines: list[dict] | None = None) -> dict | None:
        """Topmost OCR line containing needle; returns pixel center."""
        w, h = getattr(self, "_wh", (None, None))
        if w is None:
            self._wh = self.size(); w, h = self._wh
        best = None
        for l in (lines if lines is not None else self.ocr()):
            if needle.lower() in l.get("text", "").lower():
                bx, by, bw, bh = l["box"]
                cx = (bx + bw / 2) * w
                cy = (1 - (by + bh / 2)) * h   # flip: Vision origin is bottom-left
                if best is None or cy < best["y"]:
                    best = {"x": cx, "y": cy, "text": l["text"]}
        return best

    # ── acting ──
    def tap(self, px: float, py: float) -> None:
        sh(IDB, "ui", "tap", str(int(px / self.scale)), str(int(py / self.scale)), "--udid", self.udid)
        time.sleep(1.8)

    def tap_text(self, needle: str, scrolls: int = 0, retries: int = 3) -> bool:
        w, h = self._wh if hasattr(self, "_wh") else self.size()
        self._wh = (w, h)
        for _ in range(retries):
            n = self.find(needle)
            if n:
                self.tap(n["x"], n["y"])
                return True
            if scrolls > 0:
                self.swipe(w // 2, int(h * .68), w // 2, int(h * .35)); scrolls -= 1
            else:
                time.sleep(2)
        return False

    def swipe(self, x1, y1, x2, y2, ms=400) -> None:
        s = self.scale
        sh(IDB, "ui", "swipe", str(x1 // s), str(y1 // s), str(x2 // s), str(y2 // s),
           "--duration", str(ms / 1000), "--udid", self.udid)
        time.sleep(1.2)

    def scroll_top(self) -> None:
        w, h = self._wh if hasattr(self, "_wh") else self.size()
        self._wh = (w, h)
        for _ in range(3):
            self.swipe(w // 2, int(h * .30), w // 2, int(h * .80), 300)

    def save(self, out: Path, name: str) -> None:
        out.mkdir(parents=True, exist_ok=True)
        p = out / f"{name}.png"
        self.shot(p)
        import hashlib
        digest = hashlib.md5(p.read_bytes()).hexdigest()
        dup = digest == getattr(self, "_last_digest", None)
        self._last_digest = digest
        print(f"  saved {p.name} ({p.stat().st_size//1024} KB)"
              + ("  DUPLICATE OF PREVIOUS FRAME" if dup else ""))
        blob = " ".join(l.get("text", "") for l in self.ocr(p)).lower()
        for marker in ("search or enter website", "app store", "test mode"):
            if marker in blob:
                bad = p.with_name(f"NOT-IN-APP--{p.name}")
                p.rename(bad)
                raise SystemExit(f"frame {name} shot outside the app ({marker!r} legible): {bad}")

    def back(self) -> None:
        """Compose's back arrow carries no OCR text; it sits in the top-left
        at a stable fraction of the screen."""
        w, h = self._wh if hasattr(self, "_wh") else self.size()
        self._wh = (w, h)
        self.tap(int(w * 0.055), int(h * 0.075))

    def settle(self) -> None:
        lines = self.ocr()
        n = self.find("No, thanks", lines)
        if n:
            self.tap(n["x"], n["y"])
        # App Tracking Transparency (since the 2026-09-02 ATT fix) asks once
        # per install, right after onboarding, over whatever screen is up;
        # declining is the frame-neutral answer.
        att = self.find("Ask App Not to Track", lines)
        if att:
            self.tap(att["x"], att["y"]); time.sleep(1.0)
        # the App Store sheet a test ad opens can leave an OS "Sign in to
        # Apple Account" dialog behind; Cancel is ours to press, a password
        # never is
        if self.find("Sign in to Apple Account", lines):
            c = self.find("Cancel", lines)
            if c:
                self.tap(c["x"], c["y"])

    def set_language(self, endonym: str) -> bool:
        """Switch the app language through Settings.

        The picker lists endonyms ("Polski", "Русский"), which do not change
        with the current app language — so this is the one navigation step that
        needs no translation table.
        """
        # The gear is an icon, so it is located relative to the search row. The
        # row has to be found in whatever language the app is in *now*, not the
        # one we are switching to — looking for the target language's hint is a
        # chicken-and-egg that always missed on the first switch.
        w, h = self._wh if hasattr(self, "_wh") else self.size()
        bar = None
        for loc in UI.values():
            hint = loc.get("search_servers")
            if hint:
                bar = self.find(hint.rstrip(". "))
                if bar:
                    break
        if not bar:
            print("  WARN cannot locate the search row; language unchanged")
            return False
        self.tap(w * (0.93 if not self.two_pane() else 0.42), bar["y"])
        time.sleep(2.5)
        cur = next((e for e in ENDONYMS.values() if self.find(e)), None)
        if not cur:
            print("  WARN no language row found")
            return False
        n = self.find(cur)
        self.tap(n["x"], n["y"])
        time.sleep(2.5)
        if not self.tap_text(endonym, retries=2):
            print(f"  WARN {endonym!r} not offered")
            return False
        time.sleep(3)
        self.back()
        time.sleep(1.5)
        return True

    def _chrome(self) -> set:
        """Words that are furniture, not list content — in this app's language."""
        base = {"9:41", "force wipe"}
        for key in TAB_KEYS + ["search_servers", "search_items",
                               "search_monuments", "official"]:
            v = self.s.get(key)
            if v:
                base.add(v.lower())
        return base

    def _tab_candidates(self, lines: list[dict]) -> dict[str, tuple[float, float]]:
        w, h = self._wh if hasattr(self, "_wh") else self.size()
        self._wh = (w, h)
        out = {}
        for l in lines:
            t = l.get("text", "").strip().lower()
            bx, by, bw, bh = l.get("box", (0, 0, 0, 0))
            cx = (bx + bw / 2) * w
            cy = (1 - (by + bh / 2)) * h
            for key in TAB_KEYS:
                label = (self.s.get(key) or key)
                # bottom bar on iPhone, left navigation rail on iPad
                if t == label.lower() and (cy > h * 0.86 or cx < w * 0.12):
                    out[key] = (cx, cy)
        return out

    def ensure_app(self) -> None:
        """A tapped link can hand the whole run to Safari or the App Store
        sheet; nothing may be injected into a screen we do not own. If no tab
        label is legible at the bottom, relaunch the app (state persists)."""
        if self._tab_candidates(self.ocr()):
            return
        lines = self.ocr()
        att = self.find("Ask App Not to Track", lines)
        if att:
            self.tap(att["x"], att["y"]); time.sleep(1.5)
            if self._tab_candidates(self.ocr()):
                return
            lines = self.ocr()
        # StoreKit's rating sheet (gated off under the automation flag since
        # 2026-09-02, but an older build shows it after the third details
        # screen): dismiss rather than relaunch, since it survives a relaunch.
        not_now = self.find("Not Now", lines)
        if not_now:
            self.tap(not_now["x"], not_now["y"]); time.sleep(1.5)
            if self._tab_candidates(self.ocr()):
                return
            lines = self.ocr()
        if self.find("Sign in to Apple Account", lines):
            c = self.find("Cancel", lines)
            if c:
                self.tap(c["x"], c["y"]); time.sleep(1.5)
                if self._tab_candidates(self.ocr()):
                    return
        print("  (not on the app shell; relaunching)")
        self.terminate(); time.sleep(2)
        self.launch()
        for _ in range(10):
            lines = self.ocr()
            if self._tab_candidates(lines):
                return
            att = self.find("Ask App Not to Track", lines)
            if att:
                self.tap(att["x"], att["y"])
                continue
            if self.find("Sign in to Apple Account", lines):
                c = self.find("Cancel", lines)
                if c:
                    self.tap(c["x"], c["y"])
                    continue
            time.sleep(2)
        raise SystemExit("relaunched but the tab bar never became legible")

    def go_tab(self, tab: str) -> bool:
        tab = {"Servers": "servers", "Items": "items", "Monuments": "monuments",
               "Raids": "raids", "Farming": "farming"}.get(tab, tab.lower())
        """Tabs sit in the bottom 14% of the screen; only match there, so the
        Servers tab cannot lose to 'Search servers…' (Scrubline trap analog)."""
        cands = self._tab_candidates(self.ocr())
        if tab not in cands:
            self.ensure_app()
            cands = self._tab_candidates(self.ocr())
            if tab not in cands:
                return False
        x, y = cands[tab]
        w, _ = self._wh
        hint = {"Servers": "Search servers", "Items": "Search items",
                "Monuments": "Search monuments"}.get(tab)
        for _ in range(3):
            self.tap(x, y - (40 if x > w * 0.12 else 20))  # icon sits above the label
            time.sleep(1.2)
            if hint is None or self.find(hint):
                return True
        return hint is None

    def two_pane(self) -> bool:
        """iPad-class width shows list+detail side by side (Material3 Expanded).

        Below it the detail is its own screen; above it an unselected list frame
        is mostly the "Select an entry from the list to view its details"
        placeholder, which is what made those frames worth rejecting.
        """
        w, _ = self._wh if hasattr(self, "_wh") else self.size()
        return (w / self.scale) >= 840

    def detail_signature(self) -> str:
        """What the detail pane is currently showing, as an identity."""
        w, _ = self._wh if hasattr(self, "_wh") else self.size()
        skip = {"other options", "back", "general info", "settings"}
        cands = []
        for l in self.ocr():
            t = l.get("text", "").strip()
            bx, by, bw, bh = l["box"]
            if (bx + bw / 2) <= 0.5 or len(t) <= 6 or t.lower() in skip:
                continue
            cands.append(((1 - (by + bh / 2)), t))
        return min(cands)[1] if cands else ""

    def filter_official(self) -> bool:
        """Restrict the server list to official servers.

        Unfiltered, the feed is whatever BattleMetrics ranked that minute —
        `localhost`, `ServerName`, half of it non-English. Official servers are
        the recognisable ones and they carry the header images that make a
        detail pane worth showing.

        The filter control is an icon, so OCR cannot name it: step rightwards
        from the search field and confirm the sheet actually opened.
        """
        w, h = self._wh if hasattr(self, "_wh") else self.size()
        self._wh = (w, h)
        bar = self.find(self.s.get("search_servers", "Search servers").rstrip(". "))
        if not bar:
            print("  WARN no search bar; list stays unfiltered")
            return False
        # The icon's x differs by shell: on iPhone the search bar spans the width
        # and the icon sits near 0.79w; on iPad the bar is confined to the list
        # pane and it lands near 0.36w. One offset cannot serve both, so scan
        # plausible positions at the bar's own y and confirm the sheet opened.
        opened = False
        fracs = (0.36, 0.33, 0.40) if self.two_pane() else (0.79, 0.75, 0.83, 0.72)
        for frac in fracs:
            self.tap(w * frac, bar["y"])
            time.sleep(2.0)
            if self.find(self.s.get("filter_options", "Filter Options")) or \
               self.find(self.s.get("server_type", "Server type")):
                opened = True
                break
        if not opened:
            print("  WARN could not open the filter sheet; list stays unfiltered")
            return False
        if not self.tap_text(self.s.get("official", "Official"), retries=2):
            print("  WARN no Official option in the filter sheet")
            return False
        time.sleep(1.0)
        show_re = re.compile(self.s.get("show_re", r"Show \d+ servers"))
        show = next((l for l in self.ocr() if show_re.search(l["text"])), None)
        if not show:
            print("  WARN no apply button in the filter sheet")
            return False
        print(f"  filtering: {show['text']}")
        bx, by, bw, bh = show["box"]
        self.tap((bx + bw / 2) * w, (1 - (by + bh / 2)) * h)
        time.sleep(3.5)
        return True

    def first_row(self) -> dict | None:
        """Topmost OCR line in the content band that is not chrome."""
        w, h = self._wh if hasattr(self, "_wh") else self.size()
        self._wh = (w, h)
        chrome = self._chrome()
        lines = self.ocr()
        floor = h * 0.20
        allchip = self.find("All", lines)
        if allchip and allchip["y"] < h * 0.55:
            floor = max(floor, allchip["y"] + 60)
        best = None
        for l in lines:
            t = l.get("text", "").strip()
            if not t or t.lower() in chrome:
                continue
            bx, by, bw, bh = l["box"]
            cy = (1 - (by + bh / 2)) * h
            if floor < cy < h * 0.75:
                if best is None or cy < best["y"]:
                    best = {"x": (bx + bw / 2) * w, "y": cy, "text": t}
        return best


    def nth_row(self, index: int) -> dict | None:
        """The index-th distinct list row.

        A row is several OCR lines (name, badges, stats), so the index-th *line*
        is usually still row 0 — group by a vertical band first. In the expanded
        shell the detail pane's text interleaves by y, so rows are taken from the
        list pane only.
        """
        w, h = self._wh if hasattr(self, "_wh") else self.size()
        self._wh = (w, h)
        chrome = self._chrome()
        lines = self.ocr()
        floor = h * 0.20
        allchip = self.find("All", lines)
        if allchip and allchip["y"] < h * 0.55:
            floor = max(floor, allchip["y"] + 60)
        right = 0.45 if self.two_pane() else 1.01
        cands = []
        for l in lines:
            t = l.get("text", "").strip()
            if not t or t.lower() in chrome:
                continue
            bx, by, bw, bh = l["box"]
            if (bx + bw / 2) > right:
                continue
            cy = (1 - (by + bh / 2)) * h
            if floor < cy < h * 0.80:
                cands.append({"x": (bx + bw / 2) * w, "y": cy, "text": t})
        cands.sort(key=lambda n: n["y"])
        bands = []
        for n in cands:
            if not bands or n["y"] - bands[-1]["y"] > h * 0.05:
                bands.append(n)
        return bands[index] if index < len(bands) else None


GUEST_LABELS = ("Start browsing", "Continue as Guest", "Skip")


def guest_labels(sim) -> tuple:
    """The onboarding CTA in this app's language, then the English fallbacks."""
    return tuple(x for x in (sim.s.get("start_browsing"), *GUEST_LABELS) if x)


def _guest_label(sim: Sim) -> str | None:
    """The onboarding CTA, whatever it is called this month.

    The screen moved from `continue_as_guest` to `start_browsing`; the old
    string still exists in strings.xml, so grepping the resources does not
    tell you which one is on screen. Try each.
    """
    for label in guest_labels(sim):
        if sim.find(label):
            return label
    return None


def setup_fresh(sim: Sim, out: Path, skip_rewarded: bool = False) -> None:
    # onboarding
    label = None
    for _ in range(12):
        label = _guest_label(sim)
        if label:
            break
        time.sleep(2)
    if label:
        sim.save(out, "00-onboarding")
        sim.tap_text(label)
        time.sleep(4)
    # UMP consent form
    for _ in range(3):
        if not sim.tap_text("Consent"):
            break
        time.sleep(3)
    if skip_rewarded:
        print("  skipping rewarded remove-ads (ads suppressed)")
        return
    # rewarded remove-ads
    if not sim.tap_text("Remove ads", retries=4):
        print("  WARN no Remove ads row; frames may carry a test ad")
        return
    time.sleep(1)
    if not (sim.tap_text("Watch ad") or sim.tap_text("Watch")):
        print("  WARN no Watch ad button")
        return
    print("  watching rewarded ad...")
    w, h = sim.size()
    deadline = time.time() + 150
    while time.time() < deadline:
        time.sleep(5)
        lines = sim.ocr()
        if sim.find("Farming", lines) and not sim.find("Reward", lines):
            break
        pill = sim.find("Reward granted", lines)
        if pill:
            # the close X sits just right of the "Reward granted" pill
            sim.tap(min(pill["x"] + 150, w - 40), pill["y"])
            continue
        for cx, cy in ((w - 66, 132), (66, 132), (w - 66, 256), (66, 256)):
            sim.tap(cx, cy)
            if sim.find("Farming"):
                break
    sim.ensure_app()
    lines = sim.ocr()
    hidden = sim.find("Farming", lines) and not sim.find("Remove ads", lines)
    print("  ads:", "hidden (tab bar legible, no Remove ads row)" if hidden else "STILL SHOWING OR UNKNOWN")


def mission(sim: Sim, out: Path, only: set[str] | None) -> None:
    def want(n): return only is None or n in only
    def shoot(n): time.sleep(1.0); sim.settle(); sim.save(out, n)

    def list_and_detail(tab, list_frame, list_key, detail_frame, detail_key):
        """List frame and detail frame for one tab.

        On iPad the list never leaves the screen, so an unselected list frame is
        mostly the "Select an entry from the list to view its details"
        placeholder. Select first, and make the detail frame a *different* entry
        so the pair is not the same picture twice.
        """
        if not sim.go_tab(tab):
            print(f"  WARN {tab} tab unreachable")
            return
        time.sleep(2)
        sim.scroll_top()
        if sim.two_pane():
            first = sim.nth_row(0)
            if first:
                sim.tap(first["x"], first["y"]); time.sleep(3)
            else:
                print(f"  WARN no {tab} row to select")
            if want(list_key):
                shoot(list_frame)
            if want(detail_key):
                before = sim.detail_signature()
                for idx in range(1, 5):
                    other = sim.nth_row(idx)
                    if not other:
                        break
                    sim.tap(other["x"], other["y"]); time.sleep(3)
                    if sim.detail_signature() != before:
                        break
                    print(f"  {tab}: row {idx} selected the same entry; trying next")
                shoot(detail_frame)
        else:
            if want(list_key):
                shoot(list_frame)
            if want(detail_key):
                opened = False
                for idx in range(3):
                    r = sim.nth_row(idx)
                    if not r:
                        break
                    sim.tap(r["x"], r["y"]); time.sleep(3)
                    markers = [sim.s.get("general_info"), sim.s.get("attributes"), "Back"]
                    if any(m and sim.find(m) for m in markers):
                        opened = True
                        break
                if opened:
                    shoot(detail_frame); sim.back()
                else:
                    print(f"  WARN {tab}: no row opened a detail screen")

    if want("servers") or want("server-details"):
        sim.go_tab("Servers")
        sim.filter_official()
        list_and_detail("Servers", "01-servers", "servers",
                        "02-server-details", "server-details")
    if want("items") or want("item-details"):
        list_and_detail("Items", "03-items", "items",
                        "04-item-details", "item-details")
    if want("monuments") or want("monument-details"):
        list_and_detail("Monuments", "05-monuments", "monuments",
                        "06-monument-details", "monument-details")
    if want("farming"):
        sim.go_tab("Farming"); time.sleep(2); shoot("07-farming")
    if want("raids"):
        sim.go_tab("Raids")
        # the automation seed writes three demo raids through the network
        # once the empty list has loaded; wait for the first to appear
        for _ in range(15):
            if sim.find("Rocket raid"):
                break
            time.sleep(2)
        time.sleep(1.5); shoot("08-raids")


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--device", required=True)
    ap.add_argument("--set", dest="set_name", required=True)
    ap.add_argument("--out", default="raw")
    ap.add_argument("--app", help=".app bundle to install")
    ap.add_argument("--setup", action="store_true")
    ap.add_argument("--locale", default="en", help="app locale code for string matching")
    ap.add_argument("--lang", help="endonym to switch the app to before capturing")
    ap.add_argument("--skip-rewarded", action="store_true",
                    help="(kept for old invocations; ads are always suppressed by the automation flag)")
    ap.add_argument("--only")
    args = ap.parse_args()
    sim = Sim(args.device, args.locale)
    out = Path(args.out) / args.set_name
    print(f"{args.device} -> {sim.udid}, set {args.set_name}")
    sim.boot(); sim.prepare()
    sim.require_companion()
    if args.app:
        sim.install(args.app)
    sim.launch()
    if args.setup:
        # ads are suppressed by the automation flag; nothing to remove
        setup_fresh(sim, out, skip_rewarded=True)
    if args.lang:
        print(f"  language -> {args.lang}")
        sim.set_language(args.lang)
    mission(sim, out, set(args.only.split(",")) if args.only else None)
    print("done")
    return 0

if __name__ == "__main__":
    sys.exit(main())
