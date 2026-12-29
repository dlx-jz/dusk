package dev.duskbot.core;

import dev.duskbot.api.GameState;

/** Receives everything the bot does. */
public interface BotLog
{
	/** @param game the state it happened in, or null outside the game loop */
	void write(GameState game, String message);
}
