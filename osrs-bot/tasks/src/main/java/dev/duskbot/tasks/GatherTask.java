package dev.duskbot.tasks;

import dev.duskbot.api.Actions;
import dev.duskbot.api.Entity;
import dev.duskbot.api.GameState;
import dev.duskbot.api.Levels;
import dev.duskbot.api.Tile;
import dev.duskbot.core.Next;
import dev.duskbot.core.State;
import dev.duskbot.core.StateId;
import dev.duskbot.core.Task;
import java.util.Map;
import java.util.Optional;

/** Gathers one resource, banks it when the inventory is full, and stops at a level. */
public class GatherTask implements Task
{
	/** Close enough to see and use things at a place. */
	private static final int ARRIVED = 6;

	private final GatherSpot spot;
	private final int targetLevel;

	public GatherTask(GatherSpot spot, int targetLevel)
	{
		if (targetLevel < 2 || targetLevel > 99)
		{
			throw new IllegalArgumentException("Level must be from 2 to 99");
		}
		this.spot = spot;
		this.targetLevel = targetLevel;
	}

	@Override
	public String name()
	{
		return spot.name + " to level " + targetLevel;
	}

	@Override
	public boolean isComplete(GameState game)
	{
		return game.xp(spot.skill) >= Levels.xpFor(targetLevel);
	}

	@Override
	public Map<StateId, State> states()
	{
		return Map.of(
			StateId.IDLE, this::decide,
			StateId.WALKING, this::walk,
			StateId.GATHERING, this::gather,
			StateId.BANKING, this::bank);
	}

	private Next decide(GameState game, Actions actions)
	{
		if (game.inventoryFull() && game.count(spot.item) == 0)
		{
			return Next.pause("the inventory is full of other items");
		}
		return Next.go(StateId.WALKING);
	}

	private Next walk(GameState game, Actions actions)
	{
		boolean toBank = game.inventoryFull();
		Tile goal = toBank ? spot.bankPlace : spot.place;
		if (game.position.distance(goal) <= ARRIVED)
		{
			return Next.go(toBank ? StateId.BANKING : StateId.GATHERING);
		}
		if (!game.moving)
		{
			actions.walkTo(goal);
		}
		return Next.stay();
	}

	private Next gather(GameState game, Actions actions)
	{
		if (game.inventoryFull())
		{
			return Next.go(StateId.WALKING);
		}
		if (!game.animating && !game.moving)
		{
			// none standing means they are regrowing, so wait
			game.nearest(spot.resource).ifPresent(e -> actions.interact(e.key, spot.option));
		}
		return Next.stay();
	}

	private Next bank(GameState game, Actions actions)
	{
		if (game.count(spot.item) == 0)
		{
			return Next.go(StateId.IDLE);
		}
		if (game.bankOpen)
		{
			actions.deposit(spot.item);
		}
		else if (!game.moving)
		{
			Optional<Entity> booth = game.nearest(spot.bank);
			if (booth.isEmpty())
			{
				return Next.pause("no " + spot.bank + " here");
			}
			actions.interact(booth.get().key, spot.bankOption);
		}
		return Next.stay();
	}
}
