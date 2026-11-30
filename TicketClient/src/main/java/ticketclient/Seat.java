package ticketclient;

public class Seat {
    private int id;
    private int eventId;
    private String rowLabel;
    private int seatNumber;
    private String status;

    public Seat(int id, int eventId, String rowLabel, int seatNumber, String status) {
        this.id = id;
        this.eventId = eventId;
        this.rowLabel = rowLabel;
        this.seatNumber = seatNumber;
        this.status = status;
    }

    public static Seat fromProtocolString(int eventId, String text) {
        String[] fields = text.split(Protocol.ITEM_SEPARATOR);
        int id = Integer.parseInt(fields[0]);
        int seatNumber = Integer.parseInt(fields[2]);
        return new Seat(id, eventId, fields[1], seatNumber, fields[3]);
    }

    public int getId() {
        return id;
    }

    public int getEventId() {
        return eventId;
    }

    public String getRowLabel() {
        return rowLabel;
    }

    public int getSeatNumber() {
        return seatNumber;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getLabel() {
        return rowLabel + seatNumber;
    }

    public boolean isAvailable() {
        return status.equals(Protocol.AVAILABLE);
    }

    public String toProtocolString() {
        return id + Protocol.ITEM_SEPARATOR
                + rowLabel + Protocol.ITEM_SEPARATOR
                + seatNumber + Protocol.ITEM_SEPARATOR
                + status;
    }

    @Override
    public String toString() {
        return getLabel() + " (" + status + ")";
    }
}
