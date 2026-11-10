package com.bailey.ambush;

import java.awt.Color;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

@ConfigGroup("ambush")
public interface AmbushConfig extends Config
{
	@ConfigItem(
		keyName = "minLevel",
		name = "Min mob level",
		description = "Mobs below this combat level are never hidden (0 = no minimum)",
		position = 0
	)
	default int minLevel()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "maxLevel",
		name = "Max mob level",
		description = "Mobs above this combat level are never hidden (0 = no maximum)",
		position = 1
	)
	default int maxLevel()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "wildernessExempt",
		name = "Wilderness exempt",
		description = "Aggressive mobs stay a threat in the Wilderness whatever the level gap, and never lose aggression",
		position = 2
	)
	default boolean wildernessExempt()
	{
		return true;
	}

	@ConfigItem(
		keyName = "hideOthersOpponents",
		name = "Hide other players' opponents",
		description = "Mobs fighting someone else stay hidden too, until one of them hits you",
		position = 3
	)
	default boolean hideOthersOpponents()
	{
		return false;
	}

	@ConfigItem(
		keyName = "toleranceFade",
		name = "Tolerance outline",
		description = "After 10 minutes in one area, lapsed-aggression mobs appear with a thin green outline. Turn off where aggression never lapses, like God Wars",
		position = 4
	)
	default boolean toleranceFade()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showNpcFights",
		name = "Show NPC-vs-NPC fights",
		description = "Mobs fighting other NPCs (guards, quest fights) are visible while they fight. Off: only fights involving a player show",
		position = 5
	)
	default boolean showNpcFights()
	{
		return false;
	}

	@ConfigItem(
		keyName = "toleranceColor",
		name = "Tolerance outline color",
		description = "Outline color for mobs whose aggression has lapsed",
		position = 6
	)
	default Color toleranceColor()
	{
		return Color.GREEN;
	}

	@Range(min = 1, max = 10)
	@ConfigItem(
		keyName = "toleranceWidth",
		name = "Tolerance outline width",
		description = "Thickness of the tolerance outline, in pixels",
		position = 7
	)
	default int toleranceWidth()
	{
		return 1;
	}

	@ConfigItem(
		keyName = "toleranceFill",
		name = "Tolerance fill",
		description = "Fill lapsed-aggression mobs with a translucent wash of the outline color",
		position = 8
	)
	default boolean toleranceFill()
	{
		return false;
	}

	@ConfigItem(
		keyName = "flashColor",
		name = "Disappear flash color",
		description = "Outline color for the one-tick flash when a mob goes back to invisible",
		position = 9
	)
	default Color flashColor()
	{
		return Color.RED;
	}

	@Range(min = 1, max = 10)
	@ConfigItem(
		keyName = "flashWidth",
		name = "Disappear flash width",
		description = "Thickness of the disappear flash outline, in pixels",
		position = 10
	)
	default int flashWidth()
	{
		return 2;
	}

	@ConfigItem(
		keyName = "showAreaLines",
		name = "Show aggression area lines",
		description = "Draws the borders of the areas where NPCs lose aggression, like the NPC Aggression Timer: run past a line to reset the 10-minute timer. Lines use the tolerance color: aggro color while the timer runs, tolerance color once mobs have lost interest",
		position = 11
	)
	default boolean showAreaLines()
	{
		return true;
	}
}
