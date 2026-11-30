package ticketserver;

import java.util.concurrent.ConcurrentHashMap;

public class ClientRegistry {
    private ConcurrentHashMap<Integer, ClientHandler> clients = new ConcurrentHashMap<Integer, ClientHandler>();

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
}
