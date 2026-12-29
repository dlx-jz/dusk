package dev.duskbot.tasks;

import dev.duskbot.api.GameState;
import dev.duskbot.api.Levels;
import dev.duskbot.core.Task;

/** Trains one skill to a level. */
abstract class SkillTask implements Task
{
	private final String title;
	private final String skill;
	private final int targetLevel;
	final Walker walker = new Walker(Roads.map2009());

	SkillTask(String title, String skill, int targetLevel)
	{
		if (targetLevel < 2 || targetLevel > 99)
		{
			throw new IllegalArgumentException("Level must be from 2 to 99");
		}
		this.title = title;
		this.skill = skill;
		this.targetLevel = targetLevel;
	}

	@Override
	public String name()
	{
		return title + " to " + skill + " level " + targetLevel;
	}

	@Override
	public boolean isComplete(GameState game)
	{
		return game.xp(skill) >= Levels.xpFor(targetLevel);
	}
}
