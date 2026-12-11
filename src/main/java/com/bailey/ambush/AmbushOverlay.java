package com.bailey.ambush;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.GeneralPath;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.geometry.Geometry;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;

class AmbushOverlay extends Overlay
{
	private final AmbushPlugin plugin;
	private final Client client;
	private final ModelOutlineRenderer outlineRenderer;

	AmbushOverlay(AmbushPlugin plugin, Client client, ModelOutlineRenderer outlineRenderer)
	{
		this.plugin = plugin;
		this.client = client;
		this.outlineRenderer = outlineRenderer;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		Player me = client.getLocalPlayer();
		WorldView world = client.getTopLevelWorldView();
		if (me == null || world == null)
		{
			return null;
		}
		if (plugin.showAreaLines())
		{
			drawAreaLines(graphics, me);
		}
		for (NPC npc : world.npcs())
		{
			if (!plugin.isThreat(npc) || plugin.isRevealed(npc))
			{
				continue;
			}
			if (plugin.toleranceActive())
			{
				if (plugin.toleranceFill())
				{
					Shape hull = npc.getConvexHull();
					if (hull != null)
					{
						Color c = plugin.toleranceColor();
						graphics.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 50));
						graphics.fill(hull);
					}
				}
				outlineRenderer.drawOutline(npc, plugin.toleranceWidth(), plugin.toleranceColor(), 0);
			}
			else if (plugin.isFlashing(npc))
			{
				outlineRenderer.drawOutline(npc, plugin.flashWidth(), plugin.flashColor(), 2);
			}
		}
		return null;
	}

	private void drawAreaLines(Graphics2D graphics, Player me)
	{
		Area area = new Area();
		for (WorldPoint center : plugin.safeCenters())
		{
			if (center == null || center.getPlane() != me.getWorldLocation().getPlane())
			{
				continue;
			}
			Polygon poly = new Polygon();
			poly.addPoint(center.getX() - 10, center.getY() - 10);
			poly.addPoint(center.getX() - 10, center.getY() + 11);
			poly.addPoint(center.getX() + 11, center.getY() + 11);
			poly.addPoint(center.getX() + 11, center.getY() - 10);
			area.add(new Area(poly));
		}
		if (area.isEmpty())
		{
			return;
		}
		GeneralPath path = new GeneralPath(area);
		path = Geometry.splitIntoSegments(path, 1);
		path = Geometry.filterPath(path, (p1, p2) ->
			cornerCanvas((int) p1[0], (int) p1[1]) != null
			&& cornerCanvas((int) p2[0], (int) p2[1]) != null);
		path = Geometry.transformPath(path, coords ->
		{
			Point p = cornerCanvas((int) coords[0], (int) coords[1]);
			coords[0] = p.getX();
			coords[1] = p.getY();
		});
		Color base = plugin.toleranceCounting() ? plugin.flashColor() : plugin.toleranceColor();
		graphics.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), 160));
		graphics.setStroke(new BasicStroke(1));
		graphics.draw(path);
	}

	private Point cornerCanvas(int x, int y)
	{
		LocalPoint lp = LocalPoint.fromWorld(client, x, y);
		if (lp == null)
		{
			return null;
		}
		LocalPoint corner = new LocalPoint(lp.getX() - Perspective.LOCAL_TILE_SIZE / 2, lp.getY() - Perspective.LOCAL_TILE_SIZE / 2);
		return Perspective.localToCanvas(client, corner, client.getPlane());
	}
}
