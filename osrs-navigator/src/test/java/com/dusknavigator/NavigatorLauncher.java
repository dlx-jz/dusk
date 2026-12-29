package com.dusknavigator;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class NavigatorLauncher
{
	@SuppressWarnings("unchecked")
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(NavigatorPlugin.class);
		RuneLite.main(args);
	}
}
