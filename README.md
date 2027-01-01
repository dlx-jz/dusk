successfully downloaded text file (SHA: 5de965331c8a5e17763957ce3314298830c300ec)
# Dusk

[![Tests](https://github.com/dlx-jz/dusk/actions/workflows/tests.yml/badge.svg)](https://github.com/dlx-jz/dusk/actions/workflows/tests.yml)

A dark, neon-edged desktop for [Hyprland](https://hypr.land): a full-width taskbar, pages of live widgets, a built-in AI assistant, and controls for your homelab and media server.

[![A tour of the Dusk desktop, widgets, AI and Media pages](docs/media/tour.gif)](docs/media/tour.mp4)

<sub>A quick tour of the desktop, widgets, Dusk AI and Media page. [Watch in HD](docs/media/tour.mp4)</sub>

![Dusk desktop with widgets](docs/screenshot.png)

*This picture and the ones in the Dusk AI and Media sections use made-up sample data, and so do three of the four screens in the tour. They were taken in a test compositor without blur; on Hyprland the panels are frosted.*

## On a real desktop

Photos from a two-screen setup in daily use. Private parts are blurred.

![Widgets for the computer, homelab and Proxmox cluster](docs/desktop-widgets.png)

![Dusk AI opened over the desktop, before an account is connected](docs/desktop-ai.png)

![The OpenBot app running on Dusk, with an agent working on a drone design](docs/desktop-openbot.png)

### Working with AI agents on this desktop

[OpenBot](https://openbot.run) is a separate app that fits in well here: Dusk shows its status card and keeps it on the taskbar.

1. Install the OpenBot desktop app and open your server in it.
2. Go to **Server settings > General > Your computer** and turn on **Share this computer with agents**.
3. To let agents use the mouse and keyboard, turn on **Settings > Computer Use**. You see what they do and can stop them.
4. For the OpenBot card on the desktop, set `"openbot": true` and a `feed_url` in `settings.json`.

## What is in it

- **Pages:** the dots at the top are pages, like a phone's home screens. Each one has its own set of widgets
- **Taskbar:** start button, AI, pinned and running apps, tray and clock along the whole bottom edge
- **Dusk AI:** a large assistant window that can see your desktop's state when you let it
- **Media page:** manage Jellyfin or Plex and import files into a library
- **Homelab widgets:** service status lights and a Proxmox cluster card
- **Everyday widgets:** clock, calendar, system gauges, sound and media controls, weather
- **Theme:** Hyprland, Waybar, Rofi, Kitty, Mako, Hyprlock, btop, cava and a matching GTK theme
- **Wallpaper:** drawn by a Python script, so it is original and can be re-rolled
- **Optional:** an OpenBot card with AI plan gauges
- **Safe installer:** backs up your current config first
- **Safe preview:** try it in a throwaway window without changing your setup

## Why I built it

I moved from GNOME to Hyprland and wanted a desktop that looked the way I liked and showed the state of my home servers at a glance. I chose the features, directed the design and run it on my own hardware. The code was written with help from an AI assistant.

## How it fits together

```mermaid
flowchart LR
    H[Hyprland] --> W[Rofi, Mako]
    H --> D[Taskbar and page dots]
    H --> P[Pages of widgets]
    H --> A[Dusk AI]
    A -->|HTTPS| C[Claude API]
    P -->|HTTP API| J[Jellyfin or Plex]
    P -->|rsync, over SSH if remote| J
    S[settings.json] --> P
    P -->|port check| V[Home services]
    P -->|HTTPS| M[Open-Meteo weather]
    P -->|JSON over HTTP| F[dusk_feed.py]
    F -->|one read-only command over SSH| X[Proxmox cluster]
```

## Requirements

Built for **Ubuntu 26.04 LTS with Hyprland 0.53.3**. Other distributions need their own package names. On Ubuntu and Debian the installer offers to install whatever is missing.

```bash
sudo apt install hyprland hyprlock waybar rofi kitty mako-notifier swaybg thunar \
  btop fastfetch cava starship grim slurp wl-clipboard libnotify-bin playerctl \
  wireplumber pavucontrol rsync openssh-client xdg-utils python3-venv python3-gi python3-gi-cairo gir1.2-gtk-3.0 \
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

**Updating:** run `git pull` and `./install.sh` again. Inside a running Hyprland session the desktop updates on the spot. Your screen layout, `settings.json`, pinned apps and media servers are kept.

The installer replaces your Hyprland, Waybar, Rofi, Kitty, Mako, btop, fastfetch and cava settings. Copies of the old ones go to `~/.config/dusk-backup-<date>`. To go back:

```bash
cp -a ~/.config/dusk-backup-<date>/. ~/.config/
```

To try it first, from inside a running Hyprland session:

```bash
./preview.sh
```

## Pages

Every workspace is a page. Turn it with `Super` + a number, a click on a dot, scrolling on the dots, or a three-finger swipe. `Super` + `P` picks what the current page shows.

| Page | Preset | Widgets |
|---|---|---|
| 1 | `home` | Everything except Media |
| 2 | `media` | Jellyfin or Plex, system, calendar, services |
| 3 | `homelab` | Clock, system, services, Proxmox, OpenBot |
| 4 | `focus` | Clock and the ask bar |
| 5 | `empty` | Only the wallpaper |

Make your own presets in `settings.json`:

```json
"presets": {"morning": ["clock", "weather", "calendar"]},
"pages": {"4": "morning"}
```

Widget names: `clock`, `ask`, `calendar`, `weather`, `system`, `services`, `proxmox`, `media`, `openbot`, `plans`.

## Dusk AI

![Dusk AI answering a question about the homelab](docs/ai.png)

`Super` + `Space` opens it. `Super` + `Shift` + `Space` asks about what is on the screen. It uses Anthropic's Claude API, which is billed to your own account per use. Sign in once:

```bash
ant auth login   # or set ANTHROPIC_API_KEY, ant CLI: https://platform.claude.com/docs/en/cli-sdks-libraries/cli/quickstart
```

A key in `~/.config/dusk/anthropic.key` (mode 600) works too.

- **What is sent:** your messages in the open chat. Screenshots and the clipboard are sent only when you attach them. With **Desktop access** on, Claude can also read window titles, system load, service status and Proxmox data when a question needs it.
- **What it can do:** open apps, switch windows and workspaces, change the volume and control music. It asks before opening a link and cannot run shell commands.
- **Models:** Opus 5.6 by default, Sonnet 5.6 and Haiku 5.5 in the menu. Opus 5.6 requires 30-day data retention at Anthropic. If a safety filter declines a question on Opus or Sonnet, the API may answer with another model.
- **Turn it off:** `"ai": false` in `settings.json`.

## Media page

![The Media page with library counts, streams and import](docs/media.png)

Open page 2, choose Jellyfin or Plex, and enter the server's address and key.

- **Jellyfin key:** Dashboard, API Keys.
- **Plex token:[redacted] see Plex's help page [Finding an authentication token](https://support.plex.tv/articles/204059436-finding-an-authentication-token-x-plex-token/).

You can search, see who is watching, pause or stop a stream, and scan libraries. Plex can only stop streams, and needs Plex Pass for that.

**Importing:** drop files on the page, browse, or paste a path. Pick a library and its folder, then **Import**. The folder can be on this computer (`/mnt/media/movies`) or on the server (`user@server:/srv/media/movies`). For a server folder, set up SSH keys and connect once by hand first:

```bash
ssh-copy-id user@server
```

Existing files are never replaced. A stopped copy waits in a hidden `.dusk-partial` folder and continues when you import the same file again. When a copy ends, Dusk asks the server to scan that library.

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
  "openbot": false,
  "clock": 24,
  "ai": {"model": "claude-opus-5-6", "effort": "medium"}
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
| `clock` | `12` or `24`. Run `./install.sh` again to change the lock screen too |
| `ai` | Starting model and effort for Dusk AI, or `false` to turn it off |
| `pages`, `presets` | See [Pages](#pages) |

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
| `Super` + `Space` | Dusk AI |
| `Super` + `Shift` + `Space` | Ask Dusk AI about the screen |
| `Super` + `P` | Choose the widgets on this page |
| `Super` + `Enter` | Terminal |
| `Super` + `E` | Files |
| `Super` + `A` | Bring widgets to the front |
| `Super` + `D` | Monitoring dashboard |
| `Super` + `/` | Shortcut list |
| `Super` + `C` | Close window |
| `Super` + `F` / `V` | Full screen / float |
| `Super` + drag | Move a window |
| `Super` + `1` to `0` | Switch page |
| `Super` + `L` | Lock |
| `Super` + `Esc` | Power menu |
| `Print` | Screenshot an area |

## Known limits

- Widgets are on one screen. The other screens have the taskbar, the dots and a clock.
- The taskbar needs about 1000 pixels of width.
- The config uses the Hyprland 0.53 rule syntax, so older versions will report errors.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md), and [SECURITY.md](SECURITY.md) for reporting a vulnerability.

## Support

MIT licensed and free to use — no paywalls or sponsor-only parts. If this project helps you, [sponsor dlx-jz](https://github.com/sponsors/dlx-jz) to help cover filament, test hardware and maintenance time (when the Sponsor button is active). A star or a build report helps too.

## Licence

[MIT](LICENSE)
