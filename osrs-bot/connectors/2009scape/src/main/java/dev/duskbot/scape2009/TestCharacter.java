package dev.duskbot.scape2009;

import core.cache.crypto.ISAACCipher;
import core.cache.crypto.ISAACPair;
import core.game.node.entity.player.Player;
import core.game.node.entity.player.info.PlayerDetails;
import core.game.node.entity.player.info.login.LoginConfiguration;
import core.game.node.entity.skill.Skills;
import core.game.node.item.Item;
import core.game.world.map.Location;
import core.game.world.repository.Repository;
import core.net.IoSession;

/** A normal player without a client, for trying the bot. The server never saves it. */
final class TestCharacter
{
	private static final Location START = Location.create(3093, 3243, 0);
	private static final int SKILL_LEVEL = 35;
	/** Strong enough that the dark wizards by the willows leave it alone. */
	private static final int COMBAT_LEVEL = 60;
	/** Adamant axe and pickaxe, small fishing net, tinderbox, knife. */
	private static final int[] TOOLS = {1357, 1271, 303, 590, 946};
	/** Raw shrimps, raw anchovies, logs. */
	private static final int[] SUPPLIES = {317, 321, 1511};
	private static final int SUPPLY = 100;

	private TestCharacter()
	{
	}

	/** Drops everything the server sends. */
	private static final class NoClient extends IoSession
	{
		NoClient()
		{
			super(null, null);
			setIsaacPair(new ISAACPair(new ISAACCipher(new int[4]), new ISAACCipher(new int[4])));
		}

		@Override
		public void write(Object message, boolean instant)
		{
		}
	}

	@SuppressWarnings("deprecation") // the server has no other way to place a player before it joins
	static Player create()
	{
		PlayerDetails details = new PlayerDetails("bot_test");
		details.setSession(new NoClient());
		Player player = new Player(details);
		player.setLocation(START);
		player.getProperties().setSpawnLocation(START);
		Repository.addPlayer(player);
		// without this, the server would show the login screen or cap every skill at tutorial levels
		player.setAttribute("tutorial:complete", true);
		player.init();
		LoginConfiguration.configureGameWorld(player);

		for (int skill = 0; skill < Skills.NUM_SKILLS; skill++)
		{
			boolean combat = skill == Skills.ATTACK || skill == Skills.STRENGTH || skill == Skills.DEFENCE
				|| skill == Skills.HITPOINTS;
			player.getSkills().setStaticLevel(skill, combat ? COMBAT_LEVEL : SKILL_LEVEL);
		}
		player.getSkills().setLifepoints(COMBAT_LEVEL);
		player.getSkills().updateCombatLevel();
		player.getInventory().clear();
		for (int tool : TOOLS)
		{
			player.getInventory().add(new Item(tool));
		}
		for (int supply : SUPPLIES)
		{
			player.getBank().add(new Item(supply, SUPPLY));
		}
		return player;
	}
}
