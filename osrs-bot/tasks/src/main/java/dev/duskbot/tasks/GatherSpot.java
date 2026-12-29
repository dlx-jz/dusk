package dev.duskbot.tasks;

import dev.duskbot.api.Entity;
import dev.duskbot.api.Tile;
import java.util.List;
import java.util.function.Predicate;

/** Where and what to gather. Another resource only needs another one of these. */
public final class GatherSpot
{
	private static final Tile WILLOWS = new Tile(3087, 3235, 0);
	private static final Tile EAST_DRAYNOR = new Tile(3100, 3245, 0);
	private static final Tile SOUTH_EAST_VARROCK_MINE = new Tile(3285, 3366, 0);

	/** Uses today's Old School names. */
	public static final GatherSpot DRAYNOR_WILLOWS = new GatherSpot("Draynor willows", "Woodcutting",
		named("Willow tree"), "Chop down", WILLOWS, BankPlace.DRAYNOR_OSRS, "Willow logs");

	/** The rest use the names from 2009. */
	static final GatherSpot TREES = new GatherSpot("Draynor trees", "Woodcutting",
		named("Tree"), "Chop down", EAST_DRAYNOR, BankPlace.DRAYNOR, "Logs");
	static final GatherSpot OAKS = new GatherSpot("Draynor oaks", "Woodcutting",
		named("Oak"), "Chop down", EAST_DRAYNOR, BankPlace.DRAYNOR, "Oak logs");
	static final GatherSpot WILLOWS_2009 = new GatherSpot("Draynor willows", "Woodcutting",
		named("Willow"), "Chop down", WILLOWS, BankPlace.DRAYNOR, "Willow logs");
	static final GatherSpot SHRIMP = new GatherSpot("Draynor shrimp", "Fishing",
		named("Fishing spot"), "Net", new Tile(3087, 3228, 0), BankPlace.DRAYNOR, "Raw shrimps", "Raw anchovies");
	static final GatherSpot COPPER = new GatherSpot("Varrock copper", "Mining",
		kinds(11960, 11961, 11962), "Mine", SOUTH_EAST_VARROCK_MINE, BankPlace.VARROCK_EAST, "Copper ore");
	static final GatherSpot TIN = new GatherSpot("Varrock tin", "Mining",
		kinds(11957, 11958, 11959), "Mine", SOUTH_EAST_VARROCK_MINE, BankPlace.VARROCK_EAST, "Tin ore");
	static final GatherSpot IRON = new GatherSpot("Varrock iron", "Mining",
		kinds(11954, 11955, 11956), "Mine", SOUTH_EAST_VARROCK_MINE, BankPlace.VARROCK_EAST, "Iron ore");
	static final GatherSpot CLAY = new GatherSpot("Varrock clay", "Mining",
		kinds(15503, 15504, 15505), "Mine", new Tile(3181, 3372, 0), BankPlace.VARROCK_WEST, "Clay");

	final String name;
	final String skill;
	final Predicate<Entity> resource;
	final String option;
	final Tile place;
	final BankPlace bank;
	/** What it gives. Anything else in the inventory is kept. */
	final List<String> items;

	public GatherSpot(String name, String skill, Predicate<Entity> resource, String option, Tile place,
		BankPlace bank, String... items)
	{
		this.name = name;
		this.skill = skill;
		this.resource = resource.and(e -> e.can(option));
		this.option = option;
		this.place = place;
		this.bank = bank;
		this.items = List.of(items);
	}

	public static Predicate<Entity> named(String name)
	{
		return e -> e.name.equalsIgnoreCase(name);
	}

	/** For rocks, which all have the same name. An empty rock is another kind. */
	public static Predicate<Entity> kinds(Integer... ids)
	{
		List<Integer> wanted = List.of(ids);
		return e -> wanted.contains(e.id);
	}
}
