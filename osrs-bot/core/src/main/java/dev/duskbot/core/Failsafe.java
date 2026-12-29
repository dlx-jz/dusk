package dev.duskbot.core;

import dev.duskbot.api.GameState;

/** Checked every tick before the current state runs. */
public interface Failsafe
{
	Verdict check(GameState game);

	/** Called after recovery, so old evidence is not held against the fresh start. */
	default void reset()
	{
	}

	final class Verdict
	{
		public enum Kind
		{
			CONTINUE, RECOVER, PAUSE, STOP
		}

		public static final Verdict CONTINUE = new Verdict(Kind.CONTINUE, "");

		public final Kind kind;
		public final String reason;

		public Verdict(Kind kind, String reason)
		{
			this.kind = kind;
			this.reason = reason;
		}
	}
}
