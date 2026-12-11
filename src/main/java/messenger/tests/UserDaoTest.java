package messenger.tests;

import messenger.db.Database;
import messenger.db.UserDao;
import messenger.exception.UsernameTakenException;
import messenger.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import messenger.SHA;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserDaoTest {
    private UserDao users;

    @BeforeEach
    void setUp() throws Exception {
        Database db = TestDb.database();
        TestDb.clean(db);
        users = new UserDao(db);
    }

    @Test
    void registerReturnsTheUserWithAnId() throws Exception {
        User user = users.register("luka", "1234");

        assertTrue(user.getId() > 0);
        assertEquals("luka", user.getUsername());
        assertEquals(SHA.sha256("1234"), user.getPassword());
        assertNotNull(user.getCreatedAt());

        // it really was stored
        User stored = users.findById(user.getId());
        assertNotNull(stored);
        assertEquals("luka", stored.getUsername());
    }

    @Test
    void registeringTheSameNameTwiceThrows() throws Exception {
        users.register("luka", "1234");

        assertThrows(UsernameTakenException.class, () -> users.register("luka", "5678"));
    }

    @Test
    void findByUsernameOfAnUnknownNameReturnsNull() throws Exception {
        assertNull(users.findByUsername("nobody"));
    }

    @Test
    void findByUsernameFindsARegisteredUser() throws Exception {
        User registered = users.register("luka", "1234");

        User found = users.findByUsername("luka");

        assertNotNull(found);
        assertEquals(registered.getId(), found.getId());
        assertEquals("luka", found.getUsername());
    }

    @Test
    void findByIdOfAnUnknownIdReturnsNull() throws Exception {
        assertNull(users.findById(999_999));
    }

    @Test
    void checkLoginWithTheRightPasswordReturnsTheUser() throws Exception {
        User registered = users.register("luka", "1234");

        User user = users.checkLogin("luka", "1234");

        assertNotNull(user);
        assertEquals(registered.getId(), user.getId());
    }

    @Test
    void checkLoginWithAWrongPasswordOrUnknownUserReturnsNull() throws Exception {
        users.register("luka", "1234");

        assertNull(users.checkLogin("luka", "wrong"));
        assertNull(users.checkLogin("nobody", "1234"));
    }
}