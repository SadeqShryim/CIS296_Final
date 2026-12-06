import java.util.Scanner;
public class LoginScreen {

    private Scanner input;

    public LoginScreen() {
        input = new Scanner(System.in);
    }

    public void displayLogin() {
        System.out.println("===================================");
        System.out.println("           TICKETMASTER");
        System.out.println("-----------------------------------");
        System.out.println("               LOGIN");
        System.out.println("-----------------------------------");

        System.out.println("Enter Email: ");
        String email = input.nextLine();

        System.out.println("Enter Password: ");
        String password = input.nextLine();

        if (validateLogin(email, password)) {
            System.out.println("Login successful!");
            System.out.println("Welcome back to Ticketmaster!");
        } else {
            System.out.println("Invalid email or password.");
            System.out.println("Please try again.");
        }
    }

    private boolean validateLogin(string email, string password) {

        String correctEmail = "user@email.com";
        String correctPassword = "password123";

        return email.equals(correctEmail) &&
                password.equals(correctPassword);
    }
}
