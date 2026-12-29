package com.dusknavigator.plan;

import java.util.Collections;
import java.util.Map;
import lombok.Builder;
import lombok.Value;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;

/** The account at one moment. */
@Value
@Builder
public class PlayerSnapshot
{
	@Builder.Default
	Map<Skill, Integer> xp = Collections.emptyMap();
	@Builder.Default
	Map<Integer, QuestState> quests = Collections.emptyMap();
	int questPoints;
	boolean membersWorld;

	public int xp(Skill skill)
	{
		return xp.getOrDefault(skill, 0);
	}

	public QuestState quest(int id)
	{
		return quests.getOrDefault(id, QuestState.NOT_STARTED);
	}

	public boolean finished(int id)
	{
		return quest(id) == QuestState.FINISHED;
	}
}
