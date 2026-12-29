package com.dusknavigator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import com.dusknavigator.plan.QuestInfo;
import java.util.Collections;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.DBTableID;
import org.junit.Test;

public class QuestCatalogTest
{
	private final Client client = mock(Client.class);

	private void field(Quest quest, int column, int tuple, Object... values)
	{
		when(client.getDBTableField(quest.getId(), column, tuple)).thenReturn(values);
	}

	@Test
	public void readsRequirementsAndScalesRewards()
	{
		when(client.getDBTableField(anyInt(), anyInt(), anyInt())).thenReturn(new Object[0]);
		field(Quest.COOKS_ASSISTANT, DBTableID.Quest.COL_STAT_XP_AWARDED, 0, Skill.COOKING.ordinal());
		field(Quest.COOKS_ASSISTANT, DBTableID.Quest.COL_STAT_XP_AWARDED, 1, 3000);
		field(Quest.COOKS_ASSISTANT, DBTableID.Quest.COL_REQUIREMENT_QUESTS, 0, -1);
		field(Quest.COOKS_ASSISTANT, DBTableID.Quest.COL_STARTCOORD, 0, (3206 << 14) | 3214);
		field(Quest.LOST_CITY, DBTableID.Quest.COL_MEMBERS, 0, 1);
		field(Quest.LOST_CITY, DBTableID.Quest.COL_REQUIREMENT_STATS, 0, Skill.CRAFTING.ordinal(), Skill.WOODCUTTING.ordinal());
		field(Quest.LOST_CITY, DBTableID.Quest.COL_REQUIREMENT_STATS, 1, 31, 36);

		Map<Integer, QuestInfo> catalog = QuestCatalog.load(client);

		assertEquals(Quest.values().length, catalog.size());
		QuestInfo cook = catalog.get(Quest.COOKS_ASSISTANT.getId());
		assertEquals(Map.of(Skill.COOKING, 300), cook.getXpRewards());
		assertEquals(new WorldPoint(3206, 3214, 0), cook.getStart());
		assertEquals(Collections.emptyList(), cook.getQuests());
		QuestInfo lostCity = catalog.get(Quest.LOST_CITY.getId());
		assertTrue(lostCity.isMembers());
		assertNull(lostCity.getStart());
		assertEquals(Map.of(Skill.CRAFTING, 31, Skill.WOODCUTTING, 36), lostCity.getSkills());
	}
}
