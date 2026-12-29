package dev.duskbot.tasks;

import dev.duskbot.api.Actions;
import dev.duskbot.api.GameState;
import dev.duskbot.core.Next;
import dev.duskbot.core.State;
import dev.duskbot.core.StateId;
import dev.duskbot.core.Task;
import java.util.List;
import java.util.Map;

/** Works through a quest's steps in order. A quest that was started earlier is picked up where it was left. */
class QuestTask implements Task
{
	private final String quest;
	/** Free inventory slots that the steps need at most. */
	private final int slots;
	private final List<Step> steps;
	private final Walker walker = new Walker(Roads.map2009());
	/** Never goes back, because an item that was handed in would look as if it still had to be found. */
	private int at;

	QuestTask(String quest, int slots, Step... steps)
	{
		this.quest = quest;
		this.slots = slots;
		this.steps = List.of(steps);
	}

	@Override
	public String name()
	{
		return quest;
	}

	@Override
	public boolean isComplete(GameState game)
	{
		return game.quest(quest) >= GameState.QUEST_COMPLETE;
	}

	@Override
	public Map<StateId, State> states()
	{
		return Map.of(
			StateId.IDLE, this::decide,
			StateId.QUESTING, this::run);
	}

	private Next decide(GameState game, Actions actions)
	{
		if (at == 0 && game.quest(quest) == 0 && GameState.INVENTORY_SIZE - game.inventory.size() < slots)
		{
			return Next.pause("this quest needs " + slots + " free inventory slots");
		}
		return Next.go(StateId.QUESTING);
	}

	private Next run(GameState game, Actions actions)
	{
		while (at < steps.size() && steps.get(at).done(game))
		{
			at++;
		}
		if (at == steps.size())
		{
			return Next.pause("every step is done, but the quest is not complete");
		}
		return steps.get(at).tick(game, actions, walker);
	}
}
