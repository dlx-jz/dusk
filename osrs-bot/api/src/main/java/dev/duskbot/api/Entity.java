package dev.duskbot.api;

import java.util.Collections;
import java.util.List;

/** An object, NPC or ground item near the player. */
public final class Entity
{
	/** Identifies this one thing, so an action hits the right tree. Chosen by the server. */
	public final int key;
	/** The kind of thing, for telling apart things that share a name, such as rocks. */
	public final int id;
	public final String name;
	public final Tile tile;
	/** Its right-click menu, such as "Chop down". */
	public final List<String> options;

	public Entity(int key, int id, String name, Tile tile, List<String> options)
	{
		this.key = key;
		this.id = id;
		this.name = name;
		this.tile = tile;
		this.options = Collections.unmodifiableList(options);
	}

	public boolean can(String option)
	{
		return options.stream().anyMatch(o -> sameOption(o, option));
	}

	/** Servers write the same option as "Chop down" or "Chop-down", so treat them alike. */
	public static boolean sameOption(String a, String b)
	{
		return a.replace('-', ' ').equalsIgnoreCase(b.replace('-', ' '));
	}
}
