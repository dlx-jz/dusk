package com.dusknavigator.guide;

import lombok.Value;

/** An item and how many of it a step uses. */
@Value
public class Need
{
	String name;
	int itemId;
	int quantity;
}
