package messenger.db;

import messenger.model.Room;

import java.sql.Types;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.CallableStatement;
import java.util.ArrayList;
import java.util.List;

public class RoomDao extends BaseDao<Room> {
    public RoomDao(Database db) {
        super(db);
    }

    public Room findByName(String name) throws SQLException {
        if (!Room.NameIsValid(name))
            return null;

        String sql = "SELECT id, name, created_at FROM rooms WHERE name = ?";

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public Room create(String name) throws SQLException {
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{CALL insert_room(?)}")) {
            cs.setString(1, name);
            try (ResultSet rs = cs.executeQuery()) {
                rs.next();
                return mapRow(rs);
            }
        }
    }

    public Room findOrCreate(String name) throws SQLException {
        if (!Room.NameIsValid(name))
            return null;

        Room room = findByName(name);
        if (room != null)
            return room;

        try {
            return create(name);
        } catch (SQLIntegrityConstraintViolationException e) {
            // another client created the same room between our find and create
            return findByName(name);
        }
    }

    public List<Room> findAll() throws SQLException {
        String sql = "SELECT id, name, created_at FROM rooms ORDER BY name ASC";
        List<Room> rooms = new ArrayList<>();

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rooms.add(mapRow(rs));
            }
        }
        return rooms;
    }

    protected Room mapRow(ResultSet rs) throws SQLException {
        return new Room(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getTimestamp("created_at").toLocalDateTime());
    }
}