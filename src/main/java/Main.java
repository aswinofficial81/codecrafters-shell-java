
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {

    private static File findExecutable(String command) {
        String path = System.getenv("PATH");

        for (String dir : path.split(":")) {
            File file = new File(dir, command);

            if (file.exists() && file.canExecute()) {
                return file;
            }
        }

        return null;
    }

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");

            String command = sc.nextLine();
            String[] parts = command.split(" ", 2);

            if (command.equals("exit") || command.equals("exit 0")) {
                break;
            } else if (parts[0].equals("echo")) {
                if (parts.length > 1) {
                    System.out.println(parts[1]);
                } else {
                    System.out.println();
                }
            } else if (parts[0].equals("type")) {
                if (parts.length < 2) {
                    continue;
                }

                String cmd = parts[1];

                if (cmd.equals("echo")
                        || cmd.equals("exit")
                        || cmd.equals("type")) {

                    System.out.println(cmd + " is a shell builtin");
                } else {
                    File executable = findExecutable(cmd);

                    if (executable != null) {
                        System.out.println(cmd + " is " + executable.getAbsolutePath());
                    } else {
                        System.out.println(cmd + ": not found");
                    }
                }
            } else {
                File executable = findExecutable(parts[0]);

                if (executable != null) {
                    try {
                        String[] cmdParts = command.split(" ");

                        List<String> cmd = new ArrayList<>();
                        cmd.add(executable.getAbsolutePath());

                        for (int i = 1; i < cmdParts.length; i++) {
                            cmd.add(cmdParts[i]);
                        }

                        ProcessBuilder pb = new ProcessBuilder(cmd);
                        pb.redirectErrorStream(true);

                        Process process = pb.start();

                        BufferedReader reader = new BufferedReader(
                                new InputStreamReader(process.getInputStream()));

                        String line;
                        while ((line = reader.readLine()) != null) {
                            System.out.println(line);
                        }

                        process.waitFor();

                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                } else {
                    System.out.println(command + ": command not found");
                }
            }
        }
    }
}
