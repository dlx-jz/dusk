package dev.duskbot.scape2009;

import core.game.component.Component;
import core.game.node.entity.player.Player;
import core.game.node.entity.player.link.InterfaceManager;
import core.net.packet.in.Packet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A conversation or "make" window, and where the server put its lines and buttons. */
class Menu
{
	private static final int LEVEL_UP_BOX = 740;
	private static final int SPINNING = 459;
	/** What a client sends for "Spin all". */
	private static final int SPIN_ALL_OPCODE = 124;
	private static final int SPIN_WOOL_BUTTON = 19;

	/** Click-to-continue pages are not in here. The buttons in "make" windows are the ones for the most items. */
	private static final Map<Integer, Menu> KNOWN = Map.ofEntries(
		Map.entry(228, new Menu(2, 2, 1, 2, 1)),
		Map.entry(230, new Menu(3, 2, 1, 2, 1)),
		Map.entry(232, new Menu(4, 2, 1, 2, 1)),
		Map.entry(234, new Menu(5, 2, 1, 2, 1)),
		Map.entry(307, new Menu(1, 6, 1, 3, 1)),
		Map.entry(309, new Menu(1, 6, 1, 3, 1)),
		Map.entry(303, new Menu(2, 7, 1, 5, 4)),
		Map.entry(304, new Menu(3, 8, 4, 6, 4)),
		Map.entry(305, new Menu(4, 9, 4, 7, 4)),
		Map.entry(306, new Menu(5, 10, 4, 8, 4)));
	private static final Menu CONTINUE = new Menu(0, 0, 0, 1, 1);
	private static final Menu SPIN = new Menu(1, 0, 0, SPIN_WOOL_BUTTON, 1);

	private final int lines;
	private final int firstText;
	private final int textStep;
	private final int firstButton;
	private final int buttonStep;

	private Menu(int lines, int firstText, int textStep, int firstButton, int buttonStep)
	{
		this.lines = lines;
		this.firstText = firstText;
		this.textStep = textStep;
		this.firstButton = firstButton;
		this.buttonStep = buttonStep;
	}

	/** Null when there is only the normal chat. */
	static Component box(Player player)
	{
		Component box = player.getInterfaceManager().getChatbox();
		return box == null || box.getId() == InterfaceManager.DEFAULT_CHATBOX ? null : box;
	}

	/** Null when none is open. */
	static Menu open(Player player)
	{
		Component window = player.getInterfaceManager().getOpened();
		if (window != null && window.getId() == SPINNING)
		{
			return SPIN;
		}
		Component box = box(player);
		return box == null || box.getId() == LEVEL_UP_BOX ? null : KNOWN.getOrDefault(box.getId(), CONTINUE);
	}

	int lines()
	{
		return lines;
	}

	List<String> text(Player player)
	{
		if (this == SPIN)
		{
			return List.of("Ball of wool");
		}
		List<String> out = new ArrayList<>();
		for (int i = 0; i < lines; i++)
		{
			out.add(ScreenText.at(player, box(player).getId(), firstText + i * textStep));
		}
		return out;
	}

	Packet choose(Player player, int line)
	{
		int button = firstButton + line * buttonStep;
		return this == SPIN ? new Packet.IfAction(player, SPIN_ALL_OPCODE, 0, SPINNING, button, -1, -1)
			: new Packet.ContinueOption(player, box(player).getId(), button, -1, 0);
	}
}
