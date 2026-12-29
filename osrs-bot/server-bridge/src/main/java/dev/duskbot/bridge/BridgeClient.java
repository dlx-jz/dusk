package dev.duskbot.bridge;

import dev.duskbot.api.Game;
import dev.duskbot.api.GameState;
import dev.duskbot.api.GameUnavailableException;
import dev.duskbot.api.Result;
import dev.duskbot.api.Tile;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/** The bot's side of the bridge. Only works with a server that runs {@link BridgeServer}. */
public class BridgeClient implements Game, Closeable
{
	private static final int TIMEOUT_MS = 10_000;

	private final Wire wire;

	public BridgeClient(String host, int port, String token)
	{
		Socket socket = new Socket();
		try
		{
			socket.connect(new InetSocketAddress(host, port), TIMEOUT_MS);
			socket.setSoTimeout(TIMEOUT_MS);
			wire = new Wire(socket);
			Message hello = Message.op("hello");
			hello.version = Message.VERSION;
			hello.token = token;
			ask(hello);
		}
		catch (IOException | GameUnavailableException e)
		{
			try
			{
				socket.close();
			}
			catch (IOException ignored)
			{
				// the first problem is the one to report
			}
			throw new GameUnavailableException("Could not connect to " + host + ":" + port + ": " + e.getMessage(), e);
		}
	}

	private Message ask(Message request)
	{
		try
		{
			wire.send(request);
			Message reply = wire.receive();
			if (reply == null)
			{
				throw new IOException("the server closed the connection");
			}
			if (reply.error != null)
			{
				throw new IOException(reply.error);
			}
			return reply;
		}
		catch (IOException e)
		{
			throw new GameUnavailableException(e.getMessage(), e);
		}
	}

	private Result act(Message request)
	{
		return ask(request).result;
	}

	@Override
	public GameState read()
	{
		return ask(Message.op("read")).state;
	}

	@Override
	public Result walkTo(Tile tile)
	{
		Message m = Message.op("walk");
		m.tile = tile;
		return act(m);
	}

	@Override
	public Result interact(int entityKey, String option)
	{
		Message m = Message.op("interact");
		m.entity = entityKey;
		m.text = option;
		return act(m);
	}

	@Override
	public Result useOn(String item, int entityKey)
	{
		Message m = Message.op("useOn");
		m.text = item;
		m.entity = entityKey;
		return act(m);
	}

	@Override
	public Result combine(String item, String other)
	{
		Message m = Message.op("combine");
		m.text = item;
		m.other = other;
		return act(m);
	}

	@Override
	public Result useItem(String item, String option)
	{
		Message m = Message.op("useItem");
		m.text = item;
		m.other = option;
		return act(m);
	}

	@Override
	public Result choose(int line)
	{
		Message m = Message.op("choose");
		m.number = line;
		return act(m);
	}

	@Override
	public Result withdraw(String item, int amount)
	{
		Message m = Message.op("withdraw");
		m.text = item;
		m.number = amount;
		return act(m);
	}

	@Override
	public Result deposit(String item)
	{
		Message m = Message.op("deposit");
		m.text = item;
		return act(m);
	}

	@Override
	public Result closePopup()
	{
		return act(Message.op("close"));
	}

	@Override
	public void close() throws IOException
	{
		wire.close();
	}
}
