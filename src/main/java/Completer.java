import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PushbackInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

public class Completer {

    public static List<String> complete(String line, Path cwd) {
        if (line.lastIndexOf(" ") == -1) {
            return commandCandidates(line);
        }
        String[] args = line.strip().replaceAll("\\s+", " ").split(" ");
        if(args.length > 0 && Builtin.getCompletions().containsKey(args[0])) {
            return scriptCandidates(line, cwd, args);
        }
        else {
            String filePrefix = "";
            if (args.length > 1) {
                filePrefix = args[args.length - 1];
            }
            return fileCompleter(filePrefix, cwd);
        }
    }

    private static List<String> fileCompleter(String prefix, Path currentDirectory) {
        try {
            List<String> files;
            String directoryPath;
            String filePrefix;
            if (prefix.endsWith("/")) {
                directoryPath = prefix;
                filePrefix = "";
            }
            else if (prefix.contains("/")) {
                List<String> prefixSplit = new java.util.ArrayList<>(List.of(prefix.split("/")));
                if (prefixSplit.size() < 2) {
                    return List.of();
                }
                filePrefix = prefixSplit.removeLast();
                directoryPath = String.join("/", prefixSplit);
            }
            else {
                directoryPath = "";
                filePrefix = prefix;
            }
            try (Stream<Path> paths = Files.list(currentDirectory.resolve(directoryPath))) {
                files = paths
                        .map(p -> {
                            if (Files.isDirectory(p)) {
                                return p.getFileName().toString() + "/";
                            }
                            return p.getFileName().toString();
                        })
                        .filter(string -> string.startsWith(filePrefix))
                        .sorted()
                        .toList();
            }
            if (files.size() < 2) {
                Optional<String> file = files.stream().findFirst();
                if (file.isPresent()) {
                    if (file.orElseThrow().endsWith("/")) {
                        return List.of(file.orElseThrow().substring(filePrefix.length()));
                    }
                    return List.of(file.orElseThrow().substring(filePrefix.length()) + " ");
                }
                else {
                    return List.of();
                }
            }
            else {
                String firstItem = files.getFirst();
                int longestPrefix = filePrefix.length();
                for (int i = 0; i < firstItem.length(); i++) {
                    if (i < filePrefix.length()) {
                        continue;
                    }
                    int copy = i + 1;
                    if (files.stream().allMatch(s -> s.startsWith(firstItem.substring(0, copy)))) {
                        longestPrefix = i + 1;
                    }
                    else {
                        break;
                    }

                }
                if (longestPrefix > filePrefix.length()) {
                    String commonPrefix = firstItem.substring(0, longestPrefix);
                    return List.of(commonPrefix.substring(filePrefix.length()));
                }
                return files;
            }
        }

        catch (IOException e) {
            return null;
        }
    }

    private static List<String> commandCandidates(String line) {
        List<String> externalExecutable;
        if (line.equals("ech")) {
            return List.of("o ");
        }
        else if (line.equals("exi")) {
            return List.of("t ");
        }
        else if ((externalExecutable = Environment.locateExecutableFileInPATHFromPrefix(line)) != null) {
            if (externalExecutable.size() == 1) {
                String singleExternalExecutable = externalExecutable.getFirst();
                return List.of(singleExternalExecutable + " ");
            }
            int longestPrefix = line.length();
            for (int i = 0; i < externalExecutable.getFirst().length(); i++) {
                if (i < line.length()) {
                    continue;
                }
                int copy = i + 1;
                if (externalExecutable.stream().allMatch(s -> s.startsWith(externalExecutable.getFirst().substring(0, copy)))) {
                    longestPrefix = i + 1;
                }
                else {
                    break;
                }

            }
            if (longestPrefix > line.length()) {
                String commonPrefix = externalExecutable.getFirst().substring(0, longestPrefix);
                String substring = commonPrefix.substring(line.length());
                return List.of(substring);
            }
            if (!externalExecutable.isEmpty()) {
                return externalExecutable;
            }
        }
        return List.of();
    }

    private static List<String> scriptCandidates(String line, Path cwd, String[] args) {
        String executablePath = Builtin.getCompletions().get(args[0]);
        ProcessBuilder pb = new ProcessBuilder();
        Map<String, String> env = pb.environment();
        env.put("COMP_LINE", line);
        env.put("COMP_POINT", String.valueOf(line.getBytes().length));
        if (args.length == 1 ) {
            pb.command().add(executablePath);
        }
        else {
            pb.command().add(executablePath);

            pb.command().add(args[0]);
            pb.command().add(args[args.length - 1]);
            pb.command().add(args[args.length - 2]);
        }
        try (Process process = pb.start()) {
            BufferedReader readerStd = new BufferedReader(new InputStreamReader(process.getInputStream()));
            List<String> completerResults = new ArrayList<>();
            String linePB;
            while ((linePB = readerStd.readLine()) != null) {
                completerResults.add(linePB);
            }
            if (!completerResults.isEmpty() && !completerResults.getFirst().equals("0") && completerResults.size() == 1) {
                String lineToAdd;
                if (args.length == 1) {
                    lineToAdd = completerResults.getFirst();
                }
                else {
                    lineToAdd = completerResults.getFirst().substring(args[args.length - 1].length());
                }
                return List.of(lineToAdd + " ");
            }
            else if (!completerResults.isEmpty() && !completerResults.getFirst().equals("0") && completerResults.size() > 0) {
                return completerResults;
            }
            else {
                return List.of();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return List.of();
    }
}
