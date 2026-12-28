#!/bin/bash
# Fills the dashboard workspace: monitor left, system info and sound bars right
kitty --class dash btop & sleep 0.7
kitty --class dash bash -c 'fastfetch; exec bash --rcfile ~/.config/kitty/bashrc' & sleep 0.7
kitty --class dash cava & sleep 0.7
hyprctl dispatch splitratio exact 1.15 >/dev/null
wait
