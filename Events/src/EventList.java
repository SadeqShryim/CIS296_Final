import java.util.ArrayList;

public class EventList {

    private ArrayList<Event> events;

    public Event EventList() {
        events = new ArrayList<>();

        events.add(new Event(
                "The Romantic Tour",
                "Bruno Mars",
                "May 9, 2026",
                "7:00 PM",
                "Ford Field",
                "Music",
                80.00
        ));

        events.add(new Event(
                "Detroit Pistons vs Memphis Grizzlies",
                "Detroit Pistons",
                "December 2, 2026",
                "7:00 PM",
                "Ford Field",
                "Sports",
                45.00
        ));

        events.add(new Event(
                "Boop!",
                "Boop! The Musical",
                "December 12, 2026",
                "2:00 PM",
                "Fisher Theater",
                "Theater",
                55.00
        ));

        public void displayEvents() {
            System.out.println("=========AVAIABLE EVENTS=========");

            for (int i = 0; i < events.size(); i++) {
                System.out.println("Event #" + i + 1);
                events.get(i).displayEvent();
            }
        }

        public Event getEvent(int index) {
            if ((index >= 0) && (index < events.size())) {
                return events.get(index);
            }

            return null;
        }

        public Event getEventCount() {
            return events.size();
        }
    }
}
