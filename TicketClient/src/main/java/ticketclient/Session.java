package ticketclient;

public class Session {
    private static ServerConnection connection;
    private static int userId = -1;
    private static String username;
    private static Event currentEvent;

    public static ServerConnection getConnection() {
        return connection;
    }

    public static void setConnection(ServerConnection newConnection) {
        connection = newConnection;
    }

    public static int getUserId() {
        return userId;
    }

    public static String getUsername() {
        return username;
    }

    public static boolean isLoggedIn() {
        return userId != -1;
    }

    public static void setLoggedInUser(int id, String name) {
        userId = id;
        username = name;
    }

    public static void clearLoggedInUser() {
        userId = -1;
        username = null;
    }

    public static Event getCurrentEvent() {
        return currentEvent;
    }

    public static void setCurrentEvent(Event event) {
        currentEvent = event;
    }
}
