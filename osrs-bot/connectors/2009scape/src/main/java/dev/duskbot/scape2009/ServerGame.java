package dev.duskbot.scape2009;

import core.game.component.Component;
import core.game.container.impl.BankContainer;
import core.game.interaction.MovementPulse;
import core.game.interaction.Option;
import core.game.node.Node;
import core.game.node.entity.npc.NPC;
import core.game.node.entity.player.Player;
import core.game.node.entity.player.link.InterfaceManager;
import core.game.node.entity.skill.Skills;
import core.game.node.item.Item;
import core.game.node.scenery.Scenery;
import core.game.world.GameWorld;
import core.game.node.scenery.Layer;
import core.game.world.map.Location;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
	private static final int SIGHT = 12;
	/** Objects can be several tiles wide and are measured from their corner. */
	private static final int TOUCHING = 5;
	private static final int LEVEL_UP_BOX = 740;
	private static final int REPLY_SECONDS = 5;

	private final Supplier<Player> finder;
	private final String missing;
	private final Queue<Job> jobs = new ConcurrentLinkedQueue<>();
	/** Sent last tick. The server has acted on them once the next tick comes. */
	private final List<Job> sent = new ArrayList<>();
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
		latest = player == null ? null : look(player, acted);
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
			PacketProcessor.enqueue(new Packet.WorldspaceWalk(player, tile.x, tile.y, false));
			return Result.ok();
		});
	}

	@Override
	public Result interact(int key, String option)
	{
		return onGameThread(player -> key < 0 ? clickNpc(player, -key, option) : clickScenery(player, key, option));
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

	private static Result clickNpc(Player player, int index, String wanted)
	{
		for (NPC npc : RegionManager.getLocalNPCs(player.getLocation(), SIGHT))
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

	/** The server writes the same option as "Chop down" or "Chop-down", so treat them alike. */
	private static Option option(Node node, String wanted)
	{
		for (Option option : node.getInteraction().getOptions())
		{
			if (option != null && plain(option.getName()).equals(plain(wanted)))
			{
				return option;
			}
		}
		return null;
	}

	private static String plain(String option)
	{
		return option.toLowerCase().replace('-', ' ');
	}

	private static GameState look(Player player, boolean acted)
	{
		Location here = player.getLocation();
		List<String> inventory = new ArrayList<>();
		for (Item item : player.getInventory().toArray())
		{
			if (item != null)
			{
				inventory.add(item.getName());
			}
		}
		Map<String, Integer> xp = new HashMap<>();
		for (int i = 0; i < Skills.SKILL_NAME.length; i++)
		{
			xp.put(Skills.SKILL_NAME[i], (int) player.getSkills().getExperience(i));
		}

		// an action needs one tick before its walking shows
		boolean moving = acted || player.getWalkingQueue().isMoving()
			|| player.getPulseManager().hasPulseRunning() && player.getPulseManager().getCurrent() instanceof MovementPulse;
		boolean working = player.getAnimator().isAnimating() || usingSomethingNear(player);
		return new GameState(GameWorld.getTicks(), new Tile(here.getX(), here.getY(), here.getZ()), moving, working,
			player.getBank().isOpen(), inventory, xp, nearby(player), popup(player));
	}

	/** The server can keep an old target after the player is moved away, so the distance matters. */
	private static boolean usingSomethingNear(Player player)
	{
		Node target = player.scripts.getInteractTarget();
		return player.scripts.getActiveScript() != null && target != null && target.isActive()
			&& target.getLocation().getDistance(player.getLocation()) <= TOUCHING;
	}

	private static List<Entity> nearby(Player player)
	{
		Location here = player.getLocation();
		List<Entity> out = new ArrayList<>();
		for (int x = here.getX() - SIGHT; x <= here.getX() + SIGHT; x++)
		{
			for (int y = here.getY() - SIGHT; y <= here.getY() + SIGHT; y++)
			{
				for (Layer layer : Layer.values())
				{
					Scenery scenery = RegionManager.getObject(x, y, here.getZ(), layer);
					if (scenery == null || !scenery.isActive() || scenery.getLocation().getX() != x
						|| scenery.getLocation().getY() != y)
					{
						continue;
					}
					Scenery shown = scenery.getChild(player);
					if (usable(shown))
					{
						// map positions fit in 14 bits each
						out.add(new Entity(x << 14 | y, shown.getName(), new Tile(x, y, here.getZ())));
					}
				}
			}
		}
		for (NPC npc : RegionManager.getLocalNPCs(here, SIGHT))
		{
			Location at = npc.getLocation();
			if (usable(npc.getShownNPC(player)))
			{
				out.add(new Entity(-npc.getIndex(), npc.getName(), new Tile(at.getX(), at.getY(), at.getZ())));
			}
		}
		return out;
	}

	private static boolean usable(Node node)
	{
		if (node.getName() == null || node.getName().equals("null"))
		{
			return false;
		}
		for (Option option : node.getInteraction().getOptions())
		{
			if (option != null)
			{
				return true;
			}
		}
		return false;
	}

	/** The bank is expected, so it does not count. */
	private static String popup(Player player)
	{
		if (!player.hasModalOpen() || player.getBank().isOpen())
		{
			return null;
		}
		Component chatbox = player.getInterfaceManager().getChatbox();
		if (chatbox != null && chatbox.getId() == LEVEL_UP_BOX)
		{
			return "Level up";
		}
		Component window = player.getInterfaceManager().getOpened();
		return window != null ? "window " + window.getId()
			: chatbox != null && chatbox.getId() != InterfaceManager.DEFAULT_CHATBOX ? "message box " + chatbox.getId() : "window";
	}
}
