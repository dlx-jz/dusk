package dev.duskbot.core;

import dev.duskbot.api.GameState;
import java.util.Map;

public interface Task
{
	String name();

	/** Must include {@link StateId#IDLE}, which recovery returns to. */
	Map<StateId, State> states();

	default StateId initialState()
	{
		return StateId.IDLE;
	}

	boolean isComplete(GameState game);
}
