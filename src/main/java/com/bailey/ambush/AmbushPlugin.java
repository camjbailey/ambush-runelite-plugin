package com.bailey.ambush;

import com.google.inject.Provides;
import java.awt.Color;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.Hitsplat;
import net.runelite.api.HitsplatID;
import net.runelite.api.Menu;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Renderable;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.RenderCallback;
import net.runelite.client.callback.RenderCallbackManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@PluginDescriptor(
	name = "Ambush",
	description = "Aggressive NPCs are invisible until they land a hit on you",
	tags = {"npc", "combat", "hide", "aggressive"}
)
public class AmbushPlugin extends Plugin
{
	private static final Logger log = LoggerFactory.getLogger(AmbushPlugin.class);

	private static final int SAFE_RADIUS = 10;
	private static final long TOLERANCE_SECONDS = 600;
	private static final int REVEAL_TICKS = 7;

	@Inject
	private Client client;

	@Inject
	private RenderCallbackManager callbackManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ModelOutlineRenderer outlineRenderer;

	@Inject
	private AmbushConfig config;

	@Inject
	private ConfigManager configManager;

	private AmbushOverlay overlay;

	private final BitSet aggressiveIds = loadAggressiveIds();
	private final Map<Integer, Integer> revealedUntil = new ConcurrentHashMap<>();
	private final Map<Integer, Integer> flashingUntil = new ConcurrentHashMap<>();

	private volatile int minLevel;
	private volatile int maxLevel;
	private volatile boolean wildernessExempt;
	private volatile boolean hideOthersOpponents;
	private volatile boolean toleranceFade;
	private volatile boolean showNpcFights;
	private volatile Color toleranceColor;
	private volatile int toleranceWidth;
	private volatile boolean toleranceFill;
	private volatile Color flashColor;
	private volatile int flashWidth;
	private volatile boolean showAreaLines;

	private volatile int currentTick;
	private volatile int myLevel;
	private volatile boolean inWildy;
	private volatile boolean toleranceOn;
	private volatile NPC follower;

	private final WorldPoint[] safeCenters = new WorldPoint[2];
	private Instant toleranceEnd;
	private WorldPoint lastLocation;
	private WorldPoint previousUnknownCenter;
	private boolean loggingIn;

	private final RenderCallback renderCallback = new RenderCallback()
	{
		@Override
		public boolean addEntity(Renderable renderable, boolean ui)
		{
			return !(renderable instanceof NPC) || !isHidden((NPC) renderable);
		}
	};

	@Provides
	AmbushConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(AmbushConfig.class);
	}

	@Override
	protected void startUp()
	{
		loadConfig();
		callbackManager.register(renderCallback);
		overlay = new AmbushOverlay(this, client, outlineRenderer);
		overlayManager.add(overlay);
	}

	@Override
	protected void shutDown()
	{
		callbackManager.unregister(renderCallback);
		overlayManager.remove(overlay);
		if (lastLocation != null)
		{
			saveTolerance();
		}
		reset();
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (event.getGroup().equals("ambush"))
		{
			loadConfig();
		}
	}

	@Subscribe
	public void onHitsplatApplied(HitsplatApplied event)
	{
		if (!isHit(event.getHitsplat()))
		{
			return;
		}
		Player me = client.getLocalPlayer();
		if (me == null)
		{
			return;
		}
		Actor actor = event.getActor();
		if (actor == me)
		{
			WorldView world = client.getTopLevelWorldView();
			if (world != null)
			{
				for (NPC npc : world.npcs())
				{
					if (npc.getInteracting() == me && isThreat(npc))
					{
						reveal(npc);
					}
				}
			}
			Actor mine = me.getInteracting();
			if (mine instanceof NPC && isThreat((NPC) mine))
			{
				reveal((NPC) mine);
			}
		}
		else if (actor instanceof NPC)
		{
			NPC npc = (NPC) actor;
			Actor target = npc.getInteracting();
			if (isThreat(npc) && (isMine(npc, me)
				|| (!hideOthersOpponents && (target instanceof Player
				|| (showNpcFights && target instanceof NPC)))))
			{
				reveal(npc);
			}
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		int index = event.getNpc().getIndex();
		revealedUntil.remove(index);
		flashingUntil.remove(index);
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		switch (event.getGameState())
		{
			case LOGGING_IN:
			case HOPPING:
				loggingIn = true;
				break;
			case LOGGED_IN:
				if (loggingIn)
				{
					loggingIn = false;
					Player me = client.getLocalPlayer();
					if (me != null && me.getWorldLocation() != null)
					{
						loadTolerance(me.getWorldLocation());
					}
				}
				break;
			case LOGIN_SCREEN:
				if (lastLocation != null)
				{
					saveTolerance();
				}
				safeCenters[0] = null;
				safeCenters[1] = null;
				lastLocation = null;
				toleranceEnd = null;
				previousUnknownCenter = null;
				reset();
				break;
			default:
				break;
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		Player me = client.getLocalPlayer();
		if (me == null || me.getWorldLocation() == null)
		{
			return;
		}
		currentTick = client.getTickCount();
		myLevel = me.getCombatLevel();
		inWildy = client.getVarbitValue(VarbitID.INSIDE_WILDERNESS) == 1;
		follower = client.getFollower();

		WorldPoint here = me.getWorldLocation();
		if (lastLocation != null && safeCenters[1] == null
			&& here.distanceTo2D(lastLocation) > SAFE_RADIUS * 4)
		{
			safeCenters[0] = null;
			safeCenters[1] = here;
			toleranceEnd = Instant.now().plusSeconds(TOLERANCE_SECONDS);
			flashingUntil.clear();
			previousUnknownCenter = lastLocation;
		}

		if (safeCenters[0] == null && previousUnknownCenter != null
			&& previousUnknownCenter.distanceTo2D(here) <= SAFE_RADIUS * 2)
		{
			safeCenters[1] = null;
			toleranceEnd = null;
			flashingUntil.clear();
		}

		if (safeCenters[1] != null && !withinSafe(here))
		{
			safeCenters[0] = safeCenters[1];
			safeCenters[1] = here;
			toleranceEnd = Instant.now().plusSeconds(TOLERANCE_SECONDS);
			previousUnknownCenter = null;
		}
		lastLocation = here;

		boolean tolerant = toleranceFade && toleranceEnd != null
			&& !Instant.now().isBefore(toleranceEnd)
			&& withinSafe(here)
			&& !(inWildy && wildernessExempt);
		if (toleranceOn && !tolerant)
		{
			flashToleranceMobs();
		}
		toleranceOn = tolerant;

		Iterator<Map.Entry<Integer, Integer>> it = revealedUntil.entrySet().iterator();
		while (it.hasNext())
		{
			Map.Entry<Integer, Integer> e = it.next();
			if (currentTick > e.getValue())
			{
				it.remove();
				if (!toleranceActive())
				{
					flashingUntil.put(e.getKey(), currentTick + 1);
				}
			}
		}
		flashingUntil.values().removeIf(until -> until < currentTick);
	}

	@Subscribe
	public void onPostMenuSort(PostMenuSort event)
	{
		if (client.isMenuOpen())
		{
			return;
		}
		Menu menu = client.getMenu();
		MenuEntry[] entries = menu.getMenuEntries();
		for (MenuEntry e : entries)
		{
			if (e.getNpc() != null && isHidden(e.getNpc()))
			{
				menu.setMenuEntries(Arrays.stream(entries)
					.filter(x -> x.getNpc() == null || !isHidden(x.getNpc()))
					.toArray(MenuEntry[]::new));
				return;
			}
		}
	}

	boolean isHidden(NPC npc)
	{
		return isThreat(npc) && !isRevealed(npc) && !toleranceActive();
	}

	boolean isThreat(NPC npc)
	{
		if (myLevel == 0 || npc == follower || !aggressiveIds.get(npc.getId()))
		{
			return false;
		}
		int level = npc.getCombatLevel();
		if (level <= 0)
		{
			return minLevel == 0;
		}
		if ((minLevel > 0 && level < minLevel) || (maxLevel > 0 && level > maxLevel))
		{
			return false;
		}
		return (inWildy && wildernessExempt) || myLevel <= level * 2;
	}

	boolean toleranceActive()
	{
		return toleranceOn;
	}

	private boolean withinSafe(WorldPoint p)
	{
		for (WorldPoint center : safeCenters)
		{
			if (center != null && center.getPlane() == p.getPlane()
				&& center.distanceTo2D(p) <= SAFE_RADIUS)
			{
				return true;
			}
		}
		return false;
	}

	private void saveTolerance()
	{
		if (safeCenters[1] == null || lastLocation == null || toleranceEnd == null)
		{
			configManager.unsetRSProfileConfiguration("ambush", "aggCenter1");
			configManager.unsetRSProfileConfiguration("ambush", "aggCenter2");
			configManager.unsetRSProfileConfiguration("ambush", "aggLocation");
			configManager.unsetRSProfileConfiguration("ambush", "aggDuration");
			return;
		}
		configManager.setRSProfileConfiguration("ambush", "aggCenter1", safeCenters[0]);
		configManager.setRSProfileConfiguration("ambush", "aggCenter2", safeCenters[1]);
		configManager.setRSProfileConfiguration("ambush", "aggLocation", lastLocation);
		configManager.setRSProfileConfiguration("ambush", "aggDuration", Duration.between(Instant.now(), toleranceEnd));
	}

	private void loadTolerance(WorldPoint here)
	{
		WorldPoint c1 = configManager.getRSProfileConfiguration("ambush", "aggCenter1", WorldPoint.class);
		WorldPoint c2 = configManager.getRSProfileConfiguration("ambush", "aggCenter2", WorldPoint.class);
		WorldPoint loc = configManager.getRSProfileConfiguration("ambush", "aggLocation", WorldPoint.class);
		Duration left = configManager.getRSProfileConfiguration("ambush", "aggDuration", Duration.class);
		configManager.unsetRSProfileConfiguration("ambush", "aggCenter1");
		configManager.unsetRSProfileConfiguration("ambush", "aggCenter2");
		configManager.unsetRSProfileConfiguration("ambush", "aggLocation");
		configManager.unsetRSProfileConfiguration("ambush", "aggDuration");

		if (loc == null || here.distanceTo(loc) != 0 || c2 == null)
		{
			safeCenters[0] = null;
			safeCenters[1] = here;
			toleranceEnd = Instant.now().plusSeconds(TOLERANCE_SECONDS);
		}
		else
		{
			safeCenters[0] = c1;
			safeCenters[1] = c2;
			toleranceEnd = left != null ? Instant.now().plus(left) : null;
		}
		previousUnknownCenter = null;
		lastLocation = here;
	}

	boolean isFlashing(NPC npc)
	{
		Integer until = flashingUntil.get(npc.getIndex());
		return until != null && until >= currentTick;
	}

	private void flashToleranceMobs()
	{
		WorldView world = client.getTopLevelWorldView();
		if (world == null)
		{
			return;
		}
		for (NPC npc : world.npcs())
		{
			if (isThreat(npc) && !isRevealed(npc))
			{
				flashingUntil.put(npc.getIndex(), currentTick + 1);
			}
		}
	}

	private boolean isMine(NPC npc, Player me)
	{
		Actor target = npc.getInteracting();
		return target == me
			|| (target != null && target == client.getFollower())
			|| me.getInteracting() == npc;
	}

	boolean isRevealed(NPC npc)
	{
		Integer until = revealedUntil.get(npc.getIndex());
		return until != null && until > currentTick;
	}

	private void reveal(NPC npc)
	{
		revealedUntil.put(npc.getIndex(), client.getTickCount() + REVEAL_TICKS);
		flashingUntil.remove(npc.getIndex());
	}

	private boolean isHit(Hitsplat hitsplat)
	{
		switch (hitsplat.getHitsplatType())
		{
			case HitsplatID.HEAL:
			case HitsplatID.POISON:
			case HitsplatID.VENOM:
			case HitsplatID.DISEASE:
			case HitsplatID.DISEASE_BLOCKED:
			case HitsplatID.CORRUPTION:
			case HitsplatID.PRAYER_DRAIN:
			case HitsplatID.SANITY_DRAIN:
			case HitsplatID.SANITY_RESTORE:
			case HitsplatID.CYAN_UP:
			case HitsplatID.CYAN_DOWN:
				return false;
			default:
				return true;
		}
	}

	private void loadConfig()
	{
		minLevel = config.minLevel();
		maxLevel = config.maxLevel();
		wildernessExempt = config.wildernessExempt();
		hideOthersOpponents = config.hideOthersOpponents();
		toleranceFade = config.toleranceFade();
		showNpcFights = config.showNpcFights();
		toleranceColor = config.toleranceColor();
		toleranceWidth = config.toleranceWidth();
		toleranceFill = config.toleranceFill();
		flashColor = config.flashColor();
		flashWidth = config.flashWidth();
		showAreaLines = config.showAreaLines();
	}

	boolean showAreaLines()
	{
		return showAreaLines;
	}

	WorldPoint[] safeCenters()
	{
		return safeCenters;
	}

	boolean toleranceCounting()
	{
		return toleranceEnd != null && Instant.now().isBefore(toleranceEnd);
	}

	Color toleranceColor()
	{
		return toleranceColor;
	}

	int toleranceWidth()
	{
		return toleranceWidth;
	}

	boolean toleranceFill()
	{
		return toleranceFill;
	}

	Color flashColor()
	{
		return flashColor;
	}

	int flashWidth()
	{
		return flashWidth;
	}

	private void reset()
	{
		revealedUntil.clear();
		flashingUntil.clear();
		toleranceOn = false;
		myLevel = 0;
		inWildy = false;
		follower = null;
	}

	private static BitSet loadAggressiveIds()
	{
		BitSet ids = new BitSet();
		try (BufferedReader in = new BufferedReader(new InputStreamReader(
			AmbushPlugin.class.getResourceAsStream("/aggressive-ids.txt"), StandardCharsets.UTF_8)))
		{
			String line;
			while ((line = in.readLine()) != null)
			{
				line = line.trim();
				if (line.isEmpty() || line.charAt(0) == '#')
				{
					continue;
				}
				try
				{
					int id = Integer.parseInt(line);
					if (id >= 0 && id < 100_000)
					{
						ids.set(id);
					}
				}
				catch (RuntimeException ignored)
				{
				}
			}
		}
		catch (Exception e)
		{
			log.warn("Could not load aggressive-ids.txt - nothing will be hidden", e);
		}
		return ids;
	}
}
