package com.dusknavigator.plan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.runelite.api.Experience;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import org.junit.Test;

public class PlannerTest
{
	private final Map<Integer, QuestInfo> catalog = new LinkedHashMap<>();

	private QuestInfo.QuestInfoBuilder quest(int id)
	{
		return QuestInfo.builder().id(id).name("Q" + id);
	}

	private void add(QuestInfo.QuestInfoBuilder quest)
	{
		QuestInfo q = quest.build();
		catalog.put(q.getId(), q);
	}

	private List<String> titles(PlayerSnapshot player, Goal... goals)
	{
		return new Planner(catalog).plan(Arrays.asList(goals), player).stream()
			.map(PlanStep::title).collect(Collectors.toList());
	}

	private static PlayerSnapshot fresh()
	{
		return PlayerSnapshot.builder().build();
	}

	@Test
	public void prerequisitesComeFirstAndOnlyOnce()
	{
		add(quest(1));
		add(quest(2).quests(Collections.singletonList(1)));
		add(quest(3).quests(Arrays.asList(1, 2)).skills(Map.of(Skill.MINING, 10)));
		assertEquals(Arrays.asList("Q1", "Q2", "Mining to 10", "Q3"), titles(fresh(), Goal.quest(3)));
	}

	@Test
	public void questRewardsReplaceTraining()
	{
		add(quest(1).xpRewards(Map.of(Skill.ATTACK, 13750)));
		add(quest(2).quests(Collections.singletonList(1)).skills(Map.of(Skill.ATTACK, 20)));
		assertEquals(Arrays.asList("Q1", "Q2"), titles(fresh(), Goal.quest(2)));
	}

	@Test
	public void finishedThingsAreSkipped()
	{
		add(quest(1));
		add(quest(2).quests(Collections.singletonList(1)));
		PlayerSnapshot player = PlayerSnapshot.builder().quests(Map.of(1, QuestState.FINISHED))
			.xp(Map.of(Skill.COOKING, Experience.getXpForLevel(40))).build();
		assertEquals(Collections.singletonList("Q2"), titles(player, Goal.quest(2), Goal.skill(Skill.COOKING, 40)));
	}

	@Test
	public void loopsInTheDataDoNotHang()
	{
		add(quest(1).quests(Collections.singletonList(2)));
		add(quest(2).quests(Collections.singletonList(1)));
		assertEquals(Arrays.asList("Q2", "Q1"), titles(fresh(), Goal.quest(1)));
	}

	@Test
	public void questPointsAndCombatAreListed()
	{
		add(quest(1).questPoints(32).combat(45));
		assertEquals(Arrays.asList("Reach 32 quest points", "Reach combat level 45", "Q1"),
			titles(fresh(), Goal.quest(1)));
	}

	@Test
	public void newAccountIsCombatThree()
	{
		assertEquals(3, Planner.combat(Collections.emptyMap()));
	}

	@Test
	public void availableHidesMembersAndLockedQuests()
	{
		add(quest(1).difficulty(2));
		add(quest(2).members(true));
		add(quest(3).skills(Map.of(Skill.MAGIC, 50)));
		add(quest(4).difficulty(1));
		List<String> names = new Planner(catalog).available(fresh()).stream()
			.map(QuestInfo::getName).collect(Collectors.toList());
		assertEquals(Arrays.asList("Q4", "Q1"), names);
		assertEquals(Collections.singletonList("50 Magic"), new Planner(catalog).missing(catalog.get(3), fresh()));
	}

	@Test
	public void goalsSurviveSavingAndBadText()
	{
		List<Goal> goals = Arrays.asList(Goal.quest(17), Goal.skill(Skill.WOODCUTTING, 40));
		assertEquals(goals, Goal.loadAll(Goal.saveAll(goals)));
		assertTrue(Goal.loadAll("junk;Q:x;S:NOPE:3;").isEmpty());
	}
}
