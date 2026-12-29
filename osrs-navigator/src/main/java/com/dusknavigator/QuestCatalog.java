package com.dusknavigator;

import com.dusknavigator.plan.QuestInfo;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.DBTableID;

/** Reads quest requirements from the game's own quest table, so they stay current. */
@Slf4j
class QuestCatalog
{
	private static final int COOKS_ASSISTANT_XP = 300;

	private QuestCatalog()
	{
	}

	/** Must run on the client thread. */
	static Map<Integer, QuestInfo> load(Client client)
	{
		int scale = rewardScale(client);
		Map<Integer, QuestInfo> out = new LinkedHashMap<>();
		for (Quest quest : Quest.values())
		{
			// RuneLite's quest ids are the row ids of this table
			int row = quest.getId();
			try
			{
				Integer start = first(client, row, DBTableID.Quest.COL_STARTCOORD);
				List<Integer> needs = new ArrayList<>();
				for (Object id : column(client, row, DBTableID.Quest.COL_REQUIREMENT_QUESTS, 0))
				{
					// -1 is the table's "none"
					if ((Integer) id >= 0)
					{
						needs.add((Integer) id);
					}
				}
				out.put(row, QuestInfo.builder()
					.id(row)
					.name(quest.getName())
					.members(bool(client, row, DBTableID.Quest.COL_MEMBERS))
					.difficulty(number(client, row, DBTableID.Quest.COL_DIFFICULTY))
					.length(number(client, row, DBTableID.Quest.COL_LENGTH))
					.subquest(column(client, row, DBTableID.Quest.COL_PARENT_QUEST, 0).length > 0)
					.start(start == null || start <= 0 ? null : WorldPoint.fromCoord(start))
					.skills(stats(client, row, DBTableID.Quest.COL_REQUIREMENT_STATS, 1))
					.quests(needs)
					.questPoints(number(client, row, DBTableID.Quest.COL_REQUIREMENT_QUESTPOINTS))
					.combat(number(client, row, DBTableID.Quest.COL_REQUIREMENT_COMBAT))
					.xpRewards(scale == 0 ? Map.of() : stats(client, row, DBTableID.Quest.COL_STAT_XP_AWARDED, scale))
					.build());
			}
			catch (RuntimeException e)
			{
				log.warn("Could not read quest data for {}", quest.getName(), e);
			}
		}
		return out;
	}

	/**
	 * The game may store XP in tenths. Cook's Assistant is known to give 300,
	 * so it shows which. 0 means the value makes no sense: ignore rewards.
	 */
	private static int rewardScale(Client client)
	{
		try
		{
			int stored = stats(client, Quest.COOKS_ASSISTANT.getId(), DBTableID.Quest.COL_STAT_XP_AWARDED, 1)
				.getOrDefault(Skill.COOKING, 0);
			return stored == COOKS_ASSISTANT_XP ? 1 : stored == COOKS_ASSISTANT_XP * 10 ? 10 : 0;
		}
		catch (RuntimeException e)
		{
			log.warn("Could not read quest rewards", e);
			return 0;
		}
	}

	private static Map<Skill, Integer> stats(Client client, int row, int column, int divideBy)
	{
		Object[] ids = column(client, row, column, 0);
		Object[] values = column(client, row, column, 1);
		Map<Skill, Integer> out = new EnumMap<>(Skill.class);
		Skill[] skills = Skill.values();
		for (int i = 0; i < Math.min(ids.length, values.length); i++)
		{
			int id = (Integer) ids[i];
			if (id >= 0 && id < skills.length)
			{
				out.put(skills[id], (Integer) values[i] / divideBy);
			}
		}
		return out;
	}

	private static Object[] column(Client client, int row, int column, int tuple)
	{
		Object[] values = client.getDBTableField(row, column, tuple);
		return values == null ? new Object[0] : values;
	}

	private static Integer first(Client client, int row, int column)
	{
		Object[] values = column(client, row, column, 0);
		return values.length == 0 ? null : (Integer) values[0];
	}

	private static int number(Client client, int row, int column)
	{
		Integer value = first(client, row, column);
		return value == null ? 0 : Math.max(0, value);
	}

	private static boolean bool(Client client, int row, int column)
	{
		return number(client, row, column) == 1;
	}
}
