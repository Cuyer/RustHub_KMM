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
import re
import subprocess
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
OCR = HERE / "tools" / "ocr"
IDB = str(Path.home() / "Library/Python/3.12/bin/idb")
BUNDLE = "pl.cuyer.rusthub.ios"
TABS = ["Servers", "Items", "Monuments", "Raids", "Farming"]

def sh(*a: str, timeout: int = 120) -> subprocess.CompletedProcess:
    return subprocess.run(a, capture_output=True, text=True, timeout=timeout)

class Sim:
    def __init__(self, device: str):
        self.udid = self._resolve(device)
        self.name = device
        out = sh("xcrun", "simctl", "list", "devices", "-j").stdout
        self.scale = 3 if "iPhone" in device else 2
        # Per-device: two sim lanes run concurrently and a single shared
        # scratch path would have each reading the other's screenshot.
        self._shot = HERE / f".step-{self.udid[:8]}.png"

    @staticmethod
    def _resolve(device: str) -> str:
        data = json.loads(sh("xcrun", "simctl", "list", "devices", "-j").stdout)
        for runtime, devs in data["devices"].items():
            for d in devs:
                if d["name"] == device and d.get("isAvailable"):
                    return d["udid"]
        raise SystemExit(f"no available simulator named {device!r}")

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
        r = sh("xcrun", "simctl", "install", self.udid, app)
        if r.returncode != 0:
            raise SystemExit(f"install failed: {r.stderr.strip()}")

    def launch(self) -> None:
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
        # the App Store sheet a test ad opens can leave an OS "Sign in to
        # Apple Account" dialog behind; Cancel is ours to press, a password
        # never is
        if self.find("Sign in to Apple Account", lines):
            c = self.find("Cancel", lines)
            if c:
                self.tap(c["x"], c["y"])

    def _tab_candidates(self, lines: list[dict]) -> dict[str, tuple[float, float]]:
        w, h = self._wh if hasattr(self, "_wh") else self.size()
        self._wh = (w, h)
        out = {}
        for l in lines:
            t = l.get("text", "").strip().lower()
            bx, by, bw, bh = l.get("box", (0, 0, 0, 0))
            cx = (bx + bw / 2) * w
            cy = (1 - (by + bh / 2)) * h
            for tab in TABS:
                # bottom bar on iPhone, left navigation rail on iPad
                if t == tab.lower() and (cy > h * 0.86 or cx < w * 0.12):
                    out[tab] = (cx, cy)
        return out

    def ensure_app(self) -> None:
        """A tapped link can hand the whole run to Safari or the App Store
        sheet; nothing may be injected into a screen we do not own. If no tab
        label is legible at the bottom, relaunch the app (state persists)."""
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
            if self.find("Sign in to Apple Account", lines):
                c = self.find("Cancel", lines)
                if c:
                    self.tap(c["x"], c["y"])
                    continue
            time.sleep(2)
        raise SystemExit("relaunched but the tab bar never became legible")

    def go_tab(self, tab: str) -> bool:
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

    def first_row(self) -> dict | None:
        """Topmost OCR line in the content band that is not chrome."""
        w, h = self._wh if hasattr(self, "_wh") else self.size()
        self._wh = (w, h)
        chrome = {t.lower() for t in TABS} | {"all", "favourites", "subscribed", "wiping soon",
                                              "force wipe", "search servers...", "search items...",
                                              "search monuments...", "9:41"}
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


GUEST_LABELS = ("Start browsing", "Continue as Guest", "Skip")


def _guest_label(sim: Sim) -> str | None:
    """The onboarding CTA, whatever it is called this month.

    The screen moved from `continue_as_guest` to `start_browsing`; the old
    string still exists in strings.xml, so grepping the resources does not
    tell you which one is on screen. Try each.
    """
    for label in GUEST_LABELS:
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

    if want("servers"):
        sim.go_tab("Servers"); sim.scroll_top(); shoot("01-servers")
    if want("server-details"):
        sim.go_tab("Servers"); sim.scroll_top()
        r = sim.first_row()
        if r: sim.tap(r["x"], r["y"]); time.sleep(3); shoot("02-server-details"); sim.back()
        else: print("  WARN no server row")
    if want("items"):
        sim.go_tab("Items"); time.sleep(2); sim.scroll_top(); shoot("03-items")
    if want("item-details"):
        sim.go_tab("Items"); sim.scroll_top()
        r = sim.first_row()
        if r: sim.tap(r["x"], r["y"]); time.sleep(3); shoot("04-item-details"); sim.back()
    if want("monuments"):
        if not sim.go_tab("Monuments"):
            print("  WARN Monuments tab unreachable"); return
        time.sleep(2); sim.scroll_top(); shoot("05-monuments")
    if want("monument-details"):
        sim.go_tab("Monuments"); sim.scroll_top()
        r = sim.first_row()
        if r: sim.tap(r["x"], r["y"]); time.sleep(3); shoot("06-monument-details"); sim.back()
    if want("farming"):
        sim.go_tab("Farming"); time.sleep(2); shoot("07-farming")
    if want("raids"):
        sim.go_tab("Raids"); time.sleep(2); shoot("08-raids")


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--device", required=True)
    ap.add_argument("--set", dest="set_name", required=True)
    ap.add_argument("--out", default="raw")
    ap.add_argument("--app", help=".app bundle to install")
    ap.add_argument("--setup", action="store_true")
    ap.add_argument("--skip-rewarded", action="store_true",
                    help="ads already suppressed; skip the rewarded remove-ads flow")
    ap.add_argument("--only")
    args = ap.parse_args()
    sim = Sim(args.device)
    out = Path(args.out) / args.set_name
    print(f"{args.device} -> {sim.udid}, set {args.set_name}")
    sim.boot(); sim.prepare()
    if args.app:
        sim.install(args.app)
    sim.launch()
    if args.setup:
        setup_fresh(sim, out, skip_rewarded=args.skip_rewarded)
    mission(sim, out, set(args.only.split(",")) if args.only else None)
    print("done")
    return 0

if __name__ == "__main__":
    sys.exit(main())
