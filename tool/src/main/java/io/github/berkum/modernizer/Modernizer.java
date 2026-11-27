package io.github.berkum.modernizer;

import io.github.berkum.modernizer.cli.ApproveCommand;
import io.github.berkum.modernizer.cli.EstimateCommand;
import io.github.berkum.modernizer.cli.MetricsCommand;
import io.github.berkum.modernizer.cli.StepCommand;
import picocli.CommandLine;
import picocli.CommandLine.Command;

/**
 * Entry point of the {@code modernize} CLI. Each pipeline step is a subcommand that reads its
 * inputs from disk and writes its outputs to disk, so that it can be replayed and tested alone.
 */
@Command(
    name = "modernize",
    mixinStandardHelpOptions = true,
    versionProvider = ToolVersion.class,
    description = "Extracts the business logic of a Java Swing application into a Spring Boot back-end.",
    subcommands = {
        StepCommand.Analyze.class,
        StepCommand.Map.class,
        StepCommand.Characterize.class,
        StepCommand.Extract.class,
        StepCommand.Generate.class,
        StepCommand.Verify.class,
        EstimateCommand.class,
        ApproveCommand.class,
        MetricsCommand.class,
    })
public final class Modernizer {

    public static void main(String[] args) {
        System.exit(commandLine().execute(args));
    }

    /** The configured command line, also used by the tests. */
    public static CommandLine commandLine() {
        return new CommandLine(new Modernizer())
            .setCaseInsensitiveEnumValuesAllowed(true)
            .setExecutionExceptionHandler(new ErrorHandler());
    }
}
