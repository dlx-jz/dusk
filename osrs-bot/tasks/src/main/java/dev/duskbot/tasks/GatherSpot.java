package dev.duskbot.tasks;

import dev.duskbot.api.Tile;

/** Where and what to gather. Another resource only needs another one of these. */
public final class GatherSpot
{
	/** Tile positions follow Old School RuneScape's map. Change them if your server's map differs. */
	public static final GatherSpot DRAYNOR_WILLOWS = new GatherSpot("Draynor willows", "Woodcutting",
		"Willow tree", "Chop down", "Willow logs", new Tile(3088, 3235, 0),
		"Bank booth", "Bank", new Tile(3092, 3243, 0));

	/** The same place as it was in 2009, when the names were different. */
	public static final GatherSpot DRAYNOR_WILLOWS_2009 = new GatherSpot("Draynor willows", "Woodcutting",
		"Willow", "Chop down", "Willow logs", new Tile(3088, 3235, 0),
		"Bank booth", "Use-quickly", new Tile(3092, 3243, 0));

	final String name;
	final String skill;
	final String resource;
	final String option;
	final String item;
	final Tile place;
	final String bank;
	final String bankOption;
	final Tile bankPlace;

	public GatherSpot(String name, String skill, String resource, String option, String item, Tile place,
		String bank, String bankOption, Tile bankPlace)
	{
		this.name = name;
		this.skill = skill;
		this.resource = resource;
		this.option = option;
		this.item = item;
		this.place = place;
		this.bank = bank;
		this.bankOption = bankOption;
		this.bankPlace = bankPlace;
	}
}
