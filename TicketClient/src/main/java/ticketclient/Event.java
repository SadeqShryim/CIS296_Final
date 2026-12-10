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

    @Override
    public String toString() {
        return name + " - " + venue + " - " + dateTime + " - " + getPriceText();
    }
}
