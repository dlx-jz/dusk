# OSRS Bot (private servers)

A state-machine bot for a RuneScape-style server that **you run**. The first task chops willows at Draynor and banks them.

It talks to a small add-on inside your server. It has no screen reading or mouse control, so it can't play on servers without the add-on, including the official game.

## Try it without a server

You need Java 11 or newer.

```bash
./gradlew installDist
```

```bash
app/build/install/osrs-bot/bin/osrs-bot sim --level 32
```

This plays a built-in fake Draynor and writes every state change and action to `bot.log`.

## How it fits together

```mermaid
flowchart LR
    M[State machine] --> F[Failsafes]
    M --> T[Task states]
    T -->|actions| B[Bridge client]
    B -->|JSON over TCP| S[Bridge server, inside your game server]
    S --> G[Your Game class]
```

| Folder | Holds |
|---|---|
| `api` | Game state and action interfaces |
| `core` | State machine, failsafes, logging |
| `tasks` | Gathering and banking |
| `sim` | Fake world for tests |
| `server-bridge` | Network link, both sides |
| `app` | Command line |
| `connectors` | Add-ons for specific servers |

## Play on 2009scape

A ready-made connector is in [`connectors/2009scape`](connectors/2009scape/README.md).

## Connect another server

1. **Write one class** in your server that implements `dev.duskbot.api.Game` for the player to control. `SimGame` is a working example. What your class must do:
   - `read()` returns the current tick, position, inventory, XP and nearby things.
   - `moving` is true from the tick after an accepted `walkTo` or `interact` until the player arrives.
   - `interact` walks to the target first, as a normal click does.
   - Calls arrive on the bridge's thread. Pass them to your game thread if your server needs that.
2. **Start the bridge** when the server starts:
   ```java
   new BridgeServer(myGame, InetAddress.getLoopbackAddress(), 43601, token);
   ```
3. **Put the same token** (16 or more characters) in a file and run:
   ```bash
   app/build/install/osrs-bot/bin/osrs-bot connect --token-file token.txt --level 40 --spot willows-osrs
   ```

The link is not encrypted. Keep it on one machine or a network you trust.

## When something goes wrong

- **Stuck:** no change for 30 seconds, or 150 seconds while animating, starts recovery.
- **Moved suddenly:** a jump too far to have run pauses the bot, because the character probably died.
- **Unexpected window:** the bot closes it. If it won't close after three tries, the bot pauses.
- **Repeated trouble:** a fourth recovery without any XP gained pauses the bot. Press Enter to resume, or type `q` to quit.
- **Lost server:** the bot stops with an error.

## Add a task

For another tree, rock or fishing spot, add a `GatherSpot` with its names and tiles, and a name for it in `Main.spot`. For anything else, write a `Task` that supplies a state for each step.

## Tests

```bash
./gradlew test
```
