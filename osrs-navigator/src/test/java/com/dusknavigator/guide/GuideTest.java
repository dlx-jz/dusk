package com.dusknavigator.guide;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.List;
import java.util.Map;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class GuideTest
{
	@Test
	public void cooksAssistantFollowsTheInventory()
	{
		List<GuideStep> steps = QuestGuides.get(Quest.COOKS_ASSISTANT).steps(1);
		assertEquals(0, QuestGuide.current(steps, id -> 0));
		Map<Integer, Integer> eggAndBucket = Map.of(ItemID.EGG, 1, ItemID.BUCKET_EMPTY, 1);
		assertEquals(2, QuestGuide.current(steps, id -> eggAndBucket.getOrDefault(id, 0)));
		Map<Integer, Integer> all = Map.of(ItemID.EGG, 1, ItemID.BUCKET_MILK, 1, ItemID.POT_FLOUR, 1);
		assertEquals(5, QuestGuide.current(steps, id -> all.getOrDefault(id, 0)));
	}

	@Test
	public void inBetweenProgressUsesTheStageBefore()
	{
		QuestGuide doric = QuestGuides.get(Quest.DORICS_QUEST);
		assertEquals(doric.steps(1), doric.steps(10));
	}

	/** Each stage's last step is where the player hands over what earlier steps collected. */
	@Test
	public void guidesAreWellFormed()
	{
		QuestGuides.all().forEach((quest, guide) ->
		{
			for (List<GuideStep> stage : guide.allStages())
			{
				for (int i = 0; i < stage.size(); i++)
				{
					GuideStep step = stage.get(i);
					assertFalse(quest + " needs a target: " + step.getText(), step.getTargets().isEmpty());
					boolean last = i == stage.size() - 1;
					assertTrue(quest + " never ends: " + step.getText(), last || !step.getDoneWithAny().isEmpty());
				}
			}
		});
	}

	@Test
	public void trainingPicksTheBestMethodForTheLevel()
	{
		assertEquals(35, Training.best(Skill.MINING, 40).getXp(), 0);
		assertEquals(4, Training.best(Skill.WOODCUTTING, 1).actions(0, 83));
		assertNull(Training.best(Skill.SAILING, 50));
	}
}
