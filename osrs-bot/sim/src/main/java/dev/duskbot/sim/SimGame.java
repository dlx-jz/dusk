package dev.duskbot.sim;

import dev.duskbot.api.Entity;
import dev.duskbot.api.Game;
import dev.duskbot.api.GameState;
import dev.duskbot.api.Levels;
import dev.duskbot.api.Result;
import dev.duskbot.api.Tile;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * A tiny make-believe Draynor: willows that fall and regrow, and a bank.
 * Every {@link #read()} moves time on by one tick. The same seed always plays
 * out the same way. The public fields let tests make things go wrong.
 */
public class SimGame implements Game
{
	private static final int RUN_TILES = 2;
	private static final int SIGHT = 15;
	private static final int REGROW_TICKS = 14;
	private static final int XP_TENTHS = 675;

	/** The player cannot move. */
	public boolean rooted;
	/** Trees never give logs. */
	public boolean emptyTrees;
	/** The close button does nothing. */
	public boolean popupJammed;
	public String popup;

	private final Random random;
	private final Tile[] trees = {new Tile(3086, 3232, 0), new Tile(3088, 3238, 0), new Tile(3090, 3231, 0)};
	private final long[] regrowsAt = new long[trees.length];
	private final Tile booth = new Tile(3091, 3245, 0);
	private final List<String> inventory = new ArrayList<>(List.of("Rune axe"));
	private long tick;
	private long xpTenths = Levels.xpFor(30) * 10L;
	Tile position = new Tile(3104, 3249, 0);
	private Tile destination;
	/** Tree index, trees.length for the bank, or -1. */
	private int target = -1;
	private boolean chopping;
	private boolean bankOpen;
	private int banked;

	public SimGame(long seed)
	{
		random = new Random(seed);
	}

	public int banked()
	{
		return banked;
	}

	public void give(String item, int count)
	{
		inventory.addAll(Collections.nCopies(count, item));
	}

	@Override
	public GameState read()
	{
		tick++;
		if (popup == null)
		{
			step();
		}
		List<Entity> nearby = new ArrayList<>();
		for (int i = 0; i < trees.length; i++)
		{
			if (standing(i) && trees[i].distance(position) <= SIGHT)
			{
				nearby.add(new Entity(i, 1, "Willow tree", trees[i], List.of("Chop down")));
			}
		}
		if (booth.distance(position) <= SIGHT)
		{
			nearby.add(new Entity(trees.length, 2, "Bank booth", booth, List.of("Bank")));
		}
		GameState.Builder state = new GameState.Builder(tick, position);
		state.moving = destination != null;
		state.animating = chopping;
		state.bankOpen = bankOpen;
		state.inventory = new ArrayList<>(inventory);
		state.xp = Map.of("Woodcutting", (int) (xpTenths / 10));
		state.nearby = nearby;
		state.popup = popup;
		return state.build();
	}

	private void step()
	{
		if (destination != null)
		{
			if (!rooted)
			{
				position = new Tile(toward(position.x, destination.x), toward(position.y, destination.y), 0);
			}
			if (position.distance(destination) <= (target < 0 ? 0 : 1))
			{
				destination = null;
				bankOpen = target == trees.length;
				chopping = target >= 0 && target < trees.length;
			}
			return;
		}
		if (!chopping)
		{
			return;
		}
		if (!standing(target) || inventory.size() >= GameState.INVENTORY_SIZE)
		{
			chopping = false;
			return;
		}
		if (!emptyTrees && tick % 4 == 0 && random.nextInt(3) == 0)
		{
			inventory.add("Willow logs");
			xpTenths += XP_TENTHS;
			if (random.nextInt(8) == 0)
			{
				regrowsAt[target] = tick + REGROW_TICKS;
			}
		}
	}

	private static int toward(int from, int to)
	{
		return from + Math.max(-RUN_TILES, Math.min(RUN_TILES, to - from));
	}

	private boolean standing(int tree)
	{
		return regrowsAt[tree] <= tick;
	}

	private void start(Tile where, int what)
	{
		destination = where;
		target = what;
		chopping = false;
		bankOpen = false;
	}

	@Override
	public Result walkTo(Tile tile)
	{
		if (popup != null)
		{
			return Result.refused("a window is open");
		}
		start(tile, -1);
		return Result.ok();
	}

	@Override
	public Result interact(int key, String option)
	{
		if (popup != null)
		{
			return Result.refused("a window is open");
		}
		if (key == trees.length && option.equals("Bank"))
		{
			start(booth, key);
			return Result.ok();
		}
		if (key < 0 || key >= trees.length || !option.equals("Chop down"))
		{
			return Result.refused("nothing to " + option);
		}
		if (!standing(key))
		{
			return Result.refused("the tree is gone");
		}
		start(trees[key], key);
		return Result.ok();
	}

	@Override
	public Result deposit(String item)
	{
		if (!bankOpen)
		{
			return Result.refused("the bank is closed");
		}
		int before = inventory.size();
		inventory.removeIf(item::equals);
		banked += before - inventory.size();
		return Result.ok();
	}

	@Override
	public Result useOn(String item, int key)
	{
		return Result.refused("not in this world");
	}

	@Override
	public Result combine(String item, String other)
	{
		return Result.refused("not in this world");
	}

	@Override
	public Result useItem(String item, String option)
	{
		return Result.refused("not in this world");
	}

	@Override
	public Result choose(int line)
	{
		return Result.refused("no menu is open");
	}

	@Override
	public Result withdraw(String item, int amount)
	{
		return Result.refused("not in this world");
	}

	@Override
	public Result closePopup()
	{
		if (popupJammed)
		{
			return Result.refused("it will not close");
		}
		popup = null;
		return Result.ok();
	}
}
