package messenger.db;

import messenger.db.BaseDao;
import messenger.db.Database;
import messenger.exception.UsernameTakenException;
import messenger.exception.InvalidUsernameException;
import messenger.exception.InvalidPasswordException;
import messenger.model.User;

import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.CallableStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import messenger.SHA;

public class UserDao extends BaseDao<User> {
    public UserDao(Database db) {
        super(db);
    }

    public User register(String username, String password)
            throws SQLException, UsernameTakenException {
        if (!User.UsernameIsValid(username))
            throw new InvalidUsernameException("Username too short!");
        if (!User.PasswordIsValid(password))
            throw new InvalidPasswordException("Password too short!");

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{CALL insert_user(?, ?)}")) {
            cs.setString(1, username);
            cs.setString(2, password);
            try (ResultSet rs = cs.executeQuery()) {
                rs.next();
                return mapRow(rs);
            }
        } catch (SQLIntegrityConstraintViolationException e) {
            if (e.getMessage().equals("Duplicate entry '" + username +  "' for key 'users.uq_users_username'"))
                throw new UsernameTakenException(username);

            throw e;
        }
    }

    public User findByUsername(String username) throws SQLException {
        if (!User.UsernameIsValid(username))
            return null;

        String sql = "SELECT id, username, password, created_at FROM users WHERE username = ?";

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public User findById(int id) throws SQLException {
        String sql = "SELECT id, username, password, created_at FROM users WHERE id = ?";

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public User checkLogin(String username, String password) throws SQLException {
        User user = findByUsername(username);
        if (user != null && user.getPassword().equals(SHA.sha256(password)))
            return user;
        return null;
    }

    protected User mapRow(ResultSet rs) throws SQLException {
        return new User(
                rs.getInt("id"),
                rs.getString("username"),
                rs.getString("password"),
                rs.getTimestamp("created_at").toLocalDateTime());
    }
}