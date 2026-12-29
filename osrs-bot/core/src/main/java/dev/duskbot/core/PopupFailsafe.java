package dev.duskbot.core;

import dev.duskbot.api.GameState;

/** Sends unexpected windows to recovery, which closes them or pauses. */
public class PopupFailsafe implements Failsafe
{
	@Override
	public Verdict check(GameState game)
	{
		return game.popup == null ? Verdict.CONTINUE
			: new Verdict(Verdict.Kind.RECOVER, "window open: " + game.popup);
	}
}
