package ticketserver;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Database {
    private static final String[] ROW_LABELS = {"A", "B", "C", "D", "E", "F", "G", "H", "I", "J"};
    private static final int SEATS_PER_ROW = 10;
    private static final int HOLD_MINUTES = 2;
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static final int HOLD_SUCCESS = 0;
    public static final int HOLD_SEAT_NOT_FOUND = 1;
    public static final int HOLD_NOT_AVAILABLE = 2;

    public static final int RELEASE_SUCCESS = 0;
    public static final int RELEASE_SEAT_NOT_FOUND = 1;
    public static final int RELEASE_NOT_HELD = 2;
    public static final int RELEASE_NOT_OWNER = 3;

    public static final int BUY_SUCCESS = 0;
    public static final int BUY_SEAT_NOT_FOUND = 1;
    public static final int BUY_NOT_HELD = 2;
    public static final int BUY_ALREADY_SOLD = 3;
    public static final int BUY_NOT_OWNER = 4;
    public static final int BUY_HOLD_EXPIRED = 5;

    public static final int CANCEL_SUCCESS = 0;
    public static final int CANCEL_ORDER_NOT_FOUND = 1;
    public static final int CANCEL_NOT_OWNER = 2;
    public static final int CANCEL_ALREADY_CANCELLED = 3;
    public static final int CANCEL_NOT_ACTIVE = 4;

    private Connection connection;
    private Map<Integer, Integer> holdOwners = new HashMap<Integer, Integer>();

    public Database(String path) throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite:" + path);
        turnOnForeignKeys();
        createTables();
        if (countEvents() == 0) {
            seedData();
        }
    }

    private void turnOnForeignKeys() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
    }

    private void createTables() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS users ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "username TEXT UNIQUE NOT NULL, "
                    + "password_hash TEXT NOT NULL, "
                    + "created_at TEXT)");

            statement.execute("CREATE TABLE IF NOT EXISTS events ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "name TEXT NOT NULL, "
                    + "venue TEXT NOT NULL, "
                    + "event_date TEXT NOT NULL, "
                    + "price_cents INTEGER NOT NULL)");

            statement.execute("CREATE TABLE IF NOT EXISTS seats ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "event_id INTEGER NOT NULL REFERENCES events(id), "
                    + "row_label TEXT NOT NULL, "
                    + "seat_number INTEGER NOT NULL, "
                    + "status TEXT NOT NULL DEFAULT 'AVAILABLE', "
                    + "held_by_user_id INTEGER REFERENCES users(id), "
                    + "hold_expires_at TEXT, "
                    + "UNIQUE (event_id, row_label, seat_number))");

            statement.execute("CREATE TABLE IF NOT EXISTS orders ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "user_id INTEGER NOT NULL REFERENCES users(id), "
                    + "seat_id INTEGER NOT NULL REFERENCES seats(id), "
                    + "price_cents INTEGER NOT NULL, "
                    + "purchased_at TEXT NOT NULL, "
                    + "status TEXT NOT NULL DEFAULT 'ACTIVE')");
        }
    }

    private int countEvents() throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM events")) {
            result.next();
            return result.getInt(1);
        }
    }

    private void seedData() throws SQLException {
        connection.setAutoCommit(false);
        try {
            int firstEvent = insertEvent("Nova Lights: Midnight Echo Tour", "Fox Theatre", "2026-12-12 20:00", 7500);
            insertSeats(firstEvent);
            int secondEvent = insertEvent("The Velvet Satellites Live", "The Fillmore Detroit", "2027-01-16 19:30", 5500);
            insertSeats(secondEvent);
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private int insertEvent(String name, String venue, String eventDate, int priceCents) throws SQLException {
        String sql = "INSERT INTO events (name, venue, event_date, price_cents) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setString(2, venue);
            statement.setString(3, eventDate);
            statement.setInt(4, priceCents);
            statement.executeUpdate();
        }
        return lastInsertedId();
    }

    private int lastInsertedId() throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT last_insert_rowid()")) {
            result.next();
            return result.getInt(1);
        }
    }

    private void insertSeats(int eventId) throws SQLException {
        String sql = "INSERT INTO seats (event_id, row_label, seat_number) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (String rowLabel : ROW_LABELS) {
                for (int seatNumber = 1; seatNumber <= SEATS_PER_ROW; seatNumber++) {
                    statement.setInt(1, eventId);
                    statement.setString(2, rowLabel);
                    statement.setInt(3, seatNumber);
                    statement.executeUpdate();
                }
            }
        }
    }

    public synchronized boolean registerUser(String username, String password) throws SQLException {
        if (usernameExists(username)) {
            return false;
        }
        String sql = "INSERT INTO users (username, password_hash, created_at) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            statement.setString(2, hashPassword(password));
            statement.setString(3, LocalDateTime.now().format(TIMESTAMP_FORMAT));
            statement.executeUpdate();
        }
        return true;
    }

    private boolean usernameExists(String username) throws SQLException {
        String sql = "SELECT id FROM users WHERE username = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public synchronized int login(String username, String password) throws SQLException {
        String sql = "SELECT id FROM users WHERE username = ? AND password_hash = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            statement.setString(2, hashPassword(password));
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return result.getInt("id");
                }
                return -1;
            }
        }
    }

    public synchronized List<Event> getEvents() throws SQLException {
        List<Event> events = new ArrayList<Event>();
        String sql = "SELECT id, name, venue, event_date, price_cents FROM events ORDER BY event_date";
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                int id = result.getInt("id");
                String name = result.getString("name");
                String venue = result.getString("venue");
                String eventDate = result.getString("event_date");
                int priceCents = result.getInt("price_cents");
                events.add(new Event(id, name, venue, eventDate, priceCents));
            }
        }
        return events;
    }

    public synchronized List<Seat> getSeats(int eventId) throws SQLException {
        List<Seat> seats = new ArrayList<Seat>();
        String sql = "SELECT id, row_label, seat_number, status FROM seats "
                + "WHERE event_id = ? ORDER BY row_label, seat_number";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, eventId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    int id = result.getInt("id");
                    String rowLabel = result.getString("row_label");
                    int seatNumber = result.getInt("seat_number");
                    String status = result.getString("status");
                    seats.add(new Seat(id, eventId, rowLabel, seatNumber, status));
                }
            }
        }
        return seats;
    }

    public synchronized Seat getSeat(int seatId) throws SQLException {
        String sql = "SELECT event_id, row_label, seat_number, status FROM seats WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, seatId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                int eventId = result.getInt("event_id");
                String rowLabel = result.getString("row_label");
                int seatNumber = result.getInt("seat_number");
                String status = result.getString("status");
                return new Seat(seatId, eventId, rowLabel, seatNumber, status);
            }
        }
    }

    public synchronized int holdSeat(int seatId, int userId, int clientId) throws SQLException {
        String status = getSeatStatus(seatId);
        if (status == null) {
            return HOLD_SEAT_NOT_FOUND;
        }
        if (!status.equals(Protocol.AVAILABLE)) {
            return HOLD_NOT_AVAILABLE;
        }
        String expiresAt = LocalDateTime.now().plusMinutes(HOLD_MINUTES).format(TIMESTAMP_FORMAT);
        String sql = "UPDATE seats SET status = ?, held_by_user_id = ?, hold_expires_at = ? WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, Protocol.HELD);
            statement.setInt(2, userId);
            statement.setString(3, expiresAt);
            statement.setInt(4, seatId);
            statement.executeUpdate();
        }
        holdOwners.put(seatId, clientId);
        return HOLD_SUCCESS;
    }

    public synchronized int releaseSeat(int seatId, int userId) throws SQLException {
        String sql = "SELECT status, held_by_user_id FROM seats WHERE id = ?";
        String status;
        int heldBy;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, seatId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return RELEASE_SEAT_NOT_FOUND;
                }
                status = result.getString("status");
                heldBy = result.getInt("held_by_user_id");
            }
        }
        if (!status.equals(Protocol.HELD)) {
            return RELEASE_NOT_HELD;
        }
        if (heldBy != userId) {
            return RELEASE_NOT_OWNER;
        }
        clearHold(seatId);
        holdOwners.remove(seatId);
        return RELEASE_SUCCESS;
    }

    public synchronized int buySeat(int seatId, int userId) throws SQLException {
        connection.setAutoCommit(false);
        try {
            String sql = "SELECT status, held_by_user_id, hold_expires_at FROM seats WHERE id = ?";
            String status;
            int heldBy;
            String expiresAt;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, seatId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        connection.rollback();
                        return BUY_SEAT_NOT_FOUND;
                    }
                    status = result.getString("status");
                    heldBy = result.getInt("held_by_user_id");
                    expiresAt = result.getString("hold_expires_at");
                }
            }
            if (status.equals(Protocol.SOLD)) {
                connection.rollback();
                return BUY_ALREADY_SOLD;
            }
            if (!status.equals(Protocol.HELD)) {
                connection.rollback();
                return BUY_NOT_HELD;
            }
            if (heldBy != userId) {
                connection.rollback();
                return BUY_NOT_OWNER;
            }
            String now = LocalDateTime.now().format(TIMESTAMP_FORMAT);
            if (expiresAt == null || expiresAt.compareTo(now) <= 0) {
                connection.rollback();
                return BUY_HOLD_EXPIRED;
            }
            int priceCents = getSeatPrice(seatId);
            markSeatSold(seatId);
            insertOrder(userId, seatId, priceCents, now);
            connection.commit();
            holdOwners.remove(seatId);
            return BUY_SUCCESS;
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private int getSeatPrice(int seatId) throws SQLException {
        String sql = "SELECT e.price_cents FROM seats s JOIN events e ON s.event_id = e.id WHERE s.id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, seatId);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getInt("price_cents");
            }
        }
    }

    private void markSeatSold(int seatId) throws SQLException {
        String sql = "UPDATE seats SET status = ?, held_by_user_id = NULL, hold_expires_at = NULL WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, Protocol.SOLD);
            statement.setInt(2, seatId);
            statement.executeUpdate();
        }
    }

    private void insertOrder(int userId, int seatId, int priceCents, String purchasedAt) throws SQLException {
        String sql = "INSERT INTO orders (user_id, seat_id, price_cents, purchased_at, status) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setInt(2, seatId);
            statement.setInt(3, priceCents);
            statement.setString(4, purchasedAt);
            statement.setString(5, "ACTIVE");
            statement.executeUpdate();
        }
    }

    public synchronized List<Order> getOrders(int userId) throws SQLException {
        List<Order> orders = new ArrayList<Order>();
        String sql = "SELECT o.id, o.price_cents, o.purchased_at, o.status, "
                + "e.name, e.venue, s.row_label, s.seat_number "
                + "FROM orders o JOIN seats s ON o.seat_id = s.id JOIN events e ON s.event_id = e.id "
                + "WHERE o.user_id = ? ORDER BY o.purchased_at DESC";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    orders.add(new Order(result.getInt("id"), result.getString("name"),
                            result.getString("venue"), result.getString("row_label"),
                            result.getInt("seat_number"), result.getInt("price_cents"),
                            result.getString("purchased_at"), result.getString("status")));
                }
            }
        }
        return orders;
    }

    public synchronized int cancelOrder(int orderId, int userId) throws SQLException {
        connection.setAutoCommit(false);
        try {
            String sql = "SELECT user_id, seat_id, status FROM orders WHERE id = ?";
            int orderUserId;
            int seatId;
            String status;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, orderId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        connection.rollback();
                        return CANCEL_ORDER_NOT_FOUND;
                    }
                    orderUserId = result.getInt("user_id");
                    seatId = result.getInt("seat_id");
                    status = result.getString("status");
                }
            }
            if (orderUserId != userId) {
                connection.rollback();
                return CANCEL_NOT_OWNER;
            }
            if (status.equals(Protocol.CANCELLED)) {
                connection.rollback();
                return CANCEL_ALREADY_CANCELLED;
            }
            if (!status.equals(Protocol.ACTIVE)) {
                connection.rollback();
                return CANCEL_NOT_ACTIVE;
            }
            markOrderCancelled(orderId);
            clearHold(seatId);
            connection.commit();
            holdOwners.remove(seatId);
            return CANCEL_SUCCESS;
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private void markOrderCancelled(int orderId) throws SQLException {
        String sql = "UPDATE orders SET status = ? WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, Protocol.CANCELLED);
            statement.setInt(2, orderId);
            statement.executeUpdate();
        }
    }

    public synchronized List<Seat> releaseExpiredHolds() throws SQLException {
        List<Seat> expiredSeats = new ArrayList<Seat>();
        String now = LocalDateTime.now().format(TIMESTAMP_FORMAT);
        String sql = "SELECT id, event_id, row_label, seat_number, status FROM seats "
                + "WHERE status = ? AND hold_expires_at IS NOT NULL AND hold_expires_at <= ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, Protocol.HELD);
            statement.setString(2, now);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    int id = result.getInt("id");
                    int eventId = result.getInt("event_id");
                    String rowLabel = result.getString("row_label");
                    int seatNumber = result.getInt("seat_number");
                    String status = result.getString("status");
                    expiredSeats.add(new Seat(id, eventId, rowLabel, seatNumber, status));
                }
            }
        }
        for (int i = 0; i < expiredSeats.size(); i++) {
            int seatId = expiredSeats.get(i).getId();
            clearHold(seatId);
            holdOwners.remove(seatId);
        }
        return expiredSeats;
    }

    public synchronized List<Integer> releaseHeldSeatsForUser(List<Integer> seatIds, int userId, int clientId) throws SQLException {
        List<Integer> released = new ArrayList<Integer>();
        for (int i = 0; i < seatIds.size(); i++) {
            int seatId = seatIds.get(i);
            Integer ownerClientId = holdOwners.get(seatId);
            if (ownerClientId == null || ownerClientId.intValue() != clientId) {
                continue;
            }
            String sql = "SELECT status, held_by_user_id FROM seats WHERE id = ?";
            String status;
            int heldBy;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, seatId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        continue;
                    }
                    status = result.getString("status");
                    heldBy = result.getInt("held_by_user_id");
                }
            }
            if (status.equals(Protocol.HELD) && heldBy == userId) {
                clearHold(seatId);
                holdOwners.remove(seatId);
                released.add(seatId);
            }
        }
        return released;
    }

    private String getSeatStatus(int seatId) throws SQLException {
        String sql = "SELECT status FROM seats WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, seatId);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return result.getString("status");
                }
                return null;
            }
        }
    }

    private void clearHold(int seatId) throws SQLException {
        String sql = "UPDATE seats SET status = ?, held_by_user_id = NULL, hold_expires_at = NULL WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, Protocol.AVAILABLE);
            statement.setInt(2, seatId);
            statement.executeUpdate();
        }
    }

    private String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
