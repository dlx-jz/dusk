# 2009scape connector

Lets the bot play on your own copy of [2009scape](https://gitlab.com/2009scape/2009scape). It loads beside the server as a separate jar, so none of the server's files change. Tested with server commit `eac15e9b` (28 December 2026).

Use it on your own copy only, not on the public 2009scape server.

## Set up the server

You need Java 11, Git and Git LFS. No database is needed for the default settings.

```bash
sudo apt install openjdk-11-jdk git git-lfs
```

```bash
git clone --depth 1 https://gitlab.com/2009scape/2009scape.git
```

```bash
cd 2009scape && git lfs pull
```

```bash
./build -qg
```

The first build takes several minutes. If Java 11 is not your default, set `JAVA_HOME` to it for this and the next step.

## Start it with the bot connected

Run these from the `osrs-bot` folder. To try it without a game client, use a temporary character:

```bash
connectors/2009scape/start-server.sh ../2009scape --test
```

To control your own character, log in with a 2009scape client pointed at your server, then use:

```bash
connectors/2009scape/start-server.sh ../2009scape --player "Your Name"
```

The first start makes a secret in `token.txt`.

## Run the bot

In another terminal:

```bash
./gradlew installDist
```

```bash
app/build/install/osrs-bot/bin/osrs-bot connect --token-file token.txt --level 37
```

Your character needs 30 Woodcutting and an axe it can use, and should start near Draynor. The bot walks in a straight line towards its goal, so it can't cross the map.

## Good to know

- Aggressive dark wizards walk around these willows and will kill a weak character. Use one with a combat level above 40. If the character is suddenly moved, for example by dying, the bot pauses.
- The bridge only listens on the same machine.
- The bot's walking and clicking go in as normal client packets, so the server's rules apply. Banking goes straight to the server's own deposit code.
- 2009scape is licensed under the AGPL. If you let others play on a copy with this connector loaded, check what it asks you to share.
