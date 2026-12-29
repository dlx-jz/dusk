package com.dusknavigator.plan;

import com.dusknavigator.plan.PlanStep.Kind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.Experience;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;

/**
 * Turns goals into an ordered to-do list. Required quests come first, because
 * their XP rewards can shorten the training that follows.
 */
public class Planner
{
	private final Map<Integer, QuestInfo> catalog;

	public Planner(Map<Integer, QuestInfo> catalog)
	{
		this.catalog = catalog;
	}

	public List<PlanStep> plan(List<Goal> goals, PlayerSnapshot player)
	{
		Run run = new Run(player);
		for (Goal goal : goals)
		{
			if (!goal.isQuest())
			{
				run.train(goal.getSkill(), goal.getLevel(), null);
			}
			else if (catalog.containsKey(goal.getQuestId()))
			{
				run.quest(catalog.get(goal.getQuestId()), null);
			}
		}
		return run.steps;
	}

	/** Quests that can be started or continued right now, started and easiest first. */
	public List<QuestInfo> available(PlayerSnapshot player)
	{
		return catalog.values().stream()
			.filter(q -> !q.isSubquest() && !player.finished(q.getId()))
			.filter(q -> player.isMembersWorld() || !q.isMembers())
			.filter(q -> player.quest(q.getId()) == QuestState.IN_PROGRESS || missing(q, player).isEmpty())
			.sorted(Comparator
				.comparing((QuestInfo q) -> player.quest(q.getId()) != QuestState.IN_PROGRESS)
				.thenComparingInt(QuestInfo::getDifficulty)
				.thenComparingInt(QuestInfo::getLength)
				.thenComparing(QuestInfo::getName))
			.collect(Collectors.toList());
	}

	/** Requirements the player does not meet yet, as readable text. */
	public List<String> missing(QuestInfo quest, PlayerSnapshot player)
	{
		List<String> out = new ArrayList<>();
		for (int id : quest.getQuests())
		{
			if (!player.finished(id))
			{
				QuestInfo q = catalog.get(id);
				out.add(q == null ? "Quest #" + id : q.getName());
			}
		}
		quest.getSkills().forEach((skill, level) ->
		{
			if (Experience.getLevelForXp(player.xp(skill)) < level)
			{
				out.add(level + " " + skill.getName());
			}
		});
		if (player.getQuestPoints() < quest.getQuestPoints())
		{
			out.add(quest.getQuestPoints() + " quest points");
		}
		if (combat(player.getXp()) < quest.getCombat())
		{
			out.add("Combat level " + quest.getCombat());
		}
		return out;
	}

	public static boolean isDone(PlanStep step, PlayerSnapshot player)
	{
		switch (step.getKind())
		{
			case QUEST:
				return player.finished(step.getQuest().getId());
			case TRAIN:
				return player.xp(step.getSkill()) >= Experience.getXpForLevel(step.getTarget());
			case QUEST_POINTS:
				return player.getQuestPoints() >= step.getTarget();
			default:
				return combat(player.getXp()) >= step.getTarget();
		}
	}

	public static int combat(Map<Skill, Integer> xp)
	{
		return Experience.getCombatLevel(
			level(xp, Skill.ATTACK), level(xp, Skill.STRENGTH), level(xp, Skill.DEFENCE),
			Math.max(10, level(xp, Skill.HITPOINTS)), level(xp, Skill.MAGIC),
			level(xp, Skill.RANGED), level(xp, Skill.PRAYER));
	}

	private static int level(Map<Skill, Integer> xp, Skill skill)
	{
		return Math.min(99, Experience.getLevelForXp(xp.getOrDefault(skill, 0)));
	}

	/** One planning pass, tracking what the account will look like as steps complete. */
	private class Run
	{
		final PlayerSnapshot player;
		final List<PlanStep> steps = new ArrayList<>();
		final Map<Skill, Integer> xp = new EnumMap<>(Skill.class);
		final Set<Integer> visited = new HashSet<>();
		int questPoints;
		int combat;

		Run(PlayerSnapshot player)
		{
			this.player = player;
			this.questPoints = player.getQuestPoints();
			xp.putAll(player.getXp());
			combat = combat(xp);
		}

		void quest(QuestInfo quest, String reason)
		{
			// visited also stops a loop if the data ever contains one
			if (player.finished(quest.getId()) || !visited.add(quest.getId()))
			{
				return;
			}
			String name = quest.getName();
			for (int id : quest.getQuests())
			{
				QuestInfo needed = catalog.get(id);
				if (needed != null)
				{
					quest(needed, name);
				}
			}
			quest.getSkills().forEach((skill, level) -> train(skill, level, name));
			if (questPoints < quest.getQuestPoints())
			{
				questPoints = quest.getQuestPoints();
				steps.add(new PlanStep(Kind.QUEST_POINTS, null, null, questPoints, name));
			}
			combat = Math.max(combat, combat(xp));
			if (combat < quest.getCombat())
			{
				combat = quest.getCombat();
				steps.add(new PlanStep(Kind.COMBAT, null, null, combat, name));
			}
			steps.add(new PlanStep(Kind.QUEST, quest, null, 0, reason));
			quest.getXpRewards().forEach((skill, gained) -> xp.merge(skill, gained, Integer::sum));
		}

		void train(Skill skill, int level, String reason)
		{
			int needed = Experience.getXpForLevel(level);
			if (xp.getOrDefault(skill, 0) < needed)
			{
				xp.put(skill, needed);
				steps.add(new PlanStep(Kind.TRAIN, null, skill, level, reason));
			}
		}
	}
}
