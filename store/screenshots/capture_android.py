#!/usr/bin/env python3
"""RustHub store screenshot driver — Android emulators.

Ported from the Scrubline harness (~/dev/Space/mobile/store/screenshots) with
its RUNBOOK traps baked in as refusals rather than advice:

  * the device is resolved by `ro.boot.qemu.avd_name`, never "first emulator"
  * nothing is tapped, swiped or shot unless our package owns the resumed
    activity; a frame taken outside the app is prefixed NOT-IN-APP-- and the
    run exits non-zero
  * `uiautomator dump` waits for idle and lists tick every second, so dumps
    retry with --compressed, and the stale-file trap (a previous dump read
    back) is closed by deleting the remote file first
  * nodes are matched on BOTH text= and content-desc= (chips and icon rows
    carry only the description)
  * a cold start is not a duration: we wait for ResumedActivity to name us

Usage:
  python3 capture_android.py --avd Pixel_9_Pro  --slot phone       --out raw
  python3 capture_android.py --avd Pixel_Tablet --slot tablet-7in  --out raw
  python3 capture_android.py --avd Pixel_Tablet --slot tablet-10in --out raw
  ... --only servers,items     re-shoot a subset without the preamble
"""
from __future__ import annotations

import argparse
import re
import subprocess
import sys
import time
from pathlib import Path

PKG = "pl.cuyer.rusthub.android"
SLOTS = {
    # name: (wm size WxH, density or None for native)
    "phone":       ("1080x1920", 420),
    "tablet-7in":  ("1200x1920", 240),
    "tablet-10in": ("1600x2560", 320),
}
TABS = ["Servers", "Items", "Monuments", "Raids", "Farming"]

def sh(*a: str, timeout: int = 180) -> str:
    return subprocess.run(a, capture_output=True, text=True, timeout=timeout).stdout

class Device:
    def __init__(self, avd: str):
        self.serial = self._resolve(avd)
        self.avd = avd

    @staticmethod
    def _resolve(avd: str) -> str:
        for line in sh("adb", "devices").splitlines()[1:]:
            if "\tdevice" not in line:
                continue
            serial = line.split("\t")[0]
            name = sh("adb", "-s", serial, "shell", "getprop", "ro.boot.qemu.avd_name").strip()
            if name == avd:
                return serial
        raise SystemExit(f"no running emulator is {avd} (trap 4: a serial is a port, not an identity)")

    def shell(self, *a: str, timeout: int = 180) -> str:
        return sh("adb", "-s", self.serial, "shell", *a, timeout=timeout)

    def resumed(self) -> str:
        out = self.shell("dumpsys", "activity", "activities")
        m = re.search(r"topResumedActivity=ActivityRecord\{\S+ \S+ (\S+)/", out)
        return m.group(1) if m else ""

    def in_app(self) -> bool:
        return self.resumed() == PKG

    def require_app(self, what: str) -> None:
        r = self.resumed()
        if r != PKG:
            raise SystemExit(f"REFUSED {what}: resumed activity is {r or 'unknown'}, not {PKG} (trap 6)")

    def tap(self, x: int, y: int) -> None:
        self.require_app(f"tap {x},{y}")
        self.shell("input", "tap", str(x), str(y))
        time.sleep(1.6)

    def swipe(self, x1, y1, x2, y2, ms=350) -> None:
        self.require_app("swipe")
        self.shell("input", "swipe", str(x1), str(y1), str(x2), str(y2), str(ms))
        time.sleep(1.2)

    def back(self) -> None:
        self.require_app("back")
        self.shell("input", "keyevent", "4")
        time.sleep(1.4)

    def dump(self) -> str:
        """uiautomator dump with the stale-file and busy-UI traps closed."""
        for attempt in range(4):
            self.shell("rm", "-f", "/sdcard/u.xml")
            self.shell("uiautomator", "dump", "--compressed", "/sdcard/u.xml", timeout=120)
            xml = self.shell("cat", "/sdcard/u.xml", timeout=60)
            if "<hierarchy" in xml:
                return xml
            time.sleep(1.0)
        return ""

    def nodes(self) -> list[dict]:
        """Every node with its text AND content-desc (trap 12c) and bounds."""
        xml = self.dump()
        out = []
        for m in re.finditer(r"<node[^>]*>", xml):
            tag = m.group(0)
            def attr(name):
                mm = re.search(name + r'="([^"]*)"', tag)
                return mm.group(1) if mm else ""
            b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
            if not b:
                continue
            x1, y1, x2, y2 = map(int, b.groups())
            for label in filter(None, {attr("text"), attr("content-desc")}):
                out.append({
                    "label": label, "clickable": attr("clickable") == "true",
                    "x": (x1 + x2) // 2, "y": (y1 + y2) // 2,
                    "x1": x1, "y1": y1, "x2": x2, "y2": y2,
                })
        return out

    def find(self, needle: str, clickable_only=False, min_y=0) -> dict | None:
        needle = needle.lower()
        best = None
        for n in self.nodes():
            if needle in n["label"].lower() and n["y1"] >= min_y:
                if clickable_only and not n["clickable"]:
                    continue
                if best is None or n["y"] < best["y"]:
                    best = n
        return best

    def tap_text(self, needle: str, scrolls: int = 3, min_y: int = 0) -> bool:
        w, h = self.wm()
        for _ in range(scrolls + 1):
            n = self.find(needle, min_y=min_y)
            if n and n["y"] > h * 0.78:
                # A row in the gesture-bar band swallows its tap; nudge it up
                # into the middle of the screen and re-find before tapping.
                self.swipe(w // 2, int(h * .65), w // 2, int(h * .40), 400)
                n = self.find(needle, min_y=min_y)
            if n:
                self.tap(n["x"], n["y"])
                return True
            self.swipe(w // 2, int(h * .70), w // 2, int(h * .35))
        return False

    def settle(self) -> None:
        """Close anything the app floats over a screen on its own schedule —
        today that is the in-app review ask ("Enjoying RustHub?"), which sat
        squarely over the first server-details frame."""
        n = self.find("No, thanks")
        if n:
            self.tap(n["x"], n["y"])
            time.sleep(1.0)
        # a stray tap can open the search overlay with the IME up; back out
        for _ in range(2):
            if "mInputShown=true" not in self.shell("dumpsys", "input_method"):
                break
            self.require_app("dismiss IME")
            self.shell("input", "keyevent", "4")
            time.sleep(1.2)

    def setup_fresh(self, out: Path | None = None, skip_rewarded: bool = False) -> None:
        """Fresh-install preamble: onboarding -> guest, the UMP consent form,
        and the rewarded remove-ads flow so no test banner sits in a frame."""
        # onboarding: continue as guest (cold start renders late; poll)
        n = None
        for _ in range(15):
            n = (self.find("Start browsing") or self.find("Continue as Guest")
                 or self.find("Skip"))
            if n:
                break
            time.sleep(2)
        if n:
            if out is not None:
                self.save(out, "00-onboarding")
            self.tap(n["x"], n["y"]); time.sleep(3)
        # UMP consent form (Poland = EEA): prefer the plain consent button
        for _ in range(3):
            n = self.find("Consent") or self.find("Zgoda")
            if n:
                self.tap(n["x"], n["y"]); time.sleep(3)
            else:
                break
        if skip_rewarded:
            print("  skipping rewarded remove-ads (ads suppressed)")
            return
        # rewarded remove-ads: the chrome row above the banner
        n = self.find("Remove ads")
        if not n:
            time.sleep(5); n = self.find("Remove ads")
        if not n:
            print("  WARN no Remove ads row (no banner yet?) — frames may carry a test ad")
            return
        self.tap(n["x"], n["y"]); time.sleep(2)
        n = self.find("Watch ad") or self.find("Watch")
        if not n:
            print("  WARN remove-ads dialog did not offer Watch ad"); return
        self.tap(n["x"], n["y"])
        print("  watching rewarded ad...")
        w, h = self.wm()
        deadline = time.time() + 150
        rewarded = False
        while time.time() < deadline:
            time.sleep(4)
            g = self.find("Got it")     # system fullscreen toast over the ad
            if g:
                self.tap(g["x"], g["y"]); continue
            if self.find("Reward granted"):
                rewarded = True
            if self.find("Farming"):    # back on the home shell
                break
            if rewarded or time.time() > deadline - 60:
                # end card: unlabeled X in a top corner; walk the corners
                for cx, cy in ((w - 44, 88), (w - 44, 44), (44, 88), (44, 44)):
                    self.shell("input", "tap", str(cx), str(cy)); time.sleep(2.5)
                    if self.find("Farming"):
                        break
        state = self.find("hidden")
        print(f"  ads: {'hidden' if not self.find(chr(82)+'emove ads') else 'STILL SHOWING'}"
              + (f" ({state['label']!r})" if state else ""))

    def wm(self) -> tuple[int, int]:
        out = self.shell("wm", "size")
        m = re.search(r"Override size: (\d+)x(\d+)", out) or re.search(r"Physical size: (\d+)x(\d+)", out)
        return (int(m.group(1)), int(m.group(2)))

    def set_slot(self, slot: str) -> None:
        size, density = SLOTS[slot]
        self.shell("wm", "size", size)
        if density:
            self.shell("wm", "density", str(density))
        time.sleep(2)

    def demo_statusbar(self) -> None:
        """SystemUI demo mode: 12:00, full wifi/battery, no debug icons."""
        self.shell("settings", "put", "global", "sysui_demo_allowed", "1")
        for args in (["enter"],
                     ["clock", "-e", "hhmm", "1200"],
                     ["network", "-e", "wifi", "show", "-e", "level", "4", "-e", "fully", "true"],
                     ["network", "-e", "mobile", "show", "-e", "level", "4", "-e", "datatype", "false"],
                     ["battery", "-e", "level", "100", "-e", "plugged", "false"],
                     ["notifications", "-e", "visible", "false"]):
            cmd = ["am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command"] + args
            self.shell(*cmd)
        time.sleep(1)

    def dark(self, on: bool) -> None:
        self.shell("cmd", "uimode", "night", "yes" if on else "no")
        time.sleep(2.5)

    def launch(self) -> None:
        self.shell("input", "keyevent", "3")  # HOME first: LAUNCHER intents lose to overlays
        time.sleep(1)
        self.shell("am", "start", "-n", f"{PKG}/.MainActivity")
        for _ in range(30):
            if self.in_app():
                time.sleep(2)
                return
            time.sleep(1)
        raise SystemExit("app never became the resumed activity (trap 7)")

    def save(self, out: Path, name: str) -> Path:
        out.mkdir(parents=True, exist_ok=True)
        ok = self.in_app()
        fname = (name if ok else f"NOT-IN-APP--{name}") + ".png"
        p = out / fname
        raw = subprocess.run(["adb", "-s", self.serial, "exec-out", "screencap", "-p"],
                             capture_output=True, timeout=30).stdout
        p.write_bytes(raw)
        import hashlib
        digest = hashlib.md5(raw).hexdigest()
        dup = digest == getattr(self, "_last_digest", None)
        self._last_digest = digest
        print(f"  saved {p.name} ({len(raw)//1024} KB)" + ("  DUPLICATE OF PREVIOUS FRAME" if dup else ""))
        if not ok:
            raise SystemExit(f"frame shot outside the app: {p}")
        return p

    def scroll_top(self) -> None:
        w, h = self.wm()
        for _ in range(4):
            self.swipe(w // 2, int(h * .30), w // 2, int(h * .80), 250)

    def go_tab(self, tab: str) -> bool:
        """Tap a top-level destination. The shell is a bottom bar on phones and
        a navigation RAIL on tablets, and a substring match is a trap: the
        Servers tab loses a topmost-first substring match to "Search servers…"
        and the run taps the search bar instead. Exact label only, preferring
        nodes that sit where the bar or the rail actually is."""
        w, h = self.wm()
        exact = [n for n in self.nodes() if n["label"].lower() == tab.lower()]
        if not exact:
            return False
        placed = [n for n in exact if n["y1"] > h * 0.82 or n["x2"] < w * 0.22]
        n = min(placed or exact, key=lambda n: n["y"])
        self.tap(n["x"], n["y"])
        time.sleep(1.4)
        # tab sub-stacks persist: switching to a tab can land on a detail
        # screen pushed by an earlier run — pop to the tab's root
        for _ in range(3):
            if self.find("Navigate up"):
                self.back()
            else:
                break
        return True

    CHROME = {"servers", "items", "monuments", "raids", "farming", "settings",
              "search", "filters", "navigate up", "logout button", "more options"}

    def first_row(self, top_frac=0.22, bottom_frac=0.78) -> dict | None:
        """Topmost content node in the list area. Compose's compressed dump
        does not mark rows clickable (the whole card merges into text nodes),
        so we tap the first non-chrome label instead. Every list screen opens
        with a filter-chip row whose first chip is "All"; content begins below
        it — tapping the chip re-filters and pushes nothing, which is how one
        run walked back out of the app from the home shell."""
        w, h = self.wm()
        ns = self.nodes()
        floor = h * top_frac
        for n in ns:
            if n["label"] == "All" and n["y1"] < h * 0.55:
                floor = max(floor, n["y2"] + 10)
                break
        cands = [n for n in ns
                 if n["y1"] > floor and n["y2"] < h * bottom_frac
                 and n["label"].lower() not in self.CHROME
                 and (n["y2"] - n["y1"]) > 30]
        return min(cands, key=lambda n: (n["y1"], n["x1"])) if cands else None

    def go_home(self) -> None:
        """Back out of pushed destinations until the bottom bar is visible."""
        for _ in range(5):
            if self.find("Farming"):
                return
            g = self.find("Continue as Guest")
            if g:
                self.tap(g["x"], g["y"]); time.sleep(3); continue
            self.back()
        raise SystemExit("could not reach the home shell (no bottom bar found)")


def mission(dev: Device, out: Path, only: set[str] | None) -> None:
    def want(name: str) -> bool:
        return only is None or name in only

    def shoot(name: str) -> None:
        time.sleep(1.0)
        dev.settle()
        dev.save(out, name)

    dev.go_home()
    # ── servers ──
    if want("servers"):
        dev.go_tab("Servers"); dev.scroll_top(); shoot("01-servers")
    if want("server-details"):
        dev.go_tab("Servers"); dev.scroll_top()
        row = dev.first_row()
        if row:
            dev.tap(row["x"], row["y"]); time.sleep(2.5); shoot("02-server-details"); dev.back()
        else:
            print("  WARN no server row found")
    # ── items ──
    if want("items"):
        dev.go_tab("Items"); time.sleep(2); dev.scroll_top(); shoot("03-items")
    if want("item-details"):
        dev.go_tab("Items"); dev.scroll_top()
        row = dev.first_row()
        if row:
            dev.tap(row["x"], row["y"]); time.sleep(2.5); shoot("04-item-details"); dev.back()
        else:
            print("  WARN no item row found")
    # ── monuments ──
    if want("monuments"):
        dev.go_tab("Monuments"); time.sleep(2); dev.scroll_top(); shoot("05-monuments")
    if want("monument-details"):
        dev.go_tab("Monuments"); dev.scroll_top()
        row = dev.first_row()
        if row:
            dev.tap(row["x"], row["y"]); time.sleep(2.5); shoot("06-monument-details"); dev.back()
        else:
            print("  WARN no monument row found")
    # ── farming ──
    if want("farming"):
        dev.go_tab("Farming"); time.sleep(2)
        # a populated calculator beats "No clones yet": the gene keypad is
        # tappable, six genes make a clone
        if dev.find("No clones yet"):
            for gene in ("G", "G", "Y", "Y", "H", "H"):
                ns = dev.nodes()
                w_btn = next((x for x in ns if x["label"] == "W"), None)
                if not w_btn:
                    break
                # the keypad row is where W sits; a filled slot also says "G"
                n = next((x for x in ns if x["label"] == gene
                          and abs(x["y1"] - w_btn["y1"]) < 40), None)
                if n:
                    dev.tap(n["x"], n["y"])
            time.sleep(1.5)
        shoot("07-farming")
    # ── raids ──
    if want("raids"):
        dev.go_tab("Raids"); time.sleep(2); shoot("08-raids")
    # ── settings + paywall ──
    if want("settings") or want("paywall"):
        w, h = dev.wm()
        n = dev.find("Settings", min_y=0)
        if n:
            dev.tap(n["x"], n["y"]); time.sleep(2)
            if want("settings"):
                shoot("09-settings")
            if want("paywall"):
                if dev.tap_text("Subscription", scrolls=2):
                    time.sleep(3.0); shoot("10-paywall"); dev.back()
                else:
                    print("  WARN no Subscription row found in settings")


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--avd", required=True)
    ap.add_argument("--slot", required=True, choices=SLOTS)
    ap.add_argument("--out", default="raw")
    ap.add_argument("--only")
    ap.add_argument("--light", action="store_true", help="capture light theme (default dark)")
    ap.add_argument("--keep-geometry", action="store_true")
    ap.add_argument("--setup", action="store_true", help="fresh install: guest + consent + remove-ads")
    ap.add_argument("--skip-rewarded", action="store_true",
                    help="ads already suppressed; skip the rewarded remove-ads flow")
    args = ap.parse_args()

    dev = Device(args.avd)
    out = Path(args.out) / args.slot
    print(f"{args.avd} -> {dev.serial}, slot {args.slot} -> {out}")
    if not args.keep_geometry:
        dev.set_slot(args.slot)
    dev.dark(not args.light)
    dev.demo_statusbar()
    dev.launch()
    if args.setup:
        dev.setup_fresh(out, skip_rewarded=args.skip_rewarded)
    only = set(args.only.split(",")) if args.only else None
    mission(dev, out, only)
    print("done")
    return 0

if __name__ == "__main__":
    sys.exit(main())
