#!/usr/bin/env python3
"""Writes made-up settings and feed data into a folder, for preview.sh and screenshots."""
import datetime as dt, json, random, sys

out = sys.argv[1]; rng = random.Random(4); today = dt.date.today(); now = dt.datetime.now(dt.timezone.utc)
stamp = lambda days: (now + dt.timedelta(days=days)).isoformat()
nodes = ["pve1", "pve2", "pve3"]
names = ["media", "photos", "dns", "automation", "smarthome", "proxy", "monitor", "vault", "notes"]
services = ["Media", "Photos", "Automation", "Smart home", "DNS", "Vault", "Uptime", "Metrics", "Proxy"]
settings = {
    "weather": {"city": "London", "latitude": 51.507, "longitude": -0.128, "units": "metric"},
    "services": [{"name": n, "url": "http://127.0.0.1:8099"} for n in services],
    "feed_url": "feed.json",
    "proxmox": {"nodes": {n: f"https://192.0.2.{i + 10}:8006" for i, n in enumerate(nodes)}},
    "openbot": True,
}
feed = {
    "openbot": {"state": "online", "server": "homelab", "version": "1.0", "memTotalMiB": 16384, "memFreeMiB": 12288,
                "days": {str(today - dt.timedelta(i)): {"tasks": rng.randint(4, 28), "messages": rng.randint(6, 40)} for i in range(7)}},
    "usage": {"readAt": now.isoformat(), "accounts": [
        {"provider": p, "windows": [{"window": "weekly", "percentLeft": v, "resetsAt": stamp(d)}]}
        for p, v, d in (("codex", 72, 3), ("claude", 54, 4), ("grok", 88, 2), ("antigravity", 36, 5), ("mistral", 9, 6))]},
    "pve": {"storage": {"name": "tank", "percent": 41},
            "nodes": [{"name": n, "online": True, "cpu": rng.randint(2, 30), "mem": rng.randint(25, 70)} for n in nodes],
            "guests": [{"id": 100 + i, "type": "lxc", "name": n, "node": nodes[i % 3], "running": n != "notes", "cpu": rng.randint(0, 20), "mem": rng.randint(5, 60)} for i, n in enumerate(names)]},
}
json.dump(settings, open(f"{out}/settings.json", "w"), indent=2)
json.dump(feed, open(f"{out}/feed.json", "w"), indent=2)
