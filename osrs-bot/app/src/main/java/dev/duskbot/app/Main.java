package dev.duskbot.app;

import dev.duskbot.api.Game;
import dev.duskbot.api.GameState;
import dev.duskbot.api.GameUnavailableException;
import dev.duskbot.bridge.BridgeClient;
import dev.duskbot.core.BotLog;
import dev.duskbot.core.MovedFailsafe;
import dev.duskbot.core.PopupFailsafe;
import dev.duskbot.core.StateMachine;
import dev.duskbot.core.StateMachine.Status;
import dev.duskbot.core.StuckFailsafe;
import dev.duskbot.sim.SimGame;
import dev.duskbot.tasks.GatherSpot;
import dev.duskbot.tasks.GatherTask;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Command line. Exit code 0: done, 1: could not run, 2: stopped or left paused. */
public final class Main
{
	private static final String HELP = String.join("\n",
		"osrs-bot sim [--level 32] [--tick-ms 0]",
		"    Plays a built-in fake world. Needs no server.",
		"osrs-bot connect --token-file token.txt [--host 127.0.0.1] [--port 43601] [--level 40] [--spot willows-2009]",
		"    Plays on your own server, which must run the bridge add-on.",
		"    Spots: willows-2009 (2009scape), willows-osrs",
		"Both also take --log bot.log");
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

	private Main()
	{
	}

	public static void main(String[] args) throws Exception
	{
		int code;
		try
		{
			code = run(args);
		}
		catch (IllegalArgumentException e)
		{
			System.err.println(e.getMessage() + "\n\n" + HELP);
			code = 1;
		}
		catch (GameUnavailableException | IOException e)
		{
			System.err.println("Stopped: " + e.getMessage());
			code = 1;
		}
		System.exit(code);
	}

	private static int run(String[] args) throws IOException, InterruptedException
	{
		String mode = args.length == 0 ? "" : args[0];
		Map<String, String> options = options(args);
		String logFile = options.getOrDefault("log", "bot.log");
		if (mode.equals("sim"))
		{
			allow(options, "level", "tick-ms", "log");
			SimGame game = new SimGame(1);
			int code = play(game, GatherSpot.DRAYNOR_WILLOWS, number(options, "level", 32),
				number(options, "tick-ms", 0), logFile);
			System.out.println("Logs banked: " + game.banked());
			return code;
		}
		if (mode.equals("connect"))
		{
			allow(options, "token-file", "host", "port", "level", "spot", "log");
			if (!options.containsKey("token-file"))
			{
				throw new IllegalArgumentException("connect needs --token-file");
			}
			GatherSpot spot = spot(options.getOrDefault("spot", "willows-2009"));
			String token = Files.readString(Path.of(options.get("token-file"))).trim();
			try (BridgeClient game = new BridgeClient(options.getOrDefault("host", "127.0.0.1"),
				number(options, "port", 43601), token))
			{
				// twice per 0.6 second tick, so none is missed. Repeats are ignored
				return play(game, spot, number(options, "level", 40), 300, logFile);
			}
		}
		throw new IllegalArgumentException("Choose sim or connect");
	}

	private static int play(Game game, GatherSpot spot, int level, int waitMs, String logFile)
		throws IOException, InterruptedException
	{
		try (PrintWriter file = new PrintWriter(Files.newBufferedWriter(Path.of(logFile),
			StandardOpenOption.CREATE, StandardOpenOption.APPEND), true))
		{
			BotLog log = (state, message) ->
			{
				String line = LocalDateTime.now().format(TIME) + where(state) + "  " + message;
				System.out.println(line);
				file.println(line);
			};
			StateMachine bot = new StateMachine(game, new GatherTask(spot, level),
				List.of(new MovedFailsafe(), new PopupFailsafe(), new StuckFailsafe(StuckFailsafe.DEFAULT_TICKS)), log);
			BufferedReader keys = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
			while (true)
			{
				Status status = bot.tick();
				if (status == Status.PAUSED)
				{
					System.out.println("Paused. Press Enter to resume, or type q to quit.");
					String answer = keys.readLine();
					if (answer == null || answer.trim().equalsIgnoreCase("q"))
					{
						return 2;
					}
					bot.resume();
				}
				else if (status != Status.RUNNING)
				{
					return status == Status.DONE ? 0 : 2;
				}
				Thread.sleep(waitMs);
			}
		}
	}

	private static GatherSpot spot(String name)
	{
		switch (name)
		{
			case "willows-2009":
				return GatherSpot.DRAYNOR_WILLOWS_2009;
			case "willows-osrs":
				return GatherSpot.DRAYNOR_WILLOWS;
			default:
				throw new IllegalArgumentException("Unknown spot " + name);
		}
	}

	private static String where(GameState state)
	{
		return state == null ? "" : "  tick " + state.tick + " @ " + state.position;
	}

	private static Map<String, String> options(String[] args)
	{
		Map<String, String> out = new HashMap<>();
		for (int i = 1; i < args.length; i += 2)
		{
			if (!args[i].startsWith("--") || i + 1 == args.length)
			{
				throw new IllegalArgumentException("Did not understand " + args[i]);
			}
			out.put(args[i].substring(2), args[i + 1]);
		}
		return out;
	}

	private static void allow(Map<String, String> options, String... names)
	{
		for (String name : options.keySet())
		{
			if (!List.of(names).contains(name))
			{
				throw new IllegalArgumentException("Unknown option --" + name);
			}
		}
	}

	private static int number(Map<String, String> options, String name, int fallback)
	{
		String text = options.get(name);
		try
		{
			int value = text == null ? fallback : Integer.parseInt(text);
			if (value >= 0)
			{
				return value;
			}
		}
		catch (NumberFormatException e)
		{
			// reported below
		}
		throw new IllegalArgumentException("--" + name + " needs a whole number, not " + text);
	}
}
