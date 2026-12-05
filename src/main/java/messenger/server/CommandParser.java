package messenger.server;

import messenger.exception.InvalidCommandException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// TODO: find a way to make this work while abiding with Java's stupid rules
public class CommandParser {
    private static class Spec {
        final int argCount;
        final boolean lastTakesRest; // last argument is "the rest of the line"

        Spec(int argCount, boolean lastTakesRest) {
            this.argCount = argCount;
            this.lastTakesRest = lastTakesRest;
        }
    }

    private static final Map<String, Spec> COMMANDS = Map.of(
            "REGISTER", new Spec(2, false),
            "LOGIN", new Spec(2, false),
            "MSG", new Spec(1, true),
            "HISTORY", new Spec(0, false),
            "USERS", new Spec(0, false),
            "QUIT", new Spec(0, false),
            "JOIN", new Spec(1, false),
            "ROOMS", new Spec(0, false),
            "W", new Spec(2, true)
    );

    public static Command parse(String line) throws InvalidCommandException {
        if (line == null || line.isBlank()) {
            throw new InvalidCommandException("Empty command");
        }

        String[] nameAndRest = line.strip().split("\\s+", 2);
        String name = nameAndRest[0].toUpperCase(Locale.ROOT);
        String rest = nameAndRest.length > 1 ? nameAndRest[1].strip() : "";

        Spec spec = COMMANDS.get(name);
        if (spec == null) {
            throw new InvalidCommandException("Unknown command: " + name);
        }

        List<String> args = new ArrayList<>();
        if (!rest.isEmpty()) {
            // with lastTakesRest the split stops after argCount pieces,
            // so the final piece keeps its spaces ("come to games!")
            String[] parts = spec.lastTakesRest
                    ? rest.split("\\s+", spec.argCount)
                    : rest.split("\\s+");
            args.addAll(Arrays.asList(parts));
        }

        if (args.size() != spec.argCount) {
            throw new InvalidCommandException(
                    "Wrong number of arguments for " + name + ": expected " + spec.argCount);
        }
        return new Command(name, args);
    }
}