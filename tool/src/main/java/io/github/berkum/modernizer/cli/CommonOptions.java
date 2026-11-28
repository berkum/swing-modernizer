package io.github.berkum.modernizer.cli;

import io.github.berkum.modernizer.ai.AnthropicAiGateway;
import io.github.berkum.modernizer.ai.Pricing;
import io.github.berkum.modernizer.config.ConfigLoader;
import io.github.berkum.modernizer.run.StepRunner;
import io.github.berkum.modernizer.run.Workspace;
import io.github.berkum.modernizer.steps.verify.ConversionScore;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;
import picocli.CommandLine.Model.CommandSpec;

import java.nio.file.Path;
import java.time.Clock;
import java.util.UUID;

/** What every command takes: the configuration of the application and where the runs go. */
public abstract class CommonOptions {

    @Parameters(index = "0", paramLabel = "<config>", description = "YAML configuration of the application")
    Path config;

    @Option(names = "--runs", paramLabel = "<dir>", defaultValue = "runs",
        description = "Directory of the outputs, one sub-directory per application (default: ${DEFAULT-VALUE})")
    Path runs;

    @Spec
    CommandSpec spec;

    /** Identifies the CLI invocation in the metrics journal. */
    final String invocation = UUID.randomUUID().toString();

    Workspace workspace() {
        return new Workspace(ConfigLoader.load(config), runs);
    }

    /** Ends the output with the conversion rate of the last verification, when there is one. */
    void printConversion(Workspace workspace) {
        ConversionScore.lastOf(workspace).ifPresent(score -> spec.commandLine().getOut().print(score.toText()));
        spec.commandLine().getOut().flush();
    }

    StepRunner runner(Workspace workspace) {
        return new StepRunner(workspace, cfg -> AnthropicAiGateway.fromEnvironment(cfg.ai().model()),
            Pricing.load(), Clock.systemUTC(), invocation, spec.commandLine().getOut());
    }
}
