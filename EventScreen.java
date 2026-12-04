import java.util.Scanner;

public class EventScreen {

    private EventList eventList;
    private Scanner input;

    public EventScreen() {
        eventList = new EventList();
        input = new Scanner(System.in);
    }

    public void showScreen() {

        System.out.println("================================");
        System.out.println("    WELCOME TO TICKETMASTER");
        System.out.println("================================");

        eventList.displayEvent();

        System.out.println("Enter an evebt numer to view details.");
        System.out.println("Enter 0 to return to the main menu.");

        int choice = input.nextInt();

        if (choice == 0) {
            System.out.println("Returning to main menu...");
        }
        else {
            Event selectedEvent = eventList.getEvent(choice - 1);

            if (selectedEvent != null) {
                System.out.println("You selected: ");
                selectedEvent.displayEvent();
            }
            else {
                System.out.println("Invalid event selection.");
            }
        }
    }
}
