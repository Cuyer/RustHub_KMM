#!/usr/bin/env python3
"""Shoot raw store frames from the screenshot build, on mock data, with speedrun.

Replaces capture_android.py / capture_ios.py for the mock pipeline: no sign-in,
no App Check, no live backend. The app is the screenshot build (debug, base URL
http://127.0.0.1:8787/), and every frame's data comes from mock/server.py.

    # Android: an emulator must be running; the APK is the screenshot build
    python3 shoot.py android --set phone --serial emulator-5554 \
        --apk ../../androidApp/build/outputs/apk/production/debug/androidApp-production-debug.apk

    # iOS: a booted simulator; the .app is the screenshot build for the simulator
    python3 shoot.py ios --set ios-phone --device "iPhone 17 Pro Max" --app path/to/iosApp.app

    --locales en,pl,de    the app languages to shoot (default: all eight)
    --only 02-electricity,03-farming    re-shoot some frames (keeps the others)
    --record              let the mock fetch fixtures it lacks from production

What it does, per locale: starts the mock (unless one already answers on :8787),
installs the app fresh, switches it to the locale, raises the automation flag
(no consent, ads, review or update prompts), forces dark mode and a clean
status bar, then runs flows/NN-*.yaml one by one into
raw/<set>/<locale>/NN-*.png. Before each flow it names the frame's screen in the
automation settings (rusthub_screen, SCREENS below): the app signs in as a guest
and opens that screen itself on launch, so a flow only launches, waits and
shoots. The app's data follows the locale too: the mock answers in the
request's language. A flow that fails, a frame that is missing, or two frames
with the same bytes fail the run. Android runs only on RustHub_Shots_*
emulators; the screen setting and the screen size are put back at the end.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shlex
import shutil
import socket
import subprocess
import sys
import time
import urllib.request
from pathlib import Path

HERE = Path(__file__).resolve().parent
FLOWS = HERE / "flows"
MOCK = HERE / "mock" / "server.py"
# Another local server may hold 8787 (a gateway, say): build the app for the same port.
PORT = int(os.environ.get("RUSTHUB_SHOTS_PORT", "8787"))

ANDROID_PKG = "pl.cuyer.rusthub.android"
# Raw geometry per Android set: a 9:16 phone screen and a 10:16 portrait tablet at
# ~1066dp wide (the expanded two-pane layout with the nav rail). compose.py puts
# each inside a device frame, so these only fix aspect and layout class.
ANDROID_GEOMETRY = {"phone": ("1080x1920", 420), "tablet": ("1600x2560", 240)}
IOS_BUNDLE = "pl.cuyer.rusthub.ios"

# Store locale -> the app's language tag with a region, so dates and numbers
# format the way that store's readers expect. Keys match captions.json and the
# app's Language.toApiValue().
LOCALES = {"en": "en-US", "pl": "pl-PL", "de": "de-DE", "fr": "fr-FR", "es": "es-ES",
           "pt": "pt-BR", "ru": "ru-RU", "uk": "uk-UA"}
# The monument frame's subject, by slug; its name in each language comes from the mock.
MONUMENT_SLUG = "launch-site"
# The item frame's subject: the Assault Rifle (rifle.ak), by Rust's own item id.
ITEM_ID = 1545779598
# The server frame's subject: the top of the mock's ranking (mock/fixtures/servers.json).
_TOP_SERVER = json.loads((HERE / "mock" / "fixtures" / "servers.json").read_text())[0]

# The screen each frame opens on, in the app's vocabulary (AutomationScreen.kt).
SCREENS = {
    "01-servers": "servers",
    "02-electricity": "electricity",
    "03-farming": "farming",
    "04-server-details": f"server/{_TOP_SERVER['id']}/{_TOP_SERVER['name']}",
    "05-item-details": f"item/{ITEM_ID}",
    "06-monument-details": f"monument/{MONUMENT_SLUG}",
    "07-raids": "raids",
    "08-items": "items",
}


def run(*cmd: str, check: bool = True, quiet: bool = False, **kw) -> str:
    if not quiet:
        print("  $", " ".join(cmd), flush=True)
    res = subprocess.run(cmd, capture_output=True, text=True, **kw)
    if check and res.returncode != 0:
        sys.exit(f"failed ({res.returncode}): {' '.join(cmd)}\n{res.stdout}\n{res.stderr}")
    return res.stdout


def mock_up() -> bool:
    with socket.socket() as s:
        s.settimeout(0.5)
        return s.connect_ex(("127.0.0.1", PORT)) == 0


def start_mock(log: Path, record: bool) -> subprocess.Popen | None:
    if mock_up():
        print(f"mock already answering on :{PORT}")
        return None
    log.parent.mkdir(parents=True, exist_ok=True)
    cmd = [sys.executable, str(MOCK), "--port", str(PORT)] + (["--record"] if record else [])
    proc = subprocess.Popen(cmd, stdout=log.open("w"), stderr=subprocess.STDOUT)
    for _ in range(50):
        if mock_up():
            print(f"mock started (log: {log})")
            return proc
        time.sleep(0.1)
    proc.kill()
    sys.exit("mock did not start")


def monument_name(locale: str) -> str:
    """MONUMENT_SLUG's name as the app shows it in locale, from the mock's catalog."""
    req = urllib.request.Request(f"http://127.0.0.1:{PORT}/monuments?language={locale}",
                                 headers={"Accept-Language": LOCALES[locale]})
    with urllib.request.urlopen(req, timeout=60) as r:
        data = json.load(r)
    for m in data.get("monuments", []):
        if m.get("slug") == MONUMENT_SLUG:
            return m["name"]
    sys.exit(f"{MONUMENT_SLUG} missing from the {locale} monuments fixture")


# -- Android -------------------------------------------------------------------

class Android:
    def __init__(self, serial: str, geometry: tuple[str, int] | None):
        self.serial = serial
        self.geometry = geometry
        self.launched_once = True  # until prepare() installs afresh
        # The run uninstalls the app, resizes the screen and turns off network
        # validation: only on the emulators made for it (RUNBOOK), never a phone.
        avd = run("adb", "-s", serial, "emu", "avd", "name", check=False, quiet=True)
        if not avd.strip().startswith("RustHub_Shots_"):
            sys.exit(f"{serial} is not a RustHub_Shots_* emulator: {avd.strip()!r}")

    def cleanup(self) -> None:
        # What would get in the way of other work on the emulator. Validation, night
        # mode and the demo status bar stay: they are the screenshot AVD's own setup.
        self.sh("settings", "delete", "system", "rusthub_screen", check=False)
        if self.geometry:
            self.sh("wm", "size", "reset", check=False)
            self.sh("wm", "density", "reset", check=False)
        run("adb", "-s", self.serial, "reverse", "--remove", f"tcp:{PORT}", check=False,
            quiet=True)

    def sh(self, *a: str, check: bool = True) -> str:
        return run("adb", "-s", self.serial, "shell", *a, check=check, quiet=True)

    def prepare(self, apk: Path, locale: str) -> None:
        if self.geometry:
            size, density = self.geometry
            self.sh("wm", "size", size)
            self.sh("wm", "density", str(density))
        run("adb", "-s", self.serial, "reverse", f"tcp:{PORT}", f"tcp:{PORT}")
        self.online()
        run("adb", "-s", self.serial, "uninstall", ANDROID_PKG, check=False)
        run("adb", "-s", self.serial, "install", "-r", "-g", str(apk))
        self.launched_once = False
        self.set_locale(locale)
        # The app's own automation flag (AutomationFlags.kt): no UMP form, no ads,
        # no review or update prompt. Read fresh by the app, so set before launch.
        self.sh("settings", "put", "system", "rusthub_skip_consent", "1")
        self.sh("settings", "delete", "system", "rusthub_automation_ads", check=False)
        self.sh("cmd", "uimode", "night", "yes")
        self.demo_statusbar()

    def online(self) -> None:
        # The app takes a network for up only once Android has validated it
        # (ConnectivityObserver). Behind a TLS-inspecting proxy the validation probe
        # fails, the app goes offline and shows its cache: no monument details, an
        # offline banner. Turned off, the probe marks every network validated.
        if self.sh("settings", "get", "global", "captive_portal_mode").strip() != "0":
            self.sh("settings", "put", "global", "captive_portal_mode", "0")
            for radio in ("wifi", "data"):
                self.sh("svc", radio, "disable")
            time.sleep(2)
            for radio in ("wifi", "data"):
                self.sh("svc", radio, "enable")
        for _ in range(30):
            caps = re.findall(r"NetworkAgentInfo.*?Capabilities: ([A-Z_&]+)",
                              self.sh("dumpsys", "connectivity"))
            if any("VALIDATED" in c.split("&") for c in caps):
                return
            time.sleep(1)
        sys.exit(f"{self.serial}: no validated network")

    def set_locale(self, locale: str) -> None:
        # The per-app language, as the app's own picker sets it (AppCompatDelegate
        # reads it back from the system on Android 13+). The app's first launch after
        # install clears a language set before it (AppCompat's autoStoreLocales sync
        # pushes its empty store to the framework, once), so launch once, then clear
        # what that launch stored (a guest, catalogues synced in the system language:
        # monuments would not sync again in the frame's language), then set it.
        if not self.launched_once:
            # am, not monkey: monkey exits 251 on images without physical keys.
            self.sh("am", "start", "-W", "-n", f"{ANDROID_PKG}/.MainActivity")
            time.sleep(4)
            self.sh("am", "force-stop", ANDROID_PKG)
            self.sh("pm", "clear", ANDROID_PKG)
            # pm clear takes back what install -g granted.
            self.sh("pm", "grant", ANDROID_PKG, "android.permission.POST_NOTIFICATIONS")
            self.launched_once = True
        tag = LOCALES[locale]
        self.sh("cmd", "locale", "set-app-locales", ANDROID_PKG, "--locales", tag)
        got = self.sh("cmd", "locale", "get-app-locales", ANDROID_PKG)
        if f"[{tag}]" not in got:
            sys.exit(f"app language not set to {tag}: {got.strip()}")

    def set_screen(self, screen: str) -> None:
        # Quoted: adb shell hands the line to the device's shell, and a server
        # name has spaces.
        self.sh("settings", "put", "system", "rusthub_screen", shlex.quote(screen))
        if self.sh("settings", "get", "system", "rusthub_screen").strip() != screen:
            sys.exit(f"rusthub_screen not set to {screen!r}")

    def demo_statusbar(self) -> None:
        # `exit` first: demo-mode network state accumulates across runs.
        self.sh("settings", "put", "global", "sysui_demo_allowed", "1")
        for args in (["exit"], ["enter"], ["clock", "-e", "hhmm", "1200"],
                     ["network", "-e", "wifi", "show", "-e", "level", "4",
                      "-e", "fully", "true"],
                     ["network", "-e", "mobile", "hide"],
                     ["battery", "-e", "level", "100", "-e", "plugged", "false"],
                     ["notifications", "-e", "visible", "false"]):
            self.sh("am", "broadcast", "-a", "com.android.systemui.demo",
                    "-e", "command", *args)
            time.sleep(0.3)

    def speedrun_args(self) -> list[str]:
        return ["--device", self.serial, "--platform", "android"]

    def env(self) -> dict[str, str]:
        return {"APP_ID": ANDROID_PKG}


# -- iOS -----------------------------------------------------------------------

class Ios:
    def __init__(self, device: str):
        self.udid = self._resolve(device)
        self._system_english()

    def _system_english(self) -> None:
        """speedrun allows the notification sheet (launchApp permissions in _start.yaml)
        by its English text, so the simulator itself runs in English; each frame's
        language is the app's own setting (set_locale). A change needs a reboot."""
        spawn = ["xcrun", "simctl", "spawn", self.udid, "defaults"]
        # A simulator that never had a language set has no AppleLanguages: not English.
        got = run(*spawn, "read", "-g", "AppleLanguages", check=False, quiet=True)
        if got.split()[1:2] == ['"en-US"']:
            return
        print("setting the simulator's system language to en-US (reboots it)")
        run(*spawn, "write", "-g", "AppleLanguages", "-array", "en-US")
        run(*spawn, "write", "-g", "AppleLocale", "-string", "en_US")
        run("xcrun", "simctl", "shutdown", self.udid)
        run("xcrun", "simctl", "boot", self.udid)
        run("xcrun", "simctl", "bootstatus", self.udid, "-b", quiet=True)

    @staticmethod
    def _resolve(device: str) -> str:
        out = run("xcrun", "simctl", "list", "devices", "booted", quiet=True)
        for line in out.splitlines():
            line = line.strip()
            if line.startswith(device + " (") or f"({device})" in line:
                return line.split("(")[-2].split(")")[0]
        sys.exit(f"no booted simulator named {device!r}")

    def prepare(self, app: Path, locale: str) -> None:
        run("xcrun", "simctl", "uninstall", self.udid, IOS_BUNDLE, check=False)
        run("xcrun", "simctl", "install", self.udid, str(app))
        self.set_locale(locale)
        run("xcrun", "simctl", "spawn", self.udid, "defaults", "write", IOS_BUNDLE,
            "rusthub_skip_consent", "-bool", "YES")
        run("xcrun", "simctl", "spawn", self.udid, "defaults", "write", IOS_BUNDLE,
            "rusthub_automation_ads", "-bool", "NO")
        run("xcrun", "simctl", "ui", self.udid, "appearance", "dark")
        run("xcrun", "simctl", "status_bar", self.udid, "override", "--time", "9:41",
            "--dataNetwork", "wifi", "--wifiMode", "active", "--wifiBars", "3",
            "--cellularMode", "active", "--cellularBars", "4", "--batteryState", "charged",
            "--batteryLevel", "100")

    def set_locale(self, locale: str) -> None:
        # RustHubLanguage is what the app's picker writes (LanguageUtil.ios.kt);
        # AppleLanguages/AppleLocale make dates and system text follow it.
        tag = LOCALES[locale]
        for args in (["RustHubLanguage", "-string", locale],
                     ["AppleLanguages", "-array", tag],
                     ["AppleLocale", "-string", tag.replace("-", "_")]):
            run("xcrun", "simctl", "spawn", self.udid, "defaults", "write", IOS_BUNDLE, *args,
                quiet=True)

    def set_screen(self, screen: str) -> None:
        run("xcrun", "simctl", "spawn", self.udid, "defaults", "write", IOS_BUNDLE,
            "rusthub_screen", "-string", screen, quiet=True)

    def cleanup(self) -> None:
        run("xcrun", "simctl", "spawn", self.udid, "defaults", "delete", IOS_BUNDLE,
            "rusthub_screen", check=False, quiet=True)

    def speedrun_args(self) -> list[str]:
        return ["--device", self.udid, "--platform", "ios"]

    def env(self) -> dict[str, str]:
        return {"APP_ID": IOS_BUNDLE}


# -- run -----------------------------------------------------------------------

def flows(only: set[str] | None) -> list[Path]:
    found = sorted(p for p in FLOWS.glob("[0-9][0-9]-*.yaml"))
    if only:
        found = [p for p in found if p.stem in only]
    if not found:
        sys.exit("no flows selected")
    return found


def shoot(target, out: Path, selected: list[Path], extra_env: dict[str, str]) -> None:
    out.mkdir(parents=True, exist_ok=True)
    debug = out / "_debug"
    env = {**target.env(), **extra_env}
    failed = []
    for flow in selected:
        frame = out / f"{flow.stem}.png"
        frame.unlink(missing_ok=True)
        if flow.stem not in SCREENS:
            sys.exit(f"{flow.stem}: no screen in SCREENS")
        target.set_screen(SCREENS[flow.stem])
        # takeScreenshot names are relative: speedrun writes them under --test-output-dir.
        cmd = ["speedrun", "test", "--plain", *target.speedrun_args(),
               "--test-output-dir", str(out), "--debug-output", str(debug / flow.stem)]
        for k, v in env.items():
            cmd += ["-e", f"{k}={v}"]
        cmd.append(str(flow))
        print(f"\n== {flow.stem}", flush=True)
        res = subprocess.run(cmd, text=True)
        collect(out, flow.stem)
        if res.returncode != 0 or not frame.exists():
            failed.append(flow.stem)
    if failed:
        sys.exit(f"\nFAILED: {', '.join(failed)} (debug output in {debug})")


def collect(out: Path, stem: str) -> None:
    """Move speedrun's <run stamp>/<flow>/takeScreenshot/<stem>.png to out/<stem>.png."""
    for run_dir in sorted(p for p in out.iterdir() if p.is_dir() and p.name[:2] == "20"):
        shot = run_dir / stem / "takeScreenshot" / f"{stem}.png"
        if shot.exists():
            shot.replace(out / f"{stem}.png")
        shutil.rmtree(run_dir)


def check_duplicates(out: Path) -> None:
    seen: dict[str, str] = {}
    dupes = []
    for png in sorted(out.glob("[0-9][0-9]-*.png")):
        digest = hashlib.md5(png.read_bytes()).hexdigest()
        if digest in seen:
            dupes.append(f"{png.name} == {seen[digest]}")
        seen[digest] = png.name
    if dupes:
        sys.exit("DUPLICATE frames (same screen shot twice): " + "; ".join(dupes))


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("platform", choices=("android", "ios"))
    ap.add_argument("--set", required=True, help="raw/<set>/, e.g. phone, tablet, ios-phone")
    ap.add_argument("--serial", help="Android: adb serial of the running emulator")
    ap.add_argument("--apk", type=Path, help="Android: the screenshot build APK")
    ap.add_argument("--device", help="iOS: booted simulator name or UDID")
    ap.add_argument("--app", type=Path, help="iOS: the screenshot build .app")
    ap.add_argument("--out", type=Path, default=HERE / "raw")
    ap.add_argument("--only", help="comma-separated flow names, e.g. 02-electricity")
    ap.add_argument("--locales", default=",".join(LOCALES),
                    help=f"comma-separated, from {','.join(LOCALES)} (default: all)")
    ap.add_argument("--record", action="store_true",
                    help="mock fetches missing fixtures from production (needs network)")
    ap.add_argument("--no-install", action="store_true",
                    help="keep the installed app and its data (re-shoot without a fresh start)")
    args = ap.parse_args()

    if args.platform == "android":
        if not args.serial or (not args.apk and not args.no_install):
            ap.error("android needs --serial and --apk")
        target = Android(args.serial, ANDROID_GEOMETRY.get(args.set))
        artefact = args.apk
    else:
        if not args.device or (not args.app and not args.no_install):
            ap.error("ios needs --device and --app")
        target = Ios(args.device)
        artefact = args.app

    locales = [x.strip() for x in args.locales.split(",") if x.strip()]
    unknown = [x for x in locales if x not in LOCALES]
    if unknown:
        ap.error(f"unknown locale(s): {', '.join(unknown)}")
    only = set(args.only.split(",")) if args.only else None
    selected = flows(only)
    root = args.out / args.set
    mock = start_mock(root / "_mock.log", args.record)
    try:
        for locale in locales:
            print(f"\n#### {args.set} / {locale}", flush=True)
            out = root / locale
            # Fresh per locale: the seeded plan takes its name from the language
            # the app first runs in.
            if args.no_install:
                target.set_locale(locale)
            else:
                target.prepare(artefact, locale)
            shoot(target, out, selected, {"MONUMENT": monument_name(locale)})
            check_duplicates(out)
    finally:
        target.cleanup()
        if mock:
            mock.terminate()
    print(f"\nraw frames in {root}/<locale>/")
    return 0


if __name__ == "__main__":
    sys.exit(main())
