"""Shared by the Dusk widgets and Dusk AI: settings, the data feed, clock format and small GTK helpers."""
import json, os, socket, subprocess, threading, time, urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
SETTINGS = os.environ.get("DUSK_SETTINGS") or os.path.expanduser("~/.config/dusk/settings.json")
LAV, CYAN, PINK = (.706, .655, 1), (.404, .910, .976), (.957, .447, .714)

def load_settings():
    try:
        with open(SETTINGS) as f: return json.load(f)
    except FileNotFoundError: return {}
    except ValueError as e: print(f"settings: {SETTINGS} is not valid JSON: {e}", flush=True); return {}

CFG = load_settings()
AI = CFG.get("ai", {})                      # "ai": false turns Dusk AI off everywhere
AI_ON = AI is not False
AI = AI if isinstance(AI, dict) else {}
H24 = str(CFG.get("clock", 12)) == "24"
CLOCK, TIME = ("%H:%M", "%H:%M") if H24 else ("%-I:%M", "%-I:%M %p")   # big clock, times inside text

def read_feed(timeout):
    """The optional JSON feed: an http(s) URL, or a file path relative to the settings file."""
    url = CFG["feed_url"]
    if "://" not in url: url = "file://" + os.path.abspath(os.path.join(os.path.dirname(SETTINGS), url))
    with urllib.request.urlopen(url, timeout=timeout) as r: return json.load(r)

def sh(*cmd, timeout=3):
    try: return subprocess.run(cmd, capture_output=True, text=True, timeout=timeout).stdout.strip()
    except Exception: return ""

def hypr(*args):
    """hyprctl with JSON output; an empty list when Hyprland can't be asked."""
    try: return json.loads(sh("hyprctl", "-j", *args))
    except ValueError: return []

def hypr_events(names, fn):
    """Calls fn(line) for every Hyprland event whose name is in `names`. Runs on its own thread and reconnects."""
    path = f"{os.environ.get('XDG_RUNTIME_DIR', '')}/hypr/{os.environ.get('HYPRLAND_INSTANCE_SIGNATURE', '')}/.socket2.sock"
    def loop():
        while True:
            try:
                with socket.socket(socket.AF_UNIX) as s:
                    s.connect(path)
                    for line in s.makefile(errors="replace"):
                        if line.split(">>", 1)[0] in names: fn(line.strip())
            except OSError: pass
            time.sleep(2)
    threading.Thread(target=loop, daemon=True).start()

# Pages: every workspace is a page with its own set of widgets, like home screens on a phone.
PAGES_FILE = os.environ.get("DUSK_PAGES") or os.path.expanduser("~/.config/dusk/pages.json")
PRESETS = {"home": ("clock", "ask", "openbot", "plans", "calendar", "system", "services", "weather", "proxmox"), "media": ("media", "system", "calendar", "services"),
           "homelab": ("clock", "system", "services", "proxmox", "openbot", "plans"), "focus": ("clock", "ask"), "empty": (), **{k: tuple(v) for k, v in CFG.get("presets", {}).items()}}
def pages():
    """Workspace number (as text) to preset name. Workspaces that aren't listed show "home"."""
    p = {"1": "home", "2": "media", "3": "homelab", "4": "focus", "5": "empty", **CFG.get("pages", {})}
    try:
        with open(PAGES_FILE) as f: p.update(json.load(f))
    except (OSError, ValueError): pass
    return p

def gtk_helpers():
    """Imported late, so that command-line use (ai.py --toggle) stays fast."""
    import gi
    gi.require_version("Gdk", "3.0"); gi.require_version("Gtk", "3.0"); gi.require_version("GtkLayerShell", "0.1")
    from gi.repository import Gtk, GtkLayerShell as LS

    def label(text="", cls=None, **kw):
        l = Gtk.Label(label=text, **kw)
        if cls: css(l, cls, True)
        return l

    def box(vertical, spacing, cls=None):
        b = Gtk.Box(orientation=Gtk.Orientation.VERTICAL if vertical else Gtk.Orientation.HORIZONTAL, spacing=spacing)
        if cls: css(b, cls, True)
        return b

    def css(w, names, on):
        c = w.get_style_context()
        for n in names.split(): (c.add_class if on else c.remove_class)(n)

    def layer_window(ns, layer, edges, margin, monitor=None):
        w = Gtk.Window(); w.set_app_paintable(True)
        v = w.get_screen().get_rgba_visual()
        if v: w.set_visual(v)
        LS.init_for_window(w); LS.set_namespace(w, ns); LS.set_layer(w, layer)
        if monitor: LS.set_monitor(w, monitor)
        for e in edges: LS.set_anchor(w, e, True); LS.set_margin(w, e, margin)
        return w
    return label, box, css, layer_window
