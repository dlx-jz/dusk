package dev.duskbot.tasks;

import dev.duskbot.api.Actions;
import dev.duskbot.api.Entity;
import dev.duskbot.api.GameState;
import dev.duskbot.core.Next;
import dev.duskbot.core.State;
import dev.duskbot.core.StateId;
import java.util.Map;
import java.util.Optional;

/** Takes a load from the bank, makes something from it, and banks the result. */
class MakeTask extends SkillTask
{
	/** Any closer and the way in may already count as arrived. */
	private static final int ARRIVED = 2;

	private final Recipe recipe;
	private final Settled settled = new Settled();

	MakeTask(Recipe recipe, int targetLevel)
	{
		super(recipe.name, recipe.skill, targetLevel);
		this.recipe = recipe;
	}

	@Override
	public Map<StateId, State> states()
	{
		return Map.of(
			StateId.IDLE, (game, actions) -> Next.go(ready(game) ? StateId.WORKING : StateId.BANKING),
			StateId.BANKING, this::bank,
			StateId.WORKING, this::work);
	}

	private boolean ready(GameState game)
	{
		return game.has(recipe.input) && (recipe.tool == null || game.has(recipe.tool));
	}

	private Next bank(GameState game, Actions actions)
	{
		Next onTheWay = recipe.bank.open(game, actions, walker);
		if (onTheWay != null)
		{
			return onTheWay;
		}
		Optional<String> other = game.inventory.stream()
			.filter(i -> !i.equals(recipe.input) && !i.equals(recipe.tool)).findFirst();
		if (other.isPresent())
		{
			actions.deposit(other.get());
			return Next.stay();
		}
		if (ready(game))
		{
			actions.closePopup();
			return Next.go(StateId.WORKING);
		}
		if (recipe.tool != null && !game.has(recipe.tool))
		{
			return take(game, actions, recipe.tool, 1);
		}
		return take(game, actions, recipe.input, GameState.INVENTORY_SIZE);
	}

	private static Next take(GameState game, Actions actions, String item, int amount)
	{
		if (!game.bank.containsKey(item))
		{
			return Next.pause("no " + item + " left in the bank");
		}
		actions.withdraw(item, amount);
		return Next.stay();
	}

	private Next work(GameState game, Actions actions)
	{
		if (!game.has(recipe.input))
		{
			return Next.go(StateId.BANKING);
		}
		if (game.menu != null)
		{
			int line = Menus.find(game.menu, recipe.product);
			if (line < 0)
			{
				actions.closePopup();
			}
			else
			{
				actions.choose(line);
			}
			settled.acted(game);
			return Next.stay();
		}
		if (recipe.place != null)
		{
			Next onTheWay = walker.go(game, actions, recipe.place, ARRIVED);
			if (onTheWay != null)
			{
				return onTheWay;
			}
		}
		if (settled.check(game))
		{
			settled.acted(game);
			if (recipe.station == null)
			{
				actions.combine(recipe.tool, recipe.input);
				return Next.stay();
			}
			Optional<Entity> station = game.nearest(e -> e.name.equalsIgnoreCase(recipe.station));
			if (station.isEmpty())
			{
				return Next.pause("no " + recipe.station + " here");
			}
			actions.useOn(recipe.input, station.get().key);
		}
		return Next.stay();
	}
}
