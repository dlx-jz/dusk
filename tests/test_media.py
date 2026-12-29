"""Tests for the Media page: both servers against a local stand-in, and real rsync copies. Run: python3 -m unittest discover tests"""
import json, os, shutil, stat, sys, tempfile, threading, unittest, urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
TMP = tempfile.mkdtemp(); os.environ["DUSK_MEDIA"] = TMP + "/conf/media.json"; os.environ.pop("DUSK_MEDIA_DEMO", None)
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "../config/hypr/scripts"))
import media_core as core

JELLY = {
    "/System/Info": {"ServerName": "Den", "Version": "10.11.0", "Id": "j1"}, "/Items/Counts": {"MovieCount": 3, "SeriesCount": 2, "EpisodeCount": 9, "SongCount": 0},
    "/Library/VirtualFolders": [{"ItemId": "lib1", "Name": "Movies", "Locations": ["/srv/movies"]}],
    "/Sessions": [{"Id": "s1", "UserName": "sam", "DeviceName": "TV", "NowPlayingItem": {"Name": "Pilot", "SeriesName": "Show", "RunTimeTicks": 200}, "PlayState": {"PositionTicks": 50, "IsPaused": True}}, {"Id": "s2", "DeviceName": "Idle"}],
    "/Items": {"Items": [{"Id": "m1", "Name": "Film", "Type": "Movie", "ProductionYear": 2001}]}}
box = lambda **k: {"MediaContainer": k}
PLEX = {
    "/": box(friendlyName="Attic", version="1.41.0-abc", machineIdentifier="p1"), "/library/sections": box(Directory=[{"key": "1", "title": "Films", "Location": [{"path": "/data/films"}]}]),
    "/library/sections/1/all": box(totalSize=7), "/status/sessions": box(Metadata=[{"title": "Film", "duration": 400, "viewOffset": 100, "Session": {"id": "x"}, "User": {"title": "alex"}, "Player": {"title": "Tablet", "state": "playing"}}]),
    "/hubs/search": box(Hub=[{"type": "movie", "Metadata": [{"title": "Film", "type": "movie", "year": 2001, "key": "/library/metadata/5"}]}, {"type": "actor", "Metadata": [{"title": "No"}]}])}
SEEN = []

class Fake(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def do_GET(self):
        u = urllib.parse.urlsplit(self.path); SEEN.append((self.command, u.path, dict(urllib.parse.parse_qsl(u.query)))); body, code = b"", 200
        good = self.headers.get("X-Plex-Token") == "key" or self.headers.get("Authorization") == 'MediaBrowser Token="key"'
        if u.path.startswith("/moved"): self.send_response(302); self.send_header("Location", "http://192.0.2.1/"); self.end_headers(); return
        if u.path.startswith("/html"): body = b"<html>"
        elif not good or u.path.endswith("terminate"): code = 401
        else: body = json.dumps((PLEX if self.headers.get("X-Plex-Token") else JELLY).get(u.path, "")).encode() if self.command == "GET" and not u.path.endswith("/refresh") else b""
        self.send_response(code); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)
    do_POST = do_GET

class Servers(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.web = ThreadingHTTPServer(("127.0.0.1", 0), Fake); threading.Thread(target=cls.web.serve_forever, daemon=True).start(); cls.url = f"http://127.0.0.1:{cls.web.server_port}"
    @classmethod
    def tearDownClass(cls): cls.web.shutdown(); cls.web.server_close()
    def server(self, kind, key="key", path=""): SEEN.clear(); return core.connect({"type": kind, "url": self.url + path, "key": key})
    def test_jellyfin(self):
        s = self.server("jellyfin"); r = s.status()
        self.assertEqual((r["name"], r["counts"][0], r["libraries"][0]["paths"]), ("Den", ("Movies", 3), ["/srv/movies"]))
        self.assertEqual(r["playing"], [{"id": "s1", "title": "Show \u00b7 Pilot", "who": "sam on TV", "paused": True, "percent": 25}])
        self.assertEqual(s.search("film")[0]["about"], "Movie \u00b7 2001"); SEEN.clear()
        s.scan("lib1"); s.scan(); s.pause("s1"); s.stop("s1")
        self.assertEqual([x[:2] for x in SEEN], [("POST", "/Items/lib1/Refresh"), ("POST", "/Library/Refresh"), ("POST", "/Sessions/s1/Playing/PlayPause"), ("POST", "/Sessions/s1/Playing/Stop")])
    def test_plex(self):
        s = self.server("plex"); r = s.status()
        self.assertEqual((r["name"], r["version"], r["counts"], r["playing"][0]["percent"]), ("Attic", "1.41.0", [("Films", 7)], 25))
        self.assertEqual([x["title"] for x in s.search("film")], ["Film"]); SEEN.clear(); s.scan("1"); self.assertEqual(SEEN[0][1], "/library/sections/1/refresh")
        with self.assertRaisesRegex(core.MediaError, "Plex Pass"): s.stop("x")
    def test_problems_are_explained(self):
        for kind in ("jellyfin", "plex"):
            for key, path, words in (("bad", "", "accept this key"), ("key", "/moved", "somewhere else"), ("key", "/html", "look like")):
                with self.assertRaisesRegex(core.MediaError, words): self.server(kind, key, path).status()
        with self.assertRaisesRegex(core.MediaError, "reach"): core.connect({"type": "plex", "url": "http://127.0.0.1:1", "key": "k"}).status()
    def test_the_other_kind_of_server(self):
        with self.assertRaises(core.MediaError): core.connect({"type": "plex", "url": self.url + "/html", "key": "key"}).status()
    def test_keys_are_private(self):
        core.save([{"name": "Den", "key": "k"}]); self.assertEqual(stat.S_IMODE(os.stat(core.FILE).st_mode), 0o600); self.assertEqual(core.load()[0]["name"], "Den")
    def test_addresses(self):
        self.assertEqual(core.clean_url(" nas.lan:8096/ "), "http://nas.lan:8096")
        for bad in ("", "ftp://nas", "http://"): self.assertRaises(core.MediaError, core.clean_url, bad)

@unittest.skipUnless(shutil.which("rsync"), "rsync is not installed")
class Copies(unittest.TestCase):
    def setUp(self):
        self.d = tempfile.mkdtemp(dir=TMP); self.src, self.dst = self.d + "/in", self.d + "/library"; os.makedirs(self.src + "/Show/Season 1"); os.makedirs(self.dst)
        for n in ("it's a film (2001).mkv", "-odd name.mkv", "Show/Season 1/e01.mkv"):
            with open(f"{self.src}/{n}", "wb") as f: f.write(os.urandom(300_000))
    def test_files_and_folders(self):
        seen = []; core.Import([self.src + "/it's a film (2001).mkv", self.src + "/-odd name.mkv", self.src + "/Show"], self.dst).run(lambda p, s: seen.append(p))
        self.assertEqual(sorted(os.listdir(self.dst)), ["-odd name.mkv", "Show", "it's a film (2001).mkv"]); self.assertTrue(os.path.exists(self.dst + "/Show/Season 1/e01.mkv")); self.assertEqual(seen[-1], 100)
    def test_never_replaces(self):
        with open(self.dst + "/-odd name.mkv", "w") as f: f.write("mine")
        core.Import([self.src + "/-odd name.mkv"], self.dst).run(lambda *a: None)
        with open(self.dst + "/-odd name.mkv") as f: self.assertEqual(f.read(), "mine")
    def test_bad_places(self):
        for dest, words in (("movies", "Enter a folder"), ("/no/such/place", "isn't on this computer"), ("-e sh:/x", "Enter a folder"), ("nas:relative", "Enter a folder")):
            with self.assertRaisesRegex(core.MediaError, words): core.Import([self.src], dest).run(lambda *a: None)
        with self.assertRaisesRegex(core.MediaError, "Not found"): core.Import(["/nope"], self.dst).run(lambda *a: None)
        self.assertIsNone(core.target_problem("me@nas.lan:/srv/media/movies"))
    def test_stop_then_continue(self):
        big = self.src + "/big.mkv"
        with open(big, "wb") as f: f.truncate(3_000_000_000)
        job = core.Import([big], self.dst); threading.Timer(.4, job.stop).start()
        with self.assertRaisesRegex(core.MediaError, "Stopped"): job.run(lambda *a: None)
        self.assertFalse(os.path.exists(self.dst + "/big.mkv")); left = os.path.getsize(self.dst + "/.dusk-partial/big.mkv"); self.assertGreater(left, 0)
        with open(big, "r+b") as f: f.truncate(left + 5_000_000)       # keeps the second half short
        core.Import([big], self.dst).run(lambda *a: None); self.assertEqual(os.path.getsize(self.dst + "/big.mkv"), left + 5_000_000); self.assertFalse(os.path.exists(self.dst + "/.dusk-partial"))

def tearDownModule(): shutil.rmtree(TMP, ignore_errors=True)
if __name__ == "__main__": unittest.main()
