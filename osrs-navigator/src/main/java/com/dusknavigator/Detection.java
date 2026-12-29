package com.dusknavigator;

import java.awt.Shape;
import java.util.function.Supplier;
import lombok.Value;

/** One thing the scanner recognised. */
@Value
class Detection
{
	enum Kind
	{
		NPC, OBJ, ITEM
	}

	Kind kind;
	String name;
	int distance;
	boolean target;
	/** Outline on screen right now. Gives null when it is off screen. */
	Supplier<Shape> outline;
}
