package messenger.tests;

import messenger.exception.InvalidCommandException;
import messenger.server.Command;
import messenger.server.CommandParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CommandParserTest {

    private static void assertParses(String line, String name, List<String> args)
            throws InvalidCommandException {
        Command c = CommandParser.parse(line);
        assertEquals(name, c.getName(), line);
        assertEquals(args, c.getArgs(), line);
    }

    private static void assertAllInvalid(String... lines) {
        for (String line : lines) {
            assertThrows(InvalidCommandException.class, () -> CommandParser.parse(line),
                    "should be invalid: '" + line + "'");
        }
    }

    @Test
    void everyCommandParsesWithTheRightNameAndArgs() throws InvalidCommandException {
        assertParses("REGISTER luka 1234", "REGISTER", List.of("luka", "1234"));
        assertParses("LOGIN luka 1234", "LOGIN", List.of("luka", "1234"));
        assertParses("MSG hello everyone", "MSG", List.of("hello everyone"));
        assertParses("HISTORY", "HISTORY", List.of());
        assertParses("USERS", "USERS", List.of());
        assertParses("QUIT", "QUIT", List.of());
        assertParses("JOIN games", "JOIN", List.of("games"));
        assertParses("ROOMS", "ROOMS", List.of());
        assertParses("W nino come to games!", "W", List.of("nino", "come to games!"));
    }

    @Test
    void commandNameIsCaseInsensitive() throws InvalidCommandException {
        assertParses("login luka 1234", "LOGIN", List.of("luka", "1234"));
        assertParses("LoGiN luka 1234", "LOGIN", List.of("luka", "1234"));
        assertParses("msg hi", "MSG", List.of("hi"));
        assertParses("w nino hi", "W", List.of("nino", "hi"));
    }

    @Test
    void msgKeepsTheSpacesInTheText() throws InvalidCommandException {
        assertParses("MSG hello   big    world", "MSG", List.of("hello   big    world"));
    }

    @Test
    void wKeepsTheSpacesInTheText() throws InvalidCommandException {
        assertParses("W nino come   to    games", "W", List.of("nino", "come   to    games"));
    }

    @Test
    void emptyLineThrows() {
        assertAllInvalid("", "   ", "\t", null);
    }

    @Test
    void unknownCommandThrows() {
        assertAllInvalid("HELLO", "hello world", "LOGOUT");
        InvalidCommandException e = assertThrows(InvalidCommandException.class,
                () -> CommandParser.parse("HELLO"));
        assertEquals("Unknown command: HELLO", e.getMessage());
    }

    @Test
    void tooFewArgumentsThrow() {
        assertAllInvalid("REGISTER", "REGISTER luka", "LOGIN", "LOGIN luka",
                "MSG", "JOIN", "W", "W nino");
    }

    @Test
    void tooManyArgumentsThrow() {
        assertAllInvalid("REGISTER luka 1234 extra", "LOGIN luka 1234 extra",
                "JOIN games extra", "HISTORY now", "USERS now", "QUIT now", "ROOMS now");
    }
}