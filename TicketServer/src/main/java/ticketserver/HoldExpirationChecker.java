package ticketserver;

import java.sql.SQLException;
import java.util.List;

public class HoldExpirationChecker implements Runnable {
    private static final long CHECK_INTERVAL_MILLIS = 10000;

    private Database database;
    private ClientRegistry registry;

    public HoldExpirationChecker(Database database, ClientRegistry registry) {
        this.database = database;
        this.registry = registry;
    }

    @Override
    public void run() {
        boolean keepRunning = true;
        while (keepRunning) {
            try {
                Thread.sleep(CHECK_INTERVAL_MILLIS);
                checkExpiredHolds();
            } catch (InterruptedException e) {
                keepRunning = false;
            }
        }
    }

    private void checkExpiredHolds() {
        try {
            List<Seat> expiredSeats = database.releaseExpiredHolds();
            for (int i = 0; i < expiredSeats.size(); i++) {
                Seat seat = expiredSeats.get(i);
                ServerLog.log("Hold expired: seat " + seat.getId() + " (" + seat.getRowLabel()
                        + seat.getSeatNumber() + ") is now AVAILABLE");
                registry.broadcastSeatUpdate(seat.getId());
            }
        } catch (SQLException e) {
            ServerLog.log("Error checking expired holds: " + e.getMessage());
        }
    }
}
