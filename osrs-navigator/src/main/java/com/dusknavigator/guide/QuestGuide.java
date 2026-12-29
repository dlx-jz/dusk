package com.dusknavigator.guide;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntUnaryOperator;
import lombok.Getter;

/** Steps for one quest, grouped by the progress number the game stores for it. */
public class QuestGuide
{
	@Getter
	private final int varp;
	private final TreeMap<Integer, List<GuideStep>> stages = new TreeMap<>();

	QuestGuide(int varp)
	{
		this.varp = varp;
	}

	QuestGuide stage(int progress, GuideStep... steps)
	{
		stages.put(progress, Arrays.asList(steps));
		return this;
	}

	/** Steps for this progress. In-between numbers belong to the stage before them. */
	public List<GuideStep> steps(int progress)
	{
		Map.Entry<Integer, List<GuideStep>> entry = stages.floorEntry(progress);
		return (entry == null ? stages.firstEntry() : entry).getValue();
	}

	/** First step whose item is not in hand yet. The last step is never skipped. */
	public static int current(List<GuideStep> steps, IntUnaryOperator carried)
	{
		for (int i = 0; i < steps.size() - 1; i++)
		{
			if (!steps.get(i).isDone(carried))
			{
				return i;
			}
		}
		return steps.size() - 1;
	}

	public Iterable<List<GuideStep>> allStages()
	{
		return stages.values();
	}
}
