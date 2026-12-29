package com.dusknavigator.guide;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntUnaryOperator;
import lombok.Getter;
import net.runelite.api.coords.WorldPoint;

/** One instruction: what to do, where, and what to look for on screen. */
@Getter
public class GuideStep
{
	private final String text;
	/** Null when it can be done anywhere. */
	private final WorldPoint where;
	/** Names of NPCs, objects or ground items to lock on to. */
	private final List<String> targets = new ArrayList<>();
	private final List<Need> needs = new ArrayList<>();
	/** The step is over once the player holds any one of these. */
	private final List<Need> doneWithAny = new ArrayList<>();

	private GuideStep(String text, WorldPoint where)
	{
		this.text = text;
		this.where = where;
	}

	public static GuideStep at(String text, int x, int y, int plane)
	{
		return new GuideStep(text, new WorldPoint(x, y, plane));
	}

	public static GuideStep at(String text, WorldPoint where)
	{
		return new GuideStep(text, where);
	}

	public static GuideStep anywhere(String text)
	{
		return new GuideStep(text, null);
	}

	public GuideStep look(String... names)
	{
		targets.addAll(Arrays.asList(names));
		return this;
	}

	public GuideStep need(String name, int itemId, int quantity)
	{
		needs.add(new Need(name, itemId, quantity));
		return this;
	}

	public GuideStep until(int itemId, int quantity)
	{
		doneWithAny.add(new Need("", itemId, quantity));
		return this;
	}

	public boolean matches(String name)
	{
		return name != null && targets.stream().anyMatch(name::equalsIgnoreCase);
	}

	/** @param carried how many of an item id the player holds */
	public boolean isDone(IntUnaryOperator carried)
	{
		return doneWithAny.stream().anyMatch(n -> carried.applyAsInt(n.getItemId()) >= n.getQuantity());
	}
}
