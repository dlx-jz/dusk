package dev.duskbot.api;

/** What the bot may ask the server to do. The server decides whether it happens. */
public interface Actions
{
	Result walkTo(Tile tile);

	/** Walks up to something if needed, then uses a menu option on it, such as "Chop down". */
	Result interact(int entityKey, String option);

	/** Uses an inventory item on something nearby, such as raw fish on a range. */
	Result useOn(String item, int entityKey);

	/** Uses one inventory item on another, such as a knife on logs. */
	Result combine(String item, String other);

	/** Uses an item's own menu option, such as "Bury". */
	Result useItem(String item, String option);

	/** Picks a line of {@link GameState#menu}, counted from 0. For a page without choices, any number continues. */
	Result choose(int line);

	/** Banks every item with this name. The bank must be open. */
	Result deposit(String item);

	/** Takes up to this many of an item. The bank must be open. */
	Result withdraw(String item, int amount);

	Result closePopup();
}
