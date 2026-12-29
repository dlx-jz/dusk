package com.dusknavigator;

import com.dusknavigator.guide.Need;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/** The "thinking out loud" panel: goal, what was found, and what comes next. */
class HudOverlay extends OverlayPanel
{
	private static final Color GOOD = new Color(120, 240, 160);
	private static final Color BAD = new Color(255, 130, 130);
	private static final Color DIM = new Color(165, 165, 180);

	private final NavigatorPlugin plugin;
	private final NavigatorConfig config;

	@Inject
	HudOverlay(NavigatorPlugin plugin, NavigatorConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		NavState s = plugin.getState();
		if (!config.hud() || !s.isLoggedIn())
		{
			return null;
		}
		panelComponent.setPreferredSize(new Dimension(210, 0));
		panelComponent.getChildren().add(TitleComponent.builder().text("DUSK NAVIGATOR").color(config.targetColor()).build());
		if (s.getCurrent() == null)
		{
			line("GOAL", "none", DIM);
			text("Pick a goal in the side panel.", Color.WHITE);
			return super.render(g);
		}

		line("GOAL", s.getCurrent().title(), Color.WHITE);
		if (s.getProgress() != null)
		{
			text(s.getProgress(), DIM);
		}
		long npcs = count(s, Detection.Kind.NPC);
		long objects = count(s, Detection.Kind.OBJ);
		line("SCAN", npcs + " npc / " + objects + " obj / " + count(s, Detection.Kind.ITEM) + " item", DIM);

		Detection target = s.target();
		boolean looking = !s.getStep().getTargets().isEmpty();
		line("MATCH", target != null ? target.getName() + " " + target.getDistance() + "t" : looking ? "not in range" : "-",
			target != null ? GOOD : DIM);
		if (s.getStep().getWhere() != null)
		{
			line("RANGE", s.getDistance() < 0 ? "other floor" : s.getDistance() + " tiles", DIM);
		}
		line("STATE", s.getActivity().label, s.getActivity() == NavState.Activity.IDLE ? config.targetColor() : GOOD);

		String count = s.getStepCount() > 1 ? "NEXT " + (s.getStepIndex() + 1) + "/" + s.getStepCount() + ": " : "NEXT: ";
		text(count + s.getStep().getText(), Color.WHITE);
		for (Need need : s.getStep().getNeeds())
		{
			int has = s.has(need);
			line("  " + need.getName(), has + "/" + need.getQuantity(), has >= need.getQuantity() ? GOOD : BAD);
		}
		if (s.getWarning() != null)
		{
			text(s.getWarning(), BAD);
		}
		return super.render(g);
	}

	private static long count(NavState s, Detection.Kind kind)
	{
		return s.getDetections().stream().filter(d -> d.getKind() == kind).count();
	}

	private void line(String left, String right, Color color)
	{
		panelComponent.getChildren().add(LineComponent.builder()
			.left(left).leftColor(DIM).right(right).rightColor(color).build());
	}

	private void text(String text, Color color)
	{
		panelComponent.getChildren().add(LineComponent.builder().left(text).leftColor(color).build());
	}
}
