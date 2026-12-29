package com.dusknavigator.guide;

import static com.dusknavigator.guide.GuideStep.anywhere;
import static com.dusknavigator.guide.GuideStep.at;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.Value;
import net.runelite.api.Skill;

/** Simple free-to-play training spots. XP values are from RuneLite's skill calculator. */
public final class Training
{
	@Value
	public static class Method
	{
		int level;
		/** XP for one action, or 0 when it varies. */
		double xp;
		GuideStep step;

		/** Actions left to a target XP, or 0 when unknown. */
		public int actions(int currentXp, int targetXp)
		{
			return xp <= 0 ? 0 : (int) Math.ceil(Math.max(0, targetXp - currentXp) / xp);
		}
	}

	private static final Map<Skill, List<Method>> METHODS = new EnumMap<>(Skill.class);

	private Training()
	{
	}

	public static List<Method> all(Skill skill)
	{
		return METHODS.getOrDefault(skill, Collections.emptyList());
	}

	/** Highest method the level allows, or null for skills without built-in advice. */
	public static Method best(Skill skill, int level)
	{
		Method best = null;
		for (Method m : all(skill))
		{
			if (m.level <= level)
			{
				best = m;
			}
		}
		return best;
	}

	private static void add(Skill skill, int level, double xp, GuideStep step)
	{
		METHODS.computeIfAbsent(skill, s -> new ArrayList<>()).add(new Method(level, xp, step));
	}

	static
	{
		add(Skill.WOODCUTTING, 1, 25, anywhere("Chop normal trees").look("Tree"));
		add(Skill.WOODCUTTING, 15, 37.5, anywhere("Chop oak trees").look("Oak", "Oak tree"));
		add(Skill.WOODCUTTING, 30, 67.5, at("Chop willows at Draynor Village", 3088, 3235, 0).look("Willow", "Willow tree"));

		add(Skill.MINING, 1, 17.5, at("Mine copper and tin south-east of Varrock", 3286, 3365, 0)
			.look("Copper rocks", "Tin rocks"));
		add(Skill.MINING, 15, 35, at("Mine iron south-east of Varrock", 3286, 3365, 0).look("Iron rocks"));

		add(Skill.FISHING, 1, 10, at("Net shrimps in Lumbridge Swamp", 3244, 3153, 0).look("Fishing spot"));
		add(Skill.FISHING, 20, 50, at("Fly fish trout at Barbarian Village", 3103, 3424, 0).look("Rod Fishing spot"));
		add(Skill.FISHING, 30, 70, at("Fly fish salmon at Barbarian Village", 3103, 3424, 0).look("Rod Fishing spot"));

		add(Skill.COOKING, 1, 30, at("Cook shrimps on the Lumbridge Castle range", 3211, 3215, 0)
			.look("Cooking range", "Range"));
		add(Skill.COOKING, 15, 70, at("Cook trout on the Lumbridge Castle range", 3211, 3215, 0)
			.look("Cooking range", "Range"));
		add(Skill.COOKING, 25, 90, at("Cook salmon on the Lumbridge Castle range", 3211, 3215, 0)
			.look("Cooking range", "Range"));

		add(Skill.FIREMAKING, 1, 40, anywhere("Burn normal logs with a tinderbox"));
		add(Skill.FIREMAKING, 15, 60, anywhere("Burn oak logs with a tinderbox"));
		add(Skill.FIREMAKING, 30, 90, anywhere("Burn willow logs with a tinderbox"));

		add(Skill.SMITHING, 1, 6.2, at("Smelt bronze bars at Lumbridge furnace", 3226, 3255, 0).look("Furnace"));
		add(Skill.SMITHING, 15, 12.5, at("Smelt iron bars at Lumbridge furnace", 3226, 3255, 0).look("Furnace"));

		for (Skill s : new Skill[]{Skill.ATTACK, Skill.STRENGTH, Skill.DEFENCE, Skill.HITPOINTS, Skill.RANGED, Skill.MAGIC})
		{
			add(s, 1, 0, at("Fight cows east of Lumbridge", 3257, 3267, 0).look("Cow", "Cow calf"));
		}
	}
}
