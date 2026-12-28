#!/usr/bin/env python3
"""Dusk desktop widgets: clock, calendar, system panel, weather, home services, Proxmox cluster
and (optional) OpenBot and AI plan gauges. They sit on the wallpaper; SIGUSR1 (Super+A) raises them
above windows and back. Everything personal lives in ~/.config/dusk/settings.json."""
import calendar, datetime as dt, glob, json, math, os, re, shutil, signal, socket, subprocess, threading, time, urllib.parse, urllib.request
import gi
gi.require_version("Gdk", "3.0"); gi.require_version("Gtk", "3.0"); gi.require_version("GtkLayerShell", "0.1"); gi.require_version("PangoCairo", "1.0")
from gi.repository import Gtk, Gdk, GLib, GtkLayerShell as LS, Pango, PangoCairo
import cairo

SETTINGS = os.environ.get("DUSK_SETTINGS") or os.path.expanduser("~/.config/dusk/settings.json")

def load_settings():
    try:
        with open(SETTINGS) as f: return json.load(f)
    except FileNotFoundError: return {}
    except ValueError as e: print(f"settings: {SETTINGS} is not valid JSON: {e}", flush=True); return {}

CFG = load_settings()
MAIN = os.environ.get("DUSK_MAIN") or CFG.get("widget_monitor", "")  # screen that holds the widgets

def read_feed(timeout):
    """The optional JSON feed: an http(s) URL, or a file path relative to the settings file."""
    url = CFG["feed_url"]
    if "://" not in url: url = "file://" + os.path.abspath(os.path.join(os.path.dirname(SETTINGS), url))
    with urllib.request.urlopen(url, timeout=timeout) as r: return json.load(r)
HERE = os.path.dirname(os.path.abspath(__file__))
LAV, CYAN, PINK = (.706, .655, 1), (.404, .910, .976), (.957, .447, .714)
CSS = b"""
* { font-family: "Inter"; color: #e6e8ff; text-shadow: none; -gtk-icon-shadow: none; }
window { background: transparent; }
.panel { background: rgba(17,19,44,.62); border: 1px solid rgba(180,167,255,.28); border-radius: 20px; padding: 18px; }
.card { background: rgba(255,255,255,.055); border-radius: 14px; padding: 12px 14px; }
.title { font-weight: 600; font-size: 14px; }
.dim { color: rgba(214,219,255,.62); font-size: 12px; }
.icon { font-family: "Material Icons"; font-size: 18px; color: #b4a7ff; }
.time { font-family: "Inter Display"; font-weight: 200; font-size: 118px; color: rgba(255,255,255,.95); }
.date { font-family: "Inter Display"; font-weight: 500; font-size: 21px; color: rgba(255,255,255,.82); }
button { background: rgba(255,255,255,.06); background-image: none; border: none; box-shadow: none; border-radius: 12px; padding: 9px 0; }
button:hover { background: rgba(180,167,255,.30); }
button label { font-family: "Material Icons"; font-size: 20px; }
.pill { background: rgba(110,231,183,.16); color: #6ee7b7; border-radius: 10px; padding: 2px 10px; font-size: 11px; font-weight: 600; }
.pill.off { background: rgba(244,114,182,.18); color: #f9a8d4; }
.big { font-family: "Inter Display"; font-weight: 600; font-size: 24px; }
.day { font-size: 12px; min-width: 30px; min-height: 22px; border-radius: 11px; }
.day.today { background: #b4a7ff; color: #11132c; font-weight: 700; }
.day.other { color: rgba(214,219,255,.25); }
button.pve { padding: 2px 6px; border-radius: 8px; background: transparent; }
button.pve:hover { background: rgba(180,167,255,.26); }
button.pve label { font-family: "Inter"; font-size: 11px; }
button.pve .dot { font-size: 8px; color: #f472b6; }
button.pve .dot.up { color: #6ee7b7; }
.wx { font-family: "Material Icons"; font-size: 34px; color: #ffe3b0; }
.dow { font-size: 11px; color: rgba(180,167,255,.8); }
button.svc { padding: 7px 10px; border-radius: 10px; }
button.svc label { font-family: "Inter"; font-size: 12px; }
button.svc .dot { font-size: 9px; color: rgba(214,219,255,.3); }
button.svc .dot.up { color: #6ee7b7; }
button.svc .dot.down { color: #f472b6; }
button.nav { padding: 0; min-width: 24px; min-height: 22px; background: transparent; }
button.nav label { font-size: 18px; }
scale { padding: 0; min-height: 18px; }
scale trough { background: rgba(255,255,255,.12); border: none; border-radius: 6px; min-height: 6px; box-shadow: none; }
scale highlight { background: linear-gradient(to right, #b4a7ff, #67e8f9); background-image: linear-gradient(to right, #b4a7ff, #67e8f9); border: none; border-radius: 6px; }
scale slider { background: #fff; background-image: none; border: none; box-shadow: none; min-width: 14px; min-height: 14px; margin: -5px; border-radius: 9px; }
"""

def sh(*cmd):
    try: return subprocess.run(cmd, capture_output=True, text=True, timeout=3).stdout.strip()
    except Exception: return ""

def label(text="", cls=None, **kw):
    l = Gtk.Label(label=text, **kw)
    if cls: l.get_style_context().add_class(cls)
    return l

def box(vertical, spacing, cls=None):
    b = Gtk.Box(orientation=Gtk.Orientation.VERTICAL if vertical else Gtk.Orientation.HORIZONTAL, spacing=spacing)
    if cls: b.get_style_context().add_class(cls)
    return b

def layer_window(ns, layer, edges, margin, monitor=None):
    w = Gtk.Window(); w.set_app_paintable(True)
    v = w.get_screen().get_rgba_visual()
    if v: w.set_visual(v)
    LS.init_for_window(w); LS.set_namespace(w, ns); LS.set_layer(w, layer)
    if monitor: LS.set_monitor(w, monitor)
    for e in edges: LS.set_anchor(w, e, True); LS.set_margin(w, e, margin)
    return w

class Ring(Gtk.DrawingArea):
    def __init__(self, name, unit, color):
        super().__init__(); self.name, self.unit, self.color, self.v, self.shown = name, unit, color, 0, 0
        self.left = False; self.rad = 29; self.known = True; self.sub = None
        self.set_size_request(76, 90); self.connect("draw", self.draw_ring)
    def set(self, v):
        self.v = v
        if abs(self.v - self.shown) > .3: GLib.timeout_add(16, self.step)
    def step(self):
        self.shown += (self.v - self.shown) * .18; self.queue_draw()
        return abs(self.v - self.shown) > .3
    def text(self, c, s, font, cx, cy, a):
        l = PangoCairo.create_layout(c); l.set_font_description(Pango.FontDescription(font)); l.set_text(s, -1)
        w, h = l.get_pixel_size(); c.set_source_rgba(.92, .93, 1, a); c.move_to(cx - w / 2, cy - h / 2); PangoCairo.show_layout(c, l)
    def draw_ring(self, _, c):
        cx, cy, r = self.get_allocated_width() / 2, 36, self.rad
        c.set_line_width(6); c.set_line_cap(cairo.LINE_CAP_ROUND)
        c.set_source_rgba(*((*PINK, .5) if self.left and self.known and self.shown < .5 else (1, 1, 1, .10))); c.arc(cx, cy, r, 0, 2 * math.pi); c.stroke()
        hot = self.shown > 88 if not self.left else self.shown < 15; end = -math.pi / 2 + 2 * math.pi * min(max(self.shown, 1), 100) / 100
        g = cairo.LinearGradient(cx - r, cy - r, cx + r, cy + r)
        g.add_color_stop_rgb(0, *(PINK if hot else self.color)); g.add_color_stop_rgb(1, *(PINK if hot else LAV))
        if self.known and not (self.left and self.shown < .5): c.set_source(g); c.arc(cx, cy, r, -math.pi / 2, end); c.stroke()
        self.text(c, f"{self.shown:.0f}{self.unit}" if self.known else "\u2013", "Inter Semi-Bold 11", cx, cy, 1 if self.known else .5)
        self.text(c, self.name, "Inter 9" if not self.sub else "Inter Medium 9", cx, 82, .62 if not self.sub else .92)
        if self.sub: self.text(c, self.sub, "Inter 8", cx, 98, .55)

class Bars(Gtk.DrawingArea):
    N = 40
    def __init__(self):
        super().__init__(); self.v = [0] * self.N; self.set_size_request(-1, 84); self.connect("draw", self.draw_bars)
        threading.Thread(target=self.read, daemon=True).start()
    def read(self):
        while True:
            try:
                p = subprocess.Popen(["cava", "-p", f"{HERE}/../cava-panel.conf"], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True)
                for line in p.stdout:
                    v = [int(n) for n in line.strip().split(";") if n.isdigit()][:self.N]
                    if v and v != self.v: GLib.idle_add(self.update, v)
            except Exception: pass
            time.sleep(10)
    def update(self, v): self.v = v; self.queue_draw(); return False
    def draw_bars(self, _, c):
        W, H = self.get_allocated_width(), self.get_allocated_height(); s = W / len(self.v); bw = s * .58
        g = cairo.LinearGradient(0, H, 0, 0)
        g.add_color_stop_rgb(0, .45, .50, 1); g.add_color_stop_rgb(.55, *LAV); g.add_color_stop_rgb(1, *PINK)
        c.set_source(g)
        for i, n in enumerate(self.v):
            bh = max(bw, H * n / 100); X = i * s + (s - bw) / 2; Y = H - bh; r = bw / 2
            c.new_sub_path(); c.arc(X + r, Y + r, r, math.pi, 0); c.arc(X + r, H - r, r, 0, math.pi); c.close_path()
        c.fill()

class Slider(Gtk.Box):
    def __init__(self, icon, target):
        super().__init__(spacing=12); self.target, self.touched, self.busy = target, 0, False
        self.s = Gtk.Scale.new_with_range(Gtk.Orientation.HORIZONTAL, 0, 100, 1); self.s.set_draw_value(False)
        self.num = label("0%", "dim", width_chars=4, xalign=1)
        self.pack_start(label(icon, "icon"), False, False, 0); self.pack_start(self.s, True, True, 0); self.pack_start(self.num, False, False, 0)
        self.s.connect("value-changed", self.changed)
    def changed(self, s):
        self.num.set_text(f"{s.get_value():.0f}%")
        if not self.busy:
            self.touched = time.time(); subprocess.Popen(["wpctl", "set-volume", self.target, f"{s.get_value():.0f}%"])
    def show_value(self, v):
        if time.time() - self.touched > 2: self.busy = True; self.s.set_value(v); self.busy = False

class Column:
    """One side of the screen: a stack of cards in a single layer window."""
    all, raised = [], False
    def __init__(self, side, monitor, end=LS.Edge.TOP):
        self.win = layer_window("dusk-panel", LS.Layer.BOTTOM, (end, side), 14, monitor)
        self.box = box(True, 12); self.win.add(self.box); Column.all.append(self)
    def card(self):
        c = box(True, 12, "panel"); c.set_size_request(384, -1); self.box.add(c); return c
    @classmethod
    def toggle(cls):
        cls.raised = not cls.raised
        for c in cls.all: LS.set_layer(c.win, LS.Layer.OVERLAY if cls.raised else LS.Layer.BOTTOM)
        return True
    @classmethod
    def lower(cls):
        if cls.raised: cls.toggle()

def header(card, title, right=None):
    h = box(False, 8); h.pack_start(label(title, "title"), False, False, 0)
    if right: h.pack_end(right, False, False, 0)
    card.add(h); return h

def css(w, name, on):
    c = w.get_style_context(); (c.add_class if on else c.remove_class)(name)

def every(seconds, fn):
    def loop():
        while True:
            try: fn()
            except Exception as e: print("widget:", e, flush=True)
            time.sleep(seconds)
    threading.Thread(target=loop, daemon=True).start()

class Week(Gtk.DrawingArea):
    """AI tasks per day, last 7 days."""
    def __init__(self): super().__init__(); self.v = []; self.set_size_request(120, 46); self.connect("draw", self.paint)
    def set(self, v): self.v = v; self.queue_draw()
    def paint(self, _, c):
        W, H = self.get_allocated_width(), self.get_allocated_height(); top = max([n for _, n in self.v] + [1]); s = W / 7
        for i, (d, n) in enumerate(self.v):
            h = max(4, (H - 14) * n / top); x = i * s + s * .22; w = s * .56; last = i == len(self.v) - 1
            c.set_source_rgba(*((*CYAN, 1) if last else (*LAV, .55 if n else .2))); c.rectangle(x, H - 14 - h, w, h); c.fill()
            l = PangoCairo.create_layout(c); l.set_font_description(Pango.FontDescription("Inter 7")); l.set_text(d, -1)
            c.set_source_rgba(.85, .87, 1, .6); c.move_to(x + w / 2 - l.get_pixel_size()[0] / 2, H - 11); PangoCairo.show_layout(c, l)

class OpenBot:
    """OpenBot server card and the plan gauges of the paid AI models."""
    MODELS = (("codex", "ChatGPT"), ("claude", "Claude"), ("grok", "Grok"), ("antigravity", "Gemini"), ("mistral", "Mistral"))
    def __init__(self, column):
        c = column.card(); self.pill = label("...", "pill"); css(self.pill, "off", True); h = header(c, "OpenBot", self.pill)
        ic = Gtk.IconTheme.get_default()
        try: im = Gtk.Image.new_from_pixbuf(ic.load_icon("openbot", 22, Gtk.IconLookupFlags.FORCE_SIZE)); h.pack_start(im, False, False, 0); h.reorder_child(im, 0)
        except GLib.Error: pass
        body = box(False, 10, "card"); self.n = {}
        for k, t in (("tasks", "AI tasks today"), ("messages", "Messages")):
            b = box(True, 0); self.n[k] = label("0", "big", xalign=0); b.add(self.n[k]); b.add(label(t, "dim", xalign=0)); body.pack_start(b, True, True, 0)
        self.week = Week(); body.pack_end(self.week, False, False, 0); c.add(body)
        foot = box(False, 8); self.info = label("", "dim", xalign=0, ellipsize=Pango.EllipsizeMode.END); foot.pack_start(self.info, True, True, 0)
        b = Gtk.Button(label="Open OpenBot"); b.get_style_context().add_class("svc"); b.connect("clicked", self.open); foot.pack_end(b, False, False, 0); c.add(foot)
        g = column.card(); self.age = label("", "dim"); header(g, "AI plans left", self.age); row = box(False, 0, "card"); row.set_homogeneous(True); self.r = {}
        for k, t in self.MODELS:
            r = self.r[k] = Ring(t, "%", CYAN); r.set_size_request(60, 106); r.rad = 25; r.left = True; r.known = False; r.sub = "no data"; row.add(r)
        g.add(row); every(30, self.poll)
    def open(self, *_):
        Column.lower(); subprocess.Popen([f"{HERE}/dock.py", "--open", "openbot"])
    def poll(self):
        try: d = read_feed(8)
        except Exception: d = None
        GLib.idle_add(self.show, d)
    def show(self, d):
        on = bool(d) and d["openbot"].get("state") == "online"
        self.pill.set_text("Online" if on else "Offline"); css(self.pill, "off", not on)
        if not d: self.info.set_text("Can't reach the server"); return False
        o = d["openbot"]; days = o.get("days", {}); today = dt.date.today()
        for k in self.n: self.n[k].set_text(str(days.get(str(today), {}).get(k, 0)))
        self.week.set([((today - dt.timedelta(i)).strftime("%a")[0], days.get(str(today - dt.timedelta(i)), {}).get("tasks", 0)) for i in range(6, -1, -1)])
        used = (o["memTotalMiB"] - o["memFreeMiB"]) / 1024 if o.get("memTotalMiB") else 0
        self.info.set_text(f"{o.get('server') or 'server'}  \u00b7  v{o.get('version') or '?'}  \u00b7  {used:.1f} GB in use")
        u = d.get("usage", {}); acc = {a["provider"]: a["windows"] for a in u.get("accounts", [])}; now = dt.datetime.now(dt.timezone.utc)
        t = lambda x: dt.datetime.fromisoformat(x.replace("Z", "+00:00"))
        if u.get("readAt"): self.age.set_text("checked " + t(u["readAt"]).astimezone().strftime("%b %-d, %-I:%M %p"))
        for k, r in self.r.items():
            w = min(acc.get(k) or [], key=lambda x: x["percentLeft"], default=None); r.known = bool(w); tip = "OpenBot gets no usage figure for this one"
            r.sub = "no data"
            if w:
                at = t(w["resetsAt"]) if w.get("resetsAt") else None
                if at and at <= now: r.known = False; r.sub = "just reset"; tip = "New period started; the next check brings the new figure"
                else:
                    r.set(w["percentLeft"]); r.sub = at.astimezone().strftime("%b %-d") if at else w["window"]
                    tip = f"{w['window'].capitalize()} plan: {w['percentLeft']:.0f}% left" + (f", resets {at.astimezone().strftime('%A, %B %-d, %-I:%M %p')}" if at else "")
            r.set_tooltip_text(tip); r.queue_draw()
        return False

class Weather:
    """Current weather and five days from Open-Meteo (no key). Refreshes every 10 minutes."""
    def __init__(self, column, w):
        metric = w.get("units", "metric") == "metric"; self.wind = "km/h" if metric else "mph"
        q = dict(latitude=w["latitude"], longitude=w["longitude"], timezone="auto", forecast_days=5,
                 current="temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day",
                 daily="weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max",
                 temperature_unit="celsius" if metric else "fahrenheit", wind_speed_unit="kmh" if metric else "mph")
        self.url = "https://api.open-meteo.com/v1/forecast?" + urllib.parse.urlencode(q)
        c = column.card(); c.set_spacing(8); self.upd = label("", "dim"); header(c, w.get("city", "Weather"), self.upd)
        now = box(False, 12, "card"); self.icon = label("\ue2bd", "wx"); now.pack_start(self.icon, False, False, 0)
        self.temp = label("\u2013", "big"); now.pack_start(self.temp, False, False, 0)
        t = box(True, 0); self.cond = label("Loading", "title", xalign=0); self.more = label("", "dim", xalign=0); t.add(self.cond); t.add(self.more); now.pack_start(t, True, True, 0); c.add(now)
        row = box(False, 0, "card"); row.set_homogeneous(True); self.days = []
        for _ in range(5):
            b = box(True, 2); d = (label("", "dow"), label("", "icon"), label("", "dim")); [b.add(x) for x in d]; row.add(b); self.days.append(d)
        c.add(row); every(600, self.poll)
    @staticmethod
    def look(code, day=1):
        if code == 0: return ("\ue430" if day else "\uea46"), "Clear"
        if code in (1, 2): return ("\ue42d" if day else "\uea46"), "Partly cloudy"
        if code == 3: return "\ue2bd", "Cloudy"
        if code in (45, 48): return "\ue3c7", "Fog"
        if 71 <= code <= 77 or code in (85, 86): return "\ueb3b", "Snow"
        if code >= 95: return "\ue3e7", "Thunderstorms"
        return "\ue798", ("Drizzle" if code < 60 else "Rain")
    def poll(self):
        try: d = json.load(urllib.request.urlopen(self.url, timeout=10))
        except Exception: d = None
        GLib.idle_add(self.show, d)
    def show(self, d):
        if not d:
            self.upd.set_text("no connection"); return False
        n, f = d["current"], d["daily"]; ic, text = self.look(n["weather_code"], n["is_day"])
        self.icon.set_text(ic); self.temp.set_text(f"{n['temperature_2m']:.0f}\u00b0"); self.cond.set_text(text)
        self.more.set_text(f"Feels {n['apparent_temperature']:.0f}\u00b0  \u00b7  {n['relative_humidity_2m']}% humid  \u00b7  {n['wind_speed_10m']:.0f} {self.wind}")
        self.upd.set_text(time.strftime("updated %-I:%M %p"))
        for i, (name, icon, temps) in enumerate(self.days):
            day = dt.date.fromisoformat(f["time"][i]); rain = f["precipitation_probability_max"][i]
            name.set_text("Today" if day == dt.date.today() else day.strftime("%a")); icon.set_text(self.look(f["weather_code"][i])[0])
            temps.set_text(f"{f['temperature_2m_max'][i]:.0f}\u00b0 / {f['temperature_2m_min'][i]:.0f}\u00b0")
            icon.get_parent().set_tooltip_text(f"{self.look(f['weather_code'][i])[1]}, {rain or 0}% chance of rain")
        return False

class Bar(Gtk.DrawingArea):
    def __init__(self): super().__init__(); self.v = 0; self.set_size_request(54, 6); self.set_valign(Gtk.Align.CENTER); self.connect("draw", self.paint)
    def set(self, v): self.v = v; self.queue_draw()
    def paint(self, _, c):
        W, H = self.get_allocated_width(), self.get_allocated_height(); r = H / 2
        for width, rgba in ((W, (1, 1, 1, .12)), (max(H, W * self.v / 100), (*(PINK if self.v > 85 else CYAN), 1))):
            c.new_sub_path(); c.arc(r, r, r, math.pi / 2, 3 * math.pi / 2); c.arc(width - r, r, r, -math.pi / 2, math.pi / 2); c.close_path(); c.set_source_rgba(*rgba); c.fill()

class Proxmox:
    """The cluster: CPU and memory per node, and every container. A click opens it in Proxmox."""
    def __init__(self, column, nodes_cfg):
        self.NODES = nodes_cfg; wide = max([5] + [len(n) for n in nodes_cfg])
        c = column.card(); c.set_spacing(10); self.sum = label("connecting", "dim"); header(c, "Proxmox", self.sum)
        nodes = box(True, 2, "card"); self.rows = {}
        for n, u in self.NODES.items():
            b, r = self.item(u); dot = label("\u25cf", "dot"); r.pack_start(dot, False, False, 0); r.pack_start(label(n, width_chars=wide, xalign=0), False, False, 0)
            cells = []
            for t in ("CPU", "RAM"):
                bar, pct = Bar(), label("\u2013", "dim", width_chars=4, xalign=1); r.pack_start(label(t, "dow"), False, False, 0); r.pack_start(bar, True, True, 0); r.pack_start(pct, False, False, 0); cells.append((bar, pct))
            nodes.add(b); self.rows[n] = (b, dot, cells)
        c.add(nodes); self.grid = Gtk.Grid(column_homogeneous=True, column_spacing=2, row_spacing=1); self.grid.get_style_context().add_class("card"); c.add(self.grid)
        self.guests = {}; every(30, self.poll)
    def item(self, url):
        b = Gtk.Button(); b.get_style_context().add_class("pve"); r = box(False, 6); b.add(r); b.url = url
        b.connect("clicked", lambda w: (Column.lower(), subprocess.Popen(["xdg-open", w.url], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL))); return b, r
    def poll(self):
        try: d = read_feed(15).get("pve")
        except Exception: d = None
        GLib.idle_add(self.show, d)
    def show(self, d):
        if not d:
            self.sum.set_text("no connection")
            for _, dot, _ in self.rows.values(): css(dot, "up", False)
            return False
        for n in d["nodes"]:
            if n["name"] in self.rows:
                _, dot, cells = self.rows[n["name"]]; css(dot, "up", n["online"])
                for (bar, pct), v in zip(cells, (n["cpu"], n["mem"])): bar.set(v); pct.set_text(f"{v}%")
        if [g["id"] for g in d["guests"]] != list(self.guests):
            for w in self.grid.get_children(): w.destroy()
            self.guests = {}
            for i, g in enumerate(d["guests"]):
                b, r = self.item(""); dot = label("\u25cf", "dot"); name = label("", xalign=0, ellipsize=Pango.EllipsizeMode.END, max_width_chars=13)
                r.pack_start(dot, False, False, 0); r.pack_start(name, True, True, 0); self.grid.attach(b, i % 3, i // 3, 1, 1); self.guests[g["id"]] = (b, dot, name)
            self.grid.show_all()
        for g in d["guests"]:
            b, dot, name = self.guests[g["id"]]; name.set_text(g["name"]); css(dot, "up", g["running"])
            b.url = f"{self.NODES.get(g['node'], next(iter(self.NODES.values())))}/#v1:0:={g['type']}%2F{g['id']}"
            b.set_tooltip_text(f"{g['id']} {g['name']} on {g['node']}\n" + (f"CPU {g['cpu']}%  \u00b7  memory {g['mem']}%" if g["running"] else "stopped"))
        up = sum(g["running"] for g in d["guests"]); v = d.get("storage")
        self.sum.set_text(f"{up} of {len(d['guests'])} running" + (f"  \u00b7  {v['name']} {v['percent']}% full" if v else ""))
        return False

class Calendar:
    def __init__(self, column):
        self.c = column.card(); self.off = 0; self.seen = None; h = box(False, 2); self.t = label("", "title"); h.pack_start(self.t, True, True, 0); self.t.set_xalign(0)
        for ic, d in (("\ue5cb", -1), ("\ue5cc", 1)):
            b = Gtk.Button(label=ic); b.get_style_context().add_class("nav"); b.connect("clicked", lambda _, d=d: self.move(d)); h.pack_start(b, False, False, 0)
        self.c.set_spacing(6); self.c.add(h); self.g = Gtk.Grid(column_homogeneous=True, row_spacing=1); self.c.add(self.g); self.tick(); GLib.timeout_add_seconds(30, self.tick)
    def move(self, d): self.off += d; self.draw()
    def tick(self):
        if self.seen != dt.date.today(): self.seen = dt.date.today(); self.off = 0; self.draw()
        return True
    def draw(self):
        for w in self.g.get_children(): self.g.remove(w)
        n = self.seen.year * 12 + self.seen.month - 1 + self.off; y, m = n // 12, n % 12 + 1; self.t.set_text(f"{calendar.month_name[m]} {y}")
        for i, d in enumerate("SMTWTFS"): self.g.attach(label(d, "dow"), i, 0, 1, 1)
        for r, wk in enumerate(calendar.Calendar(6).monthdatescalendar(y, m)):
            for i, d in enumerate(wk):
                l = label(str(d.day), "day"); css(l, "today", d == self.seen); css(l, "other", d.month != m); l.set_halign(Gtk.Align.CENTER); self.g.attach(l, i, r + 1, 1, 1)
        self.g.show_all()

class Homelab:
    """Live dot for each service; a click opens it."""
    def __init__(self, column, services):
        self.S = [(x["name"], x["url"]) for x in services]
        c = column.card(); self.sum = label("", "dim"); header(c, "Homelab", self.sum); g = Gtk.Grid(column_homogeneous=True, column_spacing=8, row_spacing=8); self.d = {}
        for i, (n, u) in enumerate(self.S):
            b = Gtk.Button(); b.get_style_context().add_class("svc"); r = box(False, 7); self.d[n] = label("\u25cf", "dot"); r.pack_start(self.d[n], False, False, 0); r.pack_start(label(n), False, False, 0)
            b.add(r); b.set_tooltip_text(u); b.connect("clicked", self.go, u); g.attach(b, i % 3, i // 3, 1, 1)
        c.add(g); every(30, self.poll)
    def go(self, _, u): Column.lower(); subprocess.Popen(["xdg-open", u], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    def poll(self):
        up = {}
        for n, u in self.S:
            x = urllib.parse.urlsplit(u)
            try: socket.create_connection((x.hostname, x.port or (443 if x.scheme == "https" else 80)), 1.5).close(); up[n] = True
            except OSError: up[n] = False
        GLib.idle_add(self.show, up)
    def show(self, up):
        for n, v in up.items(): css(self.d[n], "up", v); css(self.d[n], "down", not v)
        self.sum.set_text(f"{sum(up.values())} of {len(up)} online"); return False

class Panel:
    def __init__(self, column):
        root = column.card()
        head = box(False, 8); head.pack_start(label("System", "title"), False, False, 0); self.up = label("", "dim"); head.pack_end(self.up, False, False, 0)
        root.add(head)
        viz = box(True, 0, "card"); viz.add(Bars()); root.add(viz)
        rings = box(False, 0, "card"); rings.set_homogeneous(True)
        self.rings = {k: Ring(n, u, c) for k, n, u, c in (("cpu", "CPU", "%", CYAN), ("ram", "Memory", "%", LAV), ("temp", "Temp", "\u00b0", PINK), ("disk", "Disk", "%", CYAN))}
        for r in self.rings.values(): rings.add(r)
        root.add(rings)
        snd = box(True, 10, "card"); self.vol = Slider("\ue050", "@DEFAULT_AUDIO_SINK@"); self.mic = Slider("\ue029", "@DEFAULT_AUDIO_SOURCE@")
        snd.add(self.vol); snd.add(self.mic); root.add(snd)
        self.media = box(False, 10, "card"); tx = box(True, 2)
        self.song = label("", "title", xalign=0, ellipsize=Pango.EllipsizeMode.END, max_width_chars=22); self.artist = label("", "dim", xalign=0, ellipsize=Pango.EllipsizeMode.END, max_width_chars=26)
        tx.add(self.song); tx.add(self.artist); self.media.pack_start(tx, True, True, 0)
        self.play = None
        for ic, cmd in (("\ue045", "previous"), ("\ue037", "play-pause"), ("\ue044", "next")):
            b = Gtk.Button(label=ic); b.set_size_request(38, -1); b.connect("clicked", lambda _, c=cmd: subprocess.Popen(["playerctl", c])); self.media.pack_start(b, False, False, 0)
            if cmd == "play-pause": self.play = b
        self.media.set_no_show_all(True); root.add(self.media)
        row = box(False, 8); row.set_homogeneous(True)
        for ic, tip, cmd in (("\ue3b0", "Screenshot", "shot.sh"), ("\ue312", "Keyboard shortcuts", "keys.sh"), ("\ue897", "Lock", "hyprlock"), ("\ue8ac", "Power", "power.sh")):
            b = Gtk.Button(label=ic); b.set_tooltip_text(tip); b.connect("clicked", self.run, cmd); row.add(b)
        root.add(row)
        threading.Thread(target=self.poll, daemon=True).start()
    def run(self, _, cmd):
        Column.lower()
        subprocess.Popen([f"{HERE}/{cmd}" if cmd.endswith(".sh") else cmd])
    def poll(self):
        temp = next((p + "/temp1_input" for p in glob.glob("/sys/class/hwmon/hwmon*") if open(p + "/name").read().strip() in ("coretemp", "k10temp")), None)
        last = None
        while True:
            try:
                n = [int(v) for v in open("/proc/stat").readline().split()[1:9]]; idle, tot = n[3] + n[4], sum(n)
                cpu = 100 * (1 - (idle - last[0]) / max(1, tot - last[1])) if last else 0; last = (idle, tot)
                m = dict(re.findall(r"(\w+):\s+(\d+)", open("/proc/meminfo").read())); du = shutil.disk_usage("/")
                up = int(float(open("/proc/uptime").read().split()[0])); d, hh, mm = up // 86400, up // 3600 % 24, up // 60 % 60
                vol = [float((re.findall(r"[\d.]+", sh("wpctl", "get-volume", t)) or [0])[0]) * 100 for t in ("@DEFAULT_AUDIO_SINK@", "@DEFAULT_AUDIO_SOURCE@")]
                GLib.idle_add(self.apply, dict(cpu=cpu, ram=100 * (1 - int(m["MemAvailable"]) / int(m["MemTotal"])), temp=int(open(temp).read()) / 1000 if temp else 0, disk=100 * du.used / du.total),
                              "up " + (f"{d}d {hh}h" if d else f"{hh}h {mm}m"), vol, sh("playerctl", "metadata", "--format", "{{status}}\t{{title}}\t{{artist}}").split("\t"))
            except Exception as e: print("panel:", e, flush=True)
            time.sleep(2)
    def apply(self, r, up, vol, med):
        for k, v in r.items(): self.rings[k].set(v)
        self.up.set_text(up); self.vol.show_value(vol[0]); self.mic.show_value(vol[1])
        if len(med) == 3 and med[1]:
            self.song.set_text(med[1]); self.artist.set_text(med[2]); self.play.set_label("\ue034" if med[0] == "Playing" else "\ue037")
            self.media.set_no_show_all(False); self.media.show_all()
        else: self.media.hide()
        return False

def main():
    p = Gtk.CssProvider(); p.load_from_data(CSS); Gtk.StyleContext.add_provider_for_screen(Gdk.Screen.get_default(), p, 900)
    d = Gdk.Display.get_default(); mons = [d.get_monitor(i) for i in range(d.get_n_monitors())]; main_mon = mons[0]
    try:
        pos = {m["name"]: (m["x"], m["y"]) for m in json.loads(sh("hyprctl", "monitors", "-j"))}
        main_mon = next((m for m in mons if (m.get_geometry().x, m.get_geometry().y) == pos.get(MAIN)), mons[0])
    except Exception: pass
    clocks = []
    for m in mons:
        w = layer_window("dusk-clock", LS.Layer.BOTTOM, (), 0, m)
        b = box(True, 0); t, dt = label("", "time"), label("", "date"); b.add(t); b.add(dt); w.add(b); w.show_all(); clocks.append((t, dt))
    def tick():
        for t, dt in clocks: t.set_text(time.strftime("%-I:%M")); dt.set_text(time.strftime("%A, %B %-d"))
        return True
    tick(); GLib.timeout_add_seconds(1, tick)
    left, right = Column(LS.Edge.LEFT, main_mon), Column(LS.Edge.RIGHT, main_mon)
    if CFG.get("openbot") and CFG.get("feed_url"): OpenBot(left)
    Calendar(left); Panel(right)
    if CFG.get("services"): Homelab(right, CFG["services"])
    if CFG.get("weather"): Weather(right, CFG["weather"])
    nodes = CFG.get("proxmox", {}).get("nodes")
    if nodes and CFG.get("feed_url"): Proxmox(Column(LS.Edge.LEFT, main_mon, LS.Edge.BOTTOM), nodes)
    for c in Column.all: c.win.show_all()
    try:
        from gi.repository import GLibUnix
        GLibUnix.signal_add(GLib.PRIORITY_DEFAULT, signal.SIGUSR1, Column.toggle)
    except (ImportError, AttributeError): GLib.unix_signal_add(GLib.PRIORITY_DEFAULT, signal.SIGUSR1, Column.toggle)
    signal.signal(signal.SIGINT, signal.SIG_DFL); Gtk.main()
main()
