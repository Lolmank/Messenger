package messenger.tests;

import messenger.server.ChatService;
import messenger.server.Recipient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatServiceTest {

    // a fake client: no socket, it just stores the lines it was sent
    private static class FakeRecipient implements Recipient {
        private final String username;
        private final String room;
        final List<String> lines = new ArrayList<>();

        FakeRecipient(String username, String room) {
            this.username = username;
            this.room = room;
        }

        @Override
        public String getUsername() {
            return username;
        }

        @Override
        public String getCurrentRoom() {
            return room;
        }

        @Override
        public void send(String line) {
            lines.add(line);
        }
    }

    private ChatService chat;

    @BeforeEach
    void setUp() {
        chat = new ChatService();
    }

    @Test
    void addOnlineTwiceWithTheSameNameReturnsFalse() {
        FakeRecipient first = new FakeRecipient("luka", "general");
        FakeRecipient second = new FakeRecipient("luka", "games");

        assertTrue(chat.addOnline(first));
        assertFalse(chat.addOnline(second));

        // the first one stays registered, the second never replaced it
        assertTrue(chat.sendPrivate("luka", "hi"));
        assertEquals(List.of("Private message: hi"), first.lines);
        assertTrue(second.lines.isEmpty());
    }

    @Test
    void removeOnlineMakesTheUserOffline() {
        chat.addOnline(new FakeRecipient("luka", "general"));
        assertTrue(chat.isOnline("luka"));

        chat.removeOnline("luka");
        assertFalse(chat.isOnline("luka"));

        chat.removeOnline("luka"); // removing again changes nothing and does not fail
        chat.removeOnline("nobody");
    }

    @Test
    void broadcastReachesOnlyThatRoomAndSkipsTheExceptUser() {
        FakeRecipient luka = new FakeRecipient("luka", "general");
        FakeRecipient gio = new FakeRecipient("gio", "general");
        FakeRecipient nino = new FakeRecipient("nino", "games");
        chat.addOnline(luka);
        chat.addOnline(gio);
        chat.addOnline(nino);

        chat.broadcastToRoom("general", "INFO hello", "luka");

        assertTrue(luka.lines.isEmpty(), "the excepted user gets nothing");
        assertEquals(List.of("INFO hello"), gio.lines);
        assertTrue(nino.lines.isEmpty(), "another room gets nothing");
    }

    @Test
    void broadcastWithNullExceptReachesEveryoneInTheRoom() {
        FakeRecipient luka = new FakeRecipient("luka", "general");
        FakeRecipient gio = new FakeRecipient("gio", "general");
        FakeRecipient nino = new FakeRecipient("nino", "games");
        chat.addOnline(luka);
        chat.addOnline(gio);
        chat.addOnline(nino);

        chat.broadcastToRoom("general", "MSG hey", null);

        assertEquals(List.of("MSG hey"), luka.lines);
        assertEquals(List.of("MSG hey"), gio.lines);
        assertTrue(nino.lines.isEmpty());
    }

    @Test
    void sendPrivateToAnOfflineUserReturnsFalse() {
        assertFalse(chat.sendPrivate("nobody", "hi"));

        FakeRecipient luka = new FakeRecipient("luka", "general");
        chat.addOnline(luka);
        assertTrue(chat.sendPrivate("luka", "hi"));
        assertEquals(List.of("Private message: hi"), luka.lines);

        chat.removeOnline("luka");
        assertFalse(chat.sendPrivate("luka", "again"));
        assertEquals(List.of("Private message: hi"), luka.lines);
    }

    @Test
    void countInRoomCountsOnlyThatRoom() {
        chat.addOnline(new FakeRecipient("luka", "general"));
        chat.addOnline(new FakeRecipient("gio", "general"));
        chat.addOnline(new FakeRecipient("nino", "games"));

        assertEquals(2, chat.countInRoom("general"));
        assertEquals(1, chat.countInRoom("games"));
        assertEquals(0, chat.countInRoom("homework"));
    }

    @Test
    void onlineUsersIsSortedAndChangingItDoesNotChangeTheService() {
        chat.addOnline(new FakeRecipient("nino", "games"));
        chat.addOnline(new FakeRecipient("luka", "general"));
        chat.addOnline(new FakeRecipient("gio", "general"));

        assertEquals(List.of("gio (general)", "luka (general)", "nino (games)"),
                chat.onlineUsers());

        // the returned list is a copy: changing it must not change the service
        List<String> copy = chat.onlineUsers();
        copy.clear();
        copy.add("hacker (general)");

        assertEquals(3, chat.onlineUsers().size());
        assertFalse(chat.isOnline("hacker"));
        assertTrue(chat.isOnline("gio"));
    }
}