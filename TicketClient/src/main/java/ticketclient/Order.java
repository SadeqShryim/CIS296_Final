package ticketclient;

public class Order {
    private int id;
    private String eventName;
    private String venue;
    private String seatLabel;
    private int priceCents;
    private String purchasedAt;
    private String status;

    public Order(int id, String eventName, String venue, String seatLabel, int priceCents,
            String purchasedAt, String status) {
        this.id = id;
        this.eventName = eventName;
        this.venue = venue;
        this.seatLabel = seatLabel;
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

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isActive() {
        return status.equals(Protocol.ACTIVE);
    }

    public String getPriceText() {
        return String.format("$%d.%02d", priceCents / 100, priceCents % 100);
    }

    @Override
    public String toString() {
        return eventName + " - " + venue + " - Seat " + seatLabel
                + " - " + getPriceText() + " - " + purchasedAt + " - " + status;
    }
}
