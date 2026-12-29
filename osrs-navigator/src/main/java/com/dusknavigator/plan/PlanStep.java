package com.dusknavigator.plan;

import lombok.Value;
import net.runelite.api.Skill;

@Value
public class PlanStep
{
	public enum Kind
	{
		QUEST, TRAIN, QUEST_POINTS, COMBAT
	}

	Kind kind;
	/** Set for QUEST. */
	QuestInfo quest;
	/** Set for TRAIN. */
	Skill skill;
	/** Skill level, quest points or combat level to reach. */
	int target;
	/** Which quest needs this, or null when it is a goal itself. */
	String reason;

	public String title()
	{
		switch (kind)
		{
			case QUEST:
				return quest.getName();
			case TRAIN:
				return skill.getName() + " to " + target;
			case QUEST_POINTS:
				return "Reach " + target + " quest points";
			default:
				return "Reach combat level " + target;
		}
	}
}
