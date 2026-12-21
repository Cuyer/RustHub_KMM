#!/usr/bin/env python3
"""Local stand-in for api.rusthub.me, used only by the store screenshot build.

The screenshot build of the app is compiled with its base URL set to this
server (http://127.0.0.1:8787/), so every screen renders the same data on
every run and on both platforms. Nothing here needs an account, App Check or
the network once fixtures/ and cdn/ are filled.

Three kinds of answer:

* Recorded: read-only public endpoints (items, item details, monuments, the
  electricity catalog, limits) are served from fixtures/recorded/, one file
  per request. With --record a missing file is fetched once from production
  and kept, so the first run fills the cache and later runs are offline.
* Authored: servers.json, filters.json, raids.json. servers.json is the top
  of the real official ranking, imported from a thedome export by
  import_servers.py (banners and maps copied into cdn/). Any
  {"$now": "+2d"} object becomes an ISO-8601 instant relative to the moment
  of the request ("+23d@19:00" pins the UTC time of day too), so relative
  labels like "in 22 days" read the same on every run. Any
  {"$i18n": {"en": ..., "pl": ...}} object becomes the text for the
  request's Accept-Language (English when that language is missing), so each
  store locale shows its own raid names.
* Synthesised: auth, the user, favourites, FCM, presence. A guest with Pro
  and a token that never expires, so no sign-in and no upsell ever shows.

Image URLs on https://cdn.rusthub.me/ are rewritten to this server's /cdn/,
which serves cdn/ (filled the same way under --record).

Every request is logged; one with no answer logs `MISS` and gets a 404, so a
missing fixture shows up in the log instead of as an empty screen.

    python3 server.py                 # offline, fixtures only
    python3 server.py --record        # fill missing fixtures from production
"""
from __future__ import annotations

import argparse
import base64
import hashlib
import json
import re
import sys
import threading
import urllib.request
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qsl, urlencode, urlsplit

HERE = Path(__file__).resolve().parent
FIXTURES = HERE / "fixtures"
RECORDED = FIXTURES / "recorded"
CDN = HERE / "cdn"

UPSTREAM = "https://api.rusthub.me/"
UPSTREAM_CDN = "https://cdn.rusthub.me/"
# Cloudflare in front of production refuses Python's default user agent.
USER_AGENT = "RustHub-screenshot-recorder/1.0"

# Public GETs that are recorded from production rather than authored.
RECORDABLE = ("items", "items/details", "items/io", "items/storage", "monuments",
              "config/limits")

GUEST = {
    # LOCAL with a confirmed email rather than ANONYMOUS: favourites, alerts and
    # the paywall rows all gate on a confirmed account, and a guest would show
    # "sign in to …" prompts in frames.
    "username": "Wanderer",
    "email": "wanderer@example.com",
    "provider": "LOCAL",
    "subscribed": True,
    "emailConfirmed": True,
    "obfuscatedId": "screenshot-guest",
    "accountDurability": "PERMANENT",
}

OFFSET = re.compile(r"([+-])((?:\d+[dhm])+)(?:@(\d{2}):(\d{2}))?$")
UNIT = re.compile(r"(\d+)([dhm])")

_lock = threading.Lock()
_raids: dict[str, list] = {}
_record = False


def log(msg: str) -> None:
    print(msg, flush=True)


def now_offset(spec: str) -> str:
    m = OFFSET.match(spec.strip())
    if not m:
        raise ValueError(f"bad $now offset {spec!r}")
    delta = timedelta()
    for n, unit in UNIT.findall(m.group(2)):
        delta += {"d": timedelta(days=int(n)), "h": timedelta(hours=int(n)),
                  "m": timedelta(minutes=int(n))}[unit]
    at = datetime.now(timezone.utc) + (delta if m.group(1) == "+" else -delta)
    if m.group(3):  # "+23d@19:00": that day, at a fixed UTC time, so clocks read the same
        at = at.replace(hour=int(m.group(3)), minute=int(m.group(4)), second=0)
    return at.replace(microsecond=0).isoformat().replace("+00:00", "Z")


def resolve(node, lang: str = "en"):
    """Replace every {"$now": "+1d"} with an instant, every {"$i18n": {...}} with lang's text."""
    if isinstance(node, dict):
        if set(node) == {"$now"}:
            return now_offset(node["$now"])
        if set(node) == {"$i18n"}:
            texts = node["$i18n"]
            return texts.get(lang, texts["en"])
        return {k: resolve(v, lang) for k, v in node.items()}
    if isinstance(node, list):
        return [resolve(v, lang) for v in node]
    return node


def language(headers) -> str:
    """Primary subtag of the first Accept-Language entry: 'pl-PL,pl;q=0.9' -> 'pl'."""
    raw = (headers.get("Accept-Language") or "en").split(",")[0].split(";")[0]
    return raw.strip().split("-")[0].lower() or "en"


def jwt() -> str:
    def seg(obj) -> str:
        raw = json.dumps(obj, separators=(",", ":")).encode()
        return base64.urlsafe_b64encode(raw).decode().rstrip("=")
    exp = int((datetime.now(timezone.utc) + timedelta(days=3650)).timestamp())
    return f"{seg({'alg': 'none', 'typ': 'JWT'})}.{seg({'sub': 'screenshot', 'exp': exp})}.mock"


def token_pair() -> dict:
    return {**GUEST, "accessToken": jwt(), "refreshToken": "mock-refresh", "created": False}


def load(name: str):
    return json.loads((FIXTURES / name).read_text(encoding="utf-8"))


def recorded_path(path: str, query: list[tuple[str, str]]) -> Path:
    canon = urlencode(sorted(query))
    key = path.replace("/", "_") + ("__" + canon if canon else "")
    if len(key) > 120:  # long search queries: keep the name readable, make it unique
        key = key[:100] + "__" + hashlib.sha1(canon.encode()).hexdigest()[:12]
    return RECORDED / f"{key}.json"


def fetch(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=60) as resp:
        return resp.read()


def recorded(path: str, query: list[tuple[str, str]]):
    target = recorded_path(path, query)
    if not target.exists():
        if not _record:
            return None
        url = UPSTREAM + path + ("?" + urlencode(query) if query else "")
        body = fetch(url)
        json.loads(body)  # refuse to keep anything that is not JSON
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(body)
        log(f"RECORDED {path} {urlencode(query)}")
    return json.loads(target.read_text(encoding="utf-8"))


def servers_page(query: dict, multi: dict) -> dict | None:
    servers = resolve(load("servers.json"))
    if "id" in query:
        wanted = int(query["id"])
        return next((s for s in servers if s["id"] == wanted), None)
    name = query.get("name", "").lower()
    if name:
        servers = [s for s in servers if name in s["name"].lower()]
    flt = query.get("filter", "").upper()
    if flt == "FAVORITES" or flt == "FAVOURITES":
        servers = [s for s in servers if s.get("is_favorite")]
    elif flt == "SUBSCRIBED":
        servers = [s for s in servers if s.get("is_subscribed")]
    for order in reversed(multi.get("order", [])):
        key = {"WIPE": "wipe", "RANKING": "ranking",
               "PLAYER_COUNT": "player_count"}.get(order.upper())
        if key:
            servers.sort(key=lambda s: s.get(key) or 0, reverse=key != "ranking")
    page = max(int(query.get("page", 0)), 0)  # the app pages from 0
    size = max(int(query.get("size", 20)), 1)
    chunk = servers[page * size: (page + 1) * size]
    return {"servers": chunk, "size": len(chunk),
            "total_pages": max(1, -(-len(servers) // size)), "total_items": len(servers)}


def raids(lang: str) -> list:
    """This language's raids. Kept in memory per language, so edits made in a run stick."""
    with _lock:
        if lang not in _raids:
            _raids[lang] = resolve(load("raids.json"), lang)
        return _raids[lang]


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):  # the default goes to stderr, noisily
        pass

    # -- plumbing ----------------------------------------------------------
    def _body(self) -> dict:
        n = int(self.headers.get("Content-Length") or 0)
        if not n:
            return {}
        try:
            return json.loads(self.rfile.read(n))
        except ValueError:
            return {}

    def _send(self, status: int, payload, content_type="application/json") -> None:
        if isinstance(payload, (bytes, bytearray)):
            data = bytes(payload)
        else:
            text = json.dumps(payload, ensure_ascii=False)
            host = self.headers.get("Host", "127.0.0.1:8787")
            text = text.replace(UPSTREAM_CDN, f"http://{host}/cdn/")
            data = text.encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def _miss(self, path: str) -> None:
        log(f"MISS {self.command} /{path}")
        self._send(404, {"error": "not_mocked", "message": f"no mock for {self.command} /{path}"})

    def _route(self) -> None:
        parts = urlsplit(self.path)
        path = parts.path.strip("/")
        pairs = parse_qsl(parts.query, keep_blank_values=True)
        query = dict(pairs)
        multi: dict[str, list[str]] = {}
        for k, v in pairs:
            multi.setdefault(k, []).append(v)
        method = self.command
        log(f"{method} /{path}{'?' + parts.query if parts.query else ''}")

        if path.startswith("cdn/"):
            return self._cdn(path[4:])
        if method == "GET" and path in RECORDABLE:
            try:
                data = recorded(path, pairs)
            except Exception as e:  # upstream down while recording
                log(f"RECORD FAILED {path}: {e}")
                data = None
            return self._send(200, data) if data is not None else self._miss(path)

        if path.startswith("auth/"):
            self._body()
            if path in ("auth/anonymous", "auth/refresh", "auth/login", "auth/register",
                        "auth/google", "auth/apple", "auth/vk", "auth/upgrade"):
                return self._send(200, token_pair())
            if path == "auth/email-exists":
                return self._send(200, {"exists": False})
            return self._send(200, {})
        if path == "me":
            return self._send(200, {**GUEST, "favourites": [], "subscriptions": []})
        if path == "servers" and method == "GET":
            data = servers_page(query, multi)
            return self._send(200, data) if data is not None else self._miss(path)
        if path == "filters/options":
            return self._send(200, load("filters.json"))
        if path == "raids":
            if method == "GET":
                return self._send(200, raids(language(self.headers)))
            if method == "POST":
                raid = self._body()
                current = raids(language(self.headers))
                with _lock:
                    current.append(raid)
                return self._send(200, {})
        if path.startswith("raids/"):
            raid_id = path.split("/", 1)[1]
            body = self._body()
            current = raids(language(self.headers))
            with _lock:
                current[:] = [r for r in current if r.get("id") != raid_id]
                if method == "PATCH" and body:
                    current.append(body)
            return self._send(200, {})
        if path.startswith(("favourites/", "subscriptions/", "fcm/", "billing/",
                            "console/favourites/")):
            self._body()
            return self._send(200, {})
        if path == "steam/presence/query":
            self._body()
            return self._send(200, {"entries": [], "stale": False, "refreshQueued": False})
        if path == "steam/players/search":
            self._body()
            return self._send(200, {"players": []})
        if path.startswith("servers/") and path.endswith("/players"):
            return self._send(200, {"players": []})
        if path == "console/tabs":
            return self._send(200, {"wiping_soon": False, "recommended": False})
        if path == "console/servers":
            return self._send(200, {"servers": [], "total_pages": 1, "total_items": 0})
        return self._miss(path)

    def _cdn(self, name: str) -> None:
        name = name.split("?", 1)[0]
        if "/" in name or name.startswith("."):
            return self._miss("cdn/" + name)
        target = CDN / name
        if not target.exists() and _record:
            try:
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(fetch(UPSTREAM_CDN + name))
                log(f"RECORDED cdn/{name}")
            except Exception as e:
                log(f"RECORD FAILED cdn/{name}: {e}")
        if not target.exists():
            return self._miss("cdn/" + name)
        kind = {"webp": "image/webp", "png": "image/png", "jpg": "image/jpeg",
                "jpeg": "image/jpeg", "svg": "image/svg+xml"}.get(target.suffix[1:], "application/octet-stream")
        self._send(200, target.read_bytes(), kind)

    def _guarded(self) -> None:
        try:
            self._route()
        except Exception as e:  # a bug here must not hang the app's request
            log(f"ERROR {self.command} {self.path}: {e!r}")
            self._send(500, {"error": "mock_error", "message": str(e)})

    do_GET = do_POST = do_PUT = do_PATCH = do_DELETE = _guarded


def main() -> int:
    global _record
    ap = argparse.ArgumentParser()
    ap.add_argument("--port", type=int, default=8787)
    ap.add_argument("--host", default="127.0.0.1")
    ap.add_argument("--record", action="store_true",
                    help="fetch missing recorded fixtures and CDN images from production")
    args = ap.parse_args()
    _record = args.record
    srv = ThreadingHTTPServer((args.host, args.port), Handler)
    log(f"mock api on http://{args.host}:{args.port}/ (record={'on' if _record else 'off'})")
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        pass
    return 0


if __name__ == "__main__":
    sys.exit(main())
