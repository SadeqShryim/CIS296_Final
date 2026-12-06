package ticketserver;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ClientHandler implements Runnable {
    private Socket socket;
    private int clientId;
    private Database database;
    private ClientRegistry registry;
    private BufferedReader in;
    private PrintWriter out;
    private int userId = -1;
    private String username;
    private int viewingEventId = -1;
    private List<Integer> heldSeatIds = new ArrayList<Integer>();

    public ClientHandler(Socket socket, int clientId, Database database, ClientRegistry registry) {
        this.socket = socket;
        this.clientId = clientId;
        this.database = database;
        this.registry = registry;
    }

    public int getClientId() {
        return clientId;
    }

    public synchronized int getViewingEventId() {
        return viewingEventId;
    }

    private synchronized void setViewingEventId(int eventId) {
        viewingEventId = eventId;
    }

    @Override
    public void run() {
        String reason = "disconnected";
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            boolean keepGoing = true;
            while (keepGoing) {
                String line = in.readLine();
                if (line == null) {
                    keepGoing = false;
                } else {
                    keepGoing = handleLine(line);
                }
            }
        } catch (IOException e) {
            reason = "connection lost (" + e.getMessage() + ")";
        } finally {
            registry.remove(this);
            int releasedCount = 0;
            try {
                releasedCount = releaseAllHeldSeats();
            } catch (SQLException e) {
                log("could not release held seats on disconnect: " + e.getMessage());
            }
            closeSocket();
            log(reason + ", released " + releasedCount + " held seat(s), "
                    + registry.count() + " client(s) connected");
        }
    }

    private int releaseAllHeldSeats() throws SQLException {
        if (heldSeatIds.isEmpty()) {
            return 0;
        }
        List<Integer> released = database.releaseHeldSeatsForUser(heldSeatIds, userId, clientId);
        heldSeatIds.clear();
        for (int i = 0; i < released.size(); i++) {
            int seatId = released.get(i);
            registry.broadcastSeatUpdate(seatId);
            log("released held seat " + seatId);
        }
        return released.size();
    }

    public synchronized void sendMessage(String message) {
        if (out != null) {
            out.println(message);
        }
    }

    private boolean handleLine(String line) {
        String[] parts = Protocol.splitFields(line);
        String command = parts[0];
        logRequest(parts);
        if (command.equals(Protocol.QUIT)) {
            return false;
        }
        sendMessage(buildReply(command, parts));
        return true;
    }

    private String buildReply(String command, String[] parts) {
        try {
            if (command.equals(Protocol.REGISTER)) {
                return handleRegister(parts);
            } else if (command.equals(Protocol.LOGIN)) {
                return handleLogin(parts);
            } else if (command.equals(Protocol.GET_EVENTS)) {
                return handleGetEvents();
            } else if (command.equals(Protocol.GET_SEATS)) {
                return handleGetSeats(parts);
            } else if (command.equals(Protocol.LOGOUT)) {
                return handleLogout();
            } else if (command.equals(Protocol.HOLD)) {
                return handleHold(parts);
            } else if (command.equals(Protocol.RELEASE)) {
                return handleRelease(parts);
            } else if (command.equals(Protocol.BUY)) {
                return handleBuy(parts);
            } else if (command.equals(Protocol.MY_ORDERS)) {
                return handleMyOrders();
            } else if (command.equals(Protocol.CANCEL)) {
                return handleCancel(parts);
            } else {
                return error("Unknown command");
            }
        } catch (SQLException e) {
            log("database error: " + e.getMessage());
            return error("Database error");
        }
    }

    private String handleRegister(String[] parts) throws SQLException {
        if (parts.length != 3) {
            return error("Usage: REGISTER|username|password");
        }
        String newUsername = parts[1];
        String password = parts[2];
        String problem = checkCredentials(newUsername, password);
        if (problem != null) {
            return error(problem);
        }
        if (database.registerUser(newUsername, password)) {
            return Protocol.join(Protocol.OK, Protocol.REGISTERED);
        }
        return error("Username already taken");
    }

    private String handleLogin(String[] parts) throws SQLException {
        if (parts.length != 3) {
            return error("Usage: LOGIN|username|password");
        }
        String problem = checkCredentials(parts[1], parts[2]);
        if (problem != null) {
            return error(problem);
        }
        int id = database.login(parts[1], parts[2]);
        if (id == -1) {
            return error("Wrong username or password");
        }
        if (userId != -1) {
            releaseAllHeldSeats();
        }
        userId = id;
        username = parts[1];
        return Protocol.join(Protocol.OK, Protocol.LOGGED_IN, String.valueOf(userId), username);
    }

    private String handleGetEvents() throws SQLException {
        List<Event> events = database.getEvents();
        StringBuilder list = new StringBuilder();
        for (int i = 0; i < events.size(); i++) {
            if (i > 0) {
                list.append(Protocol.LIST_SEPARATOR);
            }
            list.append(events.get(i).toProtocolString());
        }
        return Protocol.join(Protocol.EVENTS, list.toString());
    }

    private String handleGetSeats(String[] parts) throws SQLException {
        if (parts.length != 2) {
            return error("Usage: GET_SEATS|eventId");
        }
        int eventId;
        try {
            eventId = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return error("Event id must be a number");
        }
        setViewingEventId(eventId);
        List<Seat> seats = database.getSeats(eventId);
        if (seats.isEmpty()) {
            return error("Event not found");
        }
        StringBuilder list = new StringBuilder();
        for (int i = 0; i < seats.size(); i++) {
            if (i > 0) {
                list.append(Protocol.LIST_SEPARATOR);
            }
            list.append(seats.get(i).toProtocolString());
        }
        return Protocol.join(Protocol.SEATS, String.valueOf(eventId), list.toString());
    }

    private String handleLogout() throws SQLException {
        releaseAllHeldSeats();
        userId = -1;
        username = null;
        return Protocol.join(Protocol.OK, Protocol.LOGGED_OUT);
    }

    private String handleHold(String[] parts) throws SQLException {
        if (userId == -1) {
            return error("You must be logged in to hold a seat");
        }
        if (parts.length != 2) {
            return error("Usage: HOLD|seatId");
        }
        int seatId;
        try {
            seatId = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return error("Seat id must be a number");
        }
        int result = database.holdSeat(seatId, userId, clientId);
        if (result == Database.HOLD_SEAT_NOT_FOUND) {
            return error("Seat not found");
        }
        if (result == Database.HOLD_NOT_AVAILABLE) {
            log("HOLD rejected: seat " + seatId + " is not available");
            return error("Seat is not available");
        }
        log("HOLD ok: seat " + seatId + " held by " + username + " for 2 minutes");
        heldSeatIds.add(seatId);
        registry.broadcastSeatUpdate(seatId);
        return Protocol.join(Protocol.OK, Protocol.HELD, String.valueOf(seatId));
    }

    private String handleRelease(String[] parts) throws SQLException {
        if (userId == -1) {
            return error("You must be logged in to release a seat");
        }
        if (parts.length != 2) {
            return error("Usage: RELEASE|seatId");
        }
        int seatId;
        try {
            seatId = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return error("Seat id must be a number");
        }
        int result = database.releaseSeat(seatId, userId);
        if (result == Database.RELEASE_SEAT_NOT_FOUND) {
            return error("Seat not found");
        }
        if (result == Database.RELEASE_NOT_HELD) {
            return error("Seat is not held");
        }
        if (result == Database.RELEASE_NOT_OWNER) {
            log("RELEASE rejected: seat " + seatId + " is not held by " + username);
            return error("You do not hold this seat");
        }
        log("RELEASE ok: seat " + seatId + " released by " + username);
        heldSeatIds.remove(Integer.valueOf(seatId));
        registry.broadcastSeatUpdate(seatId);
        return Protocol.join(Protocol.OK, Protocol.RELEASED, String.valueOf(seatId));
    }

    private String handleBuy(String[] parts) throws SQLException {
        if (userId == -1) {
            return error("You must be logged in to buy a seat");
        }
        if (parts.length != 2) {
            return error("Usage: BUY|seatId");
        }
        int seatId;
        try {
            seatId = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return error("Seat id must be a number");
        }
        int result = database.buySeat(seatId, userId);
        if (result == Database.BUY_SEAT_NOT_FOUND) {
            return error("Seat not found");
        }
        if (result == Database.BUY_ALREADY_SOLD) {
            log("BUY rejected: seat " + seatId + " is already sold");
            return error("Seat is already sold");
        }
        if (result == Database.BUY_NOT_HELD) {
            return error("Seat is not held");
        }
        if (result == Database.BUY_NOT_OWNER) {
            log("BUY rejected: seat " + seatId + " is not held by " + username);
            return error("You do not hold this seat");
        }
        if (result == Database.BUY_HOLD_EXPIRED) {
            log("BUY rejected: seat " + seatId + " hold has expired");
            return error("Your hold on this seat has expired");
        }
        log("BUY ok: seat " + seatId + " purchased by " + username);
        heldSeatIds.remove(Integer.valueOf(seatId));
        registry.broadcastSeatUpdate(seatId);
        return Protocol.join(Protocol.OK, Protocol.SOLD, String.valueOf(seatId));
    }

    private String handleMyOrders() throws SQLException {
        if (userId == -1) {
            return error("You must be logged in to view your orders");
        }
        List<Order> orders = database.getOrders(userId);
        StringBuilder list = new StringBuilder();
        for (int i = 0; i < orders.size(); i++) {
            if (i > 0) {
                list.append(Protocol.LIST_SEPARATOR);
            }
            list.append(orders.get(i).toProtocolString());
        }
        return Protocol.join(Protocol.ORDERS, list.toString());
    }

    private String handleCancel(String[] parts) throws SQLException {
        if (userId == -1) {
            return error("You must be logged in to cancel an order");
        }
        if (parts.length != 2) {
            return error("Usage: CANCEL|orderId");
        }
        int orderId;
        try {
            orderId = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return error("Order id must be a number");
        }
        int result = database.cancelOrder(orderId, userId);
        if (result == Database.CANCEL_ORDER_NOT_FOUND) {
            return error("Order not found");
        }
        if (result == Database.CANCEL_NOT_OWNER) {
            log("CANCEL rejected: order " + orderId + " does not belong to " + username);
            return error("This order does not belong to you");
        }
        if (result == Database.CANCEL_ALREADY_CANCELLED) {
            return error("This order is already cancelled");
        }
        if (result == Database.CANCEL_NOT_ACTIVE) {
            return error("This order cannot be cancelled");
        }
        log("CANCEL ok: order " + orderId + " cancelled by " + username);
        return Protocol.join(Protocol.OK, Protocol.CANCELLED, String.valueOf(orderId));
    }

    private String checkCredentials(String name, String password) {
        if (name.isEmpty() || password.isEmpty()) {
            return "Username and password cannot be empty";
        }
        if (hasReservedCharacter(name) || hasReservedCharacter(password)) {
            return "Username and password cannot contain | ; or ,";
        }
        return null;
    }

    private boolean hasReservedCharacter(String text) {
        return text.contains(Protocol.FIELD_SEPARATOR)
                || text.contains(Protocol.LIST_SEPARATOR)
                || text.contains(Protocol.ITEM_SEPARATOR);
    }

    private String error(String message) {
        return Protocol.join(Protocol.ERROR, message);
    }

    private void logRequest(String[] parts) {
        String command = parts[0];
        if (command.equals(Protocol.REGISTER) || command.equals(Protocol.LOGIN)) {
            String name = "";
            if (parts.length > 1) {
                name = parts[1];
            }
            log("-> " + command + " " + name);
        } else {
            log("-> " + Protocol.join(parts));
        }
    }

    private void log(String message) {
        String who = "Client " + clientId + " " + socket.getInetAddress();
        if (username != null) {
            who = who + " (" + username + ")";
        }
        ServerLog.log(who + " " + message);
    }

    private void closeSocket() {
        try {
            socket.close();
        } catch (IOException e) {
            log("error closing socket: " + e.getMessage());
        }
    }
}
