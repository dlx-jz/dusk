#!/usr/bin/env python3
"""Picks which widgets the current page shows (Super+P). The choice is kept in ~/.config/dusk/pages.json."""
import json, os, subprocess
from dusk_common import PAGES_FILE, PRESETS, hypr, pages
ws = hypr("activeworkspace"); ws = str(ws["id"]) if isinstance(ws, dict) and "id" in ws else "1"
now, names = pages().get(ws, "home"), list(PRESETS)
r = subprocess.run(["rofi", "-dmenu", "-i", "-p", "Page", "-format", "i", "-selected-row", str(names.index(now) if now in names else 0), "-theme-str",
                    f'window{{width:420px;}} listview{{columns:1; lines:{min(len(names), 9)}; spacing:2px;}} element{{orientation:horizontal; padding:9px 12px;}} element-text{{horizontal-align:0; font:"Inter 12";}} element-icon{{enabled:false;}} entry{{placeholder:"Widgets on page {ws}...";}}'],
                   input="\n".join(n.capitalize() for n in names), capture_output=True, text=True).stdout.strip()
if r.isdigit() and int(r) < len(names):
    try:
        with open(PAGES_FILE) as f: saved = json.load(f)
    except (OSError, ValueError): saved = {}
    saved[ws] = names[int(r)]; os.makedirs(os.path.dirname(PAGES_FILE), exist_ok=True)
    with open(PAGES_FILE, "w") as f: json.dump(saved, f)
    subprocess.run(["pkill", "-USR2", "-f", "scripts/panel.py"])
