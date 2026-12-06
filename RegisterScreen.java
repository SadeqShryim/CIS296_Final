import java.util.Scanner;
public class RegisterScreen {

    private Scanner input;

    public class RegisterScreen {
        private Scanner input;

        public RegisterScreen {
            input = new Scanner(System.in);
        }

        public void createAccount() {

            System.out.println("============================");
            System.out.println("       CREATE ACCOUNT");
            System.out.println("============================");

            System.out.println("First Name: ");
            String firstName = input.nextLine();

            System.out.println("Last Name: ");
            String lastName = input.nextLine();

            System.out.println("Email: ");
            String email = input.nextLine();

            System.out.println("Create Password: ");
            String password = input.nextLine();

            System.out.println("Account created.");
            System.out.println("Welcome to Ticketmaster, " + firstName + "!");
        }
    }
}
