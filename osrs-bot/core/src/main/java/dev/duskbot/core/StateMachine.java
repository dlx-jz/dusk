package dev.duskbot.core;

import dev.duskbot.api.Actions;
import dev.duskbot.api.Game;
import dev.duskbot.api.GameState;
import dev.duskbot.core.Failsafe.Verdict;
import java.util.List;
import java.util.Map;

/** Reads the game, checks the failsafes, runs the current state, and moves between states. */
public class StateMachine
{
	public enum Status
	{
		RUNNING, PAUSED, DONE, STOPPED
	}

	static final int MAX_RECOVERIES = 3;

	private final Game game;
	private final Task task;
	private final Map<StateId, State> states;
	private final List<Failsafe> failsafes;
	private final BotLog log;

	private Status status = Status.RUNNING;
	private String reason = "";
	/** Null until the first tick. */
	private StateId current;
	private long lastTick = -1;
	/** Recoveries since the last XP gain. */
	private int recoveries;
	private int closeAttempts;
	private long bestXp = -1;

	public StateMachine(Game game, Task task, List<Failsafe> failsafes, BotLog log)
	{
		this.game = game;
		this.task = task;
		this.states = task.states();
		this.failsafes = failsafes;
		this.log = log;
		if (!states.containsKey(StateId.IDLE))
		{
			throw new IllegalArgumentException(task.name() + " has no IDLE state");
		}
	}

	/** Runs one tick. Does nothing unless the bot is running and the game has moved on. */
	public Status tick()
	{
		if (status != Status.RUNNING)
		{
			return status;
		}
		GameState now = game.read();
		if (now.tick == lastTick)
		{
			return status;
		}
		lastTick = now.tick;

		long xp = now.xp.values().stream().mapToLong(Integer::longValue).sum();
		if (xp > bestXp)
		{
			bestXp = xp;
			recoveries = 0;
		}
		if (current == null)
		{
			log.write(now, "task: " + task.name());
			go(task.initialState(), now, "start");
		}
		if (task.isComplete(now))
		{
			return end(Status.DONE, "task complete", now);
		}

		Actions actions = new LoggedActions(game, log, now, failsafes);
		if (current == StateId.ERROR_RECOVERY)
		{
			return recover(now, actions);
		}
		for (Failsafe failsafe : failsafes)
		{
			Verdict verdict = failsafe.check(now);
			switch (verdict.kind)
			{
				case STOP:
					return end(Status.STOPPED, verdict.reason, now);
				case PAUSE:
					return end(Status.PAUSED, verdict.reason, now);
				case RECOVER:
					if (++recoveries > MAX_RECOVERIES)
					{
						return end(Status.PAUSED, "still failing after " + MAX_RECOVERIES + " recoveries: "
							+ verdict.reason, now);
					}
					closeAttempts = 0;
					go(StateId.ERROR_RECOVERY, now, verdict.reason);
					return recover(now, actions);
				default:
			}
		}

		Next next = states.get(current).tick(now, actions);
		if (next.pauseReason != null)
		{
			return end(Status.PAUSED, next.pauseReason, now);
		}
		if (next.waiting)
		{
			failsafes.forEach(Failsafe::waiting);
		}
		if (next.state != null && next.state != current)
		{
			go(next.state, now, "");
		}
		return status;
	}

	/** Closes whatever is in the way, then lets IDLE work out where things stand. */
	private Status recover(GameState now, Actions actions)
	{
		if (now.popup == null)
		{
			failsafes.forEach(Failsafe::reset);
			go(StateId.IDLE, now, "recovered");
			return status;
		}
		if (++closeAttempts > MAX_RECOVERIES)
		{
			return end(Status.PAUSED, "could not close window: " + now.popup, now);
		}
		actions.closePopup();
		return status;
	}

	/** Continues after a pause, starting over from IDLE. */
	public void resume()
	{
		if (status == Status.PAUSED)
		{
			status = Status.RUNNING;
			reason = "";
			recoveries = 0;
			failsafes.forEach(Failsafe::reset);
			log.write(null, "resumed");
			current = StateId.IDLE;
		}
	}

	private void go(StateId to, GameState now, String why)
	{
		State from = current == null ? null : states.get(current);
		if (from != null)
		{
			from.exit(now);
		}
		log.write(now, "state: " + (current == null ? "" : current + " -> ") + to + (why.isEmpty() ? "" : " (" + why + ")"));
		current = to;
		State state = states.get(to);
		if (state != null)
		{
			state.enter(now);
		}
		else if (to != StateId.ERROR_RECOVERY)
		{
			throw new IllegalStateException(task.name() + " has no state " + to);
		}
	}

	private Status end(Status how, String why, GameState now)
	{
		status = how;
		reason = why;
		log.write(now, how + ": " + why);
		return status;
	}

	public Status status()
	{
		return status;
	}

	/** Why the bot is no longer running. */
	public String reason()
	{
		return reason;
	}

	public StateId current()
	{
		return current;
	}
}
