package ticketserver;

public class Order {
    private int id;
    private String eventName;
    private String venue;
    private String rowLabel;
    private int seatNumber;
    private int priceCents;
    private String purchasedAt;
    private String status;

    public Order(int id, String eventName, String venue, String rowLabel, int seatNumber,
            int priceCents, String purchasedAt, String status) {
        this.id = id;
        this.eventName = eventName;
        this.venue = venue;
        this.rowLabel = rowLabel;
        this.seatNumber = seatNumber;
        this.priceCents = priceCents;
        this.purchasedAt = purchasedAt;
        this.status = status;
    }

    public int getId() {
        return id;
    }

    public String getStatus() {
        return status;
    }

    public String getSeatLabel() {
        return rowLabel + seatNumber;
    }

    public String toProtocolString() {
        return id + Protocol.ITEM_SEPARATOR
                + eventName + Protocol.ITEM_SEPARATOR
                + venue + Protocol.ITEM_SEPARATOR
                + getSeatLabel() + Protocol.ITEM_SEPARATOR
                + priceCents + Protocol.ITEM_SEPARATOR
                + purchasedAt + Protocol.ITEM_SEPARATOR
                + status;
    }
}
