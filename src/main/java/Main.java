
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");

            String input = scanner.nextLine().trim();

            if (input.isEmpty()) {
                continue;
            }

            String[] tokens = input.split("\\s+");
            String command = tokens[0];

            if (command.equals("exit")) {
                break;
            }

            if (command.equals("echo")) {
                for (int i = 1; i < tokens.length; i++) {
                    if (i > 1) {
                        System.out.print(" ");
                    }
                    System.out.print(tokens[i]);
                }
                System.out.println();
                continue;
            }

            if (command.equals("pwd")) {
                System.out.println(System.getProperty("user.dir"));
                continue;
            }

            System.out.println(command + ": command not found");
        }
    }
}
