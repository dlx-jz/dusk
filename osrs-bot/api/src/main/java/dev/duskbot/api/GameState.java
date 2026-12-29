package dev.duskbot.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/** Everything the bot can see at one tick. Never changes once read. */
public final class GameState
{
	public static final int INVENTORY_SIZE = 28;
	public static final int QUEST_COMPLETE = 100;

	public final long tick;
	public final Tile position;
	/** Walking, or waiting for the server to act on the last action. */
	public final boolean moving;
	/** Busy with something, such as chopping. */
	public final boolean animating;
	public final int hitpoints;
	public final boolean bankOpen;
	/** Item name to amount. Empty unless the bank is open. */
	public final Map<String, Integer> bank;
	/** One entry per filled slot, by item name. */
	public final List<String> inventory;
	/** Skill name to XP. */
	public final Map<String, Integer> xp;
	/** Quest name to stage: 0 is not started and 100 is complete. */
	public final Map<String, Integer> quests;
	public final List<Entity> nearby;
	/** Choices of an open conversation or "make" window. Empty means click to continue, null means none is open. */
	public final List<String> menu;
	/** Title of a window blocking the game, or null. */
	public final String popup;

	private GameState(Builder b)
	{
		tick = b.tick;
		position = b.position;
		moving = b.moving;
		animating = b.animating;
		hitpoints = b.hitpoints;
		bankOpen = b.bankOpen;
		bank = Collections.unmodifiableMap(b.bank);
		inventory = Collections.unmodifiableList(b.inventory);
		xp = Collections.unmodifiableMap(b.xp);
		quests = Collections.unmodifiableMap(b.quests);
		nearby = Collections.unmodifiableList(b.nearby);
		menu = b.menu == null ? null : Collections.unmodifiableList(b.menu);
		popup = b.popup;
	}

	/** Fill in what your server knows. The tick and position are required. */
	public static final class Builder
	{
		private final long tick;
		private final Tile position;
		public boolean moving;
		public boolean animating;
		public int hitpoints = 10;
		public boolean bankOpen;
		public Map<String, Integer> bank = new HashMap<>();
		public List<String> inventory = new ArrayList<>();
		public Map<String, Integer> xp = new HashMap<>();
		public Map<String, Integer> quests = new HashMap<>();
		public List<Entity> nearby = new ArrayList<>();
		public List<String> menu;
		public String popup;

		public Builder(long tick, Tile position)
		{
			this.tick = tick;
			this.position = position;
		}

		public GameState build()
		{
			return new GameState(this);
		}
	}

	public int count(String item)
	{
		return Collections.frequency(inventory, item);
	}

	public boolean has(String item)
	{
		return inventory.contains(item);
	}

	public boolean inventoryFull()
	{
		return inventory.size() >= INVENTORY_SIZE;
	}

	public int xp(String skill)
	{
		return xp.getOrDefault(skill, 0);
	}

	public int quest(String name)
	{
		return quests.getOrDefault(name, 0);
	}

	/** Idle, with nothing on screen in the way. */
	public boolean free()
	{
		return !moving && !animating;
	}

	public Optional<Entity> nearest(Predicate<Entity> wanted)
	{
		return nearby.stream().filter(wanted).min(Comparator.comparingInt(e -> e.tile.distance(position)));
	}

	public Optional<Entity> nearest(String name, String option)
	{
		return nearest(e -> e.name.equalsIgnoreCase(name) && e.can(option));
	}
}
