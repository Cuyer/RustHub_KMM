"""Drafting calculator for the short listing fields.

The LIVE strings are the fences in ../LISTING.md and ../APP_STORE_LISTING.md —
this file never carries them. It exists for drafting: measure a candidate
before it goes into a canonical doc, and check an Apple keyword-field variant
for byte count and repeats. `build.py` is the authority on what ships.

    python3 store/copy/fields.py
"""

import re


def n(s: str) -> int:
    return len(s)


def b(s: str) -> int:
    return len(s.encode())


print("== PLAY TITLE (30) ==")
for t in [
    "RustHub: Rust Mobile Companion",   # live
    "RustHub: Rust Server Companion",   # alternate
]:
    print(f"  {n(t):>3}  {t}")

print("\n== PLAY SHORT DESCRIPTION (80) ==")
for s in [
    "Rust server browser & wipe alerts: maps, items, monuments, raid calculator.",
    "Your mobile Rust companion: find servers, track wipes, craft & raid smarter!",
    "Servers, wipes, raids, items, monuments and genes — the Rust companion app.",
]:
    print(f"  {n(s):>3}  {s}")

print("\n== APPLE NAME (30) / SUBTITLE (30) ==")
for t in [
    "RustHub: Rust Mobile Companion",
    "Wipe alerts & raid calculator",
    "Wipes, raids, items and maps",
    "Track wipes, plan the raid",
]:
    print(f"  {n(t):>3}  {t}")

print("\n== APPLE KEYWORDS (100 bytes) ==")
NAME_SUB = "rusthub rust mobile companion wipe alerts raid calculator".split()
for kw in [
    "map,item,monument,craft,recycle,gene,farm,tracker,schedule,loot,puzzle,scrap,browser,cctv,server,bp",
]:
    terms = kw.split(",")
    dupes = [k for k in terms if k in NAME_SUB]
    print(f"  {b(kw):>3} bytes / {len(terms)} terms")
    print(f"  {kw}")
    print("  repeats against name+subtitle:", dupes or "none")

print("\n== APPLE PROMOTIONAL TEXT (170) ==")
for p in [
    "A fresh wipe is a fresh start. Your favourite servers, wipe alerts, raid plans and the item database, one tap away when the queue pops.",
]:
    print(f"  {n(p):>3}  {p}")
