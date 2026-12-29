package dev.duskbot.bridge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import dev.duskbot.api.GameUnavailableException;
import dev.duskbot.core.StateMachine;
import dev.duskbot.core.StateMachine.Status;
import dev.duskbot.core.StuckFailsafe;
import dev.duskbot.sim.SimGame;
import dev.duskbot.tasks.GatherSpot;
import dev.duskbot.tasks.GatherTask;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class BridgeTest
{
	private static final String TOKEN = "0123456789abcdef";

	private final SimGame game = new SimGame(3);
	private BridgeServer server;

	@Before
	public void start() throws IOException
	{
		server = new BridgeServer(game, InetAddress.getLoopbackAddress(), 0, TOKEN);
	}

	@After
	public void stop() throws IOException
	{
		server.close();
	}

	private BridgeClient connect(String token)
	{
		return new BridgeClient("127.0.0.1", server.port(), token);
	}

	@Test
	public void playsTheWholeTaskOverTheNetwork() throws IOException
	{
		try (BridgeClient client = connect(TOKEN))
		{
			StateMachine bot = new StateMachine(client, new GatherTask(GatherSpot.DRAYNOR_WILLOWS, 32),
				List.of(new StuckFailsafe(StuckFailsafe.DEFAULT_TICKS)), (state, line) -> { });
			for (int i = 0; i < 20_000 && bot.status() == Status.RUNNING; i++)
			{
				bot.tick();
			}
			assertEquals(bot.reason(), Status.DONE, bot.status());
			assertTrue(game.banked() > 0);
		}
	}

	@Test
	public void passesRefusalsBack() throws IOException
	{
		try (BridgeClient client = connect(TOKEN))
		{
			assertFalse(client.deposit("Willow logs").ok);
			assertEquals("the bank is closed", client.deposit("Willow logs").message);
		}
	}

	@Test
	public void refusesAWrongToken()
	{
		GameUnavailableException e = assertThrows(GameUnavailableException.class, () -> connect("0123456789abcdeX"));
		assertTrue(e.getMessage(), e.getMessage().contains("wrong token"));
	}

	@Test
	public void survivesJunkAndServesTheNextBot() throws IOException
	{
		try (Socket junk = new Socket("127.0.0.1", server.port()))
		{
			junk.getOutputStream().write("not json\n".getBytes(StandardCharsets.UTF_8));
		}
		try (BridgeClient client = connect(TOKEN))
		{
			assertEquals(1, client.read().tick);
		}
	}

	@Test
	public void reportsALostServer() throws IOException
	{
		int port = server.port();
		server.close();
		assertThrows(GameUnavailableException.class, () -> new BridgeClient("127.0.0.1", port, TOKEN));
	}

	@Test
	public void needsAProperToken()
	{
		assertThrows(IllegalArgumentException.class,
			() -> new BridgeServer(game, InetAddress.getLoopbackAddress(), 0, "short"));
	}
}
