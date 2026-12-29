package com.dusknavigator;

import static org.junit.Assert.assertNotEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import com.dusknavigator.guide.GuideStep;
import com.dusknavigator.guide.QuestGuides;
import com.dusknavigator.plan.PlanStep;
import com.dusknavigator.plan.QuestInfo;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import javax.imageio.ImageIO;
import net.runelite.api.Client;
import net.runelite.api.Point;
import net.runelite.api.Quest;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

/** Draws the real overlays over a made-up scene and saves build/preview.png. */
public class OverlayRenderTest
{
	private static final int W = 760;
	private static final int H = 480;

	private static Detection seen(Detection.Kind kind, String name, int distance, Rectangle box)
	{
		return new Detection(kind, name, distance, false, () -> box);
	}

	@Test
	public void drawsTargetAndReadout() throws Exception
	{
		GuideStep step = QuestGuides.get(Quest.COOKS_ASSISTANT).steps(1).get(5);
		Rectangle cook = new Rectangle(430, 175, 52, 100);
		Rectangle range = new Rectangle(600, 150, 90, 70);
		Rectangle rat = new Rectangle(330, 370, 44, 26);
		Rectangle pot = new Rectangle(540, 330, 40, 24);
		QuestInfo quest = QuestInfo.builder().id(17).name("Cook's Assistant").build();
		NavState state = NavState.builder()
			.loggedIn(true)
			.current(new PlanStep(PlanStep.Kind.QUEST, quest, null, 0, null))
			.step(step).stepIndex(5).stepCount(6).distance(4)
			.carried(Map.of(ItemID.EGG, 1, ItemID.BUCKET_MILK, 1))
			.detections(Arrays.asList(
				new Detection(Detection.Kind.NPC, "Cook", 4, true, () -> cook),
				seen(Detection.Kind.ITEM, "Pot", 3, pot),
				seen(Detection.Kind.NPC, "Rat", 5, rat),
				seen(Detection.Kind.OBJ, "Cooking range", 6, range),
				seen(Detection.Kind.OBJ, "Off screen", 9, null)))
			.build();

		NavigatorPlugin plugin = mock(NavigatorPlugin.class);
		when(plugin.getState()).thenReturn(state);
		Client client = mock(Client.class);
		when(client.getViewportWidth()).thenReturn(W);
		when(client.getViewportHeight()).thenReturn(H);
		when(client.getMouseCanvasPosition()).thenReturn(new Point(0, 0));
		NavigatorConfig config = new NavigatorConfig()
		{
		};

		BufferedImage image = new BufferedImage(W * 2, H * 2, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.scale(2, 2);
		g.setPaint(new GradientPaint(0, 0, new Color(60, 58, 66), 0, H, new Color(38, 36, 44)));
		g.fillRect(0, 0, W, H);
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		for (Rectangle r : Arrays.asList(cook, range, rat, pot))
		{
			g.setColor(new Color(105, 100, 112));
			g.fillRoundRect(r.x + 6, r.y + 6, r.width - 12, r.height - 12, 14, 14);
		}
		int before = image.getRGB(cook.x * 2 + 40, cook.y * 2 + 40);

		new VisionOverlay(client, plugin, config).render(g);
		g.setClip(null);
		g.translate(10, 10);
		HudOverlay hud = new HudOverlay(plugin, config);
		// the first pass only measures the panel
		hud.render((Graphics2D) new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB).getGraphics());
		hud.render(g);
		g.dispose();

		assertNotEquals("target is tinted", before, image.getRGB(cook.x * 2 + 40, cook.y * 2 + 40));
		File out = new File("build/preview.png");
		out.getParentFile().mkdirs();
		ImageIO.write(image, "png", out);
	}

	@Test
	public void drawsWithoutAGoal()
	{
		NavigatorPlugin plugin = mock(NavigatorPlugin.class);
		when(plugin.getState()).thenReturn(NavState.builder().loggedIn(true).detections(Collections.emptyList()).build());
		NavigatorConfig config = new NavigatorConfig()
		{
		};
		Graphics2D g = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB).createGraphics();
		new VisionOverlay(mock(Client.class), plugin, config).render(g);
		new HudOverlay(plugin, config).render(g);
	}
}
