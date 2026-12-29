package dev.duskbot.core;

public enum StateId
{
	/** Looks at the situation and picks what to do. Every task starts here, and so does recovery. */
	IDLE,
	WALKING,
	GATHERING,
	BANKING,
	/** Run by the state machine itself. Tasks do not supply it. */
	ERROR_RECOVERY
}
