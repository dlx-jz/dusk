package dev.duskbot.api;

/** Whether the server accepted an action. */
public final class Result
{
	public final boolean ok;
	/** Why it was refused, or empty. */
	public final String message;

	private Result(boolean ok, String message)
	{
		this.ok = ok;
		this.message = message;
	}

	public static Result ok()
	{
		return new Result(true, "");
	}

	public static Result refused(String why)
	{
		return new Result(false, why);
	}
}
