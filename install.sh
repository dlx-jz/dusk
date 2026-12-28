#!/bin/bash
# Installs Dusk into ~/.config. What is there now is copied to a dated backup first.
# Usage: ./install.sh [--force]     (--force: install even if some programs are missing)
set -euo pipefail
cd "$(dirname "$0")"
missing=()
for c in Hyprland hyprctl waybar rofi kitty mako swaybg hyprlock thunar btop fastfetch cava starship grim slurp wl-copy notify-send playerctl wpctl pavucontrol; do
  command -v "$c" >/dev/null || missing+=("$c")
done
python3 -c 'import gi, cairo, numpy, PIL
gi.require_version("Gtk", "3.0"); gi.require_version("GtkLayerShell", "0.1")
from gi.repository import Gtk, GtkLayerShell' 2>/dev/null || missing+=("python-libraries")
if [ ${#missing[@]} -gt 0 ]; then
  echo "Missing: ${missing[*]}"; echo "See 'Requirements' in README.md."
  [ "${1:-}" = "--force" ] || exit 1
fi

b=$HOME/.config/dusk-backup-$(date +%Y%m%d-%H%M%S); mkdir -p "$b"
for d in hypr waybar rofi kitty mako btop fastfetch cava dusk; do
  if [ -e "$HOME/.config/$d" ]; then cp -a "$HOME/.config/$d" "$b/"; fi
done

cp -r config/. "$HOME/.config/"
# your screen layout survives a reinstall
if [ -f "$b/hypr/monitors.conf" ]; then cp "$b/hypr/monitors.conf" "$HOME/.config/hypr/monitors.conf"; fi
mkdir -p "$HOME/.config/dusk" "$HOME/.local/share/themes"
if [ ! -f "$HOME/.config/dusk/settings.json" ]; then cp examples/settings.example.json "$HOME/.config/dusk/settings.json"; fi
cp -r themes/Dusk "$HOME/.local/share/themes/"

conf=$HOME/.config/btop/btop.conf; touch "$conf"
for kv in 'color_theme = "dusk"' 'theme_background = False' 'rounded_corners = True'; do
  k=${kv%% =*}
  if grep -q "^$k *=" "$conf"; then sed -i "s|^$k *=.*|$kv|" "$conf"; else echo "$kv" >> "$conf"; fi
done

python3 "$HOME/.config/hypr/scripts/wallpaper.py"
Hyprland --verify-config -c "$HOME/.config/hypr/hyprland.conf" 2>&1 | tail -3
echo "Installed. Backup of your previous files: $b"
echo "Next: edit ~/.config/dusk/settings.json, then log in to Hyprland."
