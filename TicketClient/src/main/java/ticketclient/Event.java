package ticketclient;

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

    public static Event fromProtocolString(String text) {
        String[] fields = text.split(Protocol.ITEM_SEPARATOR);
        int id = Integer.parseInt(fields[0]);
        int priceCents = Integer.parseInt(fields[4]);
        return new Event(id, fields[1], fields[2], fields[3], priceCents);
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

    public String getPriceText() {
        return String.format("$%d.%02d", priceCents / 100, priceCents % 100);
    }

    public String toProtocolString() {
        return id + Protocol.ITEM_SEPARATOR
                + name + Protocol.ITEM_SEPARATOR
                + venue + Protocol.ITEM_SEPARATOR
                + dateTime + Protocol.ITEM_SEPARATOR
                + priceCents;
    }

    @Override
    public String toString() {
        return name + " - " + venue + " - " + dateTime + " - " + getPriceText();
    }
}
