package ticketserver;

public class Event {
    private int id;
    private String name;
    private String venue;
    private String dateTime;
    private int priceCents;

    public Event(int id, String name, String venue, String dateTime, int priceCents) {
        this.id = id;
        this.name = name;
        this.venue = venue;
        this.dateTime = dateTime;
        this.priceCents = priceCents;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getVenue() {
        return venue;
    }

    public String getDateTime() {
        return dateTime;
    }

    public int getPriceCents() {
        return priceCents;
    }

    public String toProtocolString() {
        return id + Protocol.ITEM_SEPARATOR
                + name + Protocol.ITEM_SEPARATOR
                + venue + Protocol.ITEM_SEPARATOR
                + dateTime + Protocol.ITEM_SEPARATOR
                + priceCents;
    }
}
