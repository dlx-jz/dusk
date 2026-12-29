#!/bin/bash
# Shows Dusk with made-up data in a throwaway Hyprland window and saves a screenshot.
# Your own session and config are not changed. Usage: ./preview.sh [screenshot.png] [page 1-5]
R=$(cd "$(dirname "$0")" && pwd)
[ -n "$HYPRLAND_INSTANCE_SIGNATURE" ] || { echo "Run this from a terminal inside Hyprland."; exit 1; }
PAGE=${2:-1}; SHOT=$(realpath -m "${1:-$R/docs/preview.png}"); T=$(mktemp -d); H=$XDG_RUNTIME_DIR/hypr; LIVE=$HYPRLAND_INSTANCE_SIGNATURE
K=(); P=; N=
cleanup() {
  [ ${#K[@]} -gt 0 ] && kill "${K[@]}" 2>/dev/null
  [ -n "$N" ] && HYPRLAND_INSTANCE_SIGNATURE=$N hyprctl dispatch exit >/dev/null 2>&1
  [ -n "$P" ] && { sleep 1; kill "$P" 2>/dev/null; sleep 1; pkill -9 -f "$T/hyprland[.]conf"; }
  rm -rf "$T"
}
trap cleanup EXIT
# the preview must not touch the running session's services, or show what you are listening to
mkdir -p "$T/bin" "$T/web" "$(dirname "$SHOT")"
for c in systemctl dbus-update-activation-environment playerctl; do printf '#!/bin/sh\nexit 0\n' > "$T/bin/$c"; chmod +x "$T/bin/$c"; done
python3 "$R/examples/demo_data.py" "$T"
python3 "$R/config/hypr/scripts/wallpaper.py" "$T/wallpaper.png" >/dev/null
sed -E "/^exec-once/d; /^source/d; s#~/.config/hypr/scripts#$R/config/hypr/scripts#" "$R/config/hypr/hyprland.conf" > "$T/hyprland.conf"
printf 'monitor = DUSK, 1920x1080@60, 4000x0, 1\nmonitor = , preferred, 0x0, 1\nworkspace = 1, monitor:DUSK, default:true\n' >> "$T/hyprland.conf"
printf 'misc {\n    disable_watchdog_warning = true\n}\n' >> "$T/hyprland.conf"   # no launcher warning in screenshots
sed 's/"tray", //' "$R/config/waybar/config.jsonc" > "$T/waybar.jsonc"
python3 -m http.server 8099 --bind 127.0.0.1 --directory "$T/web" >/dev/null 2>&1 & K+=($!)

ls "$H" | sort > "$T/before"
PATH=$T/bin:$PATH HYPRLAND_NO_SD_VARS=1 Hyprland -c "$T/hyprland.conf" > "$T/run.log" 2>&1 & P=$!
sleep 5; N=$(ls "$H" | sort | comm -13 "$T/before" - | head -1)
[ -n "$N" ] && [ "$N" != "$LIVE" ] || { N=; echo "The test window did not start:"; tail -5 "$T/run.log"; exit 1; }
h() { HYPRLAND_INSTANCE_SIGNATURE=$N hyprctl "$@"; }
W=$(h instances -j | python3 -c "import json,sys;print([i['wl_socket'] for i in json.load(sys.stdin) if i['instance']=='$N'][0])")
h output create headless DUSK >/dev/null; sleep 1; h dispatch focusmonitor DUSK >/dev/null
echo "config errors: [$(h configerrors)]"

run() { env HYPRLAND_INSTANCE_SIGNATURE="$N" WAYLAND_DISPLAY="$W" PATH="$T/bin:$PATH" DUSK_MAIN=DUSK DUSK_SETTINGS="$T/settings.json" DUSK_PINS="$T/pins.json" \
  DUSK_PAGES="$T/pages.json" DUSK_MEDIA="$T/media.json" DUSK_MEDIA_DEMO=1 DUSK_AI_DEMO=1 XDG_DATA_HOME="$T/data" DUSK_WAYBAR="$T/waybar.jsonc" DUSK_WAYBAR_STYLE="$R/config/waybar/style.css" DUSK_WAYBAR_OUT="$T/bars.json" "$@"; }
run swaybg -i "$T/wallpaper.png" -m fill >/dev/null 2>&1 & K+=($!)
run "$R/config/hypr/scripts/panel.py" > "$T/panel.log" 2>&1 & K+=($!)
run "$R/config/hypr/scripts/dock.py" > "$T/dock.log" 2>&1 & K+=($!)
sleep 9
h dispatch workspace "$PAGE" >/dev/null; sleep 2; h dispatch movecursor 100 100 >/dev/null; sleep 1
run grim -o DUSK "$SHOT" && echo "screenshot: $SHOT"
echo "-- widget messages"; sort "$T/panel.log" "$T/dock.log" | uniq -c | head
