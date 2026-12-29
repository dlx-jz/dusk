package com.dusknavigator;

import com.dusknavigator.guide.GuideStep;
import com.dusknavigator.guide.QuestGuide;
import com.dusknavigator.guide.QuestGuides;
import com.dusknavigator.guide.Training;
import com.dusknavigator.plan.Goal;
import com.dusknavigator.plan.PlanStep;
import com.dusknavigator.plan.Planner;
import com.dusknavigator.plan.PlayerSnapshot;
import com.dusknavigator.plan.QuestInfo;
import com.dusknavigator.ui.NavigatorPanel;
import com.google.inject.Provides;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.Experience;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.WorldType;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;

/** Reads the game and gives advice. It never clicks, types or changes menus. */
@PluginDescriptor(
	name = "Dusk Navigator",
	description = "Plans quests and skills, scans the scene and marks your next click",
	tags = {"quest", "skill", "planner", "overlay", "helper"}
)
public class NavigatorPlugin extends Plugin
{
	/** Every quest needs a script call, so check them all only now and then. */
	private static final int QUEST_REFRESH_TICKS = 25;
	private static final int IDLE_TICKS_BEFORE_ALERT = 3;
	private static final int UNDERGROUND_Y = 9000;
	private static final int UNDERGROUND_OFFSET = 6400;

	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;
	@Inject
	private ClientToolbar toolbar;
	@Inject
	private ConfigManager configManager;
	@Inject
	private Notifier notifier;
	@Inject
	private NavigatorConfig config;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private WorldMapPointManager mapPoints;
	@Inject
	private SceneScanner scanner;
	@Inject
	private VisionOverlay vision;
	@Inject
	private HudOverlay hud;
	@Inject
	private NeededItemOverlay itemOverlay;

	@Getter
	private volatile NavState state = NavState.EMPTY;

	private final Map<Integer, QuestState> questStates = new HashMap<>();
	/** Null until the first login. */
	private Map<Integer, QuestInfo> catalog;
	private NavigatorPanel panel;
	private NavigationButton button;
	private WorldMapPoint mapPoint;
	private WorldPoint arrow;
	private int ticks;
	private int questPoints;
	private int idleTicks;
	private boolean wasActive;
	/** Set by the panel's back and next buttons. Dropped when the stage changes. */
	private Integer manualStep;
	private Object stageKey;

	@Provides
	NavigatorConfig provideConfig(ConfigManager manager)
	{
		return manager.getConfig(NavigatorConfig.class);
	}

	@Override
	protected void startUp()
	{
		panel = new NavigatorPanel(this::addGoal, this::removeGoal, this::moveStep);
		button = NavigationButton.builder().tooltip("Dusk Navigator").icon(icon()).priority(6).panel(panel).build();
		toolbar.addNavigation(button);
		overlayManager.add(vision);
		overlayManager.add(hud);
		overlayManager.add(itemOverlay);
		ticks = 0;
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(vision);
		overlayManager.remove(hud);
		overlayManager.remove(itemOverlay);
		toolbar.removeNavigation(button);
		clientThread.invoke(() -> point(null));
		reset();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			point(null);
			reset();
			SwingUtilities.invokeLater(panel::showLoggedOut);
		}
	}

	private void reset()
	{
		state = NavState.EMPTY;
		questStates.clear();
		ticks = 0;
		idleTicks = 0;
		wasActive = false;
		manualStep = null;
		stageKey = null;
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (NavigatorConfig.GROUP.equals(event.getGroup()) && "pointers".equals(event.getKey()))
		{
			clientThread.invoke(() -> point(null));
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		Player me = client.getLocalPlayer();
		// skills and quests are not loaded on the first tick after login
		if (me == null || ++ticks < 3)
		{
			return;
		}
		if (catalog == null)
		{
			catalog = QuestCatalog.load(client);
		}

		List<Goal> goals = goals();
		int points = client.getVarpValue(VarPlayerID.QP);
		refreshQuests(questStates.isEmpty() || points != questPoints || ticks % QUEST_REFRESH_TICKS == 0, state.getPlan());
		questPoints = points;
		PlayerSnapshot player = snapshot();
		Planner planner = new Planner(catalog);
		List<PlanStep> plan = planner.plan(goals, player);

		NavState.NavStateBuilder next = NavState.builder().loggedIn(true).plan(plan).carried(carried())
			.activity(activity(me));
		PlanStep current = plan.isEmpty() ? null : plan.get(0);
		next.current(current);
		GuideStep step = current == null ? null : guide(current, planner, player, next);
		next.step(step);
		next.distance(distance(me, step));
		next.detections(config.vision() || config.hud()
			? scanner.scan(step, config.scanRadius()) : Collections.emptyList());
		state = next.build();

		point(config.pointers() && step != null ? reachable(step.getWhere(), me.getWorldLocation()) : null);
		alert(state);

		List<QuestInfo> ready = planner.available(player);
		NavState shown = state;
		SwingUtilities.invokeLater(() -> panel.update(shown.getPlan(), shown.getStep(), shown.getStepIndex(),
			shown.getStepCount(), goals, catalog, ready));
	}

	/** All quests now and then, and the ones in the plan every tick so progress shows at once. */
	private void refreshQuests(boolean all, List<PlanStep> plan)
	{
		if (all)
		{
			for (Quest quest : Quest.values())
			{
				questStates.put(quest.getId(), quest.getState(client));
			}
		}
		else if (!plan.isEmpty() && plan.get(0).getQuest() != null)
		{
			int id = plan.get(0).getQuest().getId();
			questStates.put(id, questById(id).getState(client));
		}
	}

	private PlayerSnapshot snapshot()
	{
		Map<Skill, Integer> xp = new EnumMap<>(Skill.class);
		for (Skill skill : Skill.values())
		{
			xp.put(skill, client.getSkillExperience(skill));
		}
		return PlayerSnapshot.builder()
			.xp(xp)
			.quests(new HashMap<>(questStates))
			.questPoints(client.getVarpValue(VarPlayerID.QP))
			.membersWorld(client.getWorldType().contains(WorldType.MEMBERS))
			.build();
	}

	private GuideStep guide(PlanStep current, Planner planner, PlayerSnapshot player, NavState.NavStateBuilder next)
	{
		switch (current.getKind())
		{
			case QUEST:
				return questStep(current.getQuest(), player, next);
			case TRAIN:
			{
				int xp = player.xp(current.getSkill());
				int target = Experience.getXpForLevel(current.getTarget());
				Training.Method method = Training.best(current.getSkill(), Experience.getLevelForXp(xp));
				String left = String.format("%,d XP left", target - xp);
				if (method == null)
				{
					next.progress(left);
					return GuideStep.anywhere("Train " + current.getSkill().getName()
						+ " your own way. There is no built-in spot for it yet");
				}
				int actions = method.actions(xp, target);
				next.progress(actions == 0 ? left : left + String.format(", about %,d actions", actions));
				return method.getStep();
			}
			case QUEST_POINTS:
			{
				next.progress(player.getQuestPoints() + " / " + current.getTarget() + " quest points");
				List<QuestInfo> ready = planner.available(player);
				return ready.isEmpty()
					? GuideStep.anywhere("No quest is ready on this world. Train skills or switch world")
					: questStep(ready.get(0), player, next);
			}
			default:
				next.progress("Combat " + Planner.combat(player.getXp()) + " / " + current.getTarget());
				return Training.best(Skill.ATTACK, 1).getStep();
		}
	}

	private GuideStep questStep(QuestInfo info, PlayerSnapshot player, NavState.NavStateBuilder next)
	{
		if (info.isMembers() && !player.isMembersWorld())
		{
			next.warning("Members quest: switch to a members world");
		}
		Quest quest = questById(info.getId());
		QuestGuide guide = QuestGuides.get(quest);
		if (guide == null)
		{
			boolean started = player.quest(info.getId()) == QuestState.IN_PROGRESS;
			String text = started
				? info.getName() + " is in progress. Follow your quest journal or the Quest Helper plugin"
				: "Go to the start of " + info.getName();
			return started || info.getStart() == null ? GuideStep.anywhere(text) : GuideStep.at(text, info.getStart());
		}

		int progress = client.getVarpValue(guide.getVarp());
		List<GuideStep> steps = guide.steps(progress);
		if (!steps.equals(stageKey))
		{
			stageKey = steps;
			manualStep = null;
		}
		Map<Integer, Integer> carried = carried();
		int index = manualStep != null
			? Math.max(0, Math.min(steps.size() - 1, manualStep))
			: QuestGuide.current(steps, id -> carried.getOrDefault(id, 0));
		next.stepIndex(index).stepCount(steps.size());
		return steps.get(index);
	}

	private static Quest questById(int id)
	{
		for (Quest quest : Quest.values())
		{
			if (quest.getId() == id)
			{
				return quest;
			}
		}
		throw new IllegalArgumentException("No quest " + id);
	}

	private Map<Integer, Integer> carried()
	{
		Map<Integer, Integer> out = new HashMap<>();
		for (int id : new int[]{InventoryID.INV, InventoryID.WORN})
		{
			ItemContainer container = client.getItemContainer(id);
			if (container != null)
			{
				for (Item item : container.getItems())
				{
					out.merge(item.getId(), item.getQuantity(), Integer::sum);
				}
			}
		}
		return out;
	}

	private static NavState.Activity activity(Player me)
	{
		if (me.getInteracting() != null && me.getInteracting().getCombatLevel() > 0)
		{
			return NavState.Activity.COMBAT;
		}
		if (me.getAnimation() != -1)
		{
			return NavState.Activity.BUSY;
		}
		return me.getPoseAnimation() == me.getIdlePoseAnimation() ? NavState.Activity.IDLE : NavState.Activity.MOVING;
	}

	private static int distance(Player me, GuideStep step)
	{
		WorldPoint here = me.getWorldLocation();
		WorldPoint where = step == null ? null : reachable(step.getWhere(), here);
		return where == null || where.getPlane() != here.getPlane() ? -1 : here.distanceTo2D(where);
	}

	/**
	 * Dungeons are stored 6400 tiles north of the ground above them. When the
	 * player and the destination are on different sides, aim at the matching
	 * spot on the player's side, where the ladder usually is.
	 */
	static WorldPoint reachable(WorldPoint where, WorldPoint here)
	{
		if (where == null)
		{
			return null;
		}
		boolean below = where.getY() >= UNDERGROUND_Y;
		if (below == here.getY() >= UNDERGROUND_Y)
		{
			return where;
		}
		return below ? new WorldPoint(where.getX(), where.getY() - UNDERGROUND_OFFSET, 0)
			: where.dy(UNDERGROUND_OFFSET);
	}

	/** Tells the player once when their character stops and a click is needed. */
	private void alert(NavState now)
	{
		if (now.getActivity() != NavState.Activity.IDLE)
		{
			wasActive = true;
			idleTicks = 0;
		}
		else if (wasActive && now.getStep() != null && ++idleTicks >= IDLE_TICKS_BEFORE_ALERT)
		{
			wasActive = false;
			notifier.notify(config.waiting(), "Your click is needed: " + now.getStep().getText());
		}
	}

	private void point(WorldPoint where)
	{
		if (where == null ? arrow == null : where.equals(arrow))
		{
			return;
		}
		if (mapPoint != null)
		{
			mapPoints.remove(mapPoint);
			mapPoint = null;
		}
		client.clearHintArrow();
		arrow = where;
		if (where != null)
		{
			client.setHintArrow(where);
			mapPoint = new WorldMapPoint(where, icon());
			mapPoint.setSnapToEdge(true);
			mapPoint.setJumpOnClick(true);
			mapPoint.setName("Dusk Navigator");
			mapPoints.add(mapPoint);
		}
	}

	private List<Goal> goals()
	{
		return Goal.loadAll(config.goals());
	}

	private void addGoal(Goal goal)
	{
		List<Goal> goals = goals();
		if (!goals.contains(goal))
		{
			goals.add(goal);
			save(goals);
		}
	}

	private void removeGoal(Goal goal)
	{
		save(goals().stream().filter(g -> !g.equals(goal)).collect(Collectors.toList()));
	}

	private void save(List<Goal> goals)
	{
		configManager.setConfiguration(NavigatorConfig.GROUP, NavigatorConfig.GOALS, Goal.saveAll(goals));
	}

	private void moveStep(int by)
	{
		clientThread.invoke(() ->
		{
			manualStep = state.getStepIndex() + by;
		});
	}

	static BufferedImage icon()
	{
		BufferedImage image = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setStroke(new BasicStroke(2));
		g.setColor(new Color(196, 167, 255));
		g.drawOval(3, 3, 13, 13);
		g.setColor(new Color(125, 220, 235));
		g.drawLine(10, 0, 10, 5);
		g.drawLine(10, 14, 10, 19);
		g.drawLine(0, 10, 5, 10);
		g.drawLine(14, 10, 19, 10);
		g.dispose();
		return image;
	}
}
