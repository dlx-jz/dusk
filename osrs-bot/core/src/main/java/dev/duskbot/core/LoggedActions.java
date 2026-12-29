package dev.duskbot.core;

import dev.duskbot.api.Actions;
import dev.duskbot.api.GameState;
import dev.duskbot.api.Result;
import dev.duskbot.api.Tile;
import java.util.List;

/** Passes actions on and logs each one with its result. */
class LoggedActions implements Actions
{
	private final Actions actions;
	private final BotLog log;
	private final GameState game;
	private final List<Failsafe> failsafes;

	LoggedActions(Actions actions, BotLog log, GameState game, List<Failsafe> failsafes)
	{
		this.actions = actions;
		this.log = log;
		this.game = game;
		this.failsafes = failsafes;
	}

	@Override
	public Result walkTo(Tile tile)
	{
		return logged("walk to " + tile, actions.walkTo(tile));
	}

	@Override
	public Result interact(int entityKey, String option)
	{
		failsafes.forEach(f -> f.interacted(game, option));
		return logged(option + " " + name(entityKey), actions.interact(entityKey, option));
	}

	@Override
	public Result useOn(String item, int entityKey)
	{
		return logged("use " + item + " on " + name(entityKey), actions.useOn(item, entityKey));
	}

	@Override
	public Result combine(String item, String other)
	{
		return logged("use " + item + " on " + other, actions.combine(item, other));
	}

	@Override
	public Result useItem(String item, String option)
	{
		return logged(option + " " + item, actions.useItem(item, option));
	}

	@Override
	public Result choose(int line)
	{
		return logged(game.menu == null || line >= game.menu.size() ? "continue" : "choose \"" + game.menu.get(line) + "\"",
			actions.choose(line));
	}

	@Override
	public Result withdraw(String item, int amount)
	{
		return logged("withdraw " + amount + " " + item, actions.withdraw(item, amount));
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

	private String name(int entityKey)
	{
		return game.nearby.stream().filter(e -> e.key == entityKey).findFirst()
			.map(e -> e.name + " at " + e.tile).orElse("#" + entityKey);
	}

	private Result logged(String what, Result result)
	{
		log.write(game, "action: " + what + (result.ok ? "" : " REFUSED: " + result.message));
		return result;
	}
}
