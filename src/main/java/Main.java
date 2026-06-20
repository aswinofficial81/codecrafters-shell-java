
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");

            String input = scanner.nextLine();

            if (input.trim().isEmpty()) {
                continue;
            }

            String[] tokens = input.trim().split("\\s+");
            String command = tokens[0];

            if (command.equals("exit")) {
                if (tokens.length > 1 && tokens[1].equals("0")) {
                    break;
                }
                continue;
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

            if (command.equals("type")) {
                if (tokens.length < 2) {
                    continue;
                }

                String cmd = tokens[1];

                if (cmd.equals("echo")
                        || cmd.equals("exit")
                        || cmd.equals("type")
                        || cmd.equals("pwd")) {

                    System.out.println(cmd + " is a shell builtin");
                } else {
                    String executable = findExecutable(cmd);

                    if (executable != null) {
                        System.out.println(cmd + " is " + executable);
                    } else {
                        System.out.println(cmd + ": not found");
                    }
                }
                continue;
            }

            String executable = findExecutable(command);

            if (executable == null) {
                System.out.println(command + ": command not found");
                continue;
            }

            List<String> processCommand = new ArrayList<>();
            processCommand.add(executable);

            for (int i = 1; i < tokens.length; i++) {
                processCommand.add(tokens[i]);
            }

            Process process = new ProcessBuilder(processCommand)
                    .redirectErrorStream(true)
                    .start();

            BufferedReader reader
                    = new BufferedReader(
                            new InputStreamReader(process.getInputStream()));

            String line;
            while ((line = reader.readLine()) != null) {
                System.out.println(line);
            }

            process.waitFor();
        }
    }

    private static String findExecutable(String command) {
        String pathEnv = System.getenv("PATH");

        if (pathEnv == null) {
            return null;
        }

        for (String dir : pathEnv.split(File.pathSeparator)) {
            Path path = Paths.get(dir, command);

            if (Files.exists(path)
                    && Files.isRegularFile(path)
                    && Files.isExecutable(path)) {
                return path.toString();
            }
        }

        return null;
    }
}
