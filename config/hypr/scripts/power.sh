#!/bin/bash
i() { printf '<span font="Material Icons 30">%b</span>\n<span size="small">%s</span>|' "$1" "$2"; }
c=$( { i '\ue897' Lock; i '\ue879' 'Log out'; i '\ue5d5' Restart; i '\ue8ac' 'Shut down'; } | sed 's/|$//' |
  rofi -dmenu -sep '|' -eh 4 -markup-rows -format i -theme ~/.config/rofi/power.rasi )
case "$c" in 0) hyprlock;; 1) hyprctl dispatch exit;; 2) systemctl reboot;; 3) systemctl poweroff;; esac
