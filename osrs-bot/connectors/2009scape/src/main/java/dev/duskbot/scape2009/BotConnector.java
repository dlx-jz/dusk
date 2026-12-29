package dev.duskbot.scape2009;

import core.api.StartupListener;
import core.api.TickListener;
import core.game.bots.AIPlayer;
import core.game.node.entity.player.Player;
import core.game.node.entity.skill.Skills;
import core.game.node.item.Item;
import core.game.world.map.Location;
import core.game.world.repository.Repository;
import dev.duskbot.bridge.BridgeServer;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The server finds this class on its classpath and runs it. Settings are
 * system properties:
 * <ul>
 * <li>duskbot.tokenFile: file with the shared secret. Without it the bridge stays off.
 * <li>duskbot.player: name of the logged-in player to control
 * <li>duskbot.testCharacter=true: control a temporary character instead, which is never saved
 * <li>duskbot.port: 43601 unless set
 * </ul>
 */
public class BotConnector implements StartupListener, TickListener
{
	private static final Location TEST_START = Location.create(3093, 3243, 0);
	private static final int ADAMANT_AXE = 1357;

	// the server may create more than one of this class
	private static ServerGame game;

	@Override
	public void startup()
	{
		String tokenFile = System.getProperty("duskbot.tokenFile");
		if (tokenFile == null)
		{
			return;
		}
		String name = System.getProperty("duskbot.player", "").trim();
		boolean test = Boolean.getBoolean("duskbot.testCharacter");
		if (name.isEmpty() == !test)
		{
			System.err.println("[osrs-bot] Off: set either duskbot.player or duskbot.testCharacter=true");
			return;
		}
		try
		{
			String token = Files.readString(Path.of(tokenFile)).trim();
			ServerGame created;
			if (test)
			{
				Player character = testCharacter();
				created = new ServerGame(() -> character, "The test character is gone");
			}
			else
			{
				created = new ServerGame(() -> online(name), name + " is not logged in");
			}
			BridgeServer bridge = new BridgeServer(created, InetAddress.getLoopbackAddress(),
				Integer.getInteger("duskbot.port", 43601), token);
			game = created;
			System.out.println("[osrs-bot] Ready on port " + bridge.port() + " for "
				+ (test ? "a test character" : name));
		}
		catch (IOException | IllegalArgumentException e)
		{
			System.err.println("[osrs-bot] Off: " + e.getMessage());
		}
	}

	@Override
	public void tick()
	{
		if (game != null)
		{
			game.tick();
		}
	}

	private static Player online(String name)
	{
		Player player = Repository.getPlayerByName(name);
		return player != null && player.isPlaying() ? player : null;
	}

	private static Player testCharacter()
	{
		AIPlayer character = new AIPlayer(TEST_START);
		// before this, the server caps every skill at tutorial levels
		character.setAttribute("tutorial:complete", true);
		character.getSkills().setStaticLevel(Skills.WOODCUTTING, 35);
		// strong enough that the dark wizards by the willows leave it alone
		for (int skill : new int[] {Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE, Skills.HITPOINTS})
		{
			character.getSkills().setStaticLevel(skill, 60);
		}
		character.getSkills().setLifepoints(60);
		character.getSkills().updateCombatLevel();
		character.getInventory().add(new Item(ADAMANT_AXE));
		return character;
	}
}
