package ticketclient;

public interface SeatUpdateListener {
    void onSeatUpdate(int eventId, int seatId, String status);
}
