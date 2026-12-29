#!/bin/bash
# Installs or updates Dusk in ~/.config. What is there now is copied to a dated backup first.
# Usage: ./install.sh [--yes] [--force]
#   --yes    install missing packages with apt without asking
#   --force  go on even if some programs are missing
set -euo pipefail
cd "$(dirname "$0")"
yes=; force=
for a in "$@"; do case $a in --yes) yes=1;; --force) force=1;; *) sed -n '2,5s/^# \{0,1\}//p' "$0"; exit 2;; esac; done

# command:package, with the names Ubuntu uses
needs="Hyprland:hyprland hyprctl:hyprland waybar:waybar rofi:rofi kitty:kitty mako:mako-notifier swaybg:swaybg hyprlock:hyprlock thunar:thunar btop:btop
fastfetch:fastfetch cava:cava starship:starship grim:grim slurp:slurp wl-copy:wl-clipboard notify-send:libnotify-bin playerctl:playerctl wpctl:wireplumber
pavucontrol:pavucontrol rsync:rsync ssh:openssh-client xdg-open:xdg-utils"
gtk='import gi, cairo, numpy, PIL
gi.require_version("Gtk", "3.0"); gi.require_version("GtkLayerShell", "0.1")
from gi.repository import Gtk, GtkLayerShell'
check() {
  missing=(); packages=()
  for n in $needs; do command -v "${n%%:*}" >/dev/null || { missing+=("${n%%:*}"); packages+=("${n#*:}"); }; done
  python3 -c "$gtk" 2>/dev/null || { missing+=(python-libraries); packages+=(python3-gi python3-gi-cairo gir1.2-gtk-3.0 gir1.2-gtklayershell-0.1 python3-numpy python3-pil); }
  python3 -c 'import ensurepip, venv' 2>/dev/null || { missing+=(python-venv); packages+=(python3-venv); }
}
check
if [ ${#missing[@]} -gt 0 ]; then
  echo "Missing: ${missing[*]}"
  if command -v apt-get >/dev/null; then
    [ -n "$yes" ] || ! [ -t 0 ] || { read -rp "Install them with apt now? [Y/n] " r; case $r in ""|[Yy]*) yes=1;; esac; }
    [ -z "$yes" ] || sudo apt-get install -y "${packages[@]}" || true
    check
  fi
fi
if [ ${#missing[@]} -gt 0 ]; then
  echo "Still missing: ${missing[*]}. See 'Requirements' in README.md."
  [ -n "$force" ] || exit 1
fi

b=$HOME/.config/dusk-backup-$(date +%Y%m%d-%H%M%S); mkdir -p "$b"
for d in hypr waybar rofi kitty mako btop fastfetch cava dusk; do
  if [ -e "$HOME/.config/$d" ]; then cp -a "$HOME/.config/$d" "$b/"; fi
done

cp -r config/. "$HOME/.config/"
# your screen layout survives a reinstall
if [ -f "$b/hypr/monitors.conf" ]; then cp "$b/hypr/monitors.conf" "$HOME/.config/hypr/monitors.conf"; fi
mkdir -p "$HOME/.config/dusk" "$HOME/.local/share/themes"; chmod 700 "$HOME/.config/dusk" "$b"   # may hold keys
if [ ! -f "$HOME/.config/dusk/settings.json" ]; then cp examples/settings.example.json "$HOME/.config/dusk/settings.json"; fi
cp -r themes/Dusk "$HOME/.local/share/themes/"

conf=$HOME/.config/btop/btop.conf; touch "$conf"
for kv in 'color_theme = "dusk"' 'theme_background = False' 'rounded_corners = True'; do
  k=${kv%% =*}
  if grep -q "^$k *=" "$conf"; then sed -i "s|^$k *=.*|$kv|" "$conf"; else echo "$kv" >> "$conf"; fi
done
# the widgets and the taskbar read the clock setting themselves; the lock screen can't
if python3 -c 'import json, sys; sys.exit(str(json.load(open(sys.argv[1])).get("clock")) != "24")' "$HOME/.config/dusk/settings.json" 2>/dev/null; then
  sed -i 's/date +%-I:%M/date +%H:%M/' "$HOME/.config/hypr/hyprlock.conf"
fi

# Dusk AI needs Anthropic's Python library. It gets its own folder, so the system's Python is left alone
v=$HOME/.local/share/dusk/venv
if ! { { [ -x "$v/bin/python" ] || python3 -m venv --system-site-packages "$v"; } && "$v/bin/python" -m pip install -q --disable-pip-version-check 'anthropic>=2.25,<3'; }; then
  echo "Dusk AI's library could not be installed. Everything else works; run ./install.sh again when you are online."
fi

python3 "$HOME/.config/hypr/scripts/wallpaper.py"
if command -v Hyprland >/dev/null; then Hyprland --verify-config -c "$HOME/.config/hypr/hyprland.conf" 2>&1 | tail -3 || true; fi
echo "Installed. Backup of your previous files: $b"

if [ -n "${HYPRLAND_INSTANCE_SIGNATURE:-}" ] && hyprctl version >/dev/null 2>&1; then
  echo "Updating the running desktop"
  s=$HOME/.config/hypr/scripts
  for p in panel dock ai; do pkill -u "$(id -u)" -f "^[^ ]*python[^ ]* .*scripts/${p}[.]py" || true; done
  for p in waybar mako swaybg; do pkill -u "$(id -u)" -x "$p" || true; done
  sleep 1; hyprctl reload >/dev/null
  for c in "swaybg -i $HOME/.config/hypr/wallpaper.png -m fill" mako "$s/panel.py" "$s/dock.py" "$s/ai.sh --daemon"; do hyprctl dispatch exec "$c" >/dev/null; done
  echo "Done. Open terminals keep their old look until you open a new one."
else
  echo "Next: log in to Hyprland."
fi
echo "Settings: ~/.config/dusk/settings.json"
