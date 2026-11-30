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
import java.util.List;

public class Database {
    private static final String[] ROW_LABELS = {"A", "B", "C", "D", "E", "F", "G", "H", "I", "J"};
    private static final int SEATS_PER_ROW = 10;
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Connection connection;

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
