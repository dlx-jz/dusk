package dev.duskbot.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import dev.duskbot.api.Tile;
import dev.duskbot.core.MovedFailsafe;
import dev.duskbot.core.PopupFailsafe;
import dev.duskbot.core.StateMachine;
import dev.duskbot.core.StateMachine.Status;
import dev.duskbot.core.StuckFailsafe;
import dev.duskbot.tasks.GatherSpot;
import dev.duskbot.tasks.GatherTask;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** Plays the whole willow task in the fake world, including when things go wrong. */
public class WillowRunTest
{
	private static final int PLENTY = 20_000;

	private final SimGame game = new SimGame(7);
	private final List<String> log = new ArrayList<>();
	private final StateMachine bot = bot(35);

	private StateMachine bot(int level)
	{
		return new StateMachine(game, new GatherTask(GatherSpot.DRAYNOR_WILLOWS, level),
			List.of(new MovedFailsafe(), new PopupFailsafe(), new StuckFailsafe(StuckFailsafe.DEFAULT_TICKS)), (state, line) -> log.add(line));
	}

	private Status run(int ticks)
	{
		for (int i = 0; i < ticks && bot.status() == Status.RUNNING; i++)
		{
			bot.tick();
		}
		return bot.status();
	}

	private long logged(String text)
	{
		return log.stream().filter(line -> line.contains(text)).count();
	}

	@Test
	public void chopsAndBanksToTheTargetLevel()
	{
		assertEquals(log.toString(), Status.DONE, run(PLENTY));
		assertTrue("made several bank trips", game.banked() >= 27 * 3);
		assertEquals("each load is a full inventory beside the axe", 0, game.banked() % 27);
		assertEquals("never needed rescuing", 0, logged("ERROR_RECOVERY"));
		assertEquals("no action was refused", 0, logged("REFUSED"));
	}

	@Test
	public void closesAWindowAndCarriesOn()
	{
		run(100);
		game.popup = "Level up";
		assertEquals(Status.DONE, run(PLENTY));
		assertEquals(1, logged("window open: Level up"));
	}

	@Test
	public void pausesWhenAWindowWillNotClose()
	{
		run(20);
		game.popup = "Server notice";
		game.popupJammed = true;
		assertEquals(Status.PAUSED, run(PLENTY));
		assertEquals("could not close window: Server notice", bot.reason());

		game.popupJammed = false;
		bot.resume();
		assertEquals(Status.DONE, run(PLENTY));
	}

	@Test
	public void pausesAfterThreeRecoveriesWhenItCannotMove()
	{
		game.rooted = true;
		assertEquals(Status.PAUSED, run(PLENTY));
		assertEquals(3, logged("-> ERROR_RECOVERY"));
		assertTrue(bot.reason(), bot.reason().startsWith("still failing after 3 recoveries"));
	}

	@Test
	public void noticesAnAnimationThatNeverPaysOff()
	{
		game.emptyTrees = true;
		assertEquals(Status.PAUSED, run(PLENTY));
	}

	@Test
	public void recoversWhenTheProblemGoesAway()
	{
		game.rooted = true;
		run(60);
		assertTrue(logged("-> ERROR_RECOVERY") > 0);
		game.rooted = false;
		assertEquals(Status.DONE, run(PLENTY));
	}

	@Test
	public void pausesWhenTheCharacterIsSuddenlyElsewhere()
	{
		run(60);
		game.position = new Tile(3222, 3218, 0);
		assertEquals(Status.PAUSED, run(PLENTY));
		assertTrue(bot.reason(), bot.reason().contains("may have died"));
	}

	@Test
	public void pausesWhenFullOfOtherItems()
	{
		game.give("Bones", 27);
		assertEquals(Status.PAUSED, run(PLENTY));
		assertEquals("the inventory is full of other items", bot.reason());
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsAnImpossibleLevel()
	{
		bot(100);
	}
}
