package io.github.berkum.modernizer;

import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Runs the CLI in-process and captures what it prints. */
public final class Cli {

    public record Result(int exitCode, String out, String err) {}

    private final Path runs;

    public Cli(Path runs) {
        this.runs = runs;
    }

    public Result run(String command, Path config, String... options) {
        List<String> args = new ArrayList<>(List.of(command, config.toString(), "--runs", runs.toString()));
        args.addAll(List.of(options));
        return raw(args.toArray(String[]::new));
    }

    public static Result raw(String... args) {
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        CommandLine commandLine = Modernizer.commandLine();
        commandLine.setOut(new PrintWriter(out, true));
        commandLine.setErr(new PrintWriter(err, true));
        int exitCode = commandLine.execute(args);
        return new Result(exitCode, out.toString(), err.toString());
    }
}
