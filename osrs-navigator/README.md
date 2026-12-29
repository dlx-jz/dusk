# Dusk Navigator

A [RuneLite](https://runelite.net) plugin for Old School RuneScape that works out what to do next, reads the screen the way a bot would, and leaves every click to you.

![Overlay over a mock scene](preview.png)

*A mock scene drawn by the test suite, not a game screenshot.*

## What it does

- **Goals:** pick quests or skill levels in the side panel
- **Plan:** orders every quest, level, quest point and combat requirement. XP from quests is counted, so you train less
- **Vision overlay:** boxes and labels nearby NPCs, objects and ground items, then locks on to your next target
- **Decision readout:** shows the goal, scan results, match, distance, state and next action
- **Items:** outlines what the step needs in your inventory and bank
- **Directions:** hint arrow and world map marker
- **Alert:** can notify you when your character stops and needs a click (off by default)

It never clicks, types or changes menus, and it leaves other players out of the scan.

## What is covered

| | Coverage |
|---|---|
| Requirements and start points | Every quest RuneLite knows, read live from the game |
| Click-by-click quest guides | Cook's Assistant, Sheep Shearer, Rune Mysteries, The Restless Ghost, Romeo & Juliet, Doric's Quest, Imp Catcher, Witch's Potion, Vampyre Slayer |
| Training spots | Woodcutting, Mining, Fishing, Cooking, Firemaking, Smithing and combat, free-to-play |
| Everything else | Planned in order. You are taken to the quest start, or told the XP left |

## Run it

You need Java 11 or newer.

```bash
./gradlew run
```

This starts RuneLite with the plugin loaded. Click the crosshair icon in the sidebar and add a goal. If you use a Jagex account, follow RuneLite's guide on [using Jagex accounts in development](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts).

Run the tests:

```bash
./gradlew test
```

## Add a guide

Quest steps are in `src/main/java/com/dusknavigator/guide/QuestGuides.java` and training spots are in `Training.java`. A step is a sentence, a location, the names to look for, and the item that shows it is finished. If a guide picks the wrong step, use **Back** and **Next** in the panel.

## Status

New, and not yet tried in a live game session. The planner, guides, quest reader and overlay drawing have automated tests. Quest progress numbers are the part most worth checking in game.
