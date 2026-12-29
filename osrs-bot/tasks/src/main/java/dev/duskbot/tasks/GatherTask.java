package dev.duskbot.tasks;

import dev.duskbot.api.Actions;
import dev.duskbot.api.GameState;
import dev.duskbot.core.Next;
import dev.duskbot.core.State;
import dev.duskbot.core.StateId;
import java.util.Map;
import java.util.Optional;

/** Gathers one resource, banks it when the inventory is full, and stops at a level. */
public class GatherTask extends SkillTask
{
	/** Close enough to see and use things at a place. */
	private static final int ARRIVED = 6;

	private final GatherSpot spot;
	private final Targets targets = new Targets();

	public GatherTask(GatherSpot spot, int targetLevel)
	{
		super(spot.name, spot.skill, targetLevel);
		this.spot = spot;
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

	private Optional<String> load(GameState game)
	{
		return spot.items.stream().filter(game::has).findFirst();
	}

	private Next decide(GameState game, Actions actions)
	{
		if (!game.inventoryFull())
		{
			return Next.go(StateId.WALKING);
		}
		return load(game).isPresent() ? Next.go(StateId.BANKING) : Next.pause("the inventory is full of other items");
	}

	private Next walk(GameState game, Actions actions)
	{
		Next onTheWay = walker.go(game, actions, spot.place, ARRIVED);
		return onTheWay != null ? onTheWay : Next.go(StateId.GATHERING);
	}

	private Next gather(GameState game, Actions actions)
	{
		if (game.inventoryFull())
		{
			return Next.go(StateId.IDLE);
		}
		if (game.menu != null)
		{
			actions.closePopup();
		}
		else if (game.free())
		{
			// none there means they are regrowing, so wait
			targets.pick(game, spot.resource).ifPresent(e -> actions.interact(e.key, spot.option));
		}
		return Next.stay();
	}

	private Next bank(GameState game, Actions actions)
	{
		Optional<String> load = load(game);
		if (load.isEmpty())
		{
			return Next.go(StateId.IDLE);
		}
		Next onTheWay = spot.bank.open(game, actions, walker);
		if (onTheWay != null)
		{
			return onTheWay;
		}
		actions.deposit(load.get());
		return Next.stay();
	}
}
