
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public class Main {

    // ── Output helpers ───────────────────────────────────────────────────────
    private static void printOutput(String text, String redirectFile, boolean append) {
        if (redirectFile != null) {
            try {
                File f = new File(redirectFile);
                if (f.getParentFile() != null) {
                    f.getParentFile().mkdirs();
                }
                StandardOpenOption opt = append
                        ? StandardOpenOption.APPEND
                        : StandardOpenOption.TRUNCATE_EXISTING;
                Files.writeString(f.toPath(), text + "\n", StandardOpenOption.CREATE, opt);
            } catch (Exception e) {
            }
        } else {
            System.out.println(text);
        }
    }

    private static void initErrorFile(String filePath, boolean append) {
        try {
            File f = new File(filePath);
            if (f.getParentFile() != null) {
                f.getParentFile().mkdirs();
            }
            if (!append) {
                Files.writeString(f.toPath(), "",
                        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            } else if (!f.exists()) {
                Files.writeString(f.toPath(), "", StandardOpenOption.CREATE);
            }
        } catch (Exception e) {
        }
    }

    // ── Job tracking ─────────────────────────────────────────────────────────
    static class Job {

        int id;
        Process process;
        String command;

        Job(int id, Process process, String command) {
            this.id = id;
            this.process = process;
            this.command = command;
        }
    }

    static List<Job> jobs = new ArrayList<>();

    private static void reapJobs() {
        List<Job> completed = new ArrayList<>();
        for (int i = 0; i < jobs.size(); i++) {
            Job job = jobs.get(i);
            if (!job.process.isAlive()) {
                char marker = ' ';
                if (i == jobs.size() - 1) {
                    marker = '+';
                } else if (i == jobs.size() - 2) {
                    marker = '-';
                }
                System.out.printf("[%d]%c  %-24s %s%n", job.id, marker, "Done", job.command);
                completed.add(job);
            }
        }
        jobs.removeAll(completed);
    }

    // ── Tab-completion input reader ───────────────────────────────────────────
    private static final String[] BUILTINS = {"cd", "echo", "exit", "jobs", "pwd", "type"};

    private static String readLine(BufferedReader pipeReader) throws Exception {
        if (pipeReader != null) {
            return pipeReader.readLine();
        }

        StringBuilder input = new StringBuilder();
        while (true) {
            int ch = System.in.read();

            if (ch == -1) {
                return input.length() > 0 ? input.toString() : null;
            }

            if (ch == '\t') {
                String current = input.toString();
                List<String> matches = new ArrayList<>();
                for (String builtin : BUILTINS) {
                    if (builtin.startsWith(current)) {
                        matches.add(builtin);
                    }
                }
                if (matches.size() == 1) {
                    String remaining = matches.get(0).substring(current.length());
                    input.append(remaining).append(' ');
                    // PTY already echoed what user typed; we only print the new suffix
                    System.out.print(remaining + " ");
                    System.out.flush();
                }
                continue;
            }

            if (ch == '\n' || ch == '\r') {
                return input.toString();
            }

            // PTY echoes regular chars automatically — just record them
            input.append((char) ch);
        }
    }

    // ── Argument parser ───────────────────────────────────────────────────────
    private static List<String> parseArgs(String input) {
        List<String> argsList = new ArrayList<>();
        StringBuilder currentArg = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean isEscaped = false;
        boolean inArg = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (isEscaped) {
                currentArg.append(c);
                isEscaped = false;
                inArg = true;
            } else if (c == '\\') {
                if (inSingleQuotes) {
                    currentArg.append(c);
                    inArg = true;
                } else if (inDoubleQuotes) {
                    if (i + 1 < input.length()) {
                        char next = input.charAt(i + 1);
                        if (next == '"' || next == '\\' || next == '$' || next == '`' || next == '\n') {
                            currentArg.append(next);
                            i++;
                        } else {
                            currentArg.append(c);
                        }
                    } else {
                        currentArg.append(c);
                    }
                    inArg = true;
                } else {
                    isEscaped = true;
                    inArg = true;
                }
            } else if (c == '\'') {
                if (!inDoubleQuotes) {
                    inSingleQuotes = !inSingleQuotes;
                    inArg = true;
                } else {
                    currentArg.append(c);
                    inArg = true;
                }
            } else if (c == '"') {
                if (!inSingleQuotes) {
                    inDoubleQuotes = !inDoubleQuotes;
                    inArg = true;
                } else {
                    currentArg.append(c);
                    inArg = true;
                }
            } else if (Character.isWhitespace(c)) {
                if (inSingleQuotes || inDoubleQuotes) {
                    currentArg.append(c);
                    inArg = true;
                } else if (inArg) {
                    argsList.add(currentArg.toString());
                    currentArg.setLength(0);
                    inArg = false;
                }
            } else {
                currentArg.append(c);
                inArg = true;
            }
        }

        if (inArg) {
            argsList.add(currentArg.toString());
        }
        return argsList;
    }

    private static int getNextJobId() {
        if (jobs.isEmpty()) {
            return 1;
        }

        int max = 0;

        for (Job job : jobs) {
            max = Math.max(max, job.id);
        }

        return max + 1;
    }

    // ── Main loop ─────────────────────────────────────────────────────────────
    public static void main(String[] args) throws Exception {
        HashSet<String> inBuilt = new HashSet<>();
        for (String b : BUILTINS) {
            inBuilt.add(b);
        }

        String currentDir = Paths.get("").toAbsolutePath().toString();

        boolean isPiped = (System.console() == null);
        BufferedReader pipeReader = isPiped
                ? new BufferedReader(new InputStreamReader(System.in))
                : null;

        while (true) {
            reapJobs();
            System.out.print("$ ");
            System.out.flush();

            String input = readLine(pipeReader);
            if (input == null) {
                break;
            }

            input = input.trim();
            if (input.isEmpty()) {
                continue;
            }

            List<String> argsList = parseArgs(input);
            int pipeIndex = argsList.indexOf("|");

            if (pipeIndex != -1) {

                List<String> leftCmd
                        = new ArrayList<>(argsList.subList(0, pipeIndex));

                List<String> rightCmd
                        = new ArrayList<>(argsList.subList(pipeIndex + 1, argsList.size()));

                try {

                    ProcessBuilder pb1 = new ProcessBuilder(leftCmd);
                    pb1.directory(new File(currentDir));
                    pb1.redirectError(ProcessBuilder.Redirect.INHERIT);

                    ProcessBuilder pb2 = new ProcessBuilder(rightCmd);
                    pb2.directory(new File(currentDir));
                    pb2.redirectError(ProcessBuilder.Redirect.INHERIT);

                    Process p1 = pb1.start();
                    Process p2 = pb2.start();

                    Thread pipeThread = new Thread(() -> {
                        try (
                                var in = p1.getInputStream(); var out = p2.getOutputStream()) {
                            byte[] buffer = new byte[8192];
                            int n;

                            while ((n = in.read(buffer)) != -1) {
                                out.write(buffer, 0, n);
                                out.flush();
                            }

                            out.close();
                        } catch (Exception e) {
                        }
                    });

                    pipeThread.setDaemon(true);
                    pipeThread.start();

                    Thread outputThread = new Thread(() -> {
                        try (
                                var in = p2.getInputStream()) {
                            in.transferTo(System.out);
                            System.out.flush();
                        } catch (Exception e) {
                        }
                    });

                    outputThread.setDaemon(true);
                    outputThread.start();

                    p2.waitFor();

                    try {
                        p1.destroyForcibly();
                    } catch (Exception ignored) {
                    }

                    pipeThread.join();
                    outputThread.join();

                } catch (Exception e) {
                }

                continue;
            }
            if (argsList.isEmpty()) {
                continue;
            }

            // ── Redirection / background parsing ─────────────────────────────
            String redirectOutputFile = null;
            String redirectErrorFile = null;
            boolean appendOutput = false;
            boolean appendError = false;
            boolean runInBackground = false;
            List<String> commandArgs = new ArrayList<>();

            for (int i = 0; i < argsList.size(); i++) {
                String arg = argsList.get(i);
                if ((arg.equals(">") || arg.equals("1>")) && i + 1 < argsList.size()) {
                    redirectOutputFile = argsList.get(++i);
                    appendOutput = false;
                } else if ((arg.equals(">>") || arg.equals("1>>")) && i + 1 < argsList.size()) {
                    redirectOutputFile = argsList.get(++i);
                    appendOutput = true;
                } else if (arg.equals("2>") && i + 1 < argsList.size()) {
                    redirectErrorFile = argsList.get(++i);
                    appendError = false;
                } else if (arg.equals("2>>") && i + 1 < argsList.size()) {
                    redirectErrorFile = argsList.get(++i);
                    appendError = true;
                } else if (arg.equals("&") && i == argsList.size() - 1) {
                    runInBackground = true;
                } else {
                    commandArgs.add(arg);
                }
            }

            if (commandArgs.isEmpty()) {
                continue;
            }

            String cmd = commandArgs.get(0);
            String argscmd = commandArgs.size() > 1 ? commandArgs.get(1) : "";

            // ── Builtins ──────────────────────────────────────────────────────
            if (cmd.equals("exit")) {
                System.exit(0);

            } else if (cmd.equals("type")) {
                if (redirectErrorFile != null) {
                    initErrorFile(redirectErrorFile, appendError);
                }
                String output;
                if (inBuilt.contains(argscmd)) {
                    output = argscmd + " is a shell builtin";
                } else {
                    output = argscmd + ": not found";
                    String pathEnv = System.getenv("PATH");
                    if (pathEnv != null) {
                        for (String dir : pathEnv.split(File.pathSeparator)) {
                            File file = new File(dir, argscmd);
                            if (file.exists() && file.isFile() && file.canExecute()) {
                                output = argscmd + " is " + file.getAbsolutePath();
                                break;
                            }
                        }
                    }
                }
                printOutput(output, redirectOutputFile, appendOutput);

            } else if (cmd.equals("echo")) {
                if (redirectErrorFile != null) {
                    initErrorFile(redirectErrorFile, appendError);
                }
                printOutput(
                        String.join(" ", commandArgs.subList(1, commandArgs.size())),
                        redirectOutputFile, appendOutput);

            } else if (cmd.equals("pwd")) {
                if (redirectErrorFile != null) {
                    initErrorFile(redirectErrorFile, appendError);
                }
                printOutput(currentDir, redirectOutputFile, appendOutput);

            } else if (cmd.equals("cd")) {
                if (redirectErrorFile != null) {
                    initErrorFile(redirectErrorFile, appendError);
                }
                String pathStr = argscmd;
                if (pathStr.startsWith("~")) {
                    String homeDir = System.getenv("HOME");
                    if (homeDir == null) {
                        homeDir = System.getProperty("user.home");
                    }
                    pathStr = pathStr.replaceFirst("^~", homeDir);
                }
                Path resolvedPath = Paths.get(pathStr).isAbsolute()
                        ? Paths.get(pathStr).normalize()
                        : Paths.get(currentDir).resolve(pathStr).normalize();

                if (Files.exists(resolvedPath) && Files.isDirectory(resolvedPath)) {
                    currentDir = resolvedPath.toAbsolutePath().toString();
                } else {
                    String errText = "cd: " + argscmd + ": No such file or directory";
                    if (redirectErrorFile != null) {
                        try {
                            StandardOpenOption opt = appendError
                                    ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING;
                            Files.writeString(Paths.get(redirectErrorFile),
                                    errText + "\n", StandardOpenOption.CREATE, opt);
                        } catch (Exception e) {
                        }
                    } else {
                        System.out.println(errText);
                    }
                }

            } else if (cmd.equals("jobs")) {
                List<Job> doneJobs = new ArrayList<>();
                for (int i = 0; i < jobs.size(); i++) {
                    Job job = jobs.get(i);
                    char marker = ' ';
                    if (i == jobs.size() - 1) {
                        marker = '+';
                    } else if (i == jobs.size() - 2) {
                        marker = '-';
                    }
                    boolean alive = job.process.isAlive();

                    if (!alive) {
                        try {
                            job.process.exitValue();
                        } catch (IllegalThreadStateException e) {
                            alive = true;
                        }
                    }

                    if (alive) {
                        System.out.printf("[%d]%c  %-24s %s &%n",
                                job.id, marker, "Running", job.command);
                    } else {
                        System.out.printf("[%d]%c  %-24s %s%n",
                                job.id, marker, "Done", job.command);
                        doneJobs.add(job);
                    }
                }
                jobs.removeAll(doneJobs);

            } else {
                // ── External command ──────────────────────────────────────────
                String pathEnv = System.getenv("PATH");
                boolean found = false;
                if (pathEnv != null) {
                    for (String dir : pathEnv.split(File.pathSeparator)) {
                        File file = new File(dir, cmd);
                        if (file.exists() && file.isFile() && file.canExecute()) {
                            found = true;
                            break;
                        }
                    }
                }

                if (found) {
                    try {
                        ProcessBuilder pb = new ProcessBuilder(commandArgs.toArray(new String[0]));
                        pb.directory(new File(currentDir));

                        if (redirectOutputFile != null) {
                            File f = new File(redirectOutputFile);
                            if (f.getParentFile() != null) {
                                f.getParentFile().mkdirs();
                            }
                            pb.redirectOutput(appendOutput
                                    ? ProcessBuilder.Redirect.appendTo(f)
                                    : ProcessBuilder.Redirect.to(f));
                        } else {
                            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                        }

                        if (redirectErrorFile != null) {
                            File f = new File(redirectErrorFile);
                            if (f.getParentFile() != null) {
                                f.getParentFile().mkdirs();
                            }
                            pb.redirectError(appendError
                                    ? ProcessBuilder.Redirect.appendTo(f)
                                    : ProcessBuilder.Redirect.to(f));
                        } else {
                            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                        }

                        pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                        Process process = pb.start();

                        if (runInBackground) {
                            int jobId = getNextJobId();

                            jobs.add(
                                    new Job(
                                            jobId,
                                            process,
                                            String.join(" ", commandArgs)
                                    )
                            );

                            System.out.println("[" + jobId + "] " + process.pid());
                        } else {
                            process.waitFor();
                        }
                    } catch (Exception e) {
                    }
                } else {
                    if (redirectErrorFile != null) {
                        initErrorFile(redirectErrorFile, appendError);
                    }
                    System.out.println(cmd + ": command not found");
                }
            }
        }
    }
}
