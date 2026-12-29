package dev.duskbot.tasks;

import java.util.List;

final class Menus
{
	private Menus()
	{
	}

	/** The first line that contains any of these, or -1. */
	static int find(List<String> menu, String... wanted)
	{
		for (int i = 0; i < menu.size(); i++)
		{
			String line = menu.get(i).toLowerCase();
			for (String text : wanted)
			{
				if (line.contains(text.toLowerCase()))
				{
					return i;
				}
			}
		}
		return -1;
	}
}
