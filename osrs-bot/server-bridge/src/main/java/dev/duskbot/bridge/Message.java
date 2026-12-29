package dev.duskbot.bridge;

import dev.duskbot.api.GameState;
import dev.duskbot.api.Result;
import dev.duskbot.api.Tile;

/** One line of JSON, in either direction. Unused fields are left out. */
final class Message
{
	static final int VERSION = 2;
	/** Longest accepted line, so a bad client cannot fill the server's memory. */
	static final int MAX_LINE = 1 << 20;

	/** hello, read, or the name of one of the actions. */
	String op;
	Integer version;
	String token;
	Tile tile;
	Integer entity;
	String text;
	String other;
	Integer number;

	GameState state;
	Result result;
	String error;

	static Message op(String op)
	{
		Message m = new Message();
		m.op = op;
		return m;
	}

	static Message error(String error)
	{
		Message m = new Message();
		m.error = error;
		return m;
	}
}
