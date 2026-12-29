package com.dusknavigator.plan;

import java.util.ArrayList;
import java.util.List;
import lombok.Value;
import net.runelite.api.Skill;

/** Something the player wants: a finished quest, or a skill level. */
@Value
public class Goal
{
	/** Quest id, or -1 for a skill goal. */
	int questId;
	Skill skill;
	int level;

	public static Goal quest(int id)
	{
		return new Goal(id, null, 0);
	}

	public static Goal skill(Skill skill, int level)
	{
		return new Goal(-1, skill, Math.max(1, Math.min(99, level)));
	}

	public boolean isQuest()
	{
		return skill == null;
	}

	public String save()
	{
		return isQuest() ? "Q:" + questId : "S:" + skill.name() + ":" + level;
	}

	public static String saveAll(List<Goal> goals)
	{
		List<String> out = new ArrayList<>();
		for (Goal g : goals)
		{
			out.add(g.save());
		}
		return String.join(";", out);
	}

	/** Reads saved goals. Anything unreadable is skipped. */
	public static List<Goal> loadAll(String text)
	{
		List<Goal> out = new ArrayList<>();
		if (text == null)
		{
			return out;
		}
		for (String part : text.split(";"))
		{
			String[] f = part.split(":");
			try
			{
				if (f.length == 2 && f[0].equals("Q"))
				{
					out.add(quest(Integer.parseInt(f[1])));
				}
				else if (f.length == 3 && f[0].equals("S"))
				{
					out.add(skill(Skill.valueOf(f[1]), Integer.parseInt(f[2])));
				}
			}
			catch (IllegalArgumentException ignored)
			{
				// a goal from an older version
			}
		}
		return out;
	}
}
