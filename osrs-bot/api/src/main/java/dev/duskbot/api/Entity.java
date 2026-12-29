package dev.duskbot.api;

/** An object, NPC or ground item near the player. */
public final class Entity
{
	/** Identifies this one thing, so an action hits the right tree. Chosen by the server. */
	public final int key;
	public final String name;
	public final Tile tile;

	public Entity(int key, String name, Tile tile)
	{
		this.key = key;
		this.name = name;
		this.tile = tile;
	}
}
