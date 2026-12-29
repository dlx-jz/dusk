package com.dusknavigator.plan;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Value;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;

/** What the game itself says about a quest. */
@Value
@Builder
public class QuestInfo
{
	int id;
	String name;
	boolean members;
	int difficulty;
	int length;
	/** Part of another quest, such as the Recipe for Disaster chapters. */
	boolean subquest;
	/** Null when the game does not list one. */
	WorldPoint start;
	@Builder.Default
	Map<Skill, Integer> skills = Collections.emptyMap();
	@Builder.Default
	List<Integer> quests = Collections.emptyList();
	int questPoints;
	int combat;
	@Builder.Default
	Map<Skill, Integer> xpRewards = Collections.emptyMap();
}
