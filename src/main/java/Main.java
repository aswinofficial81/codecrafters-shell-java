
import java.util.Scanner;

public class Main {

    public static void main(String[] args) throws Exception {
        // TODO: Uncomment the code below to pass the first stage
        Scanner sc = new Scanner(System.in);
        while (true) {
            System.out.print("$ ");
            String input = sc.nextLine();
            if (input.equals("exit 0")) {
                System.exit(0);
            }
            System.out.println(input + ": command not found");
        }
    }
}
