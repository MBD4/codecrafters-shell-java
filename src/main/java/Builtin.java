import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class Builtin {
    private final static List<String> builtins = List.of("exit", "echo", "type", "pwd", "cd", "complete", "jobs");
    private static Map<String, String> completions = new HashMap<>();
    private static List<Job> jobs = new ArrayList<>();

    public static Output executeInput(Input input, Path currentDirectory, Redirect redirect) {
        String command = input.command();
        new Output(currentDirectory, null, null);
        switch (command) {
            case "exit" -> executeExit();
            case "echo" -> {
                return executeEcho(input, currentDirectory);
            }
            case "type" -> {
                return executeType(input, currentDirectory);
            }
            case "pwd" -> {
                return executePwd(currentDirectory);
            }
            case "cd" -> {
                return executeCd(input, currentDirectory);
            }
            case "complete" -> {
                return executeComplete(input, currentDirectory);
            }
            case "jobs" -> {
                return executeJobs(input, currentDirectory);
            }
            default -> {
                if (Environment.locateExecutableFileInPATH(command) != null) {
                    return executeExecutableFile(input, currentDirectory, redirect);
                }
                else {
                    return new Output(currentDirectory, null, command + ": command not found");
                }
            }
        }
        throw new RuntimeException("this line in Builtin.executeInput should never be reached");
    }

    private static void executeExit() {
        System.exit(0);
    }

    private static Output executeEcho(Input input, Path currentDirectory) {
        return new Output(currentDirectory, String.join(" ", input.args()), null);
    }

    private static Output executeType(Input input, Path currentDirectory) {
        if (input.args().isEmpty()) {
            return new Output(currentDirectory, null, null);
        }
        String fileToCheck = input.args().getFirst();
        String executableFile = Environment.locateExecutableFileInPATH(fileToCheck);
        StringBuilder sb = new StringBuilder();
        String stdOut = null;
        String stdErr = null;
        if (builtins.contains(fileToCheck)) {
            stdOut = fileToCheck + " is a shell builtin";
        }
        else if (executableFile != null) {
            stdOut = fileToCheck + " is " + executableFile;
        }
        else {
            stdErr = fileToCheck + ": not found";
        }
        return new Output(currentDirectory, stdOut, stdErr);
    }

    private static Output executePwd(Path currentDirectory) {
        return new Output(currentDirectory, currentDirectory.toString(), null);
    }

    private static Output executeCd(Input input, Path currentDirectory) {
        if (input.args().isEmpty()) {
            return new Output(currentDirectory, null, null);
        }
        Path newDirectory = Parser.parseNewDirectory(input.args().getFirst(), currentDirectory);
        if (Files.isDirectory(newDirectory)) {
            return new Output(newDirectory, null, null);
        } else {
            return new Output(currentDirectory, null, "cd: " + newDirectory + ": No such file or directory");
        }
    }

    private static Output executeComplete(Input input, Path currentDirectory) {
        String flag = input.args().getFirst();
        switch (flag) {
            case "-p" -> {
                if (input.args().size() < 2) {
                    return new Output(currentDirectory, null, "-p flag should have more args");
                } else if (!completions.containsKey(input.args().get(1))) {
                    return new Output(currentDirectory, "complete: " + input.args().get(1) + ": no completion specification", null);
                } else {
                    return new Output(currentDirectory, "complete -C '" + completions.get(input.args().get(1)) + "' " + input.args().get(1), null);
                }
            }
            case "-C" -> {
                if (input.args().size() < 3) {
                    return new Output(currentDirectory, null, "-C flag should have more args");
                } else {
                    completions.put(input.args().get(2), input.args().get(1));
                    return new Output(currentDirectory, null, null);
                }
            }
            case "-r" -> {
                if (input.args().size() < 2) {
                    return new Output(currentDirectory, null, "-r flag should have more args");
                } else {
                    completions.remove(input.args().get(1));
                    return new Output(currentDirectory, null, null);
                }
            }
        }
        return new Output(currentDirectory, null, "Error: this line should never be reached");
    }

    private static Output executeJobs(Input input, Path currentDirectory) {
        if (jobs.isEmpty()) {
            return new Output(currentDirectory, null, null);
        }
        StringBuilder sb = new StringBuilder();
        List<Job> jobsToRemove = new ArrayList<>();
        for  (int i = 0; i < jobs.size(); i++) {
            Job temp = jobs.get(i);
            long pid = temp.pid();
            boolean isRunning = ProcessHandle.of(pid)
                    .map(ProcessHandle::isAlive)
                    .orElse(false);
            String stringState;
            String commandArgs = temp.commandAndArgs();
            if (isRunning) {
                stringState = "Running";
            }
            else {
                stringState = "Done    ";
                commandArgs = commandArgs.substring(0, commandArgs.length() - 2);
                jobsToRemove.add(temp);
            }
            if (i == jobs.size() - 1) {
                sb.append("[").append(temp.jobNumber()).append("]+  ").append(stringState).append("                 ").append(commandArgs);
            }
            else if (i == jobs.size() - 2) {
                sb.append("[").append(temp.jobNumber()).append("]-  ").append(stringState).append("                 ").append(commandArgs).append(System.lineSeparator());
            }
            else {
                sb.append("[").append(temp.jobNumber()).append("]   ").append(stringState).append("                 ").append(commandArgs).append(System.lineSeparator());
            }

        }
        jobs.removeAll(jobsToRemove);
        return new Output(currentDirectory, sb.toString(), null);
    }

    public static Output getDoneJobs(Path currentDirectory) {
        if (jobs.isEmpty()) {
            return new Output(currentDirectory, null, null);
        }
        StringBuilder sb = new StringBuilder();
        List<Job> jobsToRemove = new ArrayList<>();
        for  (int i = 0; i < jobs.size(); i++) {
            Job temp = jobs.get(i);
            long pid = temp.pid();
            boolean isRunning = ProcessHandle.of(pid)
                    .map(ProcessHandle::isAlive)
                    .orElse(false);
            String stringState;
            String commandArgs = temp.commandAndArgs();
            if (isRunning) {
                continue;
            }
            stringState = "Done    ";
            commandArgs = commandArgs.substring(0, commandArgs.length() - 2);
            jobsToRemove.add(temp);
            if (i == jobs.size() - 1) {
                sb.append("[").append(temp.jobNumber()).append("]+  ").append(stringState).append("                 ").append(commandArgs);
            }
            else if (i == jobs.size() - 2) {
                sb.append("[").append(temp.jobNumber()).append("]-  ").append(stringState).append("                 ").append(commandArgs).append(System.lineSeparator());
            }
            else {
                sb.append("[").append(temp.jobNumber()).append("]   ").append(stringState).append("                 ").append(commandArgs).append(System.lineSeparator());
            }

        }
        jobs.removeAll(jobsToRemove);
        return new Output(currentDirectory, sb.toString(), null);
    }

    public static int getNewJobNumber() {
        return jobs.stream()
                .map(Job::jobNumber)
                .max(Integer::compare)
                .map(max -> max + 1)
                .orElse(1);
    }

    private static Output executeExecutableFile(Input input, Path currentDirectory, Redirect redirect) {
        return Executer.runExecutableFile(input, currentDirectory, redirect);
    }

    public static List<String> getBuiltins() {
        return builtins;
    }

    public static Map<String, String> getCompletions() {
        return completions;
    }

    public static List<Job> getJobs() {
        return jobs;
    }
}
