package ticketserver;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class ServerLog {
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    public static synchronized void log(String message) {
        System.out.println("[" + LocalTime.now().format(TIME_FORMAT) + "] " + message);
    }
}
