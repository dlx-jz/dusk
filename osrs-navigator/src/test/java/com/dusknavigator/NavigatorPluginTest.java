package com.dusknavigator;

import static org.junit.Assert.assertEquals;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

public class NavigatorPluginTest
{
	private static final WorldPoint BASEMENT = new WorldPoint(3104, 9571, 0);
	private static final WorldPoint LUMBRIDGE = new WorldPoint(3222, 3218, 0);

	@Test
	public void aimsAtTheEntranceFromAbove()
	{
		assertEquals(new WorldPoint(3104, 3171, 0), NavigatorPlugin.reachable(BASEMENT, LUMBRIDGE));
	}

	@Test
	public void aimsAtTheTargetOnTheSameSide()
	{
		assertEquals(BASEMENT, NavigatorPlugin.reachable(BASEMENT, new WorldPoint(3110, 9570, 0)));
		assertEquals(LUMBRIDGE, NavigatorPlugin.reachable(LUMBRIDGE, new WorldPoint(3104, 3171, 0)));
	}
}
