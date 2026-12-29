package dev.duskbot.api;

/** The standard XP table. */
public final class Levels
{
	private static final int[] XP = new int[100];

	static
	{
		double points = 0;
		for (int level = 1; level < 99; level++)
		{
			points += Math.floor(level + 300 * Math.pow(2, level / 7.0));
			XP[level + 1] = (int) Math.floor(points / 4);
		}
	}

	private Levels()
	{
	}

	/** XP needed for a level from 1 to 99. */
	public static int xpFor(int level)
	{
		return XP[level];
	}

	public static int levelFor(int xp)
	{
		int level = 1;
		while (level < 99 && XP[level + 1] <= xp)
		{
			level++;
		}
		return level;
	}
}
