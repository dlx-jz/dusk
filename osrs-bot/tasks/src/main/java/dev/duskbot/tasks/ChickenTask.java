package dev.duskbot.tasks;

import dev.duskbot.api.Actions;
import dev.duskbot.api.Entity;
import dev.duskbot.api.GameState;
import dev.duskbot.api.Tile;
import dev.duskbot.core.Next;
import dev.duskbot.core.State;
import dev.duskbot.core.StateId;
import java.util.Map;
import java.util.Optional;

/** Fights chickens at the Lumbridge farm and buries their bones, so it trains combat and Prayer together. */
class ChickenTask extends SkillTask
{
	private static final Tile PLACE = new Tile(3232, 3297, 0);
	private static final int ARRIVED = 4;
	private static final int REST_BELOW = 5;
	private static final int BONES_WITHIN = 5;
	private static final String BONES = "Bones";

	private final Settled settled = new Settled();
	private final Targets targets = new Targets();

	ChickenTask(String skill, int targetLevel)
	{
		super("Fight chickens", skill, targetLevel);
	}

	@Override
	public Map<StateId, State> states()
	{
		return Map.of(
			StateId.IDLE, this::walk,
			StateId.WORKING, this::fight);
	}

	private Next walk(GameState game, Actions actions)
	{
		Next onTheWay = walker.go(game, actions, PLACE, ARRIVED);
		return onTheWay != null ? onTheWay : Next.go(StateId.WORKING);
	}

	private Next fight(GameState game, Actions actions)
	{
		if (!settled.check(game))
		{
			return Next.stay();
		}
		if (game.has(BONES))
		{
			settled.acted(game);
			actions.useItem(BONES, "Bury");
			return Next.stay();
		}
		Optional<Entity> bones = game.inventoryFull() ? Optional.empty()
			: game.nearest(BONES, "Take").filter(e -> e.tile.distance(game.position) <= BONES_WITHIN);
		if (bones.isPresent())
		{
			settled.acted(game);
			actions.interact(bones.get().key, "Take");
			return Next.stay();
		}
		if (game.hitpoints < REST_BELOW)
		{
			return Next.waiting();
		}
		settled.acted(game);
		targets.pick(game, e -> e.name.equalsIgnoreCase("Chicken") && e.can("Attack"))
			.ifPresent(e -> actions.interact(e.key, "Attack"));
		return Next.stay();
	}
}
