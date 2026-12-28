#!/bin/bash
# App menu. Leaves the monitoring dashboard first, so apps don't open inside it
pkill -x rofi && exit
hyprctl monitors -j | grep -q '"name": "special:dash"' && hyprctl dispatch togglespecialworkspace dash >/dev/null
exec rofi -show drun
