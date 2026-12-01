import java.util.Scanner;
public class Main {
    public static void main(String[] args){
        Scanner input = new Scanner(System.in);

        String username, password;

        System.out.print("Username: ");
        username = input.nextLine();

        System.out.print("Password: ");
        password = input.nextLine();

        if(username.equals("userexample") && password.equals("password")){
            System.out.println("Welcome User!");
        } else{
            System.out.println("Incorrect username and/or password. Please re-enter.");
        }
    }
}
