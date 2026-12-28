#!/usr/bin/env python3
"""Dusk dock: a menu button, pinned apps and open windows at the bottom of each screen.
Click: open or focus. Middle click: new window. Right click: pin, close. dock.py --open ID opens or focuses one app."""
import json, os, re, socket, subprocess, sys, threading, time
import gi
gi.require_version("Gdk", "3.0"); gi.require_version("Gtk", "3.0"); gi.require_version("GtkLayerShell", "0.1")
from gi.repository import Gtk, Gdk, GdkPixbuf, Gio, GLib, GtkLayerShell as LS
HERE = os.path.dirname(os.path.abspath(__file__)); PINS = os.environ.get("DUSK_PINS") or os.path.expanduser("~/.config/hypr/dock.json"); SIZE = 38
DEFAULT = ["firefox", "firefox_firefox", "google-chrome", "thunar", "kitty", "openbot"]  # ids that are not installed are skipped
SKIP = re.compile(r"^(dash|hyprland-share-picker|xdg-desktop-portal.*|)$", re.I); OVERLAY = ("OpenBot \u2014 Dynamic Island", "OpenBot \u2014 Agent dock")
CSS = b"""
* { font-family: "Inter"; color: #e6e8ff; text-shadow: none; -gtk-icon-shadow: none; }
window.dock { background: transparent; }
.bar { background: rgba(17,19,44,.62); border: 1px solid rgba(180,167,255,.28); border-radius: 20px; padding: 5px 8px; }
.bar button { background: transparent; background-image: none; border: none; box-shadow: none; border-radius: 13px; padding: 5px 6px 2px; transition: background 150ms ease; }
.bar button:hover { background: rgba(180,167,255,.26); }
.bar button.active { background: rgba(255,255,255,.10); }
.bar button.menu { background: linear-gradient(135deg, rgba(180,167,255,.38), rgba(103,232,249,.26)); background-image: linear-gradient(135deg, rgba(180,167,255,.38), rgba(103,232,249,.26)); padding: 0 16px 0 12px; margin-right: 4px; }
.bar button.menu:hover { background-image: linear-gradient(135deg, rgba(180,167,255,.62), rgba(103,232,249,.45)); }
.menu .t { font-weight: 600; font-size: 13px; }
.g { font-family: "Material Icons"; font-size: 24px; color: #d9d3ff; }
.dot { min-width: 5px; min-height: 5px; border-radius: 3px; background: transparent; }
.dot.on { background: rgba(230,232,255,.65); }
.active .dot.on { background: #67e8f9; min-width: 16px; }
.sep { background: rgba(230,232,255,.16); min-width: 1px; margin: 8px 6px; }
menu { background: #1a1d3c; border: 1px solid #3a3f73; border-radius: 10px; padding: 5px; }
menuitem { padding: 6px 12px; border-radius: 7px; } menuitem:hover { background: #2c3063; }
tooltip { background: rgba(17,19,44,.95); border-radius: 9px; }
"""
def hy(*a):
    try: return subprocess.run(["hyprctl", *a], capture_output=True, text=True, timeout=3).stdout
    except Exception: return ""
def js(*a):
    try: return json.loads(hy("-j", *a))
    except ValueError: return []

class Apps:
    def __init__(self): self.load()
    def load(self):
        self.by = {a.get_id()[:-8]: a for a in Gio.AppInfo.get_all() if a.get_id()}
        self.cls = {}
        for i, a in self.by.items():
            wm = getattr(a, "get_startup_wm_class", lambda: None)(); exe = os.path.basename((a.get_commandline() or "x").split()[0].strip('"'))
            for k, strong in ((wm, 1), (i, 1), (i.split("_")[-1], 0), (i.split(".")[-1], 0), (exe, 0)):
                k = (k or "").lower()
                if k and a.should_show() and (strong or k not in self.cls): self.cls[k] = i
    def find(self, c): return self.cls.get(c.lower())
    def name(self, i): return self.by[i].get_display_name() if i in self.by else i.replace("win:", "")
    def pix(self, i):
        t = Gtk.IconTheme.get_default(); names = ["system-file-manager"] if i == "thunar" else []; a = self.by.get(i); g = a and a.get_icon()
        base = i.split("_")[-1].replace("win:", ""); names += [base, base.lower(), base.split(".")[-1].lower()]
        if g:
            f = g.get_file().get_path() if isinstance(g, Gio.FileIcon) else None
            names = names + ([f] if f else list(g.get_names()))
        for n in names + ["application-x-executable"]:
            try:
                if n.startswith("/"): return GdkPixbuf.Pixbuf.new_from_file_at_size(n, SIZE, SIZE)
                return t.load_icon(n, SIZE, Gtk.IconLookupFlags.FORCE_SIZE)
            except GLib.Error: continue
    def launch(self, i):
        leave_dash(); a = self.by.get(i)
        if a: hy("dispatch", "exec", re.sub(r"\s*(--url\s+--\s*)?%[a-zA-Z]", "", a.get_commandline()).strip())

def leave_dash():
    if any(m["specialWorkspace"]["name"] == "special:dash" for m in js("monitors")): hy("dispatch", "togglespecialworkspace", "dash")
def windows(): return [c for c in js("clients") if c["mapped"] and not SKIP.match(c["class"]) and c["title"] not in OVERLAY]
def focus(apps, i, wins, active=None):
    mine = [w["address"] for w in sorted(wins, key=lambda w: w["address"]) if (apps.find(w["class"]) or "win:" + w["class"]) == i]
    if not mine: return apps.launch(i)
    ws = {w["address"]: w["workspace"]["name"] for w in wins}; to = mine[(mine.index(active) + 1) % len(mine)] if active in mine else mine[0]
    if ws[to] != "special:dash": leave_dash()
    hy("dispatch", "focuswindow", "address:" + to); hy("dispatch", "bringactivetotop")

class Dock:
    def __init__(self, apps, monitor):
        self.apps = apps; self.w = w = Gtk.Window(); w.get_style_context().add_class("dock"); w.set_app_paintable(True); w.set_visual(w.get_screen().get_rgba_visual() or w.get_visual())
        LS.init_for_window(w); LS.set_namespace(w, "dusk-dock"); LS.set_layer(w, LS.Layer.TOP); LS.set_monitor(w, monitor)
        LS.set_anchor(w, LS.Edge.BOTTOM, True); LS.set_margin(w, LS.Edge.BOTTOM, 8); LS.set_exclusive_zone(w, 60)
        self.bar = Gtk.Box(spacing=2); self.bar.get_style_context().add_class("bar"); w.add(self.bar); w.show_all()
    def button(self, child, tip, fn, cls=None):
        b = Gtk.Button(); b.add(child); b.set_tooltip_text(tip); b.set_can_focus(False); b.connect("clicked", lambda _: fn())
        if cls: b.get_style_context().add_class(cls)
        self.bar.pack_start(b, False, False, 0); return b
    def glyph(self, g): l = Gtk.Label(label=g); l.get_style_context().add_class("g"); return l
    def sep(self): s = Gtk.Box(); s.get_style_context().add_class("sep"); self.bar.pack_start(s, False, False, 0)
    def draw(self, st):
        for c in self.bar.get_children(): c.destroy()
        m = Gtk.Box(spacing=8); m.add(self.glyph("\ue5c3")); t = Gtk.Label(label="Menu"); t.get_style_context().add_class("t"); m.add(t)
        self.button(m, "All apps", lambda: subprocess.Popen([HERE + "/apps.sh"]), "menu")
        for k, i in enumerate(st["order"]):
            if k == st["pinned"] and k: self.sep()
            v = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=2); p = self.apps.pix(i); v.add(Gtk.Image.new_from_pixbuf(p) if p else self.glyph("\ue5c3"))
            d = Gtk.Box(halign=Gtk.Align.CENTER); d.get_style_context().add_class("dot"); v.add(d); n = st["count"].get(i, 0)
            if n: d.get_style_context().add_class("on")
            b = self.button(v, self.apps.name(i) + (f"  ({n} windows)" if n > 1 else ""), lambda i=i: threading.Thread(target=focus, args=(self.apps, i, st["wins"], st["active"]), daemon=True).start(), "active" if i == st["front"] else None)
            b.connect("button-press-event", self.press, i, st)
        self.sep()
        self.button(self.glyph("\ue1bd"), "Widgets to the front", lambda: subprocess.Popen(["pkill", "-USR1", "-f", "scripts/panel.py"]))
        self.button(self.glyph("\ue871"), "Monitoring dashboard", lambda: hy("dispatch", "togglespecialworkspace", "dash"))
        self.button(self.glyph("\ue8ac"), "Power", lambda: subprocess.Popen([HERE + "/power.sh"]))
        self.bar.show_all(); self.w.resize(1, 1)
    def press(self, b, e, i, st):
        if e.button == 2: self.apps.launch(i); return True
        if e.button != 3: return False
        m = Gtk.Menu(); pinned = i in M.pins; items = []
        if i in self.apps.by: items += [("New window", lambda: self.apps.launch(i)), ("Unpin" if pinned else "Keep in dock", lambda: M.pin(i))]
        mine = [w["address"] for w in st["wins"] if (self.apps.find(w["class"]) or "win:" + w["class"]) == i]
        if mine: items.append(("Close" if len(mine) == 1 else f"Close all {len(mine)}", lambda: [hy("dispatch", "closewindow", "address:" + a) for a in mine]))
        for t, f in items: x = Gtk.MenuItem(label=t); x.connect("activate", lambda _, f=f: f()); m.append(x)
        m.show_all(); self.menu = m; m.popup_at_widget(b, Gdk.Gravity.NORTH, Gdk.Gravity.SOUTH, e); return True

class Main:
    def __init__(self):
        self.apps = Apps(); self.last = None; self.dirty = threading.Event(); self.docks = []
        try: self.pins = json.load(open(PINS))
        except Exception: self.pins = DEFAULT
        self.pins = [p for p in self.pins if p in self.apps.by]
        d = Gdk.Display.get_default(); d.connect("monitor-added", lambda *_: GLib.timeout_add(800, self.build)); d.connect("monitor-removed", lambda *_: GLib.timeout_add(800, self.build)); self.build()
        Gio.AppInfoMonitor.get().connect("changed", lambda *_: (self.apps.load(), self.kick()))
        threading.Thread(target=self.listen, daemon=True).start(); threading.Thread(target=self.work, daemon=True).start()
    def build(self):
        for x in self.docks: x.w.destroy()
        d = Gdk.Display.get_default(); self.docks = [Dock(self.apps, d.get_monitor(i)) for i in range(d.get_n_monitors())]; self.kick(); return False
    def kick(self): self.last = None; self.dirty.set()
    def pin(self, i):
        self.pins = [p for p in self.pins if p != i] if i in self.pins else self.pins + [i]; json.dump(self.pins, open(PINS, "w")); self.kick()
    def listen(self):
        path = f"{os.environ['XDG_RUNTIME_DIR']}/hypr/{os.environ['HYPRLAND_INSTANCE_SIGNATURE']}/.socket2.sock"
        while True:
            try:
                s = socket.socket(socket.AF_UNIX); s.connect(path)
                for line in s.makefile(errors="replace"):
                    if line.startswith(("openwindow>", "closewindow>", "activewindowv2>", "movewindow>")): self.dirty.set()
            except OSError: pass
            time.sleep(2)
    def work(self):
        while True:
            self.dirty.wait(15); time.sleep(.08); self.dirty.clear(); wins = windows(); a = js("activewindow"); a = a if isinstance(a, dict) else {}
            ids = {w["address"]: self.apps.find(w["class"]) or "win:" + w["class"] for w in wins}; run = list(dict.fromkeys(ids[w["address"]] for w in sorted(wins, key=lambda w: w["pid"])))
            order = self.pins + [r for r in run if r not in self.pins]; st = dict(order=order, pinned=len(self.pins), count={r: list(ids.values()).count(r) for r in run}, front=ids.get(a.get("address")), active=a.get("address"), wins=wins)
            key = (order, st["count"], st["front"])
            if key == self.last:
                for d in self.docks: d.st = st
                if self.active == st["active"]: continue
            self.last, self.active = key, st["active"]; GLib.idle_add(lambda st=st: [d.draw(st) for d in self.docks] and False)

if len(sys.argv) == 3 and sys.argv[1] == "--open": a = Apps(); focus(a, sys.argv[2], windows()); sys.exit()
p = Gtk.CssProvider(); p.load_from_data(CSS); Gtk.StyleContext.add_provider_for_screen(Gdk.Screen.get_default(), p, 900)
Gtk.Settings.get_default().set_property("gtk-icon-theme-name", "Papirus-Dark")
M = Main(); Gtk.main()
