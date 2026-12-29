package dev.duskbot.tasks;

import dev.duskbot.api.Actions;
import dev.duskbot.api.GameState;
import dev.duskbot.api.Tile;
import dev.duskbot.core.Next;
import dev.duskbot.core.State;
import dev.duskbot.core.StateId;
import java.util.Map;

/** Pickpockets the men around Lumbridge Castle, and rests when hurt. */
class PickpocketTask extends SkillTask
{
	private static final Tile PLACE = new Tile(3222, 3218, 0);
	private static final int ARRIVED = 8;
	private static final int REST_BELOW = 5;

	private final Settled settled = new Settled();
	private final Targets targets = new Targets();

	PickpocketTask(int targetLevel)
	{
		super("Pickpocket men", "Thieving", targetLevel);
	}

	@Override
	public Map<StateId, State> states()
	{
		return Map.of(
			StateId.IDLE, this::walk,
			StateId.WORKING, this::steal);
	}

	private Next walk(GameState game, Actions actions)
	{
		Next onTheWay = walker.go(game, actions, PLACE, ARRIVED);
		return onTheWay != null ? onTheWay : Next.go(StateId.WORKING);
	}

	private Next steal(GameState game, Actions actions)
	{
		if (game.hitpoints < REST_BELOW)
		{
			return Next.waiting();
		}
		if (settled.check(game))
		{
			settled.acted(game);
			targets.pick(game, e -> e.name.equalsIgnoreCase("Man") && e.can("Pickpocket"))
				.ifPresent(e -> actions.interact(e.key, "Pickpocket"));
		}
		return Next.stay();
	}
}
