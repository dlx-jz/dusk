package dev.duskbot.tasks;

import dev.duskbot.api.Tile;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/** The map as tiles joined by short walks, doors and ladders. */
public final class Roads
{
	/** Furthest that the server walks in one click, with some room. */
	private static final int REACH = 22;
	/** Standing on the wrong side of a wall is worse than a short detour. */
	private static final int OFF_ROAD_COST = 4;
	private static final int CLIMB_COST = 5;

	private static final class Loaded
	{
		static final Roads MAP_2009 = load("roads-2009.txt");
	}

	/** One way between two neighbouring tiles. */
	static final class Leg
	{
		final Tile from;
		final Tile to;
		/** Null when no door is in the way. */
		final Tile door;
		/** Null when this is a walk. */
		final String climb;
		final String climbOption;

		private Leg(Tile from, Tile to, Tile door, String climb, String climbOption)
		{
			this.from = from;
			this.to = to;
			this.door = door;
			this.climb = climb;
			this.climbOption = climbOption;
		}

		private int cost()
		{
			return climb != null ? CLIMB_COST : Math.max(1, from.distance(to));
		}
	}

	private static final class Stop
	{
		final Tile tile;
		final int cost;

		Stop(Tile tile, int cost)
		{
			this.tile = tile;
			this.cost = cost;
		}
	}

	private final Map<Tile, List<Leg>> legs = new HashMap<>();

	private Roads()
	{
	}

	public static Roads map2009()
	{
		return Loaded.MAP_2009;
	}

	private static Roads load(String name)
	{
		Roads roads = new Roads();
		try (InputStream in = Roads.class.getResourceAsStream(name);
			BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
		{
			for (String line = lines.readLine(); line != null; line = lines.readLine())
			{
				if (!line.startsWith("#"))
				{
					roads.add(line.split(" "));
				}
			}
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
		return roads;
	}

	private void add(String[] words)
	{
		Tile a = tile(words[0]);
		Tile b = tile(words[1]);
		String kind = words.length > 2 ? words[2] : "";
		if (kind.equals("climb"))
		{
			add(new Leg(a, b, null, words[3], words[4]));
			return;
		}
		Tile door = kind.equals("door") ? tile(words[3]) : null;
		add(new Leg(a, b, door, null, null));
		add(new Leg(b, a, door, null, null));
	}

	private void add(Leg leg)
	{
		legs.computeIfAbsent(leg.from, t -> new ArrayList<>()).add(leg);
		legs.computeIfAbsent(leg.to, t -> new ArrayList<>());
	}

	private static Tile tile(String text)
	{
		String[] parts = text.split(",");
		return new Tile(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
	}

	/**
	 * The way between two places, starting with the walk to the nearest road.
	 * Null when either end is too far from any road, or no road joins them.
	 */
	List<Leg> route(Tile start, Tile goal)
	{
		Tile end = legs.keySet().stream().filter(t -> t.distance(goal) <= REACH)
			.min((a, b) -> Integer.compare(a.distance(goal), b.distance(goal))).orElse(null);
		if (end == null)
		{
			return null;
		}
		Map<Tile, Integer> best = new HashMap<>();
		Map<Tile, Leg> via = new HashMap<>();
		PriorityQueue<Stop> queue = new PriorityQueue<>((a, b) -> Integer.compare(a.cost, b.cost));
		for (Tile t : legs.keySet())
		{
			if (t.distance(start) <= REACH)
			{
				int cost = t.distance(start) * OFF_ROAD_COST;
				best.put(t, cost);
				via.put(t, new Leg(start, t, null, null, null));
				queue.add(new Stop(t, cost));
			}
		}
		while (!queue.isEmpty())
		{
			Stop stop = queue.poll();
			if (stop.tile.equals(end))
			{
				break;
			}
			if (stop.cost > best.get(stop.tile))
			{
				continue;
			}
			for (Leg leg : legs.get(stop.tile))
			{
				int cost = stop.cost + leg.cost();
				if (cost < best.getOrDefault(leg.to, Integer.MAX_VALUE))
				{
					best.put(leg.to, cost);
					via.put(leg.to, leg);
					queue.add(new Stop(leg.to, cost));
				}
			}
		}
		if (!via.containsKey(end))
		{
			return null;
		}
		List<Leg> route = new ArrayList<>();
		for (Leg leg = via.get(end); leg != null; leg = leg.from.equals(start) ? null : via.get(leg.from))
		{
			route.add(leg);
		}
		Collections.reverse(route);
		return route;
	}
}
