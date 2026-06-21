
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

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

    private static List<String> parseCommand(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (inDoubleQuotes && c == '\\') {
                if (i + 1 < input.length()) {
                    char next = input.charAt(i + 1);

                    if (next == '"' || next == '\\') {
                        current.append(next);
                        i++;
                    } else {
                        current.append('\\');
                    }
                } else {
                    current.append('\\');
                }
                continue;
            }

            if (!inSingleQuotes && !inDoubleQuotes && c == '\\') {
                if (i + 1 < input.length()) {
                    current.append(input.charAt(i + 1));
                    i++;
                }
                continue;
            }

            if (c == '\'' && !inDoubleQuotes) {
                inSingleQuotes = !inSingleQuotes;
                continue;
            }

            if (c == '"' && !inSingleQuotes) {
                inDoubleQuotes = !inDoubleQuotes;
                continue;
            }

            if (Character.isWhitespace(c)
                    && !inSingleQuotes
                    && !inDoubleQuotes) {

                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
        }

        if (current.length() > 0) {
            tokens.add(current.toString());
        }

        return tokens;
    }

    private static String readLineWithCompletion() throws Exception {
        StringBuilder input = new StringBuilder();

        while (true) {
            int ch = System.in.read();

            if (ch == -1) {
                return input.toString();
            }

            if (ch == '\t') {
                String[] builtins = {
                    "echo", "exit", "type",
                    "pwd", "cd", "jobs"
                };

                String current = input.toString();
                List<String> matches = new ArrayList<>();

                for (String builtin : builtins) {
                    if (builtin.startsWith(current)) {
                        matches.add(builtin);
                    }
                }

                if (matches.size() == 1) {
                    String completion = matches.get(0);
                    String remaining = completion.substring(current.length());

                    input.append(remaining);
                    input.append(' ');

                    // Print the exact completed suffix + space and flush immediately
                    System.out.print(remaining + " ");
                    System.out.flush();
                } else {
                    // If no match or multiple matches, trigger a terminal bell ring
                    System.out.print("\u0007");
                    System.out.flush();
                }
                continue;
            }

            if (ch == '\n' || ch == '\r') {
                return input.toString();
            }

            input.append((char) ch);
        }
    }

    public static void main(String[] args) throws Exception {

        Path currentDirectory = Paths.get(System.getProperty("user.dir"))
                .toAbsolutePath()
                .normalize();

        // Detect if we're running interactively (real TTY) or piped (tester/script)
        boolean interactive = System.console() != null;
        BufferedReader pipeReader = interactive
                ? null
                : new BufferedReader(new InputStreamReader(System.in));

        while (true) {
            System.out.print("$ ");
            System.out.flush();

            String input;
            if (interactive) {
                input = readLineWithCompletion();
            } else {
                input = pipeReader.readLine();
                if (input == null) {
                    break; // EOF — tester closed stdin
                }
            }

            if (input.trim().isEmpty()) {
                continue;
            }

            List<String> parsed = parseCommand(input);

            boolean redirectStdout = false;
            boolean redirectStderr = false;
            boolean appendStderr = false;
            boolean appendStdout = false;

            String stdoutFile = null;
            String stderrFile = null;

            for (int i = 0; i < parsed.size(); i++) {
                String token = parsed.get(i);

                if (token.equals(">") || token.equals("1>")) {
                    redirectStdout = true;
                    stdoutFile = parsed.get(i + 1);
                    parsed = new ArrayList<>(parsed.subList(0, i));
                    break;
                }

                if (token.equals(">>") || token.equals("1>>")) {
                    redirectStdout = true;
                    appendStdout = true;
                    stdoutFile = parsed.get(i + 1);
                    parsed = new ArrayList<>(parsed.subList(0, i));
                    break;
                }

                if (token.equals("2>")) {
                    redirectStderr = true;
                    stderrFile = parsed.get(i + 1);
                    parsed = new ArrayList<>(parsed.subList(0, i));
                    break;
                }

                if (token.equals("2>>")) {
                    redirectStderr = true;
                    appendStderr = true;
                    stderrFile = parsed.get(i + 1);
                    parsed = new ArrayList<>(parsed.subList(0, i));
                    break;
                }
            }

            if (parsed.isEmpty()) {
                continue;
            }

            String command = parsed.get(0);
            String[] tokens = parsed.toArray(new String[0]);

            // ── Builtins ────────────────────────────────────────────────────
            if (command.equals("exit")) {
                break;
            }

            if (command.equals("echo")) {
                StringBuilder output = new StringBuilder();

                for (int i = 1; i < tokens.length; i++) {
                    if (i > 1) {
                        output.append(" ");
                    }
                    output.append(tokens[i]);
                }

                if (redirectStdout) {
                    Path outPath = currentDirectory.resolve(stdoutFile);
                    if (appendStdout) {
                        Files.writeString(outPath,
                                output + System.lineSeparator(),
                                java.nio.file.StandardOpenOption.CREATE,
                                java.nio.file.StandardOpenOption.APPEND);
                    } else {
                        Files.writeString(outPath,
                                output + System.lineSeparator());
                    }
                } else {
                    System.out.println(output);
                }

                if (redirectStderr) {
                    Path errPath = currentDirectory.resolve(stderrFile);
                    if (appendStderr) {
                        Files.writeString(errPath, "",
                                java.nio.file.StandardOpenOption.CREATE,
                                java.nio.file.StandardOpenOption.APPEND);
                    } else {
                        Files.writeString(errPath, "");
                    }
                }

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

                String pathArg = tokens[1];
                Path target;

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

            // jobs builtin — empty implementation, produces no output
            if (command.equals("jobs")) {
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
                        || cmd.equals("cd")
                        || cmd.equals("jobs")) {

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

            // ── External commands ────────────────────────────────────────────
            String executable = findExecutable(command);

            if (executable == null) {
                System.out.println(command + ": command not found");
                continue;
            }

            ProcessBuilder pb = new ProcessBuilder(parsed);
            pb.directory(currentDirectory.toFile());

            if (redirectStdout) {
                File outFile = currentDirectory.resolve(stdoutFile).toFile();
                if (appendStdout) {
                    pb.redirectOutput(ProcessBuilder.Redirect.appendTo(outFile));
                } else {
                    pb.redirectOutput(outFile);
                }
            }

            if (redirectStderr) {
                File errFile = currentDirectory.resolve(stderrFile).toFile();
                if (appendStderr) {
                    pb.redirectError(ProcessBuilder.Redirect.appendTo(errFile));
                } else {
                    pb.redirectError(errFile);
                }
            }

            Process process = pb.start();

            BufferedReader stdout = new BufferedReader(
                    new InputStreamReader(process.getInputStream()));
            BufferedReader stderr = new BufferedReader(
                    new InputStreamReader(process.getErrorStream()));

            String line;

            if (!redirectStdout) {
                while ((line = stdout.readLine()) != null) {
                    System.out.println(line);
                }
            }

            if (!redirectStderr) {
                while ((line = stderr.readLine()) != null) {
                    System.out.println(line);
                }
            }

            process.waitFor();
        }
    }
}
