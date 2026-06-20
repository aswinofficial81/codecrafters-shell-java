
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Scanner;

public class Main {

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

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        Path currentDirectory
                = Paths.get(System.getProperty("user.dir"))
                        .toAbsolutePath()
                        .normalize();

        while (true) {
            System.out.print("$ ");

            String input = scanner.nextLine();

            if (input.trim().isEmpty()) {
                continue;
            }

            String[] tokens = input.trim().split("\\s+");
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
                System.out.println(currentDirectory);
                continue;
            }
            if (command.equals("cd")) {
                if (tokens.length < 2) {
                    continue;
                }

                Path target;
                String pathArg = tokens[1];

                if (pathArg.equals("~")) {
                    target = Paths.get(System.getenv("HOME"));
                } else if (Paths.get(pathArg).isAbsolute()) {
                    target = Paths.get(pathArg);
                } else {
                    target = currentDirectory.resolve(pathArg);
                }

                target = target.normalize();

                if (Files.exists(target) && Files.isDirectory(target)) {
                    currentDirectory = target;
                } else {
                    System.out.println("cd: " + pathArg + ": No such file or directory");
                }

                continue;
            }

            if (command.equals("type")) {
                if (tokens.length < 2) {
                    continue;
                }

                String cmd = tokens[1];

                if (cmd.equals("echo")
                        || cmd.equals("exit")
                        || cmd.equals("pwd")
                        || cmd.equals("type")
                        || cmd.equals("cd")) {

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

            Process process = new ProcessBuilder(tokens)
                    .directory(currentDirectory.toFile())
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
}
