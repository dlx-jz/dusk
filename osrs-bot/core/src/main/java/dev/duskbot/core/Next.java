package dev.duskbot.core;

/** What a state wants to happen after its tick. */
public final class Next
{
	private static final Next STAY = new Next(null, null);

	/** Null to stay. */
	final StateId state;
	/** Set when the task cannot go on without a person. */
	final String pauseReason;

	private Next(StateId state, String pauseReason)
	{
		this.state = state;
		this.pauseReason = pauseReason;
	}

	public static Next stay()
	{
		return STAY;
	}

	public static Next go(StateId state)
	{
		return new Next(state, null);
	}

	public static Next pause(String reason)
	{
		return new Next(null, reason);
	}
}
