#!/usr/bin/env python3
"""Turn a thedome `servers` collection export into the mock's servers.json.

The store frames show real, popular servers: the top official ones by
ranking. The export is the backend's Mongo document shape (BattleMetrics
style `attributes`), so this maps each document to the `ServerInfoDto` JSON
the app reads from GET /servers, the way thedome's own mapping does.

Times become offsets from the export moment ({"$now": "-12d3h"}), so a frame
shot next month still says "wiped 12 days ago" and "next wipe in 22 days".
Banner and map images are copied into cdn/ and pointed at the mock, so the
capture needs no network.

    python3 import_servers.py ~/Desktop/thedome.servers.json --count 25
"""
from __future__ import annotations

import argparse
import hashlib
import json
import statistics
import sys
import urllib.request
from datetime import datetime
from pathlib import Path

HERE = Path(__file__).resolve().parent
CDN = HERE / "cdn"
OUT = HERE / "fixtures" / "servers.json"
UA = "RustHub-screenshot-recorder/1.0"

EUROPE = set("AD AL AT BA BE BG BY CH CY CZ DE DK EE ES FI FO FR GB GG GI GR HR HU IE IM IS "
             "IT JE LI LT LU LV MC MD ME MK MT NL NO PL PT RO RS RU SE SI SK SM UA VA XK".split())
AMERICA = set("AR BO BR CA CL CO CR CU DO EC GT HN JM MX NI PA PE PR PY SV US UY VE".split())
OCEANIA = set("AU NZ FJ PG NC".split())
AFRICA = set("ZA EG MA NG KE TN DZ GH".split())
MAPS = {"PROCEDURAL MAP": "PROCEDURAL", "BARREN": "BARREN", "CUSTOM MAP": "CUSTOM",
        "CRAGGY ISLAND": "CRAGGY ISLAND", "HAPPIS ISLAND": "HAPPIS ISLAND",
        "SAVAS ISLAND": "SAVAS ISLAND"}


def when(v) -> datetime | None:
    if isinstance(v, dict):
        v = v.get("$date")
    if not isinstance(v, str):
        return None
    return datetime.fromisoformat(v.replace("Z", "+00:00"))


def num(v):
    if isinstance(v, dict):
        v = v.get("$numberLong") or v.get("$numberInt")
    try:
        return int(v)
    except (TypeError, ValueError):
        return None


def offset(at: datetime | None, ref: datetime) -> dict | None:
    if at is None:
        return None
    minutes = int((at - ref).total_seconds() // 60)
    sign = "+" if minutes >= 0 else "-"
    minutes = abs(minutes)
    d, rem = divmod(minutes, 1440)
    h, m = divmod(rem, 60)
    return {"$now": f"{sign}{d}d{h}h{m}m"}


def region(country: str) -> str | None:
    if country in EUROPE:
        return "EUROPE"
    if country in AMERICA:
        return "AMERICA"
    if country in OCEANIA:
        return "OCEANIA"
    if country in AFRICA:
        return "AFRICA"
    return "ASIA" if country else None


def local_image(url: str | None) -> str | None:
    """Copy url into cdn/ once; return the cdn.rusthub.me URL the mock rewrites."""
    if not url or not url.startswith(("http://", "https://")):
        return None
    ext = Path(url.split("?")[0]).suffix.lower()
    ext = ext if ext in (".png", ".jpg", ".jpeg", ".webp") else ".png"
    name = "srv-" + hashlib.sha1(url.encode()).hexdigest()[:16] + ext
    target = CDN / name
    if not target.exists():
        try:
            req = urllib.request.Request(url, headers={"User-Agent": UA})
            with urllib.request.urlopen(req, timeout=30) as r:
                data = r.read()
            target.write_bytes(data)
        except Exception as e:
            print(f"  image failed, dropped: {url[:80]} ({e})")
            return None
    return f"https://cdn.rusthub.me/{name}"


def cycle_days(wipes: list) -> float | None:
    stamps = sorted(t for t in (when(w.get("timestamp")) for w in wipes or []) if t)
    gaps = [(b - a).total_seconds() / 86400 for a, b in zip(stamps, stamps[1:])]
    gaps = [g for g in gaps if g > 0.2]
    return round(statistics.median(gaps), 2) if gaps else None


def to_dto(doc: dict) -> dict:
    a = doc["attributes"]
    det = a.get("details") or {}
    st = det.get("rust_settings") or {}
    ref = when(a.get("updatedAt")) or datetime.now().astimezone()
    country = (a.get("country") or "").upper()
    rates = (st.get("rates") or {}).get("gather")
    wipe_type = (st.get("forceWipeType") or "").upper()
    next_wipe = offset(when(det.get("rust_next_wipe")), ref)
    return {
        "id": int(doc.get("id") or a["id"]),
        "name": a.get("name"),
        "wipe": offset(when(det.get("rust_last_wipe")), ref),
        "ranking": a.get("rank"),
        "modded": det.get("rust_type") == "modded",
        "player_count": a.get("players"),
        "server_capacity": a.get("maxPlayers"),
        "map_name": MAPS.get((det.get("map") or "").upper(), "CUSTOM"),
        "cycle": cycle_days(det.get("rust_wipes")),
        "server_flag": country or None,
        "region": region(country),
        "max_group": st.get("groupLimit"),
        "difficulty": "VANILLA" if det.get("rust_type") in ("official", "community") else None,
        "wipe_schedule": doc.get("wipeSchedule"),
        "isOfficial": bool(det.get("official")),
        "serverIp": f"{a.get('ip')}:{a.get('port')}" if a.get("ip") else None,
        "map_image": local_image((det.get("rust_maps") or {}).get("imageIconUrl")),
        "description": det.get("rust_description"),
        "status": "ONLINE" if a.get("status") == "online" else "OFFLINE",
        "wipe_type": wipe_type if wipe_type in ("MAP", "FULL", "BP") else "UNKNOWN",
        "blueprints": st.get("blueprints"),
        "kits": st.get("kits"),
        "decay": st.get("decay"),
        "upkeep": st.get("upkeep"),
        "rates": int(rates) if isinstance(rates, (int, float)) else None,
        "seed": num(det.get("rust_world_seed")),
        "map_size": det.get("rust_world_size"),
        "monuments": None,
        "average_fps": det.get("rust_fps_avg"),
        "pve": bool(det.get("pve")),
        "website": det.get("rust_url"),
        "is_premium": bool(det.get("rust_premium")),
        "map_url": None,
        "header_image": local_image(det.get("rust_headerimage")),
        "is_favorite": False,
        "is_subscribed": False,
        "next_wipe": next_wipe,
        "next_map_wipe": next_wipe,
    }


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("export", type=Path, help="thedome servers collection export (JSON array)")
    ap.add_argument("--count", type=int, default=25)
    args = ap.parse_args()
    docs = json.loads(args.export.read_text(encoding="utf-8"))
    official = [d for d in docs
                if (d.get("attributes", {}).get("details") or {}).get("official")
                and d["attributes"].get("status") == "online"
                and isinstance(d["attributes"].get("rank"), int)]
    official.sort(key=lambda d: d["attributes"]["rank"])
    CDN.mkdir(parents=True, exist_ok=True)
    servers = []
    for doc in official[: args.count]:
        servers.append(to_dto(doc))
        print(f"  #{doc['attributes']['rank']:>4} {doc['attributes']['name']}")
    # the first two are followed, the first one also alerts: the list shows the heart
    for s in servers[:2]:
        s["is_favorite"] = True
    if servers:
        servers[0]["is_subscribed"] = True
    OUT.write_text(json.dumps(servers, indent=1, ensure_ascii=False), encoding="utf-8")
    print(f"{len(servers)} servers -> {OUT}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
