package messenger.server;

import messenger.db.Database;
import messenger.db.MessageDao;
import messenger.db.RoomDao;
import messenger.db.UserDao;
import messenger.model.Message;
import messenger.model.Room;
import messenger.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageDaoTest {
    private UserDao users;
    private RoomDao rooms;
    private MessageDao messages;
    private User luka;
    private User nino;
    private Room general;
    private Room games;

    @BeforeEach
    void setUp() throws Exception {
        Database db = TestDb.database();
        TestDb.clean(db);
        users = new UserDao(db);
        rooms = new RoomDao(db);
        messages = new MessageDao(db);

        luka = users.register("luka", "1234");
        nino = users.register("nino", "1234");
        general = rooms.findByName("general");
        assertNotNull(general, "the room 'general' must be inserted by schema.sql");
        games = rooms.findOrCreate("games");
    }

    private static void assertRecent(LocalDateTime sentAt) {
        assertNotNull(sentAt);
        long seconds = Math.abs(Duration.between(sentAt, LocalDateTime.now()).getSeconds());
        assertTrue(seconds < 60, "sentAt is " + sentAt + ", more than a minute from now."
                + " Do the database and Java use the same time zone?");
    }

    @Test
    void savedRoomMessageComesBackWithIdSenderNameAndTime() throws Exception {
        Message m = messages.saveRoomMessage(luka.getId(), general.getId(), "hey guys");

        assertTrue(m.getId() > 0);
        assertEquals(luka.getId(), m.getSenderId());
        assertEquals("luka", m.getSenderName());
        assertEquals(Integer.valueOf(general.getId()), m.getRoomId());
        assertNull(m.getReceiverId());
        assertFalse(m.isPrivate());
        assertEquals("hey guys", m.getText());
        assertRecent(m.getSentAt());
        assertTrue(m.format().endsWith("] luka: hey guys"), m.format());
    }

    @Test
    void savedPrivateMessageComesBackWithIdSenderNameAndTime() throws Exception {
        Message m = messages.savePrivateMessage(luka.getId(), nino.getId(), "come to games!");

        assertTrue(m.getId() > 0);
        assertEquals(luka.getId(), m.getSenderId());
        assertEquals("luka", m.getSenderName());
        assertNull(m.getRoomId());
        assertEquals(Integer.valueOf(nino.getId()), m.getReceiverId());
        assertTrue(m.isPrivate());
        assertEquals("come to games!", m.getText());
        assertRecent(m.getSentAt());
    }

    @Test
    void findByIdFindsASavedMessageAndNullForAnUnknownId() throws Exception {
        Message saved = messages.saveRoomMessage(luka.getId(), general.getId(), "hey guys");

        Message found = messages.findById(saved.getId());

        assertNotNull(found);
        assertEquals("hey guys", found.getText());
        assertEquals("luka", found.getSenderName());
        assertNull(messages.findById(999_999));
    }

    @Test
    void findLastInRoomReturnsTheNewest20MessagesOldestFirst() throws Exception {
        for (int i = 1; i <= 25; i++) {
            messages.saveRoomMessage(luka.getId(), general.getId(), "message " + i);
        }

        List<Message> last = messages.findLastInRoom(general.getId(), 20);

        assertEquals(20, last.size());
        for (int i = 0; i < 20; i++) {
            // messages 1-5 are too old; the list starts at message 6 and ends at 25
            assertEquals("message " + (i + 6), last.get(i).getText());
            if (i > 0) {
                assertTrue(last.get(i - 1).getId() < last.get(i).getId(), "oldest first");
            }
        }
    }

    @Test
    void findLastInRoomLeavesOutOtherRoomsAndPrivateMessages() throws Exception {
        messages.saveRoomMessage(luka.getId(), general.getId(), "in general 1");
        messages.saveRoomMessage(nino.getId(), games.getId(), "in games 1");
        messages.saveRoomMessage(nino.getId(), general.getId(), "in general 2");
        messages.savePrivateMessage(luka.getId(), nino.getId(), "private");
        messages.saveRoomMessage(luka.getId(), games.getId(), "in games 2");

        List<Message> inGeneral = messages.findLastInRoom(general.getId(), 20);
        List<Message> inGames = messages.findLastInRoom(games.getId(), 20);

        assertEquals(2, inGeneral.size());
        assertEquals("in general 1", inGeneral.get(0).getText());
        assertEquals("in general 2", inGeneral.get(1).getText());
        assertEquals(2, inGames.size());
        assertEquals("in games 1", inGames.get(0).getText());
        assertEquals("in games 2", inGames.get(1).getText());
    }

    @Test
    void findLastInRoomOfAnEmptyRoomReturnsAnEmptyList() throws Exception {
        assertTrue(messages.findLastInRoom(games.getId(), 20).isEmpty());
    }

    @Test
    void countCountsEveryMessage() throws Exception {
        assertEquals(0, messages.count());

        messages.saveRoomMessage(luka.getId(), general.getId(), "one");
        messages.savePrivateMessage(nino.getId(), luka.getId(), "two");

        assertEquals(2, messages.count());
    }
}