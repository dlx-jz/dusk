package dev.duskbot.tasks;

import dev.duskbot.api.Tile;

/** Something to make from items in the bank. */
final class Recipe
{
	static final Recipe COOK_SHRIMP = new Recipe("Cook shrimps", "Cooking", "Raw shrimps", null,
		new Tile(3238, 3410, 0), "Range", "Raw shrimps", BankPlace.VARROCK_EAST);
	static final Recipe COOK_ANCHOVIES = new Recipe("Cook anchovies", "Cooking", "Raw anchovies", null,
		new Tile(3238, 3410, 0), "Range", "Raw anchovies", BankPlace.VARROCK_EAST);
	static final Recipe ARROW_SHAFTS = new Recipe("Cut arrow shafts", "Fletching", "Logs", "Knife",
		null, null, "Arrow shaft", BankPlace.DRAYNOR);

	final String name;
	final String skill;
	final String input;
	/** Kept in the inventory and used on the input. Null when there is a station instead. */
	final String tool;
	/** Where the station is, or null to work at the bank. */
	final Tile place;
	final String station;
	/** What to pick when asked what to make. */
	final String product;
	final BankPlace bank;

	private Recipe(String name, String skill, String input, String tool, Tile place, String station, String product,
		BankPlace bank)
	{
		this.name = name;
		this.skill = skill;
		this.input = input;
		this.tool = tool;
		this.place = place;
		this.station = station;
		this.product = product;
		this.bank = bank;
	}
}
