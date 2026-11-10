package com.bailey.ambush;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class AmbushPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(AmbushPlugin.class);
		RuneLite.main(args);
	}
}
