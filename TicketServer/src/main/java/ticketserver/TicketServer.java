package ticketserver;

import java.io.File;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.SQLException;

public class TicketServer {
    public static void main(String[] args) {
        String databasePath = "tickets.db";
        if (args.length > 0) {
            databasePath = args[0];
        }

        Database database;
        try {
            database = new Database(databasePath);
        } catch (SQLException e) {
            ServerLog.log("Could not open database " + databasePath + ": " + e.getMessage());
            return;
        }
        ServerLog.log("Database ready: " + new File(databasePath).getAbsolutePath());

        ClientRegistry registry = new ClientRegistry(database);

        Thread expirationThread = new Thread(new HoldExpirationChecker(database, registry));
        expirationThread.setDaemon(true);
        expirationThread.start();

        int nextClientId = 1;

        try (ServerSocket serverSocket = new ServerSocket(Protocol.PORT)) {
            ServerLog.log("Ticket server listening on port " + Protocol.PORT);
            while (true) {
                Socket socket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(socket, nextClientId, database, registry);
                registry.add(handler);
                ServerLog.log("Client " + nextClientId + " " + socket.getInetAddress()
                        + " connected, " + registry.count() + " client(s) connected");
                new Thread(handler).start();
                nextClientId++;
            }
        } catch (IOException e) {
            ServerLog.log("Server stopped: " + e.getMessage());
        }
    }
}
