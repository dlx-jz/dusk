package com.dusknavigator;

import com.dusknavigator.guide.Need;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import javax.inject.Inject;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

/** Outlines items in the inventory and bank that the current step uses. */
class NeededItemOverlay extends WidgetItemOverlay
{
	private final NavigatorPlugin plugin;
	private final NavigatorConfig config;

	@Inject
	NeededItemOverlay(NavigatorPlugin plugin, NavigatorConfig config)
	{
		this.plugin = plugin;
		this.config = config;
		showOnInventory();
		showOnBank();
	}

	@Override
	public void renderItemOverlay(Graphics2D g, int itemId, WidgetItem item)
	{
		NavState state = plugin.getState();
		if (!config.vision() || state.getStep() == null)
		{
			return;
		}
		for (Need need : state.getStep().getNeeds())
		{
			if (need.getItemId() == itemId)
			{
				Rectangle r = item.getCanvasBounds();
				g.setColor(config.targetColor());
				g.drawRect(r.x, r.y, r.width, r.height);
				return;
			}
		}
	}
}
