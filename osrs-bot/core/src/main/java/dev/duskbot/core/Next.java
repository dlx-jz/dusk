package dev.duskbot.core;

/** What a state wants to happen after its tick. */
public final class Next
{
	private static final Next STAY = new Next(null, null, false);
	private static final Next WAITING = new Next(null, null, true);

	/** Null to stay. */
	final StateId state;
	/** Set when the task cannot go on without a person. */
	final String pauseReason;
	/** Nothing is meant to change, so the bot is not stuck. */
	final boolean waiting;

	private Next(StateId state, String pauseReason, boolean waiting)
	{
		this.state = state;
		this.pauseReason = pauseReason;
		this.waiting = waiting;
	}

	public static Next stay()
	{
		return STAY;
	}

	/** Stays, and tells the failsafes that standing still is fine. */
	public static Next waiting()
	{
		return WAITING;
	}

	public static Next go(StateId state)
	{
		return new Next(state, null, false);
	}

	public static Next pause(String reason)
	{
		return new Next(null, reason, false);
	}
}
