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
import json
from pathlib import Path

PKG = "pl.cuyer.rusthub.android"
Tag_FILTER_FAB = "server_filter_fab"
SLOTS = {
    # name: (wm size WxH, density or None for native)
    "phone":       ("1080x1920", 420),
    "tablet-7in":  ("1200x1920", 240),
    "tablet-10in": ("1600x2560", 240),
}
TABS = ["Servers", "Items", "Monuments", "Raids", "Farming"]
# Endonyms as the picker shows them — stable across app languages.
ENDONYMS = ["English", "Polski", "Deutsch", "Français", "Русский",
            "Português", "Español", "Українська"]
# endonym -> locale code, so a run knows which translated strings to match
LOCALE_OF = {"English": "en", "Polski": "pl", "Deutsch": "de", "Français": "fr",
             "Русский": "ru", "Português": "pt", "Español": "es",
             "Українська": "uk"}
# Filter-sheet wording per locale, extracted from the app's own moko-resources
# by tools rather than translated here — the sheet publishes no testTags, so
# these labels are the only handle, and guessing them is how the Polish run
# silently captured an unfiltered list.
FILTER_STRINGS = json.loads(
    (Path(__file__).resolve().parent / "filter_strings.json").read_text(encoding="utf-8"))

def sh(*a: str, timeout: int = 180) -> str:
    return subprocess.run(a, capture_output=True, text=True, timeout=timeout).stdout

class Device:
    def __init__(self, avd: str, locale: str = "en"):
        self.serial = self._resolve(avd)
        self.avd = avd
        self.locale = locale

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
        """Refuse to act unless our package owns the resumed activity.

        An *empty* read is absence of evidence, not evidence of absence:
        dumpsys briefly reports no topResumedActivity mid-transition (a back
        press out of a details screen is enough), and aborting there throws
        away a whole set over a hiccup. A read naming a *different* package is
        real evidence and still refuses on the spot — the trap keeps its teeth.
        """
        for _ in range(6):
            r = self.resumed()
            if r == PKG:
                return
            if r:
                break
            time.sleep(1.0)
        else:
            r = ""

        # A stray tap can drop us on the launcher mid-mission. Losing the whole
        # set to that is worse than recovering: relaunch once and carry on. The
        # hard gate stays in save(), which still refuses to write a frame shot
        # outside the app — recovery must never be able to fake a screenshot.
        if not getattr(self, "_recovering", False):
            self._recovering = True
            try:
                print(f"  (outside the app for {what}: {r or 'unknown'} — relaunching)")
                self.launch()
            finally:
                self._recovering = False
            if self.resumed() == PKG:
                return
        raise SystemExit(
            f"REFUSED {what}: resumed activity is {r or 'unknown'}, not {PKG} (trap 6)")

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
            rid = attr("resource-id").split("/")[-1]
            # A filter object is always truthy, so `filter(...) or {""}` never
            # fell through and nodes carrying only a testTag were dropped.
            labels = {x for x in (attr("text"), attr("content-desc")) if x}
            for label in (labels or {""}):
                out.append({
                    "label": label, "rid": rid,
                    "clickable": attr("clickable") == "true",
                    "x": (x1 + x2) // 2, "y": (y1 + y2) // 2,
                    "x1": x1, "y1": y1, "x2": x2, "y2": y2,
                })
        return out

    DETAIL_ROOTS = ("server_details_root", "item_details_root",
                    "monument_details_root")

    def detail_open(self) -> bool:
        """True when a detail screen is on top.

        Replaces looking for the word "Back": that is "Do góry" in Polish and
        "Назад" in Russian, so every English-anchored check silently reported
        "no detail opened" the moment the app was captured in another language.
        """
        return any(self.find_tag(t) for t in self.DETAIL_ROOTS)

    def find_tag(self, tag: str) -> dict | None:
        """Topmost node whose testTag matches exactly.

        Every text anchor in this driver is English, which is fine until the app
        is captured in Polish and `find("Farming")` stops matching — go_home
        then backs out of the app looking for a word that is not there. The app
        already publishes stable tags (RustHubBackground sets
        testTagsAsResourceId), so navigation uses those and reads the same in
        every locale.
        """
        best = None
        for n in self.nodes():
            if n.get("rid") == tag and (best is None or n["y"] < best["y"]):
                best = n
        return best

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
        """SystemUI demo mode: 12:00, full wifi/battery, no debug icons.

        The leading `exit` is load-bearing. Demo-mode network state accumulates:
        each `network -e mobile show` adds another signal icon, so a device that
        has run this a few times renders a row of 3G glyphs across the status
        bar and every frame carries them. `exit` resets that state; `enter` then
        starts from a clean bar.
        """
        self.shell("settings", "put", "global", "sysui_demo_allowed", "1")
        for args in (["exit"],
                     ["enter"],
                     ["clock", "-e", "hhmm", "1200"],
                     ["network", "-e", "wifi", "show", "-e", "level", "4",
                      "-e", "fully", "true"],
                     ["network", "-e", "mobile", "show", "-e", "sims", "1",
                      "-e", "level", "4", "-e", "datatype", ""],
                     ["battery", "-e", "level", "100", "-e", "plugged", "false"],
                     ["notifications", "-e", "visible", "false"]):
            cmd = ["am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command"] + args
            self.shell(*cmd)
            time.sleep(0.4)
        time.sleep(1)

    def dark(self, on: bool) -> None:
        self.shell("cmd", "uimode", "night", "yes" if on else "no")
        time.sleep(2.5)

    def automation(self) -> None:
        """Raise the app's own automation flag (AutomationFlags.kt): no UMP
        form, no ads (the ads flag is cleared on purpose), no update or review
        prompts, and the raid scheduler seeds demo raids into an empty list.
        Read fresh by the app, so it must be set before launch."""
        self.shell("settings", "put", "system", "rusthub_skip_consent", "1")
        self.shell("settings", "delete", "system", "rusthub_automation_ads")

    def launch(self) -> None:
        self.shell("input", "keyevent", "3")  # HOME first: LAUNCHER intents lose to overlays
        time.sleep(1)
        self.shell("am", "start", "-n", f"{PKG}/.MainActivity")
        # A cold start after `pm clear` on a loaded host measured 13s+, and each
        # in_app() poll is itself a dumpsys that slows down under the same load.
        # This bound exists to catch a launch that never happens, not to hold the
        # app to a latency budget.
        for _ in range(90):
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

    def detail_signature(self) -> str:
        """The detail pane's title — an identity for *which entry* is shown.

        Comparing the whole pane does not work: it carries live values ("Cycle:
        ~0.93 days", "28 minutes ago") that differ between two reads of the same
        entry, so a same-entry selection looked like a change and the frame
        shipped showing the same server twice.
        """
        w, h = self.wm()
        # The app bar's own controls ("Other options", "Back") sit top-right and
        # never change, so an unfiltered top-right pick returns the same string
        # for every entry and the "did it change?" test always says no.
        skip = self.CHROME | {"other options", "back", "general info"}
        cands = [n for n in self.nodes()
                 if n["x"] > w * 0.5 and n["y"] < h * 0.35
                 and len(n["label"]) > 6
                 and n["label"].lower() not in skip]
        return min(cands, key=lambda n: n["y"])["label"] if cands else ""

    def set_language(self, endonym: str) -> bool:
        """Switch the app's language via Settings.

        The picker lists each language as its own endonym ("Polski", "Deutsch",
        "Русский"), which does not change with the current app language — so
        this works the same whichever locale we are coming from, and the driver
        never has to know the translated word for "Language".
        """
        self.go_home()
        gear = self.find_tag("settings_gear") or self.find("Settings")
        if not gear:
            print("  WARN no settings entry; language unchanged")
            return False
        self.tap(gear["x"], gear["y"])
        time.sleep(2)
        # The Language row is identified by the endonym of the *current*
        # language shown as its supporting text, so look for any known endonym
        # sitting in a row rather than for the word "Language".
        row = None
        for known in ENDONYMS:
            n = self.find(known)
            if n:
                row = n
                break
        if not row:
            print("  WARN no language row found")
            self.go_home()
            return False
        self.tap(row["x"], row["y"])
        time.sleep(2)
        target = self.find(endonym)
        if not target:
            print(f"  WARN {endonym!r} not offered in the language sheet")
            self.go_home()
            return False
        self.tap(target["x"], target["y"])
        time.sleep(3)
        self.go_home()
        time.sleep(1)
        return True

    def two_pane(self) -> bool:
        """True when the shell is showing list+detail side by side.

        Material3 calls this Expanded (>= 840dp). Below it the detail is a
        separate screen, so a "servers" frame is the list alone; above it the
        list keeps its place and the detail fills the right pane, which is why
        those two frames have to be composed differently.
        """
        w, _ = self.wm()
        density = 160
        m = re.search(r"Override density: (\d+)", self.shell("wm", "density")) \
            or re.search(r"Physical density: (\d+)", self.shell("wm", "density"))
        if m:
            density = int(m.group(1))
        return (w / (density / 160.0)) >= 840

    def filter_official(self) -> bool:
        """Restrict the server list to official servers.

        Unfiltered, the feed is whatever BattleMetrics ranked highest that
        minute — `localhost`, `ServerName`, `My Server Name`, half of it
        non-English. Official servers are the recognisable ones (Rustafied,
        Rusty Moose, Rustoria) and they carry header images, which is what
        makes the detail pane worth showing.
        """
        words = FILTER_STRINGS.get(self.locale, FILTER_STRINGS["en"])
        n = None
        for _ in range(8):
            n = self.find_tag(Tag_FILTER_FAB) or self.find("Open Filters")
            if n:
                break
            time.sleep(1.5)
        if not n:
            print("  WARN could not open filters; list stays unfiltered")
            return False
        self.tap(n["x"], n["y"])
        time.sleep(1.5)
        # "Official" is not unique on screen: the detail pane has an
        # Official/True row, and in the expanded shell that pane is visible
        # behind the sheet. Anchor to the sheet's own "Server type" heading and
        # take the segmented button just below it.
        ns = self.nodes()
        heading = next((x for x in ns if x["label"] == words["server_type"]), None)
        opt = None
        if heading:
            below = [x for x in ns if x["label"] == words["official"]
                     and 0 < x["y"] - heading["y"] < 200]
            opt = min(below, key=lambda x: x["y"]) if below else None
        if not opt:
            print("  WARN no Official option under 'Server type' in the sheet")
            self.back()
            return False
        self.tap(opt["x"], opt["y"])
        time.sleep(1.0)
        # apply button is "Show <n> servers" — the count moves, the prefix does not
        show_re = re.compile(words["show_re"])
        apply = next((x for x in sorted(self.nodes(), key=lambda k: k["y"])
                      if show_re.search(x["label"])), None)
        if not apply:
            print("  WARN no apply button in the filter sheet")
            self.back()
            return False
        print(f"  filtering: {apply['label']}")
        self.tap(apply["x"], apply["y"])
        time.sleep(3.5)
        return True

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
        n = self.find_tag(f"nav_{tab.lower()}")
        if not n:
            exact = [x for x in self.nodes() if x["label"].lower() == tab.lower()]
            if not exact:
                return False
            placed = [x for x in exact if x["y1"] > h * 0.82 or x["x2"] < w * 0.22]
            n = min(placed or exact, key=lambda x: x["y"])
        self.tap(n["x"], n["y"])
        time.sleep(1.4)
        # Tab sub-stacks persist: switching to a tab can land on a detail screen
        # pushed by an earlier run. The up affordance is labelled "Back" on
        # detail screens and "Navigate up" elsewhere — matching only the latter
        # meant this never popped, so every tab opened on a stale detail screen
        # and the "list" frames were details with no search bar.
        for _ in range(4):
            if self.detail_open() or self.find("Back") or self.find("Navigate up"):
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
        cands.sort(key=lambda n: (n["y1"], n["x1"]))
        return cands[0] if cands else None

    def tagged_rows(self, item_tag: str) -> list[dict]:
        """Distinct list rows, located by the app's own item testTag.

        Text heuristics for "the first row" are locale-bound: the floor is set
        by finding the "All" chip, which is "Wszystkie" in Polish, so the row
        picker drifted onto the force-wipe header and a tap opened an ad's web
        page instead of a server.
        """
        _, h = self.wm()
        rows = sorted((n for n in self.nodes() if n.get("rid") == item_tag),
                      key=lambda n: n["y1"])
        bands: list[dict] = []
        for n in rows:
            if not bands or n["y1"] - bands[-1]["y1"] > h * 0.04:
                bands.append(n)
        return bands

    def nth_row(self, index: int, top_frac=0.22, bottom_frac=0.78) -> dict | None:
        """The index-th distinct list row, by vertical position.

        Rows are several text nodes each, so "the next row" is not the next
        node — group by a y-band before indexing, or picking 1 lands on the
        subtitle of row 0.
        """
        w, h = self.wm()
        ns = self.nodes()
        floor = h * top_frac
        for n in ns:
            if n["label"] == "All" and n["y1"] < h * 0.55:
                floor = max(floor, n["y2"] + 10)
                break
        # In the expanded shell the detail pane is on screen too, and its
        # content interleaves with the list rows by y — "Ranking 302" from the
        # right pane otherwise counts as a list row. Rows live in the list pane.
        right_edge = w * 0.45 if self.two_pane() else w
        cands = [n for n in ns
                 if n["y1"] > floor and n["y2"] < h * bottom_frac
                 and n["x"] < right_edge
                 and n["label"].lower() not in self.CHROME
                 and (n["y2"] - n["y1"]) > 30]
        cands.sort(key=lambda n: (n["y1"], n["x1"]))
        bands: list[dict] = []
        for n in cands:
            if not bands or n["y1"] - bands[-1]["y1"] > h * 0.06:
                bands.append(n)
        return bands[index] if index < len(bands) else None

    def go_home(self) -> None:
        """Back out of pushed destinations until the bottom bar is visible."""
        for _ in range(6):
            at_shell = self.find_tag("nav_servers") or self.find("Farming")
            # In the expanded shell the detail pane sits BESIDE the list, so a
            # detail root on screen is the shell, not a pushed screen; backing
            # out of it leaves the app (the 10-inch localized runs did, five
            # times, then gave up with "no bottom bar found").
            if at_shell and (self.two_pane() or not self.detail_open()):
                return
            g = self.find("Start browsing") or self.find("Continue as Guest")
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

    def ensure_list_root(tab: str, marker: str) -> bool:
        """Guarantee the tab is showing its list, not a stale detail screen.

        go_tab pops what it can see, but tab state carries across slots and a
        detail screen that slips through turns the "list" frame into a second
        copy of the detail frame — which is exactly how 01-servers and
        02-server-details ended up 57/59 identical. Check the list's own search
        bar and press back until it is there.
        """
        tag = {"Servers": "server_list", "Items": "item_list",
               "Monuments": "monument_list"}.get(tab)

        def at_root() -> bool:
            return bool((tag and dev.find_tag(tag)) or dev.find(marker))

        for _ in range(5):
            if at_root():
                return True
            dev.back()
            time.sleep(1.2)
        if not at_root():
            dev.go_tab(tab)
            time.sleep(2)
        ok = at_root()
        if not ok:
            print(f"  WARN {tab}: never reached the list root ({marker!r})")
        return ok

    ITEM_TAG = {"Servers": "server_list_item", "Items": "item_list_item",
                "Monuments": "monument_list_item"}

    def row(tab: str, index: int) -> dict | None:
        """Row `index` of the tab's list, by testTag where the app offers one."""
        tag = ITEM_TAG.get(tab)
        if tag:
            rows = dev.tagged_rows(tag)
            if rows:
                return rows[index] if index < len(rows) else None
        return dev.nth_row(index)

    def list_and_detail(tab: str, list_frame: str, list_key: str,
                        detail_frame: str, detail_key: str,
                        marker: str | None = None) -> None:
        """Shoot a tab's list frame and its detail frame.

        In the expanded (two-pane) shell the list never leaves the screen, so an
        unselected list frame is mostly an empty "Select an entry from the list
        to view its details" placeholder — which is what made these frames worth
        rejecting. Select first, and shoot the detail frame on a *different*
        entry so the two are not the same picture twice.
        """
        dev.go_tab(tab)
        time.sleep(2)
        if marker:
            ensure_list_root(tab, marker)
        dev.scroll_top()
        # scroll_top flings the list; a fling that lands as a tap opens a row and
        # the "list" frame becomes a detail screen. Re-assert after scrolling.
        if marker:
            ensure_list_root(tab, marker)
        if dev.two_pane():
            first = row(tab, 0)
            if first:
                dev.tap(first["x"], first["y"])
                time.sleep(2.5)
            else:
                print(f"  WARN no {tab} row to select")
            if want(list_key):
                shoot(list_frame)
            if want(detail_key):
                # "The next row" by index is unreliable: a row is several text
                # nodes and a two-line title can split into two bands, so index 1
                # can be the same entry. Require the detail pane's content to
                # actually change before accepting the frame.
                before = dev.detail_signature()
                for idx in range(1, 5):
                    other = row(tab, idx)
                    if not other:
                        break
                    dev.tap(other["x"], other["y"])
                    time.sleep(2.5)
                    if dev.detail_signature() != before:
                        break
                    print(f"  {tab}: row {idx} selected the same entry; trying next")
                shoot(detail_frame)
        else:
            if want(list_key):
                shoot(list_frame)
            if want(detail_key):
                # Tapping "the first row" is a guess: the topmost content node
                # can be a chip or a label that swallows the tap, and the frame
                # then duplicates the list. Confirm we actually pushed a detail
                # screen (an up-affordance appears) and try the next row if not.
                opened = False
                for idx in range(3):
                    cand = row(tab, idx)
                    if not cand:
                        break
                    dev.tap(cand["x"], cand["y"])
                    time.sleep(2.5)
                    if dev.detail_open():
                        opened = True
                        break
                    print(f"  {tab}: row {idx} did not open a detail; trying next")
                if opened:
                    shoot(detail_frame)
                    dev.back()
                else:
                    print(f"  WARN {tab}: no row opened a detail screen")

    dev.go_home()
    # ── servers ──
    if want("servers") or want("server-details"):
        dev.go_tab("Servers")
        dev.filter_official()
        list_and_detail("Servers", "01-servers", "servers",
                        "02-server-details", "server-details",
                        marker="Search servers")
    # ── items ──
    if want("items") or want("item-details"):
        list_and_detail("Items", "03-items", "items",
                        "04-item-details", "item-details",
                        marker="Search items")
    # ── monuments ──
    if want("monuments") or want("monument-details"):
        list_and_detail("Monuments", "05-monuments", "monuments",
                        "06-monument-details", "monument-details",
                        marker="Search monuments")
    # ── farming ──
    if want("farming"):
        dev.go_tab("Farming"); time.sleep(2)
        if dev.find("No clones yet"):
            for gene in ("G", "G", "Y", "Y", "H", "H"):
                ns = dev.nodes()
                w_btn = next((x for x in ns if x["label"] == "W"), None)
                if not w_btn:
                    break
                n = next((x for x in ns if x["label"] == gene
                          and abs(x["y1"] - w_btn["y1"]) < 40), None)
                if n:
                    dev.tap(n["x"], n["y"])
            time.sleep(1.5)
        # Run it: without this the lower half of the frame is dead space, and a
        # calculator that has not calculated says nothing about the feature.
        calc = dev.find("Calculate")
        if calc:
            dev.tap(calc["x"], calc["y"])
            time.sleep(2.5)
        # A phone fits the "Add clone" card OR the clone list with its quantity
        # stepper, not both. Shot at the top scroll position the stepper lands
        # half under the tab bar — visible since the stepper got its own row
        # rather than sitting on top of the gene chips. Scroll the intro card
        # off so the clone card is whole. Tablets fit it all; leave them.
        if not dev.two_pane():
            w, h = dev.wm()
            dev.swipe(w // 2, int(h * .72), w // 2, int(h * .34), 400)
            time.sleep(1.0)
        shoot("07-farming")
    # ── raids ──
    if want("raids"):
        dev.go_tab("Raids")
        # the automation seed writes three demo raids through the network
        # once the empty list has loaded; wait for the first to appear
        for _ in range(15):
            if dev.find("Rocket raid"):
                break
            time.sleep(2)
        time.sleep(1.5); shoot("08-raids")
    # ── settings + paywall ──
    if want("settings") or want("paywall"):
        w, h = dev.wm()
        # settings_gear, not the word "Settings": the gear's content-desc is
        # "Otwórz ustawienia" in Polish, so the English anchor silently skipped
        # the settings frame in every non-English locale.
        n = dev.find_tag("settings_gear") or dev.find("Settings", min_y=0)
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
    ap.add_argument("--lang", help="switch the app to this endonym before capturing")
    ap.add_argument("--skip-rewarded", action="store_true",
                    help="(kept for old invocations; ads are always suppressed by the automation flag)")
    args = ap.parse_args()

    dev = Device(args.avd, LOCALE_OF.get(args.lang or "English", "en"))
    out = Path(args.out) / args.slot
    print(f"{args.avd} -> {dev.serial}, slot {args.slot} -> {out}")
    if not args.keep_geometry:
        dev.set_slot(args.slot)
    dev.dark(not args.light)
    dev.demo_statusbar()
    dev.automation()
    dev.launch()
    if args.setup:
        # ads are suppressed by the automation flag; the rewarded flow has
        # nothing to remove and its "Remove ads" row is not on screen
        dev.setup_fresh(out, skip_rewarded=True)
    if args.lang:
        print(f"  language -> {args.lang}")
        dev.set_language(args.lang)
    only = set(args.only.split(",")) if args.only else None
    mission(dev, out, only)
    print("done")
    return 0

if __name__ == "__main__":
    sys.exit(main())
