package com.dusknavigator;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Point;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/** Draws what the scanner sees: a box per thing, and a lock on the one to click. */
class VisionOverlay extends Overlay
{
	private static final Color PLATE = new Color(20, 16, 34, 200);
	private static final Color HOVER = new Color(120, 240, 160);
	private static final int SWEEP_MS = 3000;

	private final Client client;
	private final NavigatorPlugin plugin;
	private final NavigatorConfig config;

	@Inject
	VisionOverlay(Client client, NavigatorPlugin plugin, NavigatorConfig config)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		NavState state = plugin.getState();
		if (!config.vision() || !state.isLoggedIn())
		{
			return null;
		}
		g.setFont(FontManager.getRunescapeSmallFont());
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		if (config.sweep())
		{
			sweep(g);
		}

		List<Detection> found = state.getDetections();
		// draw far to near, so the target ends up on top
		for (int i = Math.min(found.size(), config.maxBoxes()) - 1; i >= 0; i--)
		{
			Detection d = found.get(i);
			if (i == 0 && d.isTarget())
			{
				lock(g, d);
			}
			else if (d.isTarget() || config.scanAll())
			{
				box(g, d, d.isTarget() ? config.targetColor() : config.scanColor());
			}
		}
		return null;
	}

	private void box(Graphics2D g, Detection d, Color color)
	{
		Shape shape = d.getOutline().get();
		if (shape == null)
		{
			return;
		}
		Rectangle r = shape.getBounds();
		corners(g, r, color, 1);
		label(g, r.x, r.y - 3, d.getKind() + " " + d.getName() + " " + d.getDistance() + "t", color);
	}

	private void lock(Graphics2D g, Detection d)
	{
		Shape shape = d.getOutline().get();
		if (shape == null)
		{
			return;
		}
		Point mouse = client.getMouseCanvasPosition();
		boolean onTarget = mouse != null && shape.contains(mouse.getX(), mouse.getY());
		Color color = onTarget ? HOVER : config.targetColor();

		g.setColor(alpha(color, 45));
		g.fill(shape);
		g.setStroke(new BasicStroke(1.5f));
		g.setColor(color);
		g.draw(shape);

		int pulse = (int) (3 + 3 * Math.sin(System.currentTimeMillis() / 200.0));
		Rectangle r = shape.getBounds();
		r.grow(5 + pulse, 5 + pulse);
		corners(g, r, color, 2);

		// a short crosshair tick on each side
		int cx = (int) r.getCenterX();
		int cy = (int) r.getCenterY();
		g.drawLine(cx, r.y - 8, cx, r.y);
		g.drawLine(cx, r.y + r.height, cx, r.y + r.height + 8);
		g.drawLine(r.x - 8, cy, r.x, cy);
		g.drawLine(r.x + r.width, cy, r.x + r.width + 8, cy);

		label(g, r.x, r.y - 11, "LOCK " + d.getName() + " " + d.getDistance() + "t", color);
		label(g, r.x, r.y + r.height + 22, onTarget ? "ON TARGET - CLICK" : "YOUR CLICK", color);
	}

	/** Corner brackets instead of a full rectangle, so the scene stays readable. */
	private static void corners(Graphics2D g, Rectangle r, Color color, int width)
	{
		int len = Math.max(4, Math.min(r.width, r.height) / 4);
		int x2 = r.x + r.width;
		int y2 = r.y + r.height;
		g.setColor(color);
		g.setStroke(new BasicStroke(width));
		g.drawLine(r.x, r.y, r.x + len, r.y);
		g.drawLine(r.x, r.y, r.x, r.y + len);
		g.drawLine(x2, r.y, x2 - len, r.y);
		g.drawLine(x2, r.y, x2, r.y + len);
		g.drawLine(r.x, y2, r.x + len, y2);
		g.drawLine(r.x, y2, r.x, y2 - len);
		g.drawLine(x2, y2, x2 - len, y2);
		g.drawLine(x2, y2, x2, y2 - len);
	}

	private static void label(Graphics2D g, int x, int y, String text, Color color)
	{
		FontMetrics fm = g.getFontMetrics();
		g.setColor(PLATE);
		g.fillRect(x, y - fm.getAscent(), fm.stringWidth(text) + 6, fm.getHeight());
		g.setColor(alpha(color, 255));
		g.drawString(text, x + 3, y);
	}

	private void sweep(Graphics2D g)
	{
		int width = client.getViewportWidth();
		int height = client.getViewportHeight();
		int left = client.getViewportXOffset();
		int y = client.getViewportYOffset() + (int) (System.currentTimeMillis() % SWEEP_MS * height / SWEEP_MS);
		Color color = config.scanColor();
		int tail = Math.min(40, y - client.getViewportYOffset());
		if (tail > 0)
		{
			g.setPaint(new GradientPaint(0, y - tail, alpha(color, 0), 0, y, alpha(color, 45)));
			g.fillRect(left, y - tail, width, tail);
		}
		g.setColor(alpha(color, 110));
		g.drawLine(left, y, left + width, y);
	}

	private static Color alpha(Color c, int alpha)
	{
		return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
	}
}
