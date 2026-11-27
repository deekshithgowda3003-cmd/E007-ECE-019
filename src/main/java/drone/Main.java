package drone;

import java.io.IOException;
import java.nio.file.Path;

import drone.parser.PackCommandRunner;

public class Main {
    public static void main(String[] args) throws IOException {
        if (args.length < 1) {
            System.err.println("Usage: java -cp target/classes drone.Main <commands.txt> [outputDir]");
            System.exit(1);
        }
        Path out = Path.of(args.length > 1 ? args[1] : "output");
        PackCommandRunner runner = new PackCommandRunner(out);
        runner.run(Path.of(args[0]));

        if (!runner.errors().isEmpty()) {
            System.err.println("=== INPUT ERRORS / WARNINGS ===");
            runner.errors().forEach(System.err::println);
        }
    }
}