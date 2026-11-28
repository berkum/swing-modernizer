package io.github.berkum.modernizer;

import io.github.berkum.modernizer.run.Step;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class CliTest {

    @TempDir
    Path tmp;

    @Test
    void help_listsEveryStepOfThePipeline_andTheEstimateCommands() {
        Cli.Result result = Cli.raw("--help");

        assertThat(result.exitCode()).isEqualTo(ExitCode.SUCCESS);
        assertThat(result.out()).contains(Arrays.stream(Step.values()).map(Step::id).toArray(String[]::new))
            .contains("estimate", "approve", "metrics");
    }

    @Test
    void version_isTheToolVersion() {
        Cli.Result result = Cli.raw("--version");

        assertThat(result.out().trim()).isEqualTo("modernize " + ToolVersion.current());
    }

    @Test
    void missingConfiguration_isAUsageError_withoutStackTrace() {
        Cli.Result result = new Cli(tmp.resolve("runs")).run("analyze", tmp.resolve("nope.yaml"));

        assertThat(result.exitCode()).isEqualTo(ExitCode.USAGE);
        assertThat(result.err()).contains("Configuration file not found").doesNotContain("\tat ");
    }

    @Test
    void unexpectedError_keepsItsStackTrace() throws Exception {
        FixtureApp app = FixtureApp.create(tmp);
        Path journal = tmp.resolve("runs").resolve(FixtureApp.NAME).resolve("metrics.jsonl");
        Files.createDirectories(journal.getParent());
        Files.writeString(journal, "{not json\n");

        Cli.Result result = new Cli(tmp.resolve("runs")).run("metrics", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.FAILURE);
        assertThat(result.err()).contains("\tat ");
    }

    @Test
    void metricsOfAnApplicationNeverRun_isAnEmptyReport() {
        FixtureApp app = FixtureApp.create(tmp);

        Cli.Result result = new Cli(tmp.resolve("runs")).run("metrics", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.SUCCESS);
        assertThat(result.out()).contains("| **total** | 0 |").contains("0 of 0 commands ran without calling a model (100 %)");
    }
}
