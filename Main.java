import java.util.Scanner;
public class Main {
    public static void main(String[] args){
        Scanner input = new Scanner(System.in);

        LoginScreen login = new LoginScreen();
        RegisterScreen register = new RegisterScreen();

        System.out.println("============================");
        System.out.println(" WELCOME TO TICKETMAASTER");
        System.out.println("============================");

        System.out.print("Select an option: ");
        System.out.println("1. Login");
        System.out.println("2. Create Account");
        System.out.println("3. Exit");

        int choice = input.nextInt();
        input.nextLine();

        if (choice == 1) {
            login.displayLogin();
        }
        else if (choice == 2) {
            register.createAccount();
        }
        else if (choice == 3) {
            System.out.println("Thank you for visiting Ticketmaster!");
        }
        else {
            System.out.println("Invalid selection.");
        }
    }
}
