public class Event{
    private String eventName;
    private String artist;
    private String date;
    private String time;
    private String venue;
    private String category;
    private double price;

    public Event(String eventName, String artist, String date,
                 String time, String venue, String category, double price) {
        this.eventName = eventName;
        this.artist = artist;
        this.date = date;
        this.time = time;
        this.category = category;
        this.price = price;
    }

    public String getEventName() {
        return eventName;
    }

    public String getArtist() {
        return artist;
    }

    public String getDate() {
        return date;
    }

    public String getTime() {
        return time;
    }

    public String getVenue() {
        return venue;
    }

    public String getVenueAddress() {
        return venue;
    }

    public String getCategory() {
        return category;
    }

    public double getPrice() {
        return price;
    }

    public void displayEvent() {
        System.out.println("--------------------------------");
        System.out.println("Event: " + eventName);
        System.out.println("Artist: " + artist);
        System.out.println("Date " + date);
        System.out.println("Time: " + time);
        System.out.println("Venue: " + venue);
        System.out.println("Category: " + category);
        System.out.println("Starting Price: $" + price);
        System.out.println("--------------------------------");
    }
}
