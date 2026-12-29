package dev.duskbot.tasks;

import dev.duskbot.api.Actions;
import dev.duskbot.api.Entity;
import dev.duskbot.api.GameState;
import dev.duskbot.api.Tile;
import dev.duskbot.core.Next;
import java.util.function.Predicate;

/** One part of a quest. It is skipped if it turns out to be done already. */
abstract class Step
{
	private static final int ARRIVED = 5;

	final String name;
	private final Tile place;
	private final Predicate<GameState> done;
	final Settled settled = new Settled();

	Step(String name, Tile place, Predicate<GameState> done)
	{
		this.name = name;
		this.place = place;
		this.done = done;
	}

	boolean done(GameState game)
	{
		return done.test(game);
	}

	/** Runs once the player is at the place and has nothing else to do. */
	abstract Next act(GameState game, Actions actions);

	/** Handles a conversation or "make" window. Most steps do not expect one. */
	Next menu(GameState game, Actions actions)
	{
		actions.closePopup();
		return Next.stay();
	}

	final Next tick(GameState game, Actions actions, Walker walker)
	{
		if (game.menu != null)
		{
			settled.acted(game);
			return menu(game, actions);
		}
		boolean ready = settled.check(game);
		Next onTheWay = walker.go(game, actions, place, ARRIVED);
		if (onTheWay != null)
		{
			return onTheWay;
		}
		if (!ready)
		{
			return Next.stay();
		}
		settled.acted(game);
		return act(game, actions);
	}

	/** Talks to someone. Answers are picked in the order the lines appear, and pages without choices are clicked through. */
	static Step talk(String npc, Tile place, Predicate<GameState> done, String... answers)
	{
		return new Step("talk to " + npc, place, done)
		{
			/** No conversation here is this long, so it would be going round in circles. */
			private static final int MAX_PAGES = 150;

			private int pages;

			@Override
			Next act(GameState game, Actions actions)
			{
				game.nearest(npc, "Talk-to").ifPresent(e -> actions.interact(e.key, "Talk-to"));
				return Next.stay();
			}

			@Override
			Next menu(GameState game, Actions actions)
			{
				if (++pages > MAX_PAGES)
				{
					return Next.pause("the conversation with " + npc + " never ends");
				}
				int line = game.menu.isEmpty() ? 0 : Menus.find(game.menu, answers);
				if (line < 0)
				{
					return Next.pause("not sure what to answer " + npc + ": " + game.menu);
				}
				actions.choose(line);
				return Next.waiting();
			}
		};
	}

	/** Uses an option on the nearest match until the step is done. */
	static Step use(String name, Tile place, Predicate<GameState> done, Predicate<Entity> target, String option)
	{
		return new Step(name, place, done)
		{
			private final Targets targets = new Targets();

			@Override
			Next act(GameState game, Actions actions)
			{
				targets.pick(game, target.and(e -> e.can(option))).ifPresent(e -> actions.interact(e.key, option));
				return Next.stay();
			}
		};
	}

	static Step take(String item, Tile place, Predicate<GameState> done)
	{
		return use("take " + item, place, done, GatherSpot.named(item), "Take");
	}

	/** Uses an item on something. Goes on after three tries, since it may have been done on an earlier run. */
	static Step useOn(String item, String object, Tile place, Predicate<GameState> done)
	{
		return new Step("use " + item + " on " + object, place, done)
		{
			private int tries;

			@Override
			boolean done(GameState game)
			{
				return super.done(game) || tries >= 3 && settled.check(game);
			}

			@Override
			Next act(GameState game, Actions actions)
			{
				game.nearest(e -> e.name.equalsIgnoreCase(object)).ifPresent(e ->
				{
					tries++;
					actions.useOn(item, e.key);
				});
				return Next.stay();
			}
		};
	}

	/** Uses an option one time, for things whose effect cannot be seen from there. */
	static Step once(String name, Tile place, Predicate<GameState> done, String object, String option)
	{
		return new Step(name, place, done)
		{
			private boolean used;

			@Override
			boolean done(GameState game)
			{
				return super.done(game) || used && settled.check(game);
			}

			@Override
			Next act(GameState game, Actions actions)
			{
				game.nearest(object, option).ifPresent(e ->
				{
					used = true;
					actions.interact(e.key, option);
				});
				return Next.stay();
			}
		};
	}

	/** Opens something that asks what to make, and picks the product. */
	static Step make(String product, Tile place, Predicate<GameState> done, String object, String option)
	{
		return new Step("make " + product, place, done)
		{
			@Override
			Next act(GameState game, Actions actions)
			{
				game.nearest(object, option).ifPresent(e -> actions.interact(e.key, option));
				return Next.stay();
			}

			@Override
			Next menu(GameState game, Actions actions)
			{
				int line = Menus.find(game.menu, product);
				if (line < 0)
				{
					actions.closePopup();
				}
				else
				{
					actions.choose(line);
				}
				return Next.stay();
			}
		};
	}
}
