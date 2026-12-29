package dev.duskbot.tasks;

import dev.duskbot.api.Actions;
import dev.duskbot.api.Entity;
import dev.duskbot.api.GameState;
import dev.duskbot.api.Tile;
import dev.duskbot.core.Next;
import dev.duskbot.tasks.Roads.Leg;
import java.util.List;
import java.util.Optional;

/** Follows the roads to a place, opening doors and climbing stairs on the way. */
class Walker
{
	/** Close enough to a waypoint to head for the next one without stopping. */
	private static final int NEAR = 3;
	/** Where stairs put the player can differ a little from the map. */
	private static final int LANDING = 6;
	/** Clicks on one waypoint before finding a new way from here. */
	private static final int TRIES = 5;

	private final Roads roads;
	private Tile goal;
	private List<Leg> route;
	private int at;
	private Tile sent;
	private int tries;

	Walker(Roads roads)
	{
		this.roads = roads;
	}

	/** Null once the player is this close, or else what the state should return. */
	Next go(GameState game, Actions actions, Tile where, int within)
	{
		if (!where.equals(goal))
		{
			start(game, where);
		}
		if (route == null)
		{
			goal = null;
			return Next.pause("no known way from " + game.position + " to " + where);
		}
		while (at < route.size() && passed(game, route.get(at)))
		{
			at++;
			tries = 0;
		}
		// distance alone could be through a wall
		if (at >= route.size() - 1 && doorsBehind() && game.position.distance(where) <= within)
		{
			goal = null;
			return null;
		}
		if (at == route.size())
		{
			walk(game, actions, where);
			return Next.stay();
		}
		Leg leg = route.get(at);
		if (leg.climb != null)
		{
			if (!game.moving)
			{
				// a middle floor has both ways, and there may be another ladder in sight
				game.nearest(leg.climb, leg.climbOption).ifPresent(e -> actions.interact(e.key, leg.climbOption));
			}
			return Next.stay();
		}
		if (leg.door != null)
		{
			Optional<Entity> closed = game.nearest(e -> e.tile.equals(leg.door) && e.can("Open"));
			if (closed.isPresent())
			{
				if (!game.moving)
				{
					actions.interact(closed.get().key, "Open");
				}
				return Next.stay();
			}
		}
		walk(game, actions, leg.to);
		return Next.stay();
	}

	private void start(GameState game, Tile where)
	{
		goal = where;
		route = roads.route(game.position, where);
		at = 0;
		sent = null;
		tries = 0;
	}

	private boolean doorsBehind()
	{
		return at == route.size() || route.get(at).door == null && route.get(at).climb == null;
	}

	private boolean passed(GameState game, Leg leg)
	{
		int left = game.position.distance(leg.to);
		return left <= (leg.climb != null ? LANDING : leg.door != null ? 0 : NEAR);
	}

	private void walk(GameState game, Actions actions, Tile to)
	{
		if (game.moving && to.equals(sent))
		{
			return;
		}
		if (to.equals(sent) && ++tries > TRIES)
		{
			start(game, goal);
			return;
		}
		sent = to;
		actions.walkTo(to);
	}
}
