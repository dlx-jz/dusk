package com.dusknavigator.guide;

import static com.dusknavigator.guide.GuideStep.anywhere;
import static com.dusknavigator.guide.GuideStep.at;
import java.util.EnumMap;
import java.util.Map;
import net.runelite.api.Quest;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;

/** Click-by-click guides. Quests not listed here get directions to the start point. */
public final class QuestGuides
{
	private static final Map<Quest, QuestGuide> GUIDES = new EnumMap<>(Quest.class);

	private QuestGuides()
	{
	}

	/** Null when there is no detailed guide. */
	public static QuestGuide get(Quest quest)
	{
		return GUIDES.get(quest);
	}

	public static Map<Quest, QuestGuide> all()
	{
		return GUIDES;
	}

	static
	{
		GUIDES.put(Quest.COOKS_ASSISTANT, new QuestGuide(VarPlayerID.COOKQUEST)
			.stage(0, at("Talk to the Cook in Lumbridge Castle", 3206, 3214, 0).look("Cook"))
			.stage(1,
				at("Pick up an egg at the chicken farm", 3177, 3296, 0).look("Egg").until(ItemID.EGG, 1),
				at("Get a bucket (Lumbridge general store)", 3212, 3246, 0).look("Bucket", "Shop keeper", "Shop assistant")
					.until(ItemID.BUCKET_EMPTY, 1).until(ItemID.BUCKET_MILK, 1),
				at("Milk a dairy cow", 3254, 3272, 0).look("Dairy cow")
					.need("Bucket", ItemID.BUCKET_EMPTY, 1).until(ItemID.BUCKET_MILK, 1),
				at("Take the pot from the castle kitchen", 3209, 3214, 0).look("Pot")
					.until(ItemID.POT_EMPTY, 1).until(ItemID.POT_FLOUR, 1),
				at("Pick wheat, put it in the hopper upstairs, pull the lever, then fill the pot at the flour bin",
					3166, 3306, 0).look("Wheat", "Hopper", "Hopper controls", "Flour bin")
					.need("Pot", ItemID.POT_EMPTY, 1).until(ItemID.POT_FLOUR, 1),
				at("Give the ingredients to the Cook", 3206, 3214, 0).look("Cook")
					.need("Egg", ItemID.EGG, 1).need("Bucket of milk", ItemID.BUCKET_MILK, 1)
					.need("Pot of flour", ItemID.POT_FLOUR, 1)));

		GUIDES.put(Quest.SHEEP_SHEARER, new QuestGuide(VarPlayerID.SHEEP)
			.stage(0, at("Talk to Fred the Farmer", 3190, 3273, 0).look("Fred the Farmer"))
			.stage(1,
				at("Take the shears from Fred's house", 3192, 3272, 0).look("Shears")
					.until(ItemID.SHEARS, 1).until(ItemID.WOOL, 20).until(ItemID.BALL_OF_WOOL, 20),
				at("Shear sheep until you have 20 wool", 3201, 3268, 0).look("Sheep")
					.need("Shears", ItemID.SHEARS, 1).until(ItemID.WOOL, 20).until(ItemID.BALL_OF_WOOL, 1),
				at("Spin the wool on the castle's middle floor", 3209, 3213, 1).look("Spinning wheel")
					.need("Wool", ItemID.WOOL, 20).until(ItemID.BALL_OF_WOOL, 20),
				at("Give the balls of wool to Fred", 3190, 3273, 0).look("Fred the Farmer")
					.need("Ball of wool", ItemID.BALL_OF_WOOL, 20)));

		GUIDES.put(Quest.RUNE_MYSTERIES, new QuestGuide(VarPlayerID.RUNEMYSTERIES)
			.stage(0, at("Talk to Duke Horacio upstairs in Lumbridge Castle", 3210, 3220, 1).look("Duke Horacio"))
			.stage(1, at("Take the talisman to Sedridor in the Wizards' Tower basement", 3104, 9571, 0)
				.look("Archmage Sedridor", "Sedridor").need("Air talisman", ItemID.AIR_TALISMAN, 1))
			.stage(2, at("Talk to Sedridor again for the package", 3104, 9571, 0).look("Archmage Sedridor", "Sedridor"))
			.stage(3, at("Take the package to Aubury in south-east Varrock", 3253, 3401, 0).look("Aubury")
				.need("Research package", ItemID.RESEARCH_PACKAGE, 1))
			.stage(4, at("Talk to Aubury again for the notes", 3253, 3401, 0).look("Aubury"))
			.stage(5, at("Bring the notes back to Sedridor", 3104, 9571, 0).look("Archmage Sedridor", "Sedridor")
				.need("Research notes", ItemID.RESEARCH_NOTES, 1)));

		GUIDES.put(Quest.THE_RESTLESS_GHOST, new QuestGuide(VarPlayerID.PRIESTSTART)
			.stage(0, at("Talk to Father Aereck in Lumbridge church", 3243, 3206, 0).look("Father Aereck"))
			.stage(1, at("Talk to Father Urhney in Lumbridge Swamp", 3147, 3175, 0).look("Father Urhney"))
			.stage(2, at("Wear the amulet, open the graveyard coffin and talk to the ghost", 3250, 3193, 0)
				.look("Coffin", "Restless ghost").need("Ghostspeak amulet", ItemID.AMULET_OF_GHOSTSPEAK, 1))
			.stage(3, at("Search the altar in the Wizards' Tower basement. A skeleton will attack", 3120, 9566, 0)
				.look("Altar"))
			.stage(4, at("Use the skull on the open coffin", 3250, 3193, 0).look("Coffin")
				.need("Ghost's skull", ItemID.GHOSTSKULL, 1)));

		GUIDES.put(Quest.ROMEO__JULIET, new QuestGuide(VarPlayerID.RJQUEST)
			.stage(0, at("Talk to Romeo in Varrock Square", 3211, 3422, 0).look("Romeo"))
			.stage(10, at("Talk to Juliet upstairs, west of Varrock", 3158, 3427, 1).look("Juliet"))
			.stage(20, at("Give Juliet's message to Romeo", 3211, 3422, 0).look("Romeo")
				.need("Message", ItemID.JULIETMESSAGE, 1))
			.stage(30, at("Talk to Father Lawrence in the north-east church", 3254, 3483, 0).look("Father Lawrence"))
			.stage(40,
				at("Pick cadava berries south-east of Varrock", 3266, 3365, 0).look("Cadava bush")
					.until(ItemID.CADAVABERRIES, 1).until(ItemID.CADAVA, 1),
				at("Talk to the Apothecary", 3195, 3405, 0).look("Apothecary")
					.need("Cadava berries", ItemID.CADAVABERRIES, 1))
			.stage(50,
				at("Get the potion from the Apothecary", 3195, 3405, 0).look("Apothecary", "Cadava bush")
					.need("Cadava berries", ItemID.CADAVABERRIES, 1).until(ItemID.CADAVA, 1),
				at("Give the cadava potion to Juliet", 3158, 3427, 1).look("Juliet")
					.need("Cadava potion", ItemID.CADAVA, 1))
			.stage(60, at("Talk to Romeo to finish", 3211, 3422, 0).look("Romeo")));

		GuideStep doric = at("Give the clay and ore to Doric", 2951, 3451, 0).look("Doric")
			.need("Clay", ItemID.CLAY, 6).need("Copper ore", ItemID.COPPER_ORE, 4).need("Iron ore", ItemID.IRON_ORE, 2);
		GUIDES.put(Quest.DORICS_QUEST, new QuestGuide(VarPlayerID.DORICQUEST)
			.stage(0, at("Talk to Doric, north of Falador", 2951, 3451, 0).look("Doric"))
			.stage(1,
				at("Mine 6 clay at Rimmington (or buy it)", 2977, 3240, 0).look("Clay rocks").until(ItemID.CLAY, 6),
				at("Mine 4 copper ore", 2977, 3240, 0).look("Copper rocks").until(ItemID.COPPER_ORE, 4),
				at("Mine 2 iron ore (needs 15 Mining, or buy it)", 2977, 3240, 0).look("Iron rocks")
					.until(ItemID.IRON_ORE, 2),
				doric));

		GUIDES.put(Quest.IMP_CATCHER, new QuestGuide(VarPlayerID.IMP)
			.stage(0, at("Talk to Wizard Mizgog at the top of the Wizards' Tower", 3103, 3163, 2).look("Wizard Mizgog"))
			.stage(1,
				anywhere("Kill imps for a red bead (or buy one)").look("Imp").until(ItemID.RED_BEAD, 1),
				anywhere("Kill imps for a yellow bead (or buy one)").look("Imp").until(ItemID.YELLOW_BEAD, 1),
				anywhere("Kill imps for a black bead (or buy one)").look("Imp").until(ItemID.BLACK_BEAD, 1),
				anywhere("Kill imps for a white bead (or buy one)").look("Imp").until(ItemID.WHITE_BEAD, 1),
				at("Give the four beads to Wizard Mizgog", 3103, 3163, 2).look("Wizard Mizgog")
					.need("Red bead", ItemID.RED_BEAD, 1).need("Yellow bead", ItemID.YELLOW_BEAD, 1)
					.need("Black bead", ItemID.BLACK_BEAD, 1).need("White bead", ItemID.WHITE_BEAD, 1)));

		GUIDES.put(Quest.WITCHS_POTION, new QuestGuide(VarPlayerID.HETTY)
			.stage(0, at("Talk to Hetty in Rimmington", 2968, 3205, 0).look("Hetty"))
			.stage(1,
				at("Pick an onion north of Hetty's house", 2952, 3251, 0).look("Onion").until(ItemID.ONION, 1),
				at("Kill a rat for its tail", 2956, 3204, 0).look("Rat").until(ItemID.RATS_TAIL, 1),
				at("Buy an eye of newt from Betty in Port Sarim", 3014, 3258, 0).look("Betty")
					.until(ItemID.EYE_OF_NEWT, 1),
				anywhere("Cook meat, then cook it again to burn it").look("Range", "Fire").until(ItemID.BURNT_MEAT, 1),
				at("Give the ingredients to Hetty", 2968, 3205, 0).look("Hetty")
					.need("Onion", ItemID.ONION, 1).need("Rat's tail", ItemID.RATS_TAIL, 1)
					.need("Eye of newt", ItemID.EYE_OF_NEWT, 1).need("Burnt meat", ItemID.BURNT_MEAT, 1))
			.stage(2, at("Drink from the cauldron", 2967, 3205, 0).look("Cauldron")));

		GUIDES.put(Quest.VAMPYRE_SLAYER, new QuestGuide(VarPlayerID.VAMPIRE)
			.stage(0, at("Talk to Morgan in Draynor Village", 3098, 3268, 0).look("Morgan"))
			.stage(1,
				at("Search the cupboard upstairs in Morgan's house for garlic", 3096, 3270, 1).look("Cupboard")
					.until(ItemID.GARLIC, 1),
				at("Buy a beer at the Blue Moon Inn, then talk to Dr Harlow there", 3222, 3399, 0)
					.look("Dr Harlow", "Bartender").need("Beer", ItemID.BEER, 1))
			.stage(2,
				at("Get a stake from Dr Harlow (he wants a beer)", 3222, 3399, 0).look("Dr Harlow", "Bartender")
					.until(ItemID.STAKE, 1),
				at("Get a hammer from a general store", 3212, 3246, 0).look("Hammer", "Shop keeper", "Shop assistant")
					.until(ItemID.HAMMER, 1),
				at("Open the coffin in Draynor Manor's basement and kill Count Draynor. Bring food", 3077, 9770, 0)
					.look("Coffin", "Count Draynor").need("Stake", ItemID.STAKE, 1)
					.need("Hammer", ItemID.HAMMER, 1).need("Garlic", ItemID.GARLIC, 1)));
	}
}
