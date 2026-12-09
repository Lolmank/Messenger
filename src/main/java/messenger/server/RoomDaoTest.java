package messenger.server;

import messenger.db.Database;
import messenger.db.RoomDao;
import messenger.model.Room;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class RoomDaoTest {
    private RoomDao rooms;

    @BeforeEach
    void setUp() throws Exception {
        Database db = TestDb.database();
        TestDb.clean(db);
        rooms = new RoomDao(db);
    }

    private List<String> roomNames() throws Exception {
        List<String> names = new ArrayList<>();
        for (Room r : rooms.findAll()) {
            names.add(r.getName());
        }
        return names;
    }

    @Test
    void generalExists() throws Exception {
        Room general = rooms.findByName("general");

        assertNotNull(general, "the room 'general' must be inserted by schema.sql");
        assertEquals("general", general.getName());
    }

    @Test
    void findByNameOfAnUnknownRoomReturnsNull() throws Exception {
        assertNull(rooms.findByName("nope"));
    }

    @Test
    void createReturnsTheRoomWithAnId() throws Exception {
        Room room = rooms.create("games");

        assertEquals("games", room.getName());
        assertEquals(true, room.getId() > 0);
        assertNotNull(room.getCreatedAt());
        assertEquals(room.getId(), rooms.findByName("games").getId());
    }

    @Test
    void findOrCreateTwiceWithTheSameNameCreatesOnlyOneRoom() throws Exception {
        Room first = rooms.findOrCreate("games");
        Room second = rooms.findOrCreate("games");

        assertEquals(first.getId(), second.getId());
        // general and games, nothing else
        assertEquals(List.of("games", "general"), roomNames());
    }

    @Test
    void findOrCreateReturnsAnExistingRoom() throws Exception {
        Room general = rooms.findByName("general");

        assertEquals(general.getId(), rooms.findOrCreate("general").getId());
        assertEquals(List.of("general"), roomNames());
    }

    @Test
    void findAllIsSortedByName() throws Exception {
        rooms.create("homework");
        rooms.create("games");
        rooms.create("alpha");

        assertEquals(List.of("alpha", "games", "general", "homework"), roomNames());
    }
}