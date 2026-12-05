package ticketserver;

import java.sql.SQLException;
import java.util.concurrent.ConcurrentHashMap;

public class ClientRegistry {
    private ConcurrentHashMap<Integer, ClientHandler> clients = new ConcurrentHashMap<Integer, ClientHandler>();
    private Database database;

    public ClientRegistry(Database database) {
        this.database = database;
    }

    public void add(ClientHandler handler) {
        clients.put(handler.getClientId(), handler);
    }

    public void remove(ClientHandler handler) {
        clients.remove(handler.getClientId());
    }

    public int count() {
        return clients.size();
    }

    public void broadcast(String message) {
        for (ClientHandler handler : clients.values()) {
            handler.sendMessage(message);
        }
    }

    public synchronized void broadcastSeatUpdate(int seatId) {
        try {
            Seat seat = database.getSeat(seatId);
            if (seat == null) {
                return;
            }
            String message = Protocol.join(Protocol.SEAT_UPDATE, String.valueOf(seat.getEventId()),
                    String.valueOf(seatId), seat.getStatus());
            int sentCount = 0;
            for (ClientHandler handler : clients.values()) {
                if (handler.getViewingEventId() == seat.getEventId()) {
                    handler.sendMessage(message);
                    sentCount++;
                }
            }
            ServerLog.log("Broadcast " + message + " to " + sentCount + " client(s)");
        } catch (SQLException e) {
            ServerLog.log("Could not broadcast seat " + seatId + ": " + e.getMessage());
        }
    }
}
