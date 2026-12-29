package dev.duskbot.tasks;

import static dev.duskbot.tasks.GatherSpot.kinds;
import static dev.duskbot.tasks.GatherSpot.named;
import static dev.duskbot.tasks.Step.make;
import static dev.duskbot.tasks.Step.once;
import static dev.duskbot.tasks.Step.take;
import static dev.duskbot.tasks.Step.talk;
import static dev.duskbot.tasks.Step.use;
import static dev.duskbot.tasks.Step.useOn;
import dev.duskbot.api.GameState;
import dev.duskbot.api.Tile;
import java.util.function.Predicate;

/** The steps of each quest. The wording and tiles follow 2009scape. */
final class Quests
{
	private static final Predicate<GameState> NEVER = game -> false;

	private Quests()
	{
	}

	private static Predicate<GameState> has(String... items)
	{
		return game ->
		{
			for (String item : items)
			{
				if (game.has(item))
				{
					return true;
				}
			}
			return false;
		};
	}

	private static Predicate<GameState> stage(String quest, int stage)
	{
		return game -> game.quest(quest) >= stage;
	}

	static QuestTask cooksAssistant()
	{
		String quest = "Cook's Assistant";
		String[] answers = {"What's wrong?", "I'm always happy to help", "I know where to find this stuff",
			"I'll get right on it"};
		Tile kitchen = new Tile(3208, 3213, 0);
		Tile topOfMill = new Tile(3165, 3306, 2);
		Tile mill = new Tile(3166, 3305, 0);
		return new QuestTask(quest, 4,
			talk("Cook", kitchen, stage(quest, 1), answers),
			take("Empty pot", kitchen, has("Empty pot", "Pot of flour")),
			take("Bucket", new Tile(3226, 3292, 0), has("Bucket", "Bucket of milk")),
			take("Egg", new Tile(3228, 3299, 0), has("Egg")),
			use("milk a cow", new Tile(3253, 3270, 0), has("Bucket of milk"), named("Dairy cow"), "Milk"),
			use("pick wheat", new Tile(3162, 3289, 0), has("Grain", "Pot of flour"), named("Wheat"), "Pick"),
			useOn("Grain", "Hopper", topOfMill, game -> !game.has("Grain")),
			once("work the hopper", topOfMill, has("Pot of flour"), "Hopper controls", "Operate"),
			use("collect the flour", mill, has("Pot of flour"), named("Flour bin"), "Empty"),
			talk("Cook", kitchen, NEVER, answers));
	}

	static QuestTask sheepShearer()
	{
		String quest = "Sheep Shearer";
		int balls = 20;
		// one of Fred's sheep is not really a sheep
		int impostor = 3579;
		Tile fred = new Tile(3190, 3274, 0);
		String[] answers = {"I'm looking for a quest", "Yes okay. I can do that", "Of course!",
			"I'm something of an expert", "I'm back!"};
		return new QuestTask(quest, balls + 1,
			talk("Fred the Farmer", fred, stage(quest, 1), answers),
			take("Shears", new Tile(3191, 3272, 0), game -> game.has("Shears") || game.count("Ball of wool") >= balls),
			use("shear sheep", new Tile(3201, 3266, 0),
				game -> game.count("Wool") + game.count("Ball of wool") >= balls,
				named("Sheep").and(e -> e.id != impostor), "Shear"),
			make("Ball of wool", new Tile(3208, 3214, 1), game -> !game.has("Wool"), "Spinning wheel", "Spin"),
			talk("Fred the Farmer", fred, NEVER, answers));
	}

	static QuestTask runeMysteries()
	{
		String quest = "Rune Mysteries";
		Tile sedridor = new Tile(3104, 9571, 0);
		Tile aubury = new Tile(3253, 3402, 0);
		String[] sedridorAnswers = {"I'm looking for the head wizard", "Ok, here you are", "Yes, certainly"};
		String package_ = "I have been sent here with a package";
		return new QuestTask(quest, 1,
			talk("Duke Horacio", new Tile(3208, 3222, 1), stage(quest, 10), "Have you any quests for me?", "Sure, no problem"),
			talk("Sedridor", sedridor, stage(quest, 30), sedridorAnswers),
			talk("Aubury", aubury, stage(quest, 40), package_),
			talk("Aubury", aubury, stage(quest, 50), package_),
			talk("Sedridor", sedridor, NEVER, sedridorAnswers));
	}

	static QuestTask doricsQuest()
	{
		String quest = "Doric's Quest";
		Tile doric = new Tile(2952, 3450, 0);
		Tile rimmingtonMine = new Tile(2981, 3242, 0);
		String[] answers = {"I wanted to use your anvils", "Yes I will get you the materials", "I'll be right back"};
		return new QuestTask(quest, 13,
			talk("Doric", doric, stage(quest, 1), answers),
			use("mine clay", rimmingtonMine, game -> game.count("Clay") >= 6, kinds(9711, 9713), "Mine"),
			use("mine copper", rimmingtonMine, game -> game.count("Copper ore") >= 4, kinds(9708, 9709, 9710), "Mine"),
			use("mine iron", new Tile(2971, 3240, 0), game -> game.count("Iron ore") >= 2, kinds(9717, 9718, 9719), "Mine"),
			talk("Doric", doric, NEVER, answers));
	}
}
