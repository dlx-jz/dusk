#!/bin/bash
# Select an area: saves it to Pictures/Screenshots and copies it
sleep 0.2; g=$(slurp -b 11132c88 -c b4a7ffff -w 2) || exit 0
d=~/Pictures/Screenshots; mkdir -p "$d"; f="$d/$(date +%F_%H-%M-%S).png"
grim -g "$g" "$f" && wl-copy < "$f" && notify-send -i "$f" "Screenshot saved" "Copied, and saved in Pictures/Screenshots"
