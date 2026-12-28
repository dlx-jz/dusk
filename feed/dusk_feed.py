#!/usr/bin/env python3
"""Dusk feed: serves your Proxmox cluster (and optional OpenBot / AI plan figures) as one JSON file.

It only reads. Run it on a machine that can SSH to a Proxmox node.
Usage: dusk_feed.py [config.json] [--once]     (--once prints the feed and exits)
"""
import http.server, json, os, re, shutil, subprocess, sys, threading, time

args = [a for a in sys.argv[1:] if a != "--once"]
PATH = os.path.expanduser(args[0] if args else "~/.config/dusk/feed.json")
with open(PATH) as f: CFG = json.load(f)
DATA = os.path.dirname(os.path.abspath(PATH))
PVE = CFG.get("proxmox", {})
LOCK = threading.Lock(); CACHE = {"at": 0, "data": None}
pct = lambda a, b: round(100 * a / b) if b else 0

def load(name):
    """Optional files next to the config, written by whatever tracks those numbers."""
    try:
        with open(os.path.join(DATA, name)) as f: return json.load(f)
    except (OSError, ValueError): return {}

def openbot():
    if not shutil.which("openbot"): return {}
    try: t = subprocess.run(["openbot", "status"], capture_output=True, text=True, timeout=8).stdout
    except (OSError, subprocess.TimeoutExpired): t = ""
    g = lambda p: (re.search(p, t) or [None, None])[1]
    return {"version": g(r"^OpenBot (\S+)"), "server": g(r"Server: (\S+)"), "state": g(r"Server: \S+ \((\w+)\)"),
            "memFreeMiB": int(g(r"(\d+) MiB free") or 0), "memTotalMiB": int(g(r"free of (\d+)") or 0),
            "days": load("openbot-days.json").get("days", {})}

def read_cluster():
    """Runs one fixed, read-only command. Any node can answer for the whole cluster."""
    for host in PVE.get("nodes", []):
        cmd = ["ssh", "-o", "BatchMode=yes", "-o", "ConnectTimeout=4"]
        if PVE.get("ssh_key"): cmd += ["-i", os.path.expanduser(PVE["ssh_key"])]
        cmd += [f"{PVE.get('ssh_user', 'root')}@{host}", "pvesh get /cluster/resources --output-format json"]
        try: r = json.loads(subprocess.run(cmd, capture_output=True, text=True, timeout=10).stdout)
        except (OSError, ValueError, subprocess.TimeoutExpired): continue
        store = next((x for x in r if x["type"] == "storage" and x.get("storage") == PVE.get("storage") and x.get("status") == "available"), None)
        return {"at": time.time(),
                "nodes": sorted(({"name": x["node"], "online": x.get("status") == "online", "cpu": round(x.get("cpu", 0) * 100), "mem": pct(x.get("mem", 0), x.get("maxmem", 0))}
                                 for x in r if x["type"] == "node"), key=lambda n: n["name"]),
                "guests": sorted(({"id": x["vmid"], "type": x["type"], "name": x.get("name", "?"), "node": x["node"], "running": x.get("status") == "running",
                                   "cpu": round(x.get("cpu", 0) * 100), "mem": pct(x.get("mem", 0), x.get("maxmem", 0))}
                                  for x in r if x["type"] in ("lxc", "qemu") and not x.get("template")), key=lambda g: g["id"]),
                "storage": {"name": store["storage"], "percent": pct(store["disk"], store["maxdisk"])} if store else None}
    return None

def feed():
    with LOCK:  # several widgets poll at once; ask the cluster at most every 20 seconds
        if time.time() - CACHE["at"] > 20: CACHE["data"] = read_cluster(); CACHE["at"] = time.time()
        return {"now": time.time(), "openbot": openbot(), "usage": load("ai-usage.json"), "pve": CACHE["data"]}

class Handler(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        if self.client_address[0] not in CFG.get("allow", ["127.0.0.1"]) or self.path != "/feed.json": return self.send_error(404)
        body = json.dumps(feed()).encode()
        self.send_response(200); self.send_header("Content-Type", "application/json"); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)
    def log_message(self, *a): pass

if __name__ == "__main__":
    if "--once" in sys.argv: print(json.dumps(feed(), indent=2))
    else: http.server.ThreadingHTTPServer((CFG.get("bind", "127.0.0.1"), CFG.get("port", 8932)), Handler).serve_forever()
