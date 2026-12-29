package dev.duskbot.tasks;

import dev.duskbot.api.Actions;
import dev.duskbot.api.GameState;
import dev.duskbot.api.Tile;
import dev.duskbot.core.Next;
import dev.duskbot.core.State;
import dev.duskbot.core.StateId;
import java.util.Map;

/** Chops a load of logs and burns it on the spot. Trains two skills and needs no bank. */
class BurnTask extends SkillTask
{
	private static final int ARRIVED = 6;
	private static final String TINDERBOX = "Tinderbox";
	/** Fires cannot share a tile, so each new row starts somewhere else. */
	private static final int ROWS = 7;

	private final GatherSpot trees;
	private final Settled settled = new Settled();
	private final Targets targets = new Targets();
	private int row;
	private int logsBefore = -1;

	BurnTask(GatherSpot trees, int targetLevel)
	{
		super("Burn " + trees.items.get(0), "Firemaking", targetLevel);
		this.trees = trees;
	}

	@Override
	public Map<StateId, State> states()
	{
		return Map.of(
			StateId.IDLE, this::decide,
			StateId.WALKING, this::walk,
			StateId.GATHERING, this::chop,
			StateId.WORKING, this::burn);
	}

	private Next decide(GameState game, Actions actions)
	{
		return game.has(TINDERBOX) ? Next.go(StateId.WALKING) : Next.pause("this needs a tinderbox");
	}

	private Next walk(GameState game, Actions actions)
	{
		Next onTheWay = walker.go(game, actions, trees.place, ARRIVED);
		if (onTheWay != null)
		{
			return onTheWay;
		}
		return Next.go(game.inventoryFull() ? StateId.WORKING : StateId.GATHERING);
	}

	private Next chop(GameState game, Actions actions)
	{
		if (game.inventoryFull())
		{
			return Next.go(StateId.WORKING);
		}
		if (game.free())
		{
			targets.pick(game, trees.resource).ifPresent(e -> actions.interact(e.key, trees.option));
		}
		return Next.stay();
	}

	private Next burn(GameState game, Actions actions)
	{
		String log = trees.items.get(0);
		int logs = game.count(log);
		if (logs == 0)
		{
			logsBefore = -1;
			return Next.go(StateId.WALKING);
		}
		if (settled.check(game))
		{
			settled.acted(game);
			if (logs == logsBefore)
			{
				// the last one did not light, so something is already on this tile
				row = (row + 1) % ROWS;
				logsBefore = -1;
				actions.walkTo(new Tile(trees.place.x + 2, trees.place.y + row - ROWS / 2, trees.place.plane));
				return Next.stay();
			}
			logsBefore = logs;
			actions.combine(TINDERBOX, log);
		}
		return Next.stay();
	}
}
