package dev.duskbot.tasks;

import dev.duskbot.core.Task;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.Supplier;

/** Every task that can be started by name. */
public final class Jobs
{
	private static final class Job
	{
		final String about;
		final IntFunction<Task> task;

		Job(String about, IntFunction<Task> task)
		{
			this.about = about;
			this.task = task;
		}
	}

	private static final Map<String, Job> ALL = new LinkedHashMap<>();

	static
	{
		gather("trees", "Woodcutting, level 1", GatherSpot.TREES);
		gather("oaks", "Woodcutting, level 15", GatherSpot.OAKS);
		gather("willows", "Woodcutting, level 30", GatherSpot.WILLOWS_2009);
		gather("shrimp", "Fishing, level 1. Needs a small fishing net", GatherSpot.SHRIMP);
		gather("copper", "Mining, level 1", GatherSpot.COPPER);
		gather("tin", "Mining, level 1", GatherSpot.TIN);
		gather("clay", "Mining, level 1", GatherSpot.CLAY);
		gather("iron", "Mining, level 15", GatherSpot.IRON);
		skill("burn-logs", "Firemaking and Woodcutting, level 1. Needs a tinderbox",
			level -> new BurnTask(GatherSpot.TREES, level));
		skill("cook-shrimp", "Cooking, level 1. Uses raw shrimps from the bank",
			level -> new MakeTask(Recipe.COOK_SHRIMP, level));
		skill("cook-anchovies", "Cooking, level 1. Uses raw anchovies from the bank",
			level -> new MakeTask(Recipe.COOK_ANCHOVIES, level));
		skill("arrow-shafts", "Fletching, level 1. Uses logs from the bank and a knife",
			level -> new MakeTask(Recipe.ARROW_SHAFTS, level));
		skill("pickpocket", "Thieving, level 1", PickpocketTask::new);
		skill("chickens", "Attack, and Prayer from the bones", level -> new ChickenTask("Attack", level));
		skill("bones", "The same chickens, but stops at a Prayer level", level -> new ChickenTask("Prayer", level));
		quest("cooks-assistant", "Quest: Cook's Assistant", Quests::cooksAssistant);
		quest("sheep-shearer", "Quest: Sheep Shearer", Quests::sheepShearer);
		quest("rune-mysteries", "Quest: Rune Mysteries", Quests::runeMysteries);
		quest("dorics-quest", "Quest: Doric's Quest. Needs level 15 Mining", Quests::doricsQuest);
		gather("willows-osrs", "Woodcutting, for servers with today's Old School names", GatherSpot.DRAYNOR_WILLOWS);
	}

	private Jobs()
	{
	}

	private static void gather(String name, String about, GatherSpot spot)
	{
		skill(name, about, level -> new GatherTask(spot, level));
	}

	private static void skill(String name, String about, IntFunction<Task> task)
	{
		ALL.put(name, new Job(about, task));
	}

	private static void quest(String name, String about, Supplier<Task> task)
	{
		ALL.put(name, new Job(about, level -> task.get()));
	}

	/** @param level where a skill stops. Quests ignore it */
	public static Task create(String name, int level)
	{
		Job job = ALL.get(name);
		if (job == null)
		{
			throw new IllegalArgumentException("Unknown task " + name + ". See: osrs-bot tasks");
		}
		return job.task.apply(level);
	}

	public static String list()
	{
		StringBuilder out = new StringBuilder();
		ALL.forEach((name, job) -> out.append(String.format("%-16s %s%n", name, job.about)));
		return out.toString();
	}
}
