package dev.duskbot.scape2009;

import core.game.container.impl.BankContainer;
import core.game.interaction.Option;
import core.game.node.Node;
import core.game.node.entity.npc.NPC;
import core.game.node.entity.player.Player;
import core.game.node.item.Item;
import core.game.node.scenery.Scenery;
import core.game.node.scenery.Layer;
import core.game.node.item.GroundItem;
import core.game.world.map.RegionManager;
import core.net.packet.PacketProcessor;
import core.net.packet.in.Packet;
import dev.duskbot.api.Entity;
import dev.duskbot.api.Game;
import dev.duskbot.api.GameState;
import dev.duskbot.api.GameUnavailableException;
import dev.duskbot.api.Result;
import dev.duskbot.api.Tile;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * One 2009scape player, as the bot sees it. The server is only touched from
 * its own game thread, in {@link #tick()}. Walking and clicking are sent as the
 * same packets a real client sends, so the server applies its normal rules.
 */
class ServerGame implements Game
{
	private static final int INVENTORY = 149;
	/** Running drains energy, and starting with none left would only stutter. */
	private static final int RUN_ENERGY = 10;
	private static final int REPLY_SECONDS = 5;

	private final Supplier<Player> finder;
	private final String missing;
	private final Queue<Job> jobs = new ConcurrentLinkedQueue<>();
	/** Sent last tick. The server has acted on them once the next tick comes. */
	private final List<Job> sent = new ArrayList<>();
	private final Look look = new Look();
	private volatile GameState latest;

	/** @param missing message for when the player is not there */
	ServerGame(Supplier<Player> finder, String missing)
	{
		this.finder = finder;
		this.missing = missing;
	}

	private static final class Job
	{
		final Function<Player, Result> work;
		final CompletableFuture<Result> reply = new CompletableFuture<>();
		Result result;

		Job(Function<Player, Result> work)
		{
			this.work = work;
		}
	}

	/** Called by the server once per game tick. */
	void tick()
	{
		Player player = finder.get();
		boolean acted = !sent.isEmpty();
		latest = player == null ? null : look.at(player, acted);
		sent.forEach(job -> job.reply.complete(job.result));
		sent.clear();

		for (Job job = jobs.poll(); job != null; job = jobs.poll())
		{
			if (player == null)
			{
				job.reply.completeExceptionally(new GameUnavailableException(missing, null));
				continue;
			}
			try
			{
				job.result = job.work.apply(player);
				sent.add(job);
			}
			catch (RuntimeException e)
			{
				job.reply.completeExceptionally(e);
			}
		}
	}

	@Override
	public GameState read()
	{
		GameState state = latest;
		if (state == null)
		{
			throw new GameUnavailableException(missing, null);
		}
		return state;
	}

	@Override
	public Result walkTo(Tile tile)
	{
		return onGameThread(player ->
		{
			if (tile.plane != player.getLocation().getZ())
			{
				return Result.refused("that is on another floor");
			}
			PacketProcessor.enqueue(new Packet.WorldspaceWalk(player, tile.x, tile.y,
				player.getSettings().getRunEnergy() > RUN_ENERGY));
			return Result.ok();
		});
	}

	@Override
	public Result interact(int key, String option)
	{
		return onGameThread(player ->
		{
			GroundItem item = look.groundItem(key);
			if (item != null)
			{
				return clickGroundItem(player, item, option);
			}
			return key < 0 ? clickNpc(player, -key, option) : clickScenery(player, key, option);
		});
	}

	@Override
	public Result useOn(String item, int key)
	{
		return onGameThread(player ->
		{
			int slot = slotOf(player, item, -1);
			if (slot < 0)
			{
				return Result.refused("no " + item + " in the inventory");
			}
			int id = player.getInventory().get(slot).getId();
			if (key < 0)
			{
				PacketProcessor.enqueue(new Packet.UseWithNpc(player, id, -key, INVENTORY, slot));
				return Result.ok();
			}
			int x = key >> 14;
			int y = key & 0x3FFF;
			Scenery scenery = RegionManager.getObject(x, y, player.getLocation().getZ());
			if (scenery == null)
			{
				return Result.refused("it is gone");
			}
			PacketProcessor.enqueue(new Packet.UseWithScenery(player, id, slot, scenery.getId(), x, y));
			return Result.ok();
		});
	}

	@Override
	public Result combine(String item, String other)
	{
		return onGameThread(player ->
		{
			int slot = slotOf(player, item, -1);
			int with = slotOf(player, other, slot);
			if (slot < 0 || with < 0)
			{
				return Result.refused("needs " + item + " and " + other + " in the inventory");
			}
			PacketProcessor.enqueue(new Packet.UseWithItem(player, player.getInventory().get(slot).getId(),
				player.getInventory().get(with).getId(), slot, with, INVENTORY, INVENTORY, 0, 0));
			return Result.ok();
		});
	}

	@Override
	public Result useItem(String item, String wanted)
	{
		return onGameThread(player ->
		{
			int slot = slotOf(player, item, -1);
			Item held = slot < 0 ? null : player.getInventory().get(slot);
			Option option = held == null ? null : option(held, wanted);
			if (option == null)
			{
				return Result.refused("no " + item + " to " + wanted);
			}
			PacketProcessor.enqueue(new Packet.ItemAction(player, option.getIndex(), held.getId(), slot, INVENTORY, 0));
			return Result.ok();
		});
	}

	@Override
	public Result choose(int line)
	{
		return onGameThread(player ->
		{
			Menu menu = Menu.open(player);
			if (menu == null || line < 0 || line >= Math.max(1, menu.lines()))
			{
				return Result.refused("there is no such choice");
			}
			PacketProcessor.enqueue(menu.choose(player, line));
			return Result.ok();
		});
	}

	@Override
	public Result withdraw(String item, int amount)
	{
		return onGameThread(player ->
		{
			BankContainer bank = player.getBank();
			if (!bank.isOpen())
			{
				return Result.refused("the bank is closed");
			}
			for (int slot = 0; slot < bank.capacity(); slot++)
			{
				Item stored = bank.get(slot);
				if (stored != null && stored.getName().equalsIgnoreCase(item))
				{
					bank.takeItem(slot, Math.min(amount, stored.getAmount()));
					return Result.ok();
				}
			}
			return Result.refused("no " + item + " in the bank");
		});
	}

	@Override
	public Result deposit(String item)
	{
		return onGameThread(player ->
		{
			BankContainer bank = player.getBank();
			if (!bank.isOpen())
			{
				return Result.refused("the bank is closed");
			}
			for (int slot = 0; slot < player.getInventory().capacity(); slot++)
			{
				Item held = player.getInventory().get(slot);
				if (held != null && held.getName().equalsIgnoreCase(item))
				{
					bank.addItem(slot, held.getAmount());
				}
			}
			return Result.ok();
		});
	}

	@Override
	public Result closePopup()
	{
		return onGameThread(player ->
		{
			player.getInterfaceManager().close();
			player.getInterfaceManager().closeChatbox();
			player.getDialogueInterpreter().close();
			return Result.ok();
		});
	}

	private Result onGameThread(Function<Player, Result> work)
	{
		Job job = new Job(work);
		jobs.add(job);
		try
		{
			return job.reply.get(REPLY_SECONDS, TimeUnit.SECONDS);
		}
		catch (ExecutionException e)
		{
			throw e.getCause() instanceof RuntimeException ? (RuntimeException) e.getCause() : new IllegalStateException(e);
		}
		catch (TimeoutException e)
		{
			jobs.remove(job);
			throw new GameUnavailableException("The game is not ticking", e);
		}
		catch (InterruptedException e)
		{
			Thread.currentThread().interrupt();
			throw new GameUnavailableException("The server is stopping", e);
		}
	}

	private static Result clickScenery(Player player, int key, String wanted)
	{
		int x = key >> 14;
		int y = key & 0x3FFF;
		// a tile can hold a wall, an object and a floor decoration at once
		for (Layer layer : Layer.values())
		{
			Scenery scenery = RegionManager.getObject(x, y, player.getLocation().getZ(), layer);
			if (scenery != null && scenery.isActive())
			{
				Option option = option(scenery.getChild(player), wanted);
				if (option != null)
				{
					PacketProcessor.enqueue(new Packet.SceneryAction(player, option.getIndex(), scenery.getId(), x, y));
					return Result.ok();
				}
			}
		}
		return Result.refused("nothing there to " + wanted);
	}

	private static Result clickGroundItem(Player player, GroundItem item, String wanted)
	{
		Option option = option(item, wanted);
		if (option == null)
		{
			return Result.refused("cannot " + wanted + " that");
		}
		PacketProcessor.enqueue(new Packet.GroundItemAction(player, option.getIndex(), item.getId(),
			item.getLocation().getX(), item.getLocation().getY()));
		return Result.ok();
	}

	/** Skips one slot, for using two of the same item together. */
	private static int slotOf(Player player, String item, int skip)
	{
		for (int slot = 0; slot < player.getInventory().capacity(); slot++)
		{
			Item held = player.getInventory().get(slot);
			if (slot != skip && held != null && held.getName().equalsIgnoreCase(item))
			{
				return slot;
			}
		}
		return -1;
	}

	private static Result clickNpc(Player player, int index, String wanted)
	{
		for (NPC npc : RegionManager.getLocalNPCs(player.getLocation(), Look.SIGHT))
		{
			if (npc.getIndex() == index)
			{
				Option option = option(npc.getShownNPC(player), wanted);
				if (option == null)
				{
					return Result.refused("cannot " + wanted + " that");
				}
				PacketProcessor.enqueue(new Packet.NpcAction(player, option.getIndex(), index));
				return Result.ok();
			}
		}
		return Result.refused("it is gone");
	}

	private static Option option(Node node, String wanted)
	{
		for (Option option : node.getInteraction().getOptions())
		{
			if (option != null && Entity.sameOption(option.getName(), wanted))
			{
				return option;
			}
		}
		return null;
	}
}
