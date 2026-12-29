package dev.duskbot.api;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Everything the bot can see at one tick. Never changes once read. */
public final class GameState
{
	public static final int INVENTORY_SIZE = 28;

	public final long tick;
	public final Tile position;
	public final boolean moving;
	public final boolean animating;
	public final boolean bankOpen;
	/** One entry per filled slot, by item name. */
	public final List<String> inventory;
	/** Skill name to XP. */
	public final Map<String, Integer> xp;
	public final List<Entity> nearby;
	/** Title of a window blocking the game, or null. */
	public final String popup;

	public GameState(long tick, Tile position, boolean moving, boolean animating, boolean bankOpen,
		List<String> inventory, Map<String, Integer> xp, List<Entity> nearby, String popup)
	{
		this.tick = tick;
		this.position = position;
		this.moving = moving;
		this.animating = animating;
		this.bankOpen = bankOpen;
		this.inventory = Collections.unmodifiableList(inventory);
		this.xp = Collections.unmodifiableMap(xp);
		this.nearby = Collections.unmodifiableList(nearby);
		this.popup = popup;
	}

	public int count(String item)
	{
		return Collections.frequency(inventory, item);
	}

	public boolean inventoryFull()
	{
		return inventory.size() >= INVENTORY_SIZE;
	}

	public int xp(String skill)
	{
		return xp.getOrDefault(skill, 0);
	}

	public Optional<Entity> nearest(String name)
	{
		return nearby.stream().filter(e -> e.name.equalsIgnoreCase(name))
			.min(Comparator.comparingInt(e -> e.tile.distance(position)));
	}
}
