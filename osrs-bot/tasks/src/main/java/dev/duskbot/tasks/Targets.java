package dev.duskbot.tasks;

import dev.duskbot.api.Entity;
import dev.duskbot.api.GameState;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/** Picks the nearest thing, but gives up on one that never pays off, such as a man behind a locked door. */
class Targets
{
	private static final int TRIES = 3;

	private final Map<Integer, Integer> tries = new HashMap<>();
	private Map<String, Integer> xp;
	private List<String> inventory;

	Optional<Entity> pick(GameState game, Predicate<Entity> wanted)
	{
		if (!game.xp.equals(xp) || !game.inventory.equals(inventory))
		{
			tries.clear();
			xp = game.xp;
			inventory = game.inventory;
		}
		Optional<Entity> found = game.nearest(wanted.and(e -> tries.getOrDefault(e.key, 0) < TRIES));
		if (found.isEmpty())
		{
			tries.clear();
		}
		found.ifPresent(e -> tries.merge(e.key, 1, Integer::sum));
		return found;
	}
}
