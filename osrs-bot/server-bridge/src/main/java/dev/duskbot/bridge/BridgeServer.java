package dev.duskbot.bridge;

import dev.duskbot.api.Game;
import dev.duskbot.api.GameUnavailableException;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Runs inside your game server and lets one bot at a time control one player.
 * Calls to the {@link Game} come from the bridge's own thread. If your server
 * only allows changes on its game thread, hand them over inside your Game.
 */
public class BridgeServer implements Closeable
{
	private static final int HELLO_TIMEOUT_MS = 5_000;
	private static final int QUIET_TIMEOUT_MS = 60_000;

	private final Game game;
	private final byte[] token;
	private final ServerSocket server;

	/**
	 * @param address where to listen. Use the loopback address unless the bot runs on another machine
	 * @param port 0 picks a free one
	 * @param token secret the bot must send
	 */
	public BridgeServer(Game game, InetAddress address, int port, String token) throws IOException
	{
		if (token == null || token.length() < 16)
		{
			throw new IllegalArgumentException("The token needs at least 16 characters");
		}
		this.game = game;
		this.token = token.getBytes(StandardCharsets.UTF_8);
		server = new ServerSocket(port, 1, address);
		Thread thread = new Thread(this::listen, "bot-bridge");
		thread.setDaemon(true);
		thread.start();
	}

	public int port()
	{
		return server.getLocalPort();
	}

	private void listen()
	{
		while (!server.isClosed())
		{
			try (Socket socket = server.accept(); Wire wire = new Wire(socket))
			{
				serve(socket, wire);
			}
			catch (IOException e)
			{
				// this bot went away, so wait for the next one
			}
		}
	}

	private void serve(Socket socket, Wire wire) throws IOException
	{
		socket.setSoTimeout(HELLO_TIMEOUT_MS);
		Message hello = wire.receive();
		if (hello == null || !"hello".equals(hello.op) || hello.token == null
			|| !MessageDigest.isEqual(token, hello.token.getBytes(StandardCharsets.UTF_8)))
		{
			wire.send(Message.error("wrong token"));
			return;
		}
		if (hello.version == null || hello.version != Message.VERSION)
		{
			wire.send(Message.error("this server speaks version " + Message.VERSION));
			return;
		}
		wire.send(Message.op("hello"));

		socket.setSoTimeout(QUIET_TIMEOUT_MS);
		for (Message request = wire.receive(); request != null; request = wire.receive())
		{
			Message reply;
			try
			{
				reply = handle(request);
			}
			catch (GameUnavailableException e)
			{
				reply = Message.error(e.getMessage());
			}
			catch (RuntimeException e)
			{
				reply = Message.error("server error: " + e);
			}
			wire.send(reply);
		}
	}

	private Message handle(Message request)
	{
		Message reply = new Message();
		switch (request.op == null ? "" : request.op)
		{
			case "read":
				reply.state = game.read();
				break;
			case "walk":
				reply.result = game.walkTo(need(request.tile));
				break;
			case "interact":
				reply.result = game.interact(need(request.entity), need(request.text));
				break;
			case "useOn":
				reply.result = game.useOn(need(request.text), need(request.entity));
				break;
			case "combine":
				reply.result = game.combine(need(request.text), need(request.other));
				break;
			case "useItem":
				reply.result = game.useItem(need(request.text), need(request.other));
				break;
			case "choose":
				reply.result = game.choose(need(request.number));
				break;
			case "deposit":
				reply.result = game.deposit(need(request.text));
				break;
			case "withdraw":
				reply.result = game.withdraw(need(request.text), need(request.number));
				break;
			case "close":
				reply.result = game.closePopup();
				break;
			default:
				return Message.error("unknown request");
		}
		return reply;
	}

	private static <T> T need(T value)
	{
		if (value == null)
		{
			throw new GameUnavailableException("the request is missing something", null);
		}
		return value;
	}

	@Override
	public void close() throws IOException
	{
		server.close();
	}
}
