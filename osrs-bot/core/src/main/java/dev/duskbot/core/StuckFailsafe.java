package dev.duskbot.core;

import dev.duskbot.api.GameState;
import dev.duskbot.api.Tile;
import java.util.List;
import java.util.Map;

/**
 * Notices when nothing is changing. An ongoing animation gets longer, because
 * a slow tree is normal, but not forever, because an animation can hang too.
 */
public class StuckFailsafe implements Failsafe
{
	/** 30 seconds at 0.6 seconds a tick. */
	public static final int DEFAULT_TICKS = 50;
	private static final int ANIMATING_FACTOR = 5;

	private final int limit;
	private long lastChange = -1;
	private Tile position;
	private Map<String, Integer> xp;
	private List<String> inventory;

	public StuckFailsafe(int limit)
	{
		this.limit = limit;
	}

	@Override
	public Verdict check(GameState game)
	{
		if (lastChange < 0 || !game.position.equals(position) || !game.xp.equals(xp) || !game.inventory.equals(inventory))
		{
			lastChange = game.tick;
			position = game.position;
			xp = game.xp;
			inventory = game.inventory;
			return Verdict.CONTINUE;
		}
		long still = game.tick - lastChange;
		if (still < (game.animating ? limit * ANIMATING_FACTOR : limit))
		{
			return Verdict.CONTINUE;
		}
		return new Verdict(Verdict.Kind.RECOVER, "nothing changed for " + still + " ticks");
	}

	@Override
	public void waiting()
	{
		reset();
	}

	@Override
	public void reset()
	{
		lastChange = -1;
	}
}
