# Dusk

A glassy lavender-and-cyan desktop for [Hyprland](https://hypr.land), with live widgets for your computer and your homelab.

![Dusk desktop with widgets](docs/screenshot.png)

*The screenshot uses made-up sample data (see `preview.sh`).*

## What is in it

- **Theme:** Hyprland, Waybar, Rofi, Kitty, Mako, Hyprlock, btop, cava and a matching GTK theme
- **Wallpaper:** drawn by a Python script, so it is original and can be re-rolled
- **Widgets** (Python + GTK layer shell): clock, calendar, system gauges, sound and media controls, weather
- **Dock:** pinned and running apps on every screen
- **Homelab widgets:** service status lights and a Proxmox cluster card
- **Optional:** an OpenBot card with AI plan gauges
- **Safe installer:** backs up your current config first
- **Safe preview:** try it in a throwaway window without changing your setup

## Why I built it

I moved from GNOME to Hyprland and wanted a desktop that looked the way I liked and showed the state of my home servers at a glance. I chose the features, directed the design and run it on my own hardware. The code was written with help from an AI assistant.

## How it fits together

```mermaid
flowchart LR
    H[Hyprland] --> W[Waybar, Rofi, Mako]
    H --> D[Dock]
    H --> P[Widgets]
    S[settings.json] --> P
    P -->|port check| V[Home services]
    P -->|HTTPS| M[Open-Meteo weather]
    P -->|JSON over HTTP| F[dusk_feed.py]
    F -->|one read-only command over SSH| X[Proxmox cluster]
```

## Requirements

Tested on **Ubuntu 26.04 LTS with Hyprland 0.53.3**. Other distributions need their own package names.

```bash
sudo apt install hyprland hyprlock waybar rofi kitty mako-notifier swaybg thunar \
  btop fastfetch cava starship grim slurp wl-clipboard libnotify-bin playerctl \
  wireplumber pavucontrol python3-gi python3-gi-cairo gir1.2-gtk-3.0 \
  gir1.2-gtklayershell-0.1 python3-numpy python3-pil fonts-inter \
  fonts-material-design-icons-iconfont fonts-jetbrains-mono papirus-icon-theme \
  bibata-cursor-theme polkit-kde-agent-1
```

## Install

```bash
git clone https://github.com/dlx-jz/dusk.git
cd dusk
./install.sh
```

Then log out and pick **Hyprland** on the login screen.

The installer replaces your Hyprland, Waybar, Rofi, Kitty, Mako, btop, fastfetch and cava settings. Copies of the old ones go to `~/.config/dusk-backup-<date>`. To go back:

```bash
cp -a ~/.config/dusk-backup-<date>/. ~/.config/
```

To try it first, from inside a running Hyprland session:

```bash
./preview.sh
```

## Settings

Everything personal lives in `~/.config/dusk/settings.json`. A card only appears when it is configured.

```json
{
  "widget_monitor": "HDMI-A-1",
  "weather": {"city": "London", "latitude": 51.507, "longitude": -0.128, "units": "metric"},
  "services": [
    {"name": "Media", "url": "http://media.example.lan:8096"},
    {"name": "Photos", "url": "http://photos.example.lan:2283"}
  ],
  "feed_url": "http://127.0.0.1:8932/feed.json",
  "proxmox": {"nodes": {"pve1": "https://pve1.example.lan:8006"}},
  "openbot": false
}
```

| Key | Meaning |
|---|---|
| `widget_monitor` | Screen for the widgets (`hyprctl monitors` lists names). Empty means the first one |
| `weather` | City label, coordinates, and `metric` or `imperial`. Remove it to hide the card |
| `services` | Name and address of each home service. A click opens it |
| `feed_url` | Where the data feed runs, needed for the Proxmox and OpenBot cards |
| `proxmox.nodes` | Node name and web address of each Proxmox node |
| `openbot` | `true` shows the OpenBot and AI plan cards |

Screen positions and workspaces are in `~/.config/hypr/monitors.conf`. Restart the widgets by logging out and in.

## Proxmox card

The widgets never talk to Proxmox directly. A small program, `feed/dusk_feed.py`, asks the cluster and serves the answer as JSON.

1. **Make a key just for this:**
   ```bash
   ssh-keygen -t ed25519 -f ~/.ssh/dusk_readonly -N ""
   ```
2. **Limit what the key can do.** On a Proxmox node, add the public key to `/root/.ssh/authorized_keys` with this prefix, so it can run only the one read-only command:
   ```
   restrict,command="pvesh get /cluster/resources --output-format json" ssh-ed25519 AAAA... dusk
   ```
3. **Connect once** to accept the server's fingerprint. It prints the cluster data:
   ```bash
   ssh -i ~/.ssh/dusk_readonly root@pve1.example.lan
   ```
4. **Configure and run the feed:**
   ```bash
   cp examples/feed.example.json ~/.config/dusk/feed.json   # then edit it
   python3 feed/dusk_feed.py
   ```

The feed listens on `127.0.0.1` only. If the widgets run on another computer, set `bind` to that server's address and list the computer in `allow`. It is plain HTTP, so keep it on a private network or VPN and never expose it to the internet.

For the OpenBot card, the feed reads `openbot status` and two optional files beside its config, `openbot-days.json` and `ai-usage.json`. `examples/demo_data.py` shows their shape.

## Shortcuts

`Super` is the Windows key.

| Keys | Action |
|---|---|
| `Super` (tap) | App launcher |
| `Super` + `Enter` | Terminal |
| `Super` + `E` | Files |
| `Super` + `A` | Bring widgets to the front |
| `Super` + `D` | Monitoring dashboard |
| `Super` + `/` | Shortcut list |
| `Super` + `C` | Close window |
| `Super` + `F` / `V` | Full screen / float |
| `Super` + drag | Move a window |
| `Super` + `1` to `0` | Switch workspace |
| `Super` + `L` | Lock |
| `Super` + `Esc` | Power menu |
| `Print` | Screenshot an area |

## Known limits

- With many containers, the Proxmox card can grow into the calendar on a 1080p screen.
- Widgets do not move by themselves when a screen is plugged in or removed.
- The clock is 12-hour.
- The config uses the Hyprland 0.53 rule syntax, so older versions will report errors.

## Licence

[MIT](LICENSE)
