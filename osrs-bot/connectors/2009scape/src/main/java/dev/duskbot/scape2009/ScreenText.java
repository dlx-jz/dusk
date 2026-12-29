package dev.duskbot.scape2009;

import core.game.node.entity.player.Player;
import core.net.packet.OutgoingPacket;
import core.net.packet.PacketRepository;
import core.net.packet.context.StringContext;
import core.net.packet.out.StringPacket;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/** Remembers the text that the server puts on a player's screen, since it keeps no copy itself. */
class ScreenText implements OutgoingPacket<StringContext>
{
	private static final Map<Player, Map<Integer, String>> SCREENS = new WeakHashMap<>();

	private final OutgoingPacket<StringContext> original;

	private ScreenText(OutgoingPacket<StringContext> original)
	{
		this.original = original;
	}

	/** Listens in on the packet that carries text. The client still gets it. */
	static void start()
	{
		PacketRepository.OUTGOING_PACKETS.put(StringPacket.class, new ScreenText(new StringPacket()));
	}

	@Override
	public void send(StringContext text)
	{
		original.send(text);
		screen(text.getPlayer()).put(key(text.getInterfaceId(), text.getLineId()), text.getString());
	}

	static String at(Player player, int window, int line)
	{
		return screen(player).getOrDefault(key(window, line), "").replaceAll("<[^>]*>", " ").trim();
	}

	private static Map<Integer, String> screen(Player player)
	{
		synchronized (SCREENS)
		{
			return SCREENS.computeIfAbsent(player, p -> new ConcurrentHashMap<>());
		}
	}

	private static int key(int window, int line)
	{
		return window << 16 | line;
	}
}
