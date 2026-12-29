#!/bin/bash
# Dusk AI. No argument: show or hide. --screen: ask about the screen. --daemon: start hidden.
PY=${XDG_DATA_HOME:-$HOME/.local/share}/dusk/venv/bin/python
[ -x "$PY" ] || PY=python3
exec "$PY" "$(dirname "$(readlink -f "$0")")/ai.py" "$@"
