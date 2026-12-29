package dev.duskbot.api;

public class GameUnavailableException extends RuntimeException
{
	private static final long serialVersionUID = 1L;

	public GameUnavailableException(String message, Throwable cause)
	{
		super(message, cause);
	}
}
