"""The Media page: a Jellyfin or Plex server, with controls and a way to import files. Used by panel.py."""
import os, subprocess, threading, time, urllib.parse
from dusk_common import gtk_helpers
import media_core as core
label, box, css, layer_window = gtk_helpers()
from gi.repository import Gdk, Gio, GLib, Gtk, GtkLayerShell as LS, Pango

CSS = b"""
.media { background: rgba(9,11,24,.84); border: 1px solid rgba(103,232,249,.26); border-top: 2px solid rgba(103,232,249,.75); border-radius: 6px; padding: 20px; }
.media button label { font-family: "Inter"; font-size: 13px; } .media button { padding: 7px 13px; } .media button.g label { font-family: "Material Icons"; font-size: 18px; } .media button.g { padding: 5px 9px; }
.media button.go { background: #67e8f9; } .media button.go:hover { background: #a3f2fc; } .media button.go label { color: #090b18; font-weight: 600; } .media button:disabled { opacity: .45; }
.media button.on { border-color: rgba(103,232,249,.7); background: rgba(103,232,249,.13); }
.media entry, .media combobox button { background: rgba(255,255,255,.07); border: 1px solid rgba(180,167,255,.22); border-radius: 4px; padding: 8px 11px; font-size: 13px; box-shadow: none; caret-color: #67e8f9; } .media entry:focus { border-color: #67e8f9; }
.media entry image { color: rgba(214,219,255,.7); }
.media .count { font-family: "JetBrains Mono"; font-weight: 700; font-size: 22px; } .media .play { font-size: 13px; font-weight: 500; }
.media progress { background: #67e8f9; background-image: none; border: none; border-radius: 2px; min-height: 4px; } .media trough { background: rgba(255,255,255,.13); border: none; border-radius: 2px; min-height: 4px; }
.media .drop { border: 1px dashed rgba(103,232,249,.45); border-radius: 4px; padding: 15px 14px; background: rgba(103,232,249,.045); } .media .drop:drop(active) { background: rgba(103,232,249,.20); box-shadow: none; }
.media .bad { color: #f9a8d4; } .media .good { color: #6ee7b7; }
"""

def work(fn, done):
    """Runs fn on a thread and hands (result, error text) to done on the main loop."""
    def go():
        try: r, e = fn(), None
        except core.MediaError as x: r, e = None, str(x)
        except Exception as x: print("media:", repr(x), flush=True); r, e = None, "Something went wrong. Try again"
        GLib.idle_add(lambda: done(r, e) and False)
    threading.Thread(target=go, daemon=True).start()

def button(text, fn, cls=None, tip=None):
    b = Gtk.Button(label=text); b.set_valign(Gtk.Align.CENTER); b.connect("clicked", lambda _: fn())
    if cls: css(b, cls, True)
    if tip: b.set_tooltip_text(tip); b.get_accessible().set_name(tip)
    return b
def cut(text, cls, **kw): return label(text, cls, xalign=0, ellipsize=Pango.EllipsizeMode.END, **kw)
def clear(w): [c.destroy() for c in w.get_children()]

class Media:
    W, H = 900, 700
    def __init__(self, monitor):
        self.win = layer_window("dusk-panel", LS.Layer.BOTTOM, (), 0, monitor); LS.set_keyboard_mode(self.win, LS.KeyboardMode.ON_DEMAND)
        self.root = box(True, 14, "media"); g = monitor.get_geometry(); self.root.set_size_request(min(self.W, g.width - 2 * 412 if g.width >= 1700 else g.width - 40), -1); self.win.add(self.root)
        p = Gtk.CssProvider(); p.load_from_data(CSS); Gtk.StyleContext.add_provider_for_screen(self.win.get_screen(), p, 901)
        self.servers = [{"name": "Demo", "type": "jellyfin", "url": "http://demo", "key": "-"}] if core.DEMO else core.load(); self.at = 0; self.files = []; self.job = None; self.libs = []; self.shown = False; self.gen = 0; self.draw(); GLib.timeout_add_seconds(5, self.tick)
    def show(self, on):
        self.shown = on
        if on: self.win.show(); self.root.show(); self.poll()
        else: self.win.hide()
    def tick(self):
        if self.shown and self.servers and not self.adding: self.poll()
        return True
    @property
    def cfg(self): return self.servers[self.at]

    # ── frame ──
    def draw(self, add=False):
        clear(self.root); self.adding = add or not self.servers; self.gen += 1; self.srv = None if self.adding else core.connect(self.cfg)
        h = box(False, 8); h.pack_start(label("Media", "title"), False, False, 0); self.note = cut("", "dim"); h.pack_start(self.note, True, True, 6)
        for i, s in enumerate(self.servers): h.pack_start(button(s["name"], lambda i=i: self.pick(i), "on" if i == self.at and not self.adding else None), False, False, 0)
        if self.servers: h.pack_end(button("Cancel" if self.adding else "Add server", lambda: self.draw(not self.adding)), False, False, 0)
        if not self.adding and not core.DEMO: b = button("Remove", lambda: self.remove(b)); h.pack_end(b, False, False, 0)
        self.root.add(h); self.form() if self.adding else self.page(); self.root.show_all(); self.win.resize(1, 1)
        if not self.adding: self.poll()
    def pick(self, i): self.at = i; self.draw()

    def remove(self, b):
        """Forgets the server and its key after a second click. Nothing changes on the server."""
        if b.get_label() == "Remove": b.set_label(f"Remove {self.cfg['name']}?"); GLib.timeout_add_seconds(4, lambda: b.get_parent() and b.set_label("Remove") and False); return
        if self.job: return self.tell("Stop the import first", "bad")
        self.servers.pop(self.at); core.save(self.servers); self.at = 0; self.draw()

    # ── connecting ──
    def form(self):
        c = box(True, 10, "card"); c.add(label("Connect a media server", "title", xalign=0)); kind = ["jellyfin"]; row = box(False, 8); b = {}
        hint = label("", "dim", xalign=0, wrap=True, max_width_chars=90)
        def choose(k):
            kind[0] = k; [css(w, "on", n == k) for n, w in b.items()]; url.set_placeholder_text("http://nas.lan:8096" if k == "jellyfin" else "http://nas.lan:32400")
            hint.set_text("Make a key in Jellyfin under Dashboard, API Keys." if k == "jellyfin" else "Use your X-Plex-Token. Plex's help page \u201cFinding an authentication token\u201d shows where it is.")
        for k, t in (("jellyfin", "Jellyfin"), ("plex", "Plex")): b[k] = button(t, lambda k=k: choose(k)); row.pack_start(b[k], False, False, 0)
        url, key = Gtk.Entry(activates_default=False), Gtk.Entry(visibility=False, placeholder_text="API key or token"); url.get_accessible().set_name("Server address"); key.get_accessible().set_name("API key"); said = label("", "dim", xalign=0, wrap=True, max_width_chars=70)
        def go():
            try: cfg = {"type": kind[0], "url": core.clean_url(url.get_text()), "key": key.get_text().strip()}
            except core.MediaError as e: return tell(str(e))
            if not cfg["key"] or not cfg["key"].isprintable(): return tell("Enter the key as well")
            ok.set_sensitive(False); said.set_text("Connecting"); css(said, "bad", False)
            def done(r, e):
                ok.set_sensitive(True)
                if e: return tell(e)
                self.servers.append({"name": r["name"], **cfg}); core.save(self.servers); self.at = len(self.servers) - 1; self.draw()
            work(lambda: core.connect(cfg).status(), done)
        def tell(t): said.set_text(t); css(said, "bad", True)
        ok = button("Connect", go, "go"); key.connect("activate", lambda _: go()); foot = box(False, 12); foot.pack_start(ok, False, False, 0); foot.pack_start(said, True, True, 0)
        for w in (row, url, key, hint, foot): c.add(w)
        choose("jellyfin"); self.root.add(c)

    # ── the page ──
    def page(self):
        self.counts = box(False, 8, "card"); self.counts.set_homogeneous(True); self.root.add(self.counts); self.last = {}
        self.find = Gtk.SearchEntry(placeholder_text=f"Search {self.cfg['name']}"); self.find.connect("activate", lambda _: self.search()); self.find.connect("search-changed", lambda e: None if e.get_text() else (clear(self.hits), self.hits.hide(), self.win.resize(1, 1))); self.root.add(self.find)
        self.hits = box(True, 2, "card"); self.hits.set_no_show_all(True); self.root.add(self.hits)
        two = box(False, 12); two.set_homogeneous(True); left, right = box(True, 8, "card"), box(True, 8, "card"); two.add(left); two.add(right); self.root.add(two)
        left.add(label("Playing now", "title", xalign=0)); self.now = box(True, 10); left.add(self.now)
        h = box(False, 8); h.pack_start(label("Libraries", "title", xalign=0), True, True, 0); h.pack_end(button("Scan all", lambda: self.scan(None, "all libraries")), False, False, 0); right.add(h); self.rows = box(True, 4); right.add(self.rows)
        c = box(True, 10, "card"); self.root.add(c); c.add(label("Import files", "title", xalign=0))
        self.drop = box(False, 10, "drop"); self.what = cut("Drop files or folders here", None); self.drop.pack_start(self.what, True, True, 0); self.drop.pack_end(button("Folders", lambda: self.browse(True)), False, False, 0); self.drop.pack_end(button("Files", lambda: self.browse(False)), False, False, 0)
        self.none = button("Clear", lambda: (self.files.clear(), self.pickup())); self.none.set_no_show_all(True); self.drop.pack_end(self.none, False, False, 0); zone = Gtk.EventBox(); zone.add(self.drop); self.drop.drag_dest_set(Gtk.DestDefaults.ALL, [Gtk.TargetEntry.new("text/uri-list", 0, 0)], Gdk.DragAction.COPY); self.drop.connect("drag-data-received", self.dropped); c.add(zone)
        self.path = Gtk.Entry(placeholder_text="Or paste a path and press Enter, for example ~/Videos/holiday.mkv"); self.path.connect("activate", self.typed); c.add(self.path)
        row = box(False, 8); self.lib = Gtk.ComboBoxText(); self.lib.connect("changed", lambda _: self.suggest()); self.lib.get_accessible().set_name("Library"); self.dest = Gtk.Entry(placeholder_text="Folder: /mnt/media/movies or user@server:/srv/media/movies"); self.dest.get_accessible().set_name("Destination folder"); self.dest.connect("changed", lambda _: self.ready())
        self.go = button("Import", self.start, "go"); row.pack_start(self.lib, False, False, 0); row.pack_start(self.dest, True, True, 0); row.pack_end(self.go, False, False, 0); c.add(row)
        self.bar = Gtk.ProgressBar(); self.bar.set_no_show_all(True); c.add(self.bar); self.said = cut("Files that are already there are never replaced", "dim"); c.add(self.said); self.pickup()
    def poll(self):
        if not self.srv: return
        srv, gen = self.srv, self.gen
        def done(r, e):
            if gen != self.gen: return             # another server was picked meanwhile
            self.note.set_text(e or f"{srv.name} {r['version']}  \u00b7  {urllib.parse.urlsplit(srv.url).netloc}"); css(self.note, "bad", bool(e))
            if r: self.fill(r)
        work(srv.status, done)
    def fill(self, r):
        """Redraws only what changed, so nothing moves under the pointer."""
        if r["counts"] != self.last.get("counts"):
            clear(self.counts)
            for n, v in r["counts"]: b = box(True, 0); b.add(label(f"{v:,}", "count", xalign=0)); b.add(cut(n, "dim")); self.counts.add(b)
            self.counts.show_all()
        if r["libraries"] != self.last.get("libraries"):
            clear(self.rows); self.libs = r["libraries"]; keep = self.lib.get_active_text(); self.lib.remove_all()
            for x in self.libs:
                l = box(False, 8); l.pack_start(cut(x["name"], None, tooltip_text="\n".join(x["paths"])), True, True, 0); l.pack_end(button("\ue5d5", lambda x=x: self.scan(x["id"], x["name"]), "g", f"Scan {x['name']}"), False, False, 0); self.rows.add(l); self.lib.append_text(x["name"])
            self.rows.show_all(); names = [x["name"] for x in self.libs]
            if names: self.lib.set_active(names.index(keep) if keep in names else 0)
        if r["playing"] != self.last.get("playing"):
            clear(self.now)
            for p in r["playing"]:
                row = box(False, 6); t = box(True, 3); t.add(cut(p["title"], "play", max_width_chars=30)); t.add(cut(("Paused  \u00b7  " if p["paused"] else "") + p["who"], "dim", max_width_chars=34)); m = Gtk.ProgressBar(fraction=min(1, p["percent"] / 100)); t.add(m); row.pack_start(t, True, True, 0)
                if self.srv.can_pause: row.pack_start(button("\ue037" if p["paused"] else "\ue034", lambda p=p: self.act(self.srv.pause, p["id"]), "g", "Play" if p["paused"] else "Pause"), False, False, 0)
                row.pack_start(button("\ue047", lambda p=p: self.act(self.srv.stop, p["id"]), "g", "Stop this stream"), False, False, 0); self.now.add(row)
            if not r["playing"]: self.now.add(label("Nobody is watching right now", "dim", xalign=0))
            self.now.show_all(); self.win.resize(1, 1)
        self.last = r
    def tell(self, text, cls=None): self.said.set_text(text); css(self.said, "bad", cls == "bad"); css(self.said, "good", cls == "good")
    def act(self, fn, arg): work(lambda: fn(arg), lambda _, e: (self.tell(e, "bad") if e else None, GLib.timeout_add(700, lambda: self.poll())))
    def scan(self, lib, name): work(lambda: self.srv.scan(lib), lambda _, e: self.tell(e or f"Scanning {name}", "bad" if e else "good"))
    def search(self):
        q = self.find.get_text().strip(); gen = self.gen
        if not q: return
        def done(r, e):
            if gen != self.gen: return
            clear(self.hits)
            for x in r or []:
                b = Gtk.Button(); l = box(False, 10); l.pack_start(cut(x["title"], None), False, True, 0); l.pack_start(cut(x["about"], "dim"), True, True, 0); b.add(l); b.connect("clicked", lambda _, u=x["url"]: subprocess.Popen(["xdg-open", u], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)); self.hits.add(b)
            if not r: self.hits.add(label(e or f"Nothing called \u201c{q}\u201d", "dim", xalign=0))
            self.hits.set_no_show_all(False); self.hits.show_all(); self.hits.set_no_show_all(True)
        work(lambda: self.srv.search(q), done)

    # ── importing ──
    def add(self, paths):
        new = [p for p in paths if p and os.path.exists(p) and p not in self.files]; self.files += new; self.pickup()
        if not new and paths: self.tell(f"Not found: {paths[0]}", "bad")
    def pickup(self):
        n = len(self.files); self.what.set_text("Drop files or folders here" if not n else os.path.basename(self.files[0].rstrip("/")) + (f" and {n - 1} more" if n > 1 else "")); self.what.set_tooltip_text("\n".join(self.files) or None); self.none.set_visible(bool(n) and not self.job); self.ready()
    def ready(self): self.go.set_sensitive(bool(self.job) or bool(self.files and self.dest.get_text().strip()))
    def dropped(self, _, ctx, x, y, data, info, t): self.add([Gio.File.new_for_uri(u).get_path() for u in data.get_uris()])
    def typed(self, e):
        p = os.path.expanduser(e.get_text().strip().strip("'\""))
        if p: self.add([os.path.abspath(p)])
        if p in self.files: e.set_text("")
    def browse(self, folders):
        d = Gtk.FileChooserDialog(title="Choose folders" if folders else "Choose files", action=Gtk.FileChooserAction.SELECT_FOLDER if folders else Gtk.FileChooserAction.OPEN, select_multiple=True); d.add_buttons("Cancel", Gtk.ResponseType.CANCEL, "Add", Gtk.ResponseType.OK)
        d.connect("response", lambda d, r: (self.add(d.get_filenames()) if r == Gtk.ResponseType.OK else None, d.destroy())); d.set_default_size(900, 600); d.show()
    def library(self): i = self.lib.get_active(); return self.libs[i] if 0 <= i < len(self.libs) else None
    def suggest(self):
        x = self.library()
        if x: self.dest.set_text(self.cfg.get("import", {}).get(x["name"]) or next((p for p in x["paths"] if not core.target_problem(p)), ""))
    def start(self):
        if self.job: self.job.stop(); return
        x, dest = self.library(), self.dest.get_text().strip(); bad = core.target_problem(dest)
        if bad: return self.tell(bad, "bad")
        if x and not core.DEMO: self.cfg.setdefault("import", {})[x["name"]] = dest; core.save(self.servers)
        job = self.job = core.Import(list(self.files), dest); srv, gen, n = self.srv, self.gen, len(self.files); self.go.set_label("Stop"); self.none.hide(); self.bar.set_fraction(0); self.bar.show(); self.tell(f"Copying to {dest}")
        def progress(p, speed): GLib.idle_add(lambda: (gen == self.gen and (self.bar.set_fraction(p / 100), self.tell(f"{p}%  \u00b7  {speed}"))) and False)
        def run():
            job.run(progress)
            try: srv.scan(x["id"] if x else None); return "and the library is being scanned"
            except core.MediaError as e: return f"but the scan didn't start: {e}"
        def done(r, e):
            self.job = None
            if not e: self.files = [f for f in self.files if f not in job.files]
            if gen != self.gen: subprocess.Popen(["notify-send", "-a", "Dusk", "--", "Import", GLib.markup_escape_text(e or "Finished")]); return
            self.go.set_label("Import"); self.bar.hide(); self.pickup(); self.tell(e or f"Imported {n} {'item' if n == 1 else 'items'}, {r}", "bad" if e else "good")
        work(run, done)
