#!/usr/bin/env python3
"""Dusk AI: a large overlay for talking to Claude about anything, including this desktop.
ai.py shows or hides it (starting it when needed). --screen attaches the screen, --daemon starts hidden."""
import os, socket, sys

SOCK = os.path.join(os.environ.get("XDG_RUNTIME_DIR", "/tmp"), f"dusk-ai-{os.environ.get('HYPRLAND_INSTANCE_SIGNATURE', '')[-12:]}.sock")
WANT = {"--screen": "screen", "--daemon": "daemon"}.get(sys.argv[1] if len(sys.argv) > 1 else "", "toggle")
try:   # a running Dusk AI answers in a few milliseconds, before any toolkit is loaded
    with socket.socket(socket.AF_UNIX) as s: s.settimeout(1); s.connect(SOCK); s.sendall(WANT.encode())
    sys.exit()
except OSError: pass

import base64, cairo, datetime as dt, math, signal, subprocess, threading
from dusk_common import AI_ON, CFG, CYAN, LAV, gtk_helpers, hypr
if not AI_ON: sys.exit("Dusk AI is turned off in settings.json")
label, box, css, layer_window = gtk_helpers()
from gi.repository import Gdk, GdkPixbuf, GLib, Gtk, GtkLayerShell as LS, Pango
import ai_core as core

WIDTH = 760   # reading width of the conversation
CSS = b"""
* { font-family: "Inter"; color: #e6e8ff; text-shadow: none; -gtk-icon-shadow: none; outline-style: none; }
window.ai { background: transparent; }
.scrim { background: rgba(4,5,14,.58); }
.sheet { background: rgba(9,11,24,.93); border: 1px solid rgba(103,232,249,.38); border-radius: 8px; }
.side { background: rgba(8,10,28,.42); border-right: 1px solid rgba(180,167,255,.13); border-radius: 7px 0 0 7px; padding: 18px 12px 14px; }
.brand { font-family: "JetBrains Mono"; font-weight: 700; font-size: 16px; }
.dim { color: rgba(214,219,255,.72); font-size: 12px; }
.group { font-family: "JetBrains Mono"; color: rgba(196,186,255,.85); font-size: 11px; font-weight: 600; padding: 12px 10px 4px; }
.g { font-family: "Material Icons"; font-size: 18px; }
button { background: transparent; background-image: none; border: 1px solid transparent; box-shadow: none; border-radius: 5px; padding: 7px 10px; transition: background 140ms ease; }
button:hover { background: rgba(180,167,255,.18); }
button:focus { border-color: rgba(103,232,249,.75); }
button:disabled, button:disabled label { opacity: .5; }
button.icon { padding: 5px 7px; }
button.new { background: rgba(180,167,255,.16); border-color: rgba(180,167,255,.26); padding: 9px 12px; font-weight: 600; }
button.new:hover { background: rgba(180,167,255,.30); }
button.chat { padding: 8px 10px; font-size: 13px; }
button.chat label { color: rgba(230,232,255,.86); }
button.chat.on { background: rgba(255,255,255,.10); } button.chat.on label { color: #fff; }
button.del { opacity: .4; } button.del:hover, button.del:focus, button.del.sure { opacity: 1; } button.del.sure label { color: #f9a8d4; }
button.pill { border-color: rgba(180,167,255,.24); border-radius: 5px; padding: 4px 8px 4px 13px; font-size: 12px; font-weight: 500; }
.head { padding: 14px 18px 10px 26px; } .head .t { font-family: "JetBrains Mono"; font-weight: 600; font-size: 13px; }
.hello { font-family: "JetBrains Mono"; font-weight: 300; font-size: 34px; color: #fff; }
.lead { font-size: 15px; color: rgba(222,226,255,.80); }
button.idea { background: rgba(255,255,255,.055); border-color: rgba(180,167,255,.14); border-radius: 6px; padding: 15px 16px; }
button.idea:hover { background: rgba(180,167,255,.17); border-color: rgba(180,167,255,.40); }
button.idea .g { color: #b4a7ff; font-size: 22px; } button.idea .t { font-weight: 600; font-size: 14px; }
.setup { background: rgba(255,227,176,.09); border: 1px solid rgba(255,227,176,.28); border-radius: 6px; padding: 16px 18px; }
.said { background: rgba(180,167,255,.20); border-radius: 8px 8px 2px 8px; padding: 10px 15px; font-size: 14px; }
.md { font-size: 14px; } .md.h1 { font-size: 20px; font-weight: 600; } .md.h2 { font-size: 17px; font-weight: 600; } .md.h3 { font-size: 15px; font-weight: 600; }
.md link, .md *:link { color: #67e8f9; }
.quote { border-left: 3px solid rgba(180,167,255,.55); padding: 2px 0 2px 14px; } .quote label { color: rgba(222,226,255,.82); }
.rule { background: rgba(230,232,255,.15); min-height: 1px; }
.code { background: rgba(6,8,24,.72); border: 1px solid rgba(180,167,255,.15); border-radius: 6px; }
.code .bar { padding: 5px 6px 3px 14px; } .code .bar button { padding: 2px 9px; font-size: 12px; }
.code .src { font-family: "JetBrains Mono"; font-size: 13px; padding: 3px 14px 13px; color: #d6dbff; }
.table { background: rgba(255,255,255,.04); border: 1px solid rgba(180,167,255,.15); border-radius: 6px; padding: 5px 0; }
.table label { padding: 7px 16px; font-size: 13px; } .table .th { color: rgba(196,186,255,.95); font-weight: 600; font-size: 12px; } .table .line { background: rgba(230,232,255,.09); min-height: 1px; }
.step { font-size: 12.5px; color: rgba(214,219,255,.78); } .step.g { font-size: 16px; color: #b4a7ff; } .step.bad { color: #f9a8d4; }
.thought { border-left: 2px solid rgba(180,167,255,.30); padding: 2px 0 2px 13px; } .thought label { font-size: 12.5px; color: rgba(214,219,255,.74); }
button.why { padding: 2px 8px 2px 4px; } button.why label { color: rgba(214,219,255,.78); font-size: 12.5px; } button.why .g { font-size: 16px; }
.ask { background: rgba(103,232,249,.07); border: 1px solid rgba(103,232,249,.32); border-radius: 6px; padding: 13px 16px; }
button.yes, button.no { padding: 7px 16px; } button.yes { background: #b4a7ff; } button.yes label { color: #11132c; font-weight: 600; } button.yes:hover { background: #cdc4ff; }
button.no { background: rgba(255,255,255,.08); }
.error { background: rgba(244,114,182,.10); border: 1px solid rgba(244,114,182,.34); border-radius: 6px; padding: 9px 10px 9px 15px; } .error label { font-size: 13px; }
.compose { background: rgba(255,255,255,.075); border: 1px solid rgba(180,167,255,.28); border-radius: 8px; padding: 10px 10px 9px 12px; }
.compose.on { border-color: rgba(103,232,249,.60); }
textview, textview text { background: transparent; color: #f1f2ff; font-size: 15px; caret-color: #67e8f9; }
textview text selection, label selection, entry selection { background: #6f62c9; color: #fff; }
.hint { font-size: 15px; color: rgba(214,219,255,.62); }
button.tog { border-radius: 5px; padding: 4px 11px 4px 8px; } button.tog label { font-size: 12px; color: rgba(214,219,255,.76); } button.tog .g { font-size: 17px; }
button.tog.on { background: rgba(103,232,249,.13); } button.tog.on label { color: #a3f2fc; }
.chip { background: rgba(180,167,255,.17); border-radius: 5px; padding: 4px 4px 4px 9px; } .chip label { font-size: 12px; } .chip button { padding: 0 4px; }
button.send { background: linear-gradient(135deg, #b4a7ff, #67e8f9); background-image: linear-gradient(135deg, #b4a7ff, #67e8f9); border-radius: 6px; padding: 0; min-width: 34px; min-height: 34px; }
button.send label { color: #11132c; font-size: 20px; } button.send:disabled { background: rgba(255,255,255,.12); background-image: none; } button.send:disabled label { color: #e6e8ff; }
entry { background: rgba(255,255,255,.065); border: 1px solid transparent; border-radius: 5px; padding: 6px 10px; box-shadow: none; font-size: 13px; caret-color: #67e8f9; } entry:focus { border-color: rgba(180,167,255,.55); } entry image { color: rgba(214,219,255,.6); }
scrolledwindow, viewport { background: transparent; border: none; } scrolledwindow undershoot, scrolledwindow overshoot { background: none; }
scrollbar, scrollbar trough { background: transparent; border: none; } scrollbar slider { background: rgba(180,167,255,.34); border-radius: 6px; min-width: 5px; min-height: 5px; border: 3px solid transparent; }
popover, popover.background { background: #0d1020; border: 1px solid rgba(103,232,249,.45); border-radius: 6px; padding: 5px; box-shadow: 0 8px 24px rgba(0,0,0,.5); } button.pickone { border-radius: 4px; padding: 7px 14px 7px 6px; }
tooltip { background: rgba(17,19,44,.97); border-radius: 9px; }
"""

def glyph(g, cls=""): return label(g, ("g " + cls).strip())
def button(child, cls, fn, tip=None):
    b = Gtk.Button(); b.add(child if isinstance(child, Gtk.Widget) else label(child))
    if cls: css(b, cls, True)
    if tip: b.set_tooltip_text(tip); b.get_accessible().set_name(tip)
    b.connect("clicked", lambda _: fn()); return b
def titled(icon, text, spacing=8, cls=None): b = box(False, spacing); b.add(glyph(icon)); b.add(label(text, cls)); return b
def clear(w): [c.destroy() for c in w.get_children()]
def copy(text): Gtk.Clipboard.get(Gdk.SELECTION_CLIPBOARD).set_text(text, -1)

def small_jpeg(png, side=2560):
    """The picture as JPEG, at most `side` pixels wide or high. Not every build of grim can write JPEG itself."""
    l = GdkPixbuf.PixbufLoader(); l.write(png); l.close(); p = l.get_pixbuf(); w, h = p.get_width(), p.get_height(); k = min(1, side / max(w, h))
    if k < 1: p = p.scale_simple(int(w * k), int(h * k), GdkPixbuf.InterpType.BILINEAR)
    return p.save_to_bufferv("jpeg", ["quality"], ["84"])[1]

class Orb(Gtk.DrawingArea):
    """The wallpaper's moon. It glows while Claude is working."""
    def __init__(self, size):
        super().__init__(); self.busy = False; self.t = 0; self.timer = 0; self.set_size_request(size, size); self.set_valign(Gtk.Align.CENTER); self.connect("draw", self.paint)
    def set_busy(self, on):
        self.busy = on
        if on and not self.timer: self.timer = GLib.timeout_add(33, self.step)
        self.queue_draw()
    def step(self):
        self.t += .033; self.queue_draw()
        if self.busy and self.get_mapped(): return True
        self.timer = 0; return False
    def paint(self, _, c):
        s = min(self.get_allocated_width(), self.get_allocated_height()); m = s / 2; r = s * .29; k = .5 + .5 * math.sin(self.t * 3.4) if self.busy else .35
        g = cairo.RadialGradient(m, m, r * .7, m, m, m)
        for at, rgb, a in ((0, LAV, .75 * (.45 + .55 * k)), (.45, CYAN, .30 * (.4 + .6 * k)), (1, CYAN, 0)): g.add_color_stop_rgba(at, *rgb, a)
        c.set_source(g); c.paint()
        g = cairo.LinearGradient(0, m - r, 0, m + r); g.add_color_stop_rgb(0, 1, .93, .88); g.add_color_stop_rgb(.55, .93, .78, .95); g.add_color_stop_rgb(1, *LAV)
        c.set_source(g); c.arc(m, m, r, 0, 2 * math.pi); c.fill()

class Markdown(Gtk.Box):
    """Shows Markdown. While text streams in only the parts that changed are rebuilt."""
    def __init__(self): super().__init__(orientation=Gtk.Orientation.VERTICAL, spacing=11); self.shown = []
    def set(self, text):
        new = core.blocks(text); kids = self.get_children(); same = 0
        while same < min(len(new), len(self.shown)) and new[same] == self.shown[same]: same += 1
        if same == len(new) - 1 == len(self.shown) - 1 and new[same][0] == self.shown[same][0] and self.update(kids[same], *new[same]): self.shown = new; return
        for k in kids[same:]: k.destroy()
        for kind, v in new[same:]: w = getattr(self, "make_" + kind)(v); self.pack_start(w, False, False, 0); w.show_all()
        self.shown = new
    def update(self, w, kind, v):
        if kind == "p": self.fill(w, v)
        elif kind == "item": self.fill(w.text, v[2])
        elif kind == "code": w.src.set_text(v[1]); w.lang.set_text(v[0] or "text")
        else: return False
        return kind != "item" or w.key == v[:2]
    @staticmethod
    def fill(l, text):
        m = f'<span line_height="1.32">{core.inline(text)}</span>'
        try: Pango.parse_markup(m.replace("<a href=", "<span lang=").replace("</a>", "</span>"), -1, "\0")
        except GLib.Error: m = GLib.markup_escape_text(text)
        l.set_markup(m)
    def text(self, text, cls="md", **kw):
        l = Gtk.Label(xalign=0, yalign=0, wrap=True, wrap_mode=Pango.WrapMode.WORD_CHAR, selectable=True, can_focus=False, max_width_chars=1, hexpand=True, **kw); css(l, cls, True); self.fill(l, text)
        l.connect("activate-link", lambda _, u: (UI.hide(), subprocess.Popen(["xdg-open", u], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)) and True); return l
    def make_p(self, v): return self.text(v)
    def make_h(self, v): l = self.text(v[1], f"md h{min(v[0], 3)}"); l.set_margin_top(6); return l
    def make_hr(self, _): return box(False, 0, "rule")
    def make_quote(self, v): b = box(False, 0, "quote"); b.add(self.text(v)); return b
    def make_item(self, v):
        b = box(False, 9); b.set_margin_start(6 + 20 * v[0])
        m = label(v[1], "md", yalign=0); m.set_opacity(.8); b.pack_start(m, False, False, 0); b.text = self.text(v[2]); b.pack_start(b.text, True, True, 0); b.key = v[:2]; return b
    def make_code(self, v):
        b = box(True, 0, "code"); bar = box(False, 8, "bar"); b.lang = label(v[0] or "text", "dim"); bar.pack_start(b.lang, False, False, 0); said = label("Copy")
        def do(): copy(b.src.get_text()); said.set_text("Copied"); GLib.timeout_add(1500, lambda: said.set_text("Copy") and False)
        bar.pack_end(button(said, None, do), False, False, 0); b.add(bar)
        b.src = label(v[1], "src", xalign=0, selectable=True, can_focus=False); sc = Gtk.ScrolledWindow(vscrollbar_policy=Gtk.PolicyType.NEVER, propagate_natural_height=True); sc.add(b.src); b.add(sc); return b
    def make_table(self, rows):
        g = Gtk.Grid(); css(g, "table", True); n = max(len(r) for r in rows)
        for y, r in enumerate(rows):
            if y: line = box(False, 0, "line"); g.attach(line, 0, 2 * y - 1, n, 1)
            for x in range(n):
                l = Gtk.Label(xalign=0, wrap=True, selectable=True, can_focus=False, hexpand=True, max_width_chars=34); self.fill(l, r[x] if x < len(r) else ""); css(l, "td" if y else "th", True); g.attach(l, x, 2 * y, 1, 1)
        return g

class Answer(Gtk.Box):
    """One answer: reasoning, the tools that were used, and the text, in the order they happened."""
    def __init__(self): super().__init__(orientation=Gtk.Orientation.VERTICAL, spacing=12); self.reset()
    def reset(self): clear(self); self.md = None; self.buf = ""; self.why = None; self.steps = {}; self.all = []
    def put(self, w): self.pack_start(w, False, False, 0); w.show_all(); return w
    def begin(self): self.md = None; self.buf = ""; self.why = None
    def think(self, t):
        if not self.why:
            self.md = None; b = box(True, 6); body = label("", xalign=0, wrap=True, selectable=True, can_focus=False, max_width_chars=1, hexpand=True); wrap = box(False, 0, "thought"); wrap.set_margin_start(10); wrap.add(body)
            r = Gtk.Revealer(); r.add(wrap); arrow = glyph("\ue5cc"); h = box(False, 4); h.add(arrow); h.add(label("Reasoning"))
            def flip(): r.set_reveal_child(not r.get_reveal_child()); arrow.set_text("\ue5cf" if r.get_reveal_child() else "\ue5cc")
            top = button(h, "why", flip); top.set_halign(Gtk.Align.START); b.add(top); b.add(r); self.put(b); self.why = [body, ""]
        self.why[1] += t; self.why[0].set_text(self.why[1].strip())
    def write(self, t):
        self.buf += t; self.why = None
        if not self.md: self.md = self.put(Markdown()); self.all.append(self.md)
        self.md.text_now = self.buf
    def flush(self):
        if self.md: self.md.set(self.buf)
    def step(self, b):
        self.flush(); self.begin(); ic, t, past = core.TOOL_LABEL.get(b["name"], ("\ue8b8", b["name"], b["name"])); v = b["input"]; more = next((str(x) for x in v.values()), "") if isinstance(v, dict) and b["name"] != "focus_window" else ""
        row = box(False, 8); row.pack_start(glyph(ic, "step"), False, False, 0); more = f"  \u00b7  {more}" if more else ""; l = label(t + more, "step", xalign=0, ellipsize=Pango.EllipsizeMode.END); row.pack_start(l, False, True, 0); self.put(row); l.past = past + more; self.steps[b["id"]] = l
    def step_done(self, call_id, result):
        l = self.steps.get(call_id)
        if l and not result.get("is_error"): l.set_text(l.past)
        elif l: css(l, "bad", True); l.set_text(l.get_text() + "  \u00b7  not done"); l.set_tooltip_text(str(result["content"]))
    def finish(self):
        self.flush(); text = "\n\n".join(m.text_now for m in self.all).strip()
        if not text: return
        said = glyph("\ue14d"); b = button(said, "icon", lambda: (copy(text), said.set_text("\ue5ca"), GLib.timeout_add(1500, lambda: said.set_text("\ue14d") and False)), "Copy answer"); b.set_opacity(.75); row = box(False, 0); row.pack_start(b, False, False, 0); self.put(row)

class Window:
    def __init__(self):
        self.w = w = layer_window("dusk-ai", LS.Layer.OVERLAY, (LS.Edge.TOP, LS.Edge.BOTTOM, LS.Edge.LEFT, LS.Edge.RIGHT), 0); css(w, "ai", True); LS.set_exclusive_zone(w, -1); LS.set_keyboard_mode(w, LS.KeyboardMode.EXCLUSIVE)
        self.chats = core.Chat.load_all(); self.chat = core.Chat(); self.turn = None; self.answer = None; self.view = {}   # view: running turn per chat id
        self.model = core.MODEL; self.effort = core.EFFORT; self.desktop = True; self.clip = self.shot = None; self.stick = True; self.dirty = False; self.open_menu = None
        scrim = Gtk.EventBox(); css(scrim, "scrim", True); scrim.connect("button-press-event", lambda *_: self.hide()); w.add(scrim)
        catch = Gtk.EventBox(halign=Gtk.Align.CENTER, valign=Gtk.Align.CENTER); catch.connect("button-press-event", lambda *_: True); scrim.add(catch)
        self.sheet = box(False, 0, "sheet"); catch.add(self.sheet); w.connect("size-allocate", self.fit); w.connect("key-press-event", self.key); w.connect("delete-event", lambda *_: self.hide() or True)
        self.sheet.pack_start(self.build_side(), False, False, 0); main = box(True, 0); self.sheet.pack_start(main, True, True, 0); main.pack_start(self.build_head(), False, False, 0)
        self.scroll = Gtk.ScrolledWindow(hscrollbar_policy=Gtk.PolicyType.NEVER); self.body = box(True, 22); self.body.set_margin_top(10); self.body.set_margin_bottom(20)
        self.scroll.add(self.column(self.body)); main.pack_start(self.scroll, True, True, 0); main.pack_start(self.build_compose(), False, False, 0)
        a = self.scroll.get_vadjustment(); a.connect("value-changed", lambda a: setattr(self, "stick", a.get_value() >= a.get_upper() - a.get_page_size() - 40)); a.connect("changed", lambda a: self.stick and a.set_value(a.get_upper()))
        self.draw_side(); self.draw_chat(); scrim.show_all(); self.draw_chips(); GLib.timeout_add(50, self.tick)
    def column(self, child):
        """Centres a fixed reading width inside whatever space there is."""
        o = box(False, 0); child.set_size_request(WIDTH, -1); child.set_halign(Gtk.Align.CENTER); child.set_hexpand(True); o.pack_start(child, True, True, 0); return o
    def fit(self, _, a):
        want = (min(1240, a.width - 80), min(880, a.height - 120))
        if self.sheet.get_size_request() != want: GLib.idle_add(lambda: self.sheet.set_size_request(*want) and False)

    # ── parts ──
    def build_side(self):
        s = box(True, 10, "side"); s.set_size_request(256, -1); top = box(False, 6); self.orb = Orb(34); top.add(self.orb); top.add(label("Dusk AI", "brand")); s.pack_start(top, False, False, 0)
        s.pack_start(button(titled("\ue145", "New chat"), "new", self.new, "New chat (Ctrl+N)"), False, False, 0)
        self.find = Gtk.SearchEntry(placeholder_text="Search chats"); self.find.connect("search-changed", lambda _: self.draw_side()); s.pack_start(self.find, False, False, 0)
        sc = Gtk.ScrolledWindow(hscrollbar_policy=Gtk.PolicyType.NEVER); self.list = box(True, 1); sc.add(self.list); s.pack_start(sc, True, True, 0)
        s.pack_start(label("History is saved on this computer", "dim"), False, False, 0); return s
    def build_head(self):
        h = box(False, 8, "head"); self.title = label("", "t", xalign=0, ellipsize=Pango.EllipsizeMode.END); h.pack_start(self.title, True, True, 0)
        self.pick_e, self.pick_m = label(), label()
        for l, tip, fn in ((self.pick_m, "Model", self.menu_model), (self.pick_e, "How long Claude thinks", self.menu_effort)):
            b = box(False, 2); b.add(l); b.add(glyph("\ue5cf")); p = button(b, "pill", lambda: None, tip); p.connect("clicked", fn); p.set_valign(Gtk.Align.CENTER); h.pack_start(p, False, False, 0)
        h.pack_start(button(glyph("\ue5cd"), "icon", self.hide, "Close (Esc)"), False, False, 0); self.name_picks(); return h
    def name_picks(self): self.pick_m.set_text(core.MODELS.get(self.model, (self.model,))[0]); self.pick_e.set_text(core.EFFORTS[self.effort])
    def menu(self, b, items, now, pick):
        """A popover inside the window: separate menu windows can lose their grab on layer surfaces."""
        p = self.open_menu = Gtk.Popover(relative_to=b, position=Gtk.PositionType.BOTTOM); v = box(True, 2); p.add(v)
        def choose(k): pick(k); self.name_picks(); p.popdown()
        for key, text in items:
            t = glyph("\ue5ca" if key == now else ""); t.set_size_request(22, -1); r = box(False, 6); r.add(t); r.add(label(text, xalign=0)); v.add(button(r, "pickone", lambda k=key: choose(k)))
        v.show_all(); p.popup()
    def menu_model(self, b):
        models = dict(core.MODELS); models.setdefault(self.model, (self.model, "from settings.json"))
        self.menu(b, [(k, f"{n}   {d}") for k, (n, d) in models.items()], self.model, lambda k: setattr(self, "model", k))
    def menu_effort(self, b): self.menu(b, list(core.EFFORTS.items()), self.effort, lambda k: setattr(self, "effort", k))
    def build_compose(self):
        c = self.box = box(True, 6, "compose"); self.chips = box(False, 6); c.add(self.chips); self.input = Gtk.TextView(wrap_mode=Gtk.WrapMode.WORD_CHAR, accepts_tab=False, top_margin=4, bottom_margin=4, left_margin=4); self.input.get_accessible().set_name("Message")
        self.input.connect("key-press-event", self.typed); self.input.get_buffer().connect("changed", lambda _: self.state()); self.input.connect("focus-in-event", lambda *_: css(c, "on", True)); self.input.connect("focus-out-event", lambda *_: css(c, "on", False))
        sc = Gtk.ScrolledWindow(hscrollbar_policy=Gtk.PolicyType.NEVER, propagate_natural_height=True, min_content_height=30, max_content_height=170); sc.add(self.input)
        over = Gtk.Overlay(); over.add(sc); self.hint = label("Ask anything, or ask about this desktop", "hint", halign=Gtk.Align.START, valign=Gtk.Align.START, margin_top=4, margin_start=4); over.add_overlay(self.hint); over.set_overlay_pass_through(self.hint, True); c.add(over)
        row = box(False, 4); row.pack_start(button(titled("\ue30c", "Screen", 5), "tog", self.grab, "Attach a picture of the screen behind this window"), False, False, 0); row.pack_start(button(titled("\ue14f", "Clipboard", 5), "tog", self.paste, "Attach the copied text"), False, False, 0)
        self.access = button(titled("\ue8b8", "Desktop access", 5), "tog on", self.flip, "Claude may read the state of this computer and open apps, windows and links"); row.pack_start(self.access, False, False, 0)
        self.arrow = glyph("\ue5d8"); self.send_b = button(self.arrow, "send", self.go, "Send (Enter)"); row.pack_end(self.send_b, False, False, 0); c.add(row)
        out = self.column(c); out.set_margin_bottom(20); out.set_margin_top(4); return out

    # ── sidebar ──
    def draw_side(self):
        clear(self.list); q = self.find.get_text().lower().strip(); today = dt.date.today(); last = None
        hits = [c for c in self.chats if not q or q in c.title.lower() or any(q in b.get("text", "").lower() for m in c.messages for b in m["content"])]
        for c in hits:
            days = (today - dt.date.fromtimestamp(c.updated)).days; g = "Today" if days < 1 else "Yesterday" if days == 1 else "This week" if days < 7 else "Earlier"
            if g != last: self.list.add(label(g, "group", xalign=0)); last = g
            r = box(False, 0); b = button(label(c.title, xalign=0, ellipsize=Pango.EllipsizeMode.END), "chat" + (" on" if c.id == self.chat.id else ""), lambda c=c: self.open(c)); r.pack_start(b, True, True, 0)
            ic = glyph("\ue872"); d = button(ic, "icon del", lambda: None, "Delete chat"); d.connect("clicked", self.delete, c, ic); r.pack_start(d, False, False, 0)
            self.list.add(r)
        if not hits: self.list.add(label("Nothing found" if q else "Your chats will show up here", "dim", margin_top=14))
        self.list.show_all()
    def delete(self, b, c, ic):
        if not b.get_style_context().has_class("sure"): css(b, "sure", True); ic.set_text("\ue5ca"); b.set_tooltip_text("Click again to delete"); GLib.timeout_add(3000, lambda: (css(b, "sure", False), ic.set_text("\ue872")) and False); return
        t = self.view.pop(c.id, None)
        if t: t[0].stop()
        c.delete(); self.chats.remove(c)
        if c.id == self.chat.id: self.new()
        else: self.draw_side()
    def new(self): self.open(core.Chat())
    def open(self, c):
        self.chat = c; run = self.view.get(c.id); self.turn = run[0] if run else None; self.draw_side(); self.draw_chat(); self.input.grab_focus()

    # ── conversation ──
    def put(self, w): self.body.pack_start(w, False, False, 0); w.show_all(); return w
    def draw_chat(self):
        run = self.view.get(self.chat.id)
        for k in self.body.get_children(): self.body.remove(k)     # a running answer keeps its widget
        self.answer = None; self.stick = True; self.wait = None; self.title.set_text(self.chat.title if self.chat.messages else ""); empty = not self.chat.messages
        self.body.set_valign(Gtk.Align.CENTER if empty else Gtk.Align.START)
        if empty: self.home()
        ans, tail = None, run[1] if run else None; stop = run[2] if run else len(self.chat.messages)
        for m in self.chat.messages[:stop]:
            if m["role"] == "user" and m["content"][0]["type"] != "tool_result":
                if ans: ans.finish()
                ans = None; self.said(m["content"]); continue
            ans = ans or self.put(Answer())
            for b in m["content"]:
                if b["type"] == "text": ans.begin(); ans.write(b["text"]); ans.flush()
                elif b["type"] == "thinking" and b.get("thinking"): ans.think(b["thinking"]); ans.why = None
                elif b["type"] == "tool_use": ans.step(b)
                elif b["type"] == "tool_result": ans.step_done(b["tool_use_id"], b)
        if ans: ans.finish()
        if tail: self.answer = self.put(tail)
        elif self.chat.messages and (ans is None): self.trouble("This question has no answer yet.")
        self.state()
    def said(self, content):
        b = box(True, 6); b.set_halign(Gtk.Align.END)
        for x in content:
            if x["type"] == "image":
                try: p = self.picture(x["source"]["data"], 260); b.add(p); p.set_halign(Gtk.Align.END)
                except GLib.Error: pass
            elif x["text"].startswith("<clipboard>\n") and x is not content[-1]: t = titled("\ue14f", f"Clipboard, {len(x['text']) - 25:,} characters", 6, "dim"); t.set_halign(Gtk.Align.END); b.add(t)
            else: b.add(label(x["text"], "said", xalign=0, wrap=True, wrap_mode=Pango.WrapMode.WORD_CHAR, selectable=True, can_focus=False, max_width_chars=62, halign=Gtk.Align.END))
        self.put(b)
    @staticmethod
    def picture(data, width):
        l = GdkPixbuf.PixbufLoader(); l.write(base64.b64decode(data)); l.close(); p = l.get_pixbuf(); return Gtk.Image.new_from_pixbuf(p.scale_simple(width, max(1, p.get_height() * width // p.get_width()), GdkPixbuf.InterpType.BILINEAR))
    def home(self):
        hour = dt.datetime.now().hour; orb = Orb(120); orb.set_halign(Gtk.Align.CENTER); top = box(True, 4); top.add(orb)
        top.add(label("Good " + ("morning" if 5 <= hour < 12 else "afternoon" if 12 <= hour < 18 else "evening"), "hello")); top.add(label("What are we working on?", "lead")); self.put(top)
        miss = core.setup_problem()
        if miss:
            c = box(True, 8, "setup"); c.add(label("One step before the first question", "t", xalign=0)); md = Markdown(); c.add(md)
            md.set("Dusk AI needs the `anthropic` Python package. Run the installer again:\n\n```bash\n./install.sh\n```" if miss == "sdk" else "Connect your Claude Console account in a terminal, then ask away:\n\n```bash\nant auth login\n```\n\nOr save an API key in `~/.config/dusk/anthropic.key`. The README has both.")
            self.put(c); return
        lab = bool(CFG.get("services") or CFG.get("feed_url")); g = Gtk.Grid(column_homogeneous=True, column_spacing=12, row_spacing=12, margin_top=10)
        ideas = [("\ue875" if lab else "\ue322", "Check my homelab" if lab else "Check this computer", "Services, cluster and anything unusual" if lab else "Load, memory, disk and temperature", lambda: self.quick("How is my homelab doing? Point out anything that needs attention." if lab else "How is this computer doing? Point out anything unusual.")),
                 ("\ue30c", "Explain my screen", "Attach what is behind this window", lambda: self.grab("Explain what is on my screen.")),
                 ("\ue14f", "Work on what I copied", "Summarise, fix or translate the clipboard", lambda: self.paste("Summarise this.")),
                 ("\ue871", "Find a window", "Ask for it instead of hunting for it", lambda: self.fill("Bring up the window with "))]
        for i, (ic, t, d, fn) in enumerate(ideas):
            tx = box(True, 3); tx.add(label(t, "t", xalign=0)); tx.add(label(d, "dim", xalign=0)); r = box(False, 14); r.add(glyph(ic)); r.add(tx); g.attach(button(r, "idea", fn), i % 2, i // 2, 1, 1)
        self.put(g)
    def trouble(self, text):
        e = box(False, 10, "error"); md = Markdown(); md.set(text); md.set_valign(Gtk.Align.CENTER); e.pack_start(md, True, True, 0); e.pack_end(button("Try again", "no", lambda: (e.destroy(), self.run())), False, False, 0); self.put(e)

    # ── asking ──
    def words(self): b = self.input.get_buffer(); return b.get_text(b.get_start_iter(), b.get_end_iter(), False)
    def fill(self, t): b = self.input.get_buffer(); b.set_text(t); b.place_cursor(b.get_end_iter()); self.input.grab_focus()
    def quick(self, t): self.fill(t); self.go()
    def state(self):
        busy = self.chat.id in self.view; t = self.words(); self.hint.set_visible(not t); self.arrow.set_text("\ue047" if busy else "\ue5d8"); self.send_b.set_tooltip_text("Stop (Ctrl+.)" if busy else "Send (Enter)")
        self.send_b.set_sensitive(busy or bool(t.strip())); self.orb.set_busy(bool(self.view))
    def go(self):
        if self.chat.id in self.view: self.view[self.chat.id][0].stop(); return
        t = self.words().strip()
        if not t or core.setup_problem(): return
        if self.chat not in self.chats: self.chats.insert(0, self.chat)
        self.chat.ask(t, self.clip, self.shot); self.clip = self.shot = None; self.chats.sort(key=lambda c: -c.updated); self.fill(""); self.draw_chips(); self.draw_side(); self.run()
    def run(self):
        """Answers the last question of the open chat."""
        a = Answer(); w = box(False, 8); o = Orb(26); o.set_busy(True); w.add(o); w.add(label("Thinking", "step")); a.put(w); a.wait = w
        t = core.Turn(self.chat, self.model, self.effort, self.desktop, lambda *e: GLib.idle_add(self.event, *e)); self.view[self.chat.id] = (t, a, len(self.chat.messages)); self.draw_chat(); t.start()
    def event(self, turn, kind, v):
        run = self.view.get(turn.chat.id)
        if not run or run[0] is not turn: return False
        a = run[1]
        if a.wait and kind in ("text", "thinking", "tool", "approve", "done", "error", "stopped"):
            if kind != "thinking": a.wait.destroy(); a.wait = None
        if kind == "block": a.flush(); a.begin()
        elif kind == "text": a.write(v); self.dirty = True
        elif kind == "thinking": a.think(v); a.wait and a.reorder_child(a.wait, -1)
        elif kind == "restart": a.reset(); a.wait = None
        elif kind == "tool": a.step(v)
        elif kind == "tool_done":
            a.step_done(v[0]["id"], v[1]); w = box(False, 8); o = Orb(26); o.set_busy(True); w.add(o); w.add(label("Thinking", "step")); a.wait = a.wait or a.put(w)
        elif kind == "approve": self.approve(turn, a, v)
        else: self.end(turn, a, kind, v)
        return False
    def approve(self, turn, a, b):
        c = box(True, 10, "ask"); c.add(label("Open this in your browser?", "t", xalign=0)); c.add(label(b["input"]["url"], "dim", xalign=0, wrap=True, wrap_mode=Pango.WrapMode.CHAR, selectable=True, can_focus=False, max_width_chars=1, hexpand=True)); r = box(False, 8)
        def say(ok): c.destroy(); a.card = None; turn.decide(ok)
        r.add(button("Open", "yes", lambda: say(True))); r.add(button("Don't open", "no", lambda: say(False))); c.add(r); a.put(c); a.card = c
        if not self.w.get_visible(): self.notify("Dusk AI needs an answer", "Open this in your browser? " + b["input"]["url"])
    def end(self, turn, a, kind, v):
        if getattr(a, "card", None): a.card.destroy()
        a.finish(); text = a.buf; self.view.pop(turn.chat.id); here = self.chat is turn.chat
        if here:
            self.turn = None
            if kind == "error": self.trouble(v)
            elif kind == "stopped": self.put(label("Stopped", "dim", xalign=0))
        self.draw_side(); self.state(); seen = here and self.w.get_visible()
        if seen and kind == "done" and turn.left: self.hide(); seen = False
        if not seen and kind != "stopped": self.notify(turn.chat.title if kind == "done" else "Dusk AI couldn't finish", (v or text).strip()[:220])
    def notify(self, title, text): subprocess.Popen(["notify-send", "-a", "Dusk AI", "--", title, GLib.markup_escape_text(text)], stderr=subprocess.DEVNULL)
    def tick(self):
        if self.dirty: self.dirty = False; [r[1].flush() for r in self.view.values()]
        return True

    # ── attachments ──
    def flip(self): self.desktop = not self.desktop; css(self.access, "on", self.desktop); self.access.get_child().get_children()[1].set_text("Desktop access" if self.desktop else "No desktop access")
    def draw_chips(self):
        clear(self.chips)
        for name, text, ic in (("shot", "Screen", "\ue30c"), ("clip", f"Clipboard, {len(self.clip or ''):,} characters", "\ue14f")):
            if getattr(self, name): c = titled(ic, text, 6); css(c, "chip", True); c.add(button(glyph("\ue5cd"), "icon", lambda n=name: (setattr(self, n, None), self.draw_chips()), "Remove")); self.chips.add(c)
        self.chips.set_visible(bool(self.shot or self.clip)); [c.show_all() for c in self.chips.get_children()]
    def paste(self, then=None):
        def got(_, t):
            if not t or not t.strip(): self.say("Nothing is copied yet"); return
            if len(t) > core.MAX_CLIPBOARD: self.say(f"The copied text is too long ({len(t):,} characters, the limit is {core.MAX_CLIPBOARD:,})"); return
            self.clip = t; self.draw_chips(); self.fill(self.words() or then or "")
        Gtk.Clipboard.get(Gdk.SELECTION_CLIPBOARD).request_text(got)
    def say(self, t):
        """A short message in the composer's hint line."""
        clear(self.chips); self.chips.add(label(t, "dim")); self.chips.show_all(); GLib.timeout_add(3500, lambda: self.draw_chips() and False)
    def grab(self, then=None):
        """Takes the picture with this window out of the way, then comes back."""
        self.w.hide()
        def take():
            mon = next((m["name"] for m in hypr("monitors") if m.get("focused")), None)
            try: data = small_jpeg(subprocess.run(["grim", *(["-o", mon] if mon else []), "-"], capture_output=True, timeout=8, check=True).stdout)
            except (OSError, subprocess.SubprocessError, GLib.Error) as e: print("screen:", e, flush=True); data = b""
            GLib.idle_add(back, data)
        def back(data):
            self.show()
            if data: self.shot = base64.b64encode(data).decode(); self.draw_chips(); self.fill(self.words() or then or "")
            else: self.say("Couldn't take a picture of the screen")
            return False
        GLib.timeout_add(320, lambda: threading.Thread(target=take, daemon=True).start())   # after the closing animation

    # ── window ──
    def show(self):
        if not self.chat.messages: self.draw_chat()        # greeting and setup state may be old
        self.w.show(); self.input.grab_focus()
    def hide(self): self.w.hide()
    def typed(self, _, e):
        if e.keyval in (Gdk.KEY_Return, Gdk.KEY_KP_Enter) and not e.state & Gdk.ModifierType.SHIFT_MASK:
            if self.chat.id not in self.view: self.go()    # Enter must not stop a running answer
            return True
        return False
    def key(self, _, e):
        ctrl = e.state & Gdk.ModifierType.CONTROL_MASK
        if e.keyval == Gdk.KEY_Escape: self.open_menu.popdown() if self.open_menu and self.open_menu.get_visible() else self.hide()
        elif ctrl and e.keyval == Gdk.KEY_n: self.new()
        elif ctrl and e.keyval == Gdk.KEY_f: self.find.grab_focus()
        elif ctrl and e.keyval == Gdk.KEY_period and self.chat.id in self.view: self.view[self.chat.id][0].stop()
        else: return False
        return True
    def command(self, c):
        if c == "screen": self.grab()
        elif c == "toggle": self.hide() if self.w.get_visible() else self.show()
        return False

def listen():
    try: os.unlink(SOCK)
    except FileNotFoundError: pass
    s = socket.socket(socket.AF_UNIX); old = os.umask(0o177); s.bind(SOCK); os.umask(old); s.listen(4)
    def loop():
        while True:
            c, _ = s.accept()
            with c:
                c.settimeout(1)
                try: GLib.idle_add(UI.command, c.recv(16).decode())
                except (OSError, ValueError): pass
    threading.Thread(target=loop, daemon=True).start()

p = Gtk.CssProvider(); p.load_from_data(CSS); Gtk.StyleContext.add_provider_for_screen(Gdk.Screen.get_default(), p, 900)
UI = Window(); listen(); UI.command(WANT)
signal.signal(signal.SIGINT, signal.SIG_DFL); Gtk.main()
