package dev.duskbot.tasks;

import dev.duskbot.api.Actions;
import dev.duskbot.api.Entity;
import dev.duskbot.api.GameState;
import dev.duskbot.api.Tile;
import dev.duskbot.core.Next;
import java.util.Optional;

/** A bank and how to open it. */
public final class BankPlace
{
	private static final int ARRIVED = 6;

	/** Today's Old School names, which the practice world uses too. */
	static final BankPlace DRAYNOR_OSRS = new BankPlace(new Tile(3092, 3243, 0), "Bank");
	static final BankPlace DRAYNOR = new BankPlace(new Tile(3092, 3243, 0), "Use-quickly");
	static final BankPlace VARROCK_EAST = new BankPlace(new Tile(3253, 3420, 0), "Use-quickly");
	static final BankPlace VARROCK_WEST = new BankPlace(new Tile(3185, 3437, 0), "Use-quickly");

	private final Tile place;
	private final String option;

	public BankPlace(Tile place, String option)
	{
		this.place = place;
		this.option = option;
	}

	/** Null once the bank is open, or else what the state should return. */
	Next open(GameState game, Actions actions, Walker walker)
	{
		if (game.bankOpen)
		{
			return null;
		}
		Next onTheWay = walker.go(game, actions, place, ARRIVED);
		if (onTheWay != null)
		{
			return onTheWay;
		}
		if (!game.moving)
		{
			Optional<Entity> booth = game.nearest("Bank booth", option);
			if (booth.isEmpty())
			{
				return Next.pause("no bank booth here");
			}
			actions.interact(booth.get().key, option);
		}
		return Next.stay();
	}
}
