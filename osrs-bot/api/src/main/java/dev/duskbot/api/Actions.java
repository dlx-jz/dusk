package dev.duskbot.api;

/** What the bot may ask the server to do. The server decides whether it happens. */
public interface Actions
{
	Result walkTo(Tile tile);

	/** Walks up to something if needed, then uses a menu option on it, such as "Chop down". */
	Result interact(int entityKey, String option);

	/** Banks every item with this name. The bank must be open. */
	Result deposit(String item);

	Result closePopup();
}
