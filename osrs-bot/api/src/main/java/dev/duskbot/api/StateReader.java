package dev.duskbot.api;

public interface StateReader
{
	/** @throws GameUnavailableException if the game cannot be reached */
	GameState read();
}
