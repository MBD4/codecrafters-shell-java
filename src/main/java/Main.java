import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PushbackInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.*;

public class Main {
    public static void main(String[] args) throws Exception {

        // gets the absolute PATH of the current directory the program runs in
        Path currentDirectory = Paths.get(System.getProperty("user.dir")).toAbsolutePath();

        while (true) {
            stty("-icanon", "-echo");
            System.out.print("$ ");
            String line = null;
            try {
                line = readLine(currentDirectory);
            } finally {
                stty("icanon", "echo");
                if (line == null) {
                    System.exit(0);
                }
            }
            Input input = Parser.parseInitialInput(line);

            if (input == null) {
                continue;
            }

            Redirect redirect = Parser.parseRedirectInput(input);

            Output output = Builtin.executeInput(input, currentDirectory, redirect);
            currentDirectory = output.directory();
            if (output.stdOut() == null && output.stdErr() == null) {
                continue;
            }
            if (redirect != Redirect.NONE) {
                writeFile(redirect, output, currentDirectory);
            }
            else {
                if (output.stdErr() != null) {
                    System.out.println(output.stdErr());
                }
                if (output.stdOut() != null) {
                    System.out.println((output.stdOut()));
                }
            }
            String backgroundJobs = Builtin.getDoneJobs(currentDirectory).stdOut();
            if (backgroundJobs != null && !backgroundJobs.isBlank()) {
                System.out.println(backgroundJobs);
            }
        }
    }


    private static void writeFile(Redirect redirect, Output output, Path currentDirectory) {
        try {
            String text;
            if (redirect.target() == Redirect.Target.STDERR) {
                text = output.stdErr();
            }
            else {
                text = output.stdOut();
            }
            if (text == null) {
                text = "";
            }
            if (!text.isEmpty() && !text.endsWith(System.lineSeparator())) {
                text += System.lineSeparator();
            }
            if (redirect.append()) {
                Files.writeString(currentDirectory.resolve(redirect.file()), text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            }
            else {
                Files.writeString(currentDirectory.resolve(redirect.file()), text);
            }
            if (redirect.target() == Redirect.Target.STDERR) {
                if (output.stdOut() != null) {
                    System.out.println((output.stdOut()));
                }
            }
            else {
                if (output.stdErr() != null) {
                    System.out.println((output.stdErr()));
                }
            }
        }
        catch (IOException e) {
            System.out.println("error:" + e.getMessage());
        }
    }

    private static void stty(String... args) throws Exception{
        String[] cmd = new String[args.length + 1];
        cmd[0] = "stty";
        System.arraycopy(args, 0, cmd, 1, args.length);
        new ProcessBuilder(cmd).redirectInput(ProcessBuilder.Redirect.INHERIT).start().waitFor();
    }

    private static String readLine(Path currentDirectory) throws  IOException {
        StringBuilder buffer = new StringBuilder();
        PushbackInputStream in = new PushbackInputStream(System.in);
        while (true) {
            int c = in.read();
            if (c == -1) {
                return null;
            }
            else if (c == '\n' || c == '\r') {
                System.out.print("\n");
                System.out.flush();
                return buffer.toString();
            }
            else if (c == '\t') {
                List<String> result = Completer.complete(buffer.toString(), currentDirectory);
                if (result.isEmpty()) {
                    System.out.print("\u0007");
                }
                else if (result.size() == 1) {
                    buffer.append(result.getFirst());
                    System.out.print(result.getFirst());
                }
                else {
                    System.out.print("\u0007");
                    c = in.read();
                    if (c == -1) {
                        return null;
                    }
                    if (c == '\t') {
                        System.out.println();
                        for (String temp : result) {
                            System.out.print(temp + "  ");
                        }
                        System.out.println();
                        System.out.print("$ " + buffer);
                    }
                    else {
                        in.unread(c);
                    }
                }
            }
            else if (c == 127 || c == 8) {
                if (!buffer.isEmpty()) {
                    buffer.deleteCharAt(buffer.length() - 1);
                    System.out.print("\b \b");
                }
            }
            else {
                buffer.append((char) c);
                System.out.print((char) c);
            }
            System.out.flush();
        }
    }
}
