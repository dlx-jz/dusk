package dev.duskbot.core;

import dev.duskbot.api.Actions;
import dev.duskbot.api.GameState;

public interface State
{
	default void enter(GameState game)
	{
	}

	/** Runs once per game tick. Do at most one action. */
	Next tick(GameState game, Actions actions);

	default void exit(GameState game)
	{
	}
}
