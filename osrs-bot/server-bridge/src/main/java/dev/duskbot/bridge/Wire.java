package dev.duskbot.bridge;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Sends and receives messages over a socket. */
final class Wire implements Closeable
{
	private static final Gson GSON = new Gson();

	private final Socket socket;
	private final BufferedReader in;
	private final OutputStream out;

	Wire(Socket socket) throws IOException
	{
		this.socket = socket;
		socket.setTcpNoDelay(true);
		in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
		out = socket.getOutputStream();
	}

	void send(Message message) throws IOException
	{
		out.write((GSON.toJson(message) + "\n").getBytes(StandardCharsets.UTF_8));
		out.flush();
	}

	/** Null when the other side has closed the connection. */
	Message receive() throws IOException
	{
		StringBuilder line = new StringBuilder();
		for (int c = in.read(); c != '\n'; c = in.read())
		{
			if (c < 0)
			{
				return null;
			}
			if (line.length() >= Message.MAX_LINE)
			{
				throw new IOException("Message too long");
			}
			line.append((char) c);
		}
		try
		{
			Message message = GSON.fromJson(line.toString(), Message.class);
			if (message == null)
			{
				throw new IOException("Empty message");
			}
			return message;
		}
		catch (JsonParseException e)
		{
			throw new IOException("Not a valid message", e);
		}
	}

	@Override
	public void close() throws IOException
	{
		socket.close();
	}
}
