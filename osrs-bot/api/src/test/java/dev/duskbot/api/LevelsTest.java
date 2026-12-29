package dev.duskbot.api;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class LevelsTest
{
	@Test
	public void matchesTheKnownTable()
	{
		assertEquals(83, Levels.xpFor(2));
		assertEquals(13363, Levels.xpFor(30));
		assertEquals(13034431, Levels.xpFor(99));
		assertEquals(29, Levels.levelFor(13362));
		assertEquals(30, Levels.levelFor(13363));
		assertEquals(99, Levels.levelFor(200_000_000));
	}
}
