package messenger.server;

import messenger.exception.InvalidCommandException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CommandParser {
    // command name -> (number of arguments, last argument is "the rest of the line")
    private static final Map<String, Pair<Integer, Boolean>> COMMANDS = Map.of(
            "REGISTER", new Pair<>(2, false),
            "LOGIN", new Pair<>(2, false),
            "MSG", new Pair<>(1, true),
            "HISTORY", new Pair<>(0, false),
            "USERS", new Pair<>(0, false),
            "QUIT", new Pair<>(0, false),
            "JOIN", new Pair<>(1, false),
            "ROOMS", new Pair<>(0, false),
            "W", new Pair<>(2, true)
    );

    public static Command parse(String line) throws InvalidCommandException {
        if (line == null || line.isBlank())
            throw new InvalidCommandException("Empty command");

        String[] nameAndRest = line.strip().split("\\s+", 2);
        String name = nameAndRest[0].toUpperCase(Locale.ROOT);
        String rest = nameAndRest.length > 1 ? nameAndRest[1].strip() : "";

        Pair<Integer, Boolean> spec = COMMANDS.get(name);

        if (spec == null)
            throw new InvalidCommandException("Unknown command: " + name);

        int argCount = spec.first;
        boolean lastTakesRest = spec.second;

        List<String> args = new ArrayList<>();
        if (!rest.isEmpty()) {
            // with lastTakesRest the split stops after argCount pieces,
            // so the final piece keeps its spaces ("come to games!")
            String[] parts = lastTakesRest
                    ? rest.split("\\s+", argCount)
                    : rest.split("\\s+");
            args.addAll(Arrays.asList(parts));
        }

        if (args.size() != argCount) {
            throw new InvalidCommandException(
                    "Wrong number of arguments for " + name + ": expected " + argCount);
        }
        return new Command(name, args);
    }
}