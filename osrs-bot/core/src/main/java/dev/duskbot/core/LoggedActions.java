package dev.duskbot.core;

import dev.duskbot.api.Actions;
import dev.duskbot.api.GameState;
import dev.duskbot.api.Result;
import dev.duskbot.api.Tile;

/** Passes actions on and logs each one with its result. */
class LoggedActions implements Actions
{
	private final Actions actions;
	private final BotLog log;
	private final GameState game;

	LoggedActions(Actions actions, BotLog log, GameState game)
	{
		this.actions = actions;
		this.log = log;
		this.game = game;
	}

	@Override
	public Result walkTo(Tile tile)
	{
		return logged("walk to " + tile, actions.walkTo(tile));
	}

	@Override
	public Result interact(int entityKey, String option)
	{
		return logged(option + " #" + entityKey, actions.interact(entityKey, option));
	}

	@Override
	public Result deposit(String item)
	{
		return logged("deposit " + item, actions.deposit(item));
	}

	@Override
	public Result closePopup()
	{
		return logged("close window", actions.closePopup());
	}

	private Result logged(String what, Result result)
	{
		log.write(game, "action: " + what + (result.ok ? "" : " REFUSED: " + result.message));
		return result;
	}
}
