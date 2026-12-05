package messenger.server;

import java.util.List;
import java.util.Locale;

public final class Command {
    private final String name;
    private final List<String> args;

    public Command(String name, List<String> args) {
        this.name = name.toUpperCase(Locale.ROOT);
        this.args = List.copyOf(args); // immutable copy
    }

    public String getName() {
        return name;
    }

    public List<String> getArgs() {
        return args;
    }

    public String getArg(int index) {
        return args.get(index);
    }
}