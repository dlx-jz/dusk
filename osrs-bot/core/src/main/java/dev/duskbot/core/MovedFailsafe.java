package dev.duskbot.core;

import dev.duskbot.api.GameState;
import dev.duskbot.api.Tile;

/**
 * Pauses when the character is suddenly somewhere it could not have run to.
 * That usually means it died, and carrying on could lose more items.
 */
public class MovedFailsafe implements Failsafe
{
	private static final int RUN_TILES = 2;
	/** Allows for a step landing on either side of a reading. */
	private static final int SLACK = 2;

	private Tile position;
	private long tick;

	@Override
	public Verdict check(GameState game)
	{
		Tile before = position;
		long elapsed = game.tick - tick;
		position = game.position;
		tick = game.tick;
		if (before == null || before.plane == position.plane
			&& before.distance(position) <= elapsed * RUN_TILES + SLACK)
		{
			return Verdict.CONTINUE;
		}
		return new Verdict(Verdict.Kind.PAUSE, "moved suddenly from " + before + " to " + position
			+ ", so the character may have died");
	}

	@Override
	public void reset()
	{
		position = null;
	}
}
