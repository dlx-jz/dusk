# Contributing

Bug reports and small, focused pull requests are welcome.

**Reporting a bug:** include your distribution, the output of `hyprctl version`, and what the widget prints when you start it from a terminal, for example `~/.config/hypr/scripts/panel.py`. Remove addresses and keys first.

**Trying a change:** `./preview.sh` opens the desktop with sample data in a throwaway window. `./preview.sh shot.png 2` shows page 2.

**Before a pull request:**

```bash
pip install 'anthropic>=2.25,<3'
python3 -m unittest discover tests
shellcheck -S warning install.sh preview.sh config/hypr/scripts/*.sh
```

The tests use local stand-ins, so they need no account, key or media server. Never commit `settings.json`, `media.json` or any key.

Please follow the [Code of Conduct](CODE_OF_CONDUCT.md).
