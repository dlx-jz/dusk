package dev.duskbot.scape2009;

import core.api.ContentAPIKt;
import core.game.component.Component;
import core.game.interaction.MovementPulse;
import core.game.interaction.Option;
import core.game.node.Node;
import core.game.node.entity.npc.NPC;
import core.game.node.entity.player.Player;
import core.game.node.entity.player.link.InterfaceManager;
import core.game.node.entity.player.link.quest.QuestRepository;
import core.game.node.entity.skill.Skills;
import core.game.node.item.GroundItem;
import core.game.node.item.GroundItemManager;
import core.game.node.item.Item;
import core.game.node.scenery.Scenery;
import core.game.world.GameWorld;
import core.game.node.scenery.Layer;
import core.game.world.map.Location;
import core.game.world.map.RegionManager;
import dev.duskbot.api.Entity;
import dev.duskbot.api.GameState;
import dev.duskbot.api.Tile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Turns what one player can see into a {@link GameState}. Only used from the game thread. */
class Look
{
	static final int SIGHT = 12;
	/** Objects can be several tiles wide and are measured from their corner. */
	private static final int TOUCHING = 5;
	private static final int LEVEL_UP_BOX = 740;
	/** Above every map position. */
	private static final int GROUND_ITEM = 1 << 30;

	private final Map<Integer, GroundItem> groundItems = new HashMap<>();
	private Component lastBox;

	/** Null when the key is for something else. */
	GroundItem groundItem(int key)
	{
		return groundItems.get(key);
	}

	/** @param acted whether the bot did something last tick */
	GameState at(Player player, boolean acted)
	{
		Location here = player.getLocation();
		GameState.Builder state = new GameState.Builder(GameWorld.getTicks(), tile(here));
		state.hitpoints = player.getSkills().getLifepoints();
		for (Item item : player.getInventory().toArray())
		{
			if (item != null)
			{
				state.inventory.add(item.getName());
			}
		}
		for (int i = 0; i < Skills.SKILL_NAME.length; i++)
		{
			state.xp.put(Skills.SKILL_NAME[i], (int) player.getSkills().getExperience(i));
		}
		QuestRepository.getQuests().forEach((name, quest) ->
			state.quests.put(quest.getQuest().getQuestName(), quest.getStage(player)));
		state.bankOpen = player.getBank().isOpen();
		if (state.bankOpen)
		{
			for (Item item : player.getBank().toArray())
			{
				if (item != null)
				{
					state.bank.merge(item.getName(), item.getAmount(), Integer::sum);
				}
			}
		}

		// text reaches the screen a tick after its box does
		Component box = Menu.box(player);
		boolean fresh = box != lastBox;
		lastBox = box;
		Menu menu = Menu.open(player);
		if (menu != null)
		{
			state.menu = menu.text(player);
		}
		else
		{
			state.popup = popup(player);
		}
		boolean walkingUp = player.getPulseManager().hasPulseRunning()
			&& player.getPulseManager().getCurrent() instanceof MovementPulse;
		// an action needs one tick before its walking shows
		state.moving = acted || fresh || player.getWalkingQueue().isMoving() || walkingUp;
		state.animating = player.getAnimator().isAnimating() || usingSomethingNear(player)
			|| player.getProperties().getCombatPulse().isAttacking() || ContentAPIKt.isStunned(player);
		addScenery(player, state.nearby);
		addNpcs(player, state.nearby);
		addGroundItems(player, state.nearby);
		return state.build();
	}

	private static Tile tile(Location at)
	{
		return new Tile(at.getX(), at.getY(), at.getZ());
	}

	/** The server can keep an old target after the player is moved away, so the distance matters. */
	private static boolean usingSomethingNear(Player player)
	{
		Node target = player.scripts.getInteractTarget();
		return player.scripts.getActiveScript() != null && target != null && target.isActive()
			&& target.getLocation().getDistance(player.getLocation()) <= TOUCHING;
	}

	private static void addScenery(Player player, List<Entity> out)
	{
		Location here = player.getLocation();
		for (int x = here.getX() - SIGHT; x <= here.getX() + SIGHT; x++)
		{
			for (int y = here.getY() - SIGHT; y <= here.getY() + SIGHT; y++)
			{
				for (Layer layer : Layer.values())
				{
					Scenery scenery = RegionManager.getObject(x, y, here.getZ(), layer);
					// wide objects are found on each of their tiles
					if (scenery != null && scenery.isActive() && scenery.getLocation().getX() == x
						&& scenery.getLocation().getY() == y)
					{
						// map positions fit in 14 bits each
						add(out, x << 14 | y, scenery.getChild(player), scenery.getLocation());
					}
				}
			}
		}
	}

	private static void addNpcs(Player player, List<Entity> out)
	{
		for (NPC npc : RegionManager.getLocalNPCs(player.getLocation(), SIGHT))
		{
			add(out, -npc.getIndex(), npc.getShownNPC(player), npc.getLocation());
		}
	}

	private void addGroundItems(Player player, List<Entity> out)
	{
		groundItems.clear();
		for (GroundItem item : GroundItemManager.getItems())
		{
			if (item.isActive() && item.getLocation().withinDistance(player.getLocation(), SIGHT)
				&& (!item.isPrivate() || item.droppedBy(player)))
			{
				int key = GROUND_ITEM | System.identityHashCode(item) >>> 2;
				groundItems.put(key, item);
				add(out, key, item, item.getLocation());
			}
		}
	}

	private static void add(List<Entity> out, int key, Node node, Location at)
	{
		if (node.getName() == null || node.getName().equals("null"))
		{
			return;
		}
		List<String> options = new ArrayList<>();
		for (Option option : node.getInteraction().getOptions())
		{
			if (option != null)
			{
				options.add(option.getName());
			}
		}
		out.add(new Entity(key, node.getId(), node.getName(), tile(at), options));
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
