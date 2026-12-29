package com.dusknavigator;

import com.dusknavigator.guide.GuideStep;
import java.awt.Polygon;
import java.awt.Shape;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.TileObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;

/**
 * Lists the NPCs, objects and ground items near the player. Other players are
 * left out on purpose. It only reads: nothing here can click or send input.
 */
class SceneScanner
{
	private final Client client;

	@Inject
	SceneScanner(Client client)
	{
		this.client = client;
	}

	/** Targets first, then closest first. Must run on the client thread. */
	List<Detection> scan(@Nullable GuideStep step, int radius)
	{
		List<Detection> found = new ArrayList<>();
		Player me = client.getLocalPlayer();
		if (me == null)
		{
			return found;
		}
		// on a boat the player is in another world view; stick to the main one
		WorldView view = client.getTopLevelWorldView();
		WorldPoint here = me.getWorldLocation();

		for (NPC npc : view.npcs())
		{
			if (npc == null || npc.getWorldLocation().getPlane() != here.getPlane())
			{
				continue;
			}
			NPCComposition type = npc.getTransformedComposition();
			int distance = npc.getWorldLocation().distanceTo2D(here);
			if (type != null && named(npc.getName()) && distance <= radius && !npc.isDead())
			{
				found.add(detection(Detection.Kind.NPC, npc.getName(), distance, step, npc::getConvexHull));
			}
		}

		Tile[][] tiles = view.getScene().getTiles()[view.getPlane()];
		int cx = here.getX() - view.getBaseX();
		int cy = here.getY() - view.getBaseY();
		Set<Long> seen = new HashSet<>();
		for (int x = Math.max(0, cx - radius); x <= Math.min(tiles.length - 1, cx + radius); x++)
		{
			for (int y = Math.max(0, cy - radius); y <= Math.min(tiles[x].length - 1, cy + radius); y++)
			{
				Tile tile = tiles[x][y];
				if (tile == null)
				{
					continue;
				}
				for (GameObject object : tile.getGameObjects())
				{
					addObject(found, seen, object, step, here);
				}
				addObject(found, seen, tile.getWallObject(), step, here);
				addObject(found, seen, tile.getDecorativeObject(), step, here);
				addObject(found, seen, tile.getGroundObject(), step, here);
				addItems(found, tile, step, here);
			}
		}

		found.sort(Comparator.comparing((Detection d) -> !d.isTarget()).thenComparingInt(Detection::getDistance));
		return found;
	}

	private void addObject(List<Detection> found, Set<Long> seen, TileObject object, GuideStep step, WorldPoint here)
	{
		// big objects sit on several tiles, so check the hash
		if (object == null || !seen.add(object.getHash()))
		{
			return;
		}
		ObjectComposition type = client.getObjectDefinition(object.getId());
		if (type != null && type.getImpostorIds() != null)
		{
			type = type.getImpostor();
		}
		if (type == null || !named(type.getName()) || !hasAction(type.getActions()))
		{
			return;
		}
		int distance = object.getWorldLocation().distanceTo2D(here);
		found.add(detection(Detection.Kind.OBJ, type.getName(), distance, step, object::getClickbox));
	}

	private void addItems(List<Detection> found, Tile tile, GuideStep step, WorldPoint here)
	{
		List<TileItem> items = tile.getGroundItems();
		if (items == null)
		{
			return;
		}
		for (TileItem item : items)
		{
			String name = client.getItemDefinition(item.getId()).getName();
			if (named(name))
			{
				found.add(detection(Detection.Kind.ITEM, name, tile.getWorldLocation().distanceTo2D(here), step, () ->
				{
					Polygon poly = Perspective.getCanvasTilePoly(client, tile.getLocalLocation());
					return poly;
				}));
			}
		}
	}

	private static Detection detection(Detection.Kind kind, String name, int distance, GuideStep step,
		java.util.function.Supplier<Shape> outline)
	{
		return new Detection(kind, name, distance, step != null && step.matches(name), outline);
	}

	private static boolean named(String name)
	{
		return name != null && !name.isEmpty() && !name.equals("null");
	}

	private static boolean hasAction(String[] actions)
	{
		if (actions != null)
		{
			for (String action : actions)
			{
				if (action != null)
				{
					return true;
				}
			}
		}
		return false;
	}
}
