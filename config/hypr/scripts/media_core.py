"""Jellyfin and Plex for the Media page: status, scans, search, playback and copying files into a library."""
import http.client, json, os, re, shutil, signal, subprocess, urllib.error, urllib.parse, urllib.request

FILE = os.environ.get("DUSK_MEDIA") or os.path.expanduser("~/.config/dusk/media.json")   # holds the keys, so only you can read it
DEMO = os.environ.get("DUSK_MEDIA_DEMO") == "1"

class MediaError(Exception): pass

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *a, **k): return None      # a redirect must not carry the key to another place
OPEN = urllib.request.build_opener(NoRedirect)

def load():
    try:
        with open(FILE) as f: return json.load(f)["servers"]
    except (OSError, ValueError, KeyError): return []

def save(servers):
    os.makedirs(os.path.dirname(FILE), exist_ok=True); tmp = FILE + ".tmp"
    with os.fdopen(os.open(tmp, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600), "w") as f: json.dump({"servers": servers}, f, indent=2)
    os.replace(tmp, FILE)

def clean_url(text):
    u = text.strip(); u = (u if "://" in u else "http://" + u).rstrip("/"); p = urllib.parse.urlsplit(u)
    if p.scheme not in ("http", "https") or not p.hostname: raise MediaError("Enter an address like http://nas.lan:8096")
    return u

class Server:
    def __init__(self, cfg): self.cfg = cfg; self.url = cfg["url"]; self.key = cfg["key"]
    def call(self, path, method="GET", **q):
        url = self.url + path + ("?" + urllib.parse.urlencode(q) if q else "")
        r = urllib.request.Request(url, method=method, headers={"Accept": "application/json", **self.headers()}, data=b"" if method == "POST" else None)
        try:
            with OPEN.open(r, timeout=8) as a: body = a.read()
        except urllib.error.HTTPError as e:
            if e.code in (401, 403): raise MediaError("The server didn't accept this key")
            if 300 <= e.code < 400: raise MediaError("The server sends this address somewhere else. Use its final address")
            raise MediaError(f"The server answered with error {e.code}")
        except (OSError, ValueError, http.client.HTTPException): raise MediaError("Can't reach the server")
        try: return json.loads(body) if body.strip() else {}
        except ValueError:
            if method == "GET" and "/refresh" not in path: raise MediaError(f"This doesn't look like {self.name} at that address")
            return {}

class Jellyfin(Server):
    name = "Jellyfin"
    def headers(self): return {"Authorization": f'MediaBrowser Token="{self.key}"'}
    def status(self):
        info = self.call("/System/Info"); n = self.call("/Items/Counts")
        if "ServerName" not in info: raise MediaError("This doesn't look like Jellyfin at that address")
        self.id = info.get("Id", "")
        return {"name": info["ServerName"], "version": info.get("Version", "?"), "counts": [(k, n.get(v, 0)) for k, v in (("Movies", "MovieCount"), ("Shows", "SeriesCount"), ("Episodes", "EpisodeCount"), ("Songs", "SongCount"))],
                "libraries": [{"id": x["ItemId"], "name": x["Name"], "paths": x.get("Locations", [])} for x in self.call("/Library/VirtualFolders")], "playing": self.playing()}
    def playing(self):
        out = []
        for s in self.call("/Sessions", activeWithinSeconds=960):
            i = s.get("NowPlayingItem")
            if i: p = s.get("PlayState", {}); t = i.get("RunTimeTicks") or 0; out.append({"id": s["Id"], "title": " \u00b7 ".join(x for x in (i.get("SeriesName"), i.get("Name")) if x), "who": f"{s.get('UserName') or 'Someone'} on {s.get('DeviceName', '?')}", "paused": bool(p.get("IsPaused")), "percent": round(100 * (p.get("PositionTicks") or 0) / t) if t else 0})
        return out
    def scan(self, lib=None): self.call(f"/Items/{urllib.parse.quote(lib, safe='')}/Refresh", "POST", Recursive="true", MetadataRefreshMode="Default", ImageRefreshMode="Default") if lib else self.call("/Library/Refresh", "POST")
    can_pause = True
    def pause(self, session): self.call(f"/Sessions/{urllib.parse.quote(session, safe='')}/Playing/PlayPause", "POST")
    def stop(self, session): self.call(f"/Sessions/{urllib.parse.quote(session, safe='')}/Playing/Stop", "POST")
    def search(self, text):
        r = self.call("/Items", searchTerm=text, Recursive="true", IncludeItemTypes="Movie,Series,Episode,MusicAlbum,Audio", Limit=8)
        return [{"title": i["Name"], "about": " \u00b7 ".join(str(x) for x in (i.get("SeriesName"), {"Series": "Show", "MusicAlbum": "Album", "Audio": "Song"}.get(i["Type"], i["Type"]), i.get("ProductionYear")) if x), "url": f"{self.url}/web/#/details?id={i['Id']}"} for i in r.get("Items", [])]

class Plex(Server):
    name = "Plex"; can_pause = False      # Plex servers can only end a stream
    def headers(self): return {"X-Plex-Token": self.key, "X-Plex-Client-Identifier": "dusk-desktop", "X-Plex-Product": "Dusk"}
    def box(self, *a, **k): return self.call(*a, **k).get("MediaContainer", {})
    def status(self):
        i = self.box("/"); libs = self.box("/library/sections").get("Directory", []); self.id = i.get("machineIdentifier", "")
        if not self.id: raise MediaError("This doesn't look like Plex at that address")
        size = lambda x: self.box(f"/library/sections/{x['key']}/all", **{"X-Plex-Container-Start": 0, "X-Plex-Container-Size": 0}).get("totalSize", 0)
        return {"name": i.get("friendlyName", "Plex"), "version": i.get("version", "?").split("-")[0], "counts": [(x["title"], size(x)) for x in libs[:4]],
                "libraries": [{"id": x["key"], "name": x["title"], "paths": [p["path"] for p in x.get("Location", [])]} for x in libs], "playing": self.playing()}
    def playing(self):
        return [{"id": m.get("Session", {}).get("id", ""), "title": " \u00b7 ".join(x for x in (m.get("grandparentTitle"), m.get("title")) if x), "who": f"{m.get('User', {}).get('title', 'Someone')} on {m.get('Player', {}).get('title', '?')}",
                 "paused": m.get("Player", {}).get("state") == "paused", "percent": round(100 * int(m.get("viewOffset", 0)) / int(m["duration"])) if m.get("duration") else 0} for m in self.box("/status/sessions").get("Metadata", [])]
    def scan(self, lib=None):
        for k in [lib] if lib else [x["key"] for x in self.box("/library/sections").get("Directory", [])]: self.call(f"/library/sections/{urllib.parse.quote(k, safe='')}/refresh")
    def stop(self, session):
        try: self.call("/status/sessions/terminate", sessionId=session, reason="Stopped from the Dusk desktop")
        except MediaError as e: raise MediaError("Plex refused. Ending a stream needs Plex Pass" if "key" in str(e) else str(e))
    def search(self, text):
        hits = [m for h in self.box("/hubs/search", query=text, limit=5).get("Hub", []) if h.get("type") in ("movie", "show", "episode", "album", "track") for m in h.get("Metadata", [])]
        return [{"title": m.get("title", "?"), "about": " \u00b7 ".join(str(x) for x in (m.get("grandparentTitle"), m.get("type", "").capitalize(), m.get("year")) if x), "url": f"{self.url}/web/index.html#!/server/{self.id}/details?key=" + urllib.parse.quote(m.get("key", "").removesuffix("/children"), safe="")} for m in hits[:8]]

class Demo(Server):
    """Made-up server for preview.sh and screenshots."""
    name = "Jellyfin"; can_pause = True
    def status(self): return {"name": "Homelab Cinema", "version": "10.11.4", "counts": [("Movies", 412), ("Shows", 87), ("Episodes", 3204), ("Songs", 5120)], "playing": self.playing(),
                              "libraries": [{"id": str(i), "name": n, "paths": [f"/srv/media/{n.lower().replace(' ', '-')}"]} for i, n in enumerate(("Movies", "Shows", "Music", "Home videos"))]}
    def playing(self): return [{"id": "1", "title": "Night Train to Lisbon Bay", "who": "Sam on Living room TV", "paused": False, "percent": 62}, {"id": "2", "title": "Deep Sky \u00b7 The Long Way Home", "who": "Alex on Tablet", "paused": True, "percent": 18}]
    def scan(self, lib=None): pass
    pause = stop = lambda self, s: None
    def search(self, text): return [{"title": "Night Train to Lisbon Bay", "about": "Movie \u00b7 2019", "url": "http://127.0.0.1:8099"}]

def connect(cfg): return (Demo if DEMO else {"jellyfin": Jellyfin, "plex": Plex}[cfg["type"]])(cfg)

# ── copying files in ─────────────────────────────────────────────────────────
REMOTE = re.compile(r"^(?:[A-Za-z0-9_][\w.-]*@)?[A-Za-z0-9][\w.-]*:(/.*)$")

def target_problem(dest):
    """Why files can't be copied to `dest`, or None. A folder on this computer, or user@server:/folder over SSH."""
    if REMOTE.match(dest): return None
    if not dest.startswith("/"): return "Enter a folder like /mnt/media/movies, or user@server:/srv/media/movies"
    if not os.path.isdir(dest): return "That folder isn't on this computer. For a folder on the server, write user@server:" + dest
    return None if os.access(dest, os.W_OK) else "You aren't allowed to write to that folder"

class Import:
    """Copies files with rsync. Files that are already there are never overwritten. A stopped copy waits in a hidden
    .dusk-partial folder, so the server never lists half a film, and importing the file again continues it."""
    def __init__(self, files, dest): self.files, self.dest, self.proc, self.stopped = files, dest, None, False
    def run(self, progress):
        if not shutil.which("rsync"): raise MediaError("rsync is missing. Install it with: sudo apt install rsync")
        bad = target_problem(self.dest)
        if bad: raise MediaError(bad)
        gone = [f for f in self.files if not os.path.exists(f)]
        if gone: raise MediaError(f"Not found: {gone[0]}")
        cmd = ["rsync", "-rlt", "--secluded-args", "--partial-dir=.dusk-partial", "--ignore-existing", "--info=progress2", "--no-inc-recursive", "-e", "ssh -o BatchMode=yes -o ConnectTimeout=8", "--",
               *(os.path.abspath(f) for f in self.files), self.dest.rstrip("/") + "/"]
        self.proc = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, errors="replace", start_new_session=True, env={**os.environ, "LC_ALL": "C.UTF-8"}); buf = ""
        with self.proc:
            while c := self.proc.stdout.read(1):
                if c not in "\r\n": buf += c; continue
                m = re.search(r"(\d+)%\s+(\S+/s)", buf); buf = ""
                if m: progress(int(m[1]), m[2])
            err = self.proc.stderr.read().strip()
        code = self.proc.returncode
        if self.stopped: raise MediaError("Stopped. Import the same files again to continue")
        if code: raise MediaError("Couldn't sign in to the server. Set up an SSH key for it first" if "Permission denied (" in err else (err.splitlines() or [f"rsync failed ({code})"])[0][:200])
    def stop(self):
        self.stopped = True
        if self.proc and self.proc.poll() is None: os.killpg(self.proc.pid, signal.SIGTERM)
