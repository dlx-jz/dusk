package dev.duskbot.tasks;

import dev.duskbot.api.GameState;

/** Tells a real stop from the short gaps between two swings or two fish on the range. */
class Settled
{
	private static final int TICKS = 4;

	private long lastBusy = Long.MIN_VALUE / 2;

	boolean check(GameState game)
	{
		if (!game.free())
		{
			lastBusy = game.tick;
		}
		return game.tick - lastBusy >= TICKS;
	}

	/** Call after acting, so the action gets time to start. */
	void acted(GameState game)
	{
		lastBusy = game.tick;
	}
}
