package com.dusknavigator.ui;

import com.dusknavigator.guide.GuideStep;
import com.dusknavigator.plan.Goal;
import com.dusknavigator.plan.PlanStep;
import com.dusknavigator.plan.QuestInfo;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import net.runelite.api.Skill;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

/** Side panel: pick goals, see the plan, step back and forth. */
public class NavigatorPanel extends PluginPanel
{
	private static final Color ACCENT = new Color(196, 167, 255);
	private static final int SUGGESTIONS = 5;

	private final Consumer<Goal> add;
	private final Consumer<Goal> remove;
	private final IntConsumer move;
	private final JComboBox<QuestInfo> quests = new JComboBox<>();
	private final JPanel body = new JPanel();
	private Object shown;
	private Collection<QuestInfo> listed;

	public NavigatorPanel(Consumer<Goal> add, Consumer<Goal> remove, IntConsumer move)
	{
		this.add = add;
		this.remove = remove;
		this.move = move;

		add(heading("Add a goal"));
		quests.setPreferredSize(new Dimension(0, 26));
		quests.setRenderer(new DefaultListCellRenderer()
		{
			@Override
			public java.awt.Component getListCellRendererComponent(JList<?> list, Object value, int index,
				boolean selected, boolean focus)
			{
				Object text = value instanceof QuestInfo ? ((QuestInfo) value).getName() : "Log in to load quests";
				return super.getListCellRendererComponent(list, text, index, selected, focus);
			}
		});
		JButton addQuest = new JButton("Add quest");
		addQuest.addActionListener(e ->
		{
			QuestInfo quest = (QuestInfo) quests.getSelectedItem();
			if (quest != null)
			{
				add.accept(Goal.quest(quest.getId()));
			}
		});
		add(quests);
		add(addQuest);

		JComboBox<String> skills = new JComboBox<>();
		for (Skill skill : Skill.values())
		{
			skills.addItem(skill.getName());
		}
		JSpinner level = new JSpinner(new SpinnerNumberModel(40, 2, 99, 1));
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setOpaque(false);
		row.add(skills, BorderLayout.CENTER);
		row.add(level, BorderLayout.EAST);
		JButton addSkill = new JButton("Add skill level");
		addSkill.addActionListener(e ->
			add.accept(Goal.skill(Skill.values()[skills.getSelectedIndex()], (Integer) level.getValue())));
		add(row);
		add(addSkill);

		body.setLayout(new net.runelite.client.ui.DynamicGridLayout(0, 1, 0, 4));
		body.setOpaque(false);
		add(body);
		showLoggedOut();
	}

	public void showLoggedOut()
	{
		shown = null;
		body.removeAll();
		body.add(text("Log in to see your plan.", ColorScheme.LIGHT_GRAY_COLOR));
		refresh();
	}

	/** Called every game tick, so it only rebuilds when something changed. */
	public void update(List<PlanStep> plan, GuideStep step, int stepIndex, int stepCount, List<Goal> goals,
		Map<Integer, QuestInfo> catalog, List<QuestInfo> ready)
	{
		if (listed != catalog.values() && !catalog.isEmpty())
		{
			listed = catalog.values();
			quests.setModel(new DefaultComboBoxModel<>(catalog.values().stream()
				.sorted(java.util.Comparator.comparing(QuestInfo::getName)).toArray(QuestInfo[]::new)));
		}
		Object now = java.util.Arrays.asList(plan, step, stepIndex, stepCount, goals, ready);
		if (Objects.equals(shown, now))
		{
			return;
		}
		shown = now;
		body.removeAll();

		if (step != null)
		{
			body.add(heading(stepCount > 1 ? "Now (" + (stepIndex + 1) + " of " + stepCount + ")" : "Now"));
			body.add(text(step.getText(), Color.WHITE));
			if (stepCount > 1)
			{
				JPanel buttons = new JPanel(new GridLayout(1, 2, 4, 0));
				buttons.setOpaque(false);
				buttons.add(button("Back", () -> move.accept(-1)));
				buttons.add(button("Next", () -> move.accept(1)));
				body.add(buttons);
			}
		}

		body.add(heading("Goals"));
		if (goals.isEmpty())
		{
			body.add(text("No goals yet.", ColorScheme.LIGHT_GRAY_COLOR));
		}
		for (Goal goal : goals)
		{
			QuestInfo quest = catalog.get(goal.getQuestId());
			String name = !goal.isQuest() ? goal.getSkill().getName() + " to " + goal.getLevel()
				: quest == null ? "Unknown quest" : quest.getName();
			JPanel line = new JPanel(new BorderLayout(4, 0));
			line.setOpaque(false);
			line.add(text(name, Color.WHITE), BorderLayout.CENTER);
			line.add(button("x", () -> remove.accept(goal)), BorderLayout.EAST);
			body.add(line);
		}

		if (!plan.isEmpty())
		{
			body.add(heading("Plan (" + plan.size() + ")"));
			int n = 1;
			for (PlanStep s : plan)
			{
				String why = s.getReason() == null ? "" : "<br><font color='#9a9aa8'>for " + escape(s.getReason()) + "</font>";
				body.add(html(n + ". " + escape(s.title()) + why, n == 1 ? ACCENT : Color.WHITE));
				n++;
			}
		}

		body.add(heading("Ready to start"));
		for (QuestInfo quest : ready.stream().limit(SUGGESTIONS).collect(Collectors.toList()))
		{
			body.add(button(quest.getName(), () -> add.accept(Goal.quest(quest.getId()))));
		}
		refresh();
	}

	private void refresh()
	{
		body.revalidate();
		body.repaint();
	}

	private static JLabel heading(String text)
	{
		JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeBoldFont());
		label.setForeground(ACCENT);
		label.setBorder(BorderFactory.createEmptyBorder(8, 0, 2, 0));
		return label;
	}

	private static JLabel text(String text, Color color)
	{
		return html(escape(text), color);
	}

	private static JLabel html(String html, Color color)
	{
		JLabel label = new JLabel("<html><body style='width:150px'>" + html + "</body></html>");
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(color);
		return label;
	}

	private static JComponent button(String text, Runnable action)
	{
		JButton button = new JButton(text);
		button.setFont(FontManager.getRunescapeSmallFont());
		button.addActionListener(e -> action.run());
		return button;
	}

	private static String escape(String text)
	{
		return text.replace("&", "&amp;").replace("<", "&lt;");
	}
}
