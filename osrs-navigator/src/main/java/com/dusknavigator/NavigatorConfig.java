package com.dusknavigator;

import java.awt.Color;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Notification;
import net.runelite.client.config.Range;

@ConfigGroup(NavigatorConfig.GROUP)
public interface NavigatorConfig extends Config
{
	String GROUP = "dusknavigator";
	String GOALS = "goals";

	@ConfigItem(keyName = "vision", name = "Vision overlay", position = 1,
		description = "Box and label what is around you, the way a bot would read the screen")
	default boolean vision()
	{
		return true;
	}

	@ConfigItem(keyName = "scanAll", name = "Box everything", position = 2,
		description = "Also box things that are not your target")
	default boolean scanAll()
	{
		return true;
	}

	@Range(min = 3, max = 25)
	@ConfigItem(keyName = "scanRadius", name = "Scan radius", position = 3, description = "Tiles around you to scan")
	default int scanRadius()
	{
		return 12;
	}

	@Range(min = 5, max = 100)
	@ConfigItem(keyName = "maxBoxes", name = "Most boxes", position = 4, description = "Closest things are boxed first")
	default int maxBoxes()
	{
		return 30;
	}

	@ConfigItem(keyName = "sweep", name = "Scan line", position = 5, description = "Animated line sweeping the screen")
	default boolean sweep()
	{
		return true;
	}

	@ConfigItem(keyName = "hud", name = "Decision readout", position = 6,
		description = "Panel showing the goal, what was found and what to click next")
	default boolean hud()
	{
		return true;
	}

	@ConfigItem(keyName = "pointers", name = "Map and arrow", position = 7,
		description = "Mark the destination on the world map and with the hint arrow")
	default boolean pointers()
	{
		return true;
	}

	@ConfigItem(keyName = "waiting", name = "Click needed alert", position = 8,
		description = "Notify you when your character has stopped and needs a click")
	default Notification waiting()
	{
		return Notification.OFF;
	}

	@Alpha
	@ConfigItem(keyName = "targetColor", name = "Target color", position = 9, description = "Box around your next click")
	default Color targetColor()
	{
		return new Color(196, 167, 255);
	}

	@Alpha
	@ConfigItem(keyName = "scanColor", name = "Scan color", position = 10, description = "Boxes around everything else")
	default Color scanColor()
	{
		return new Color(125, 220, 235, 150);
	}

	@ConfigItem(keyName = GOALS, name = "", description = "", hidden = true)
	default String goals()
	{
		return "";
	}
}
