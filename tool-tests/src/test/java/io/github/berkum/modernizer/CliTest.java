package io.github.berkum.modernizer;

import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.steps.verify.ConversionScore;
import io.github.berkum.modernizer.steps.verify.VerifyStep;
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

    @Test
    void metrics_endWithTheConversionRateOfTheLastVerification_whenItHasOne() throws Exception {
        FixtureApp app = FixtureApp.create(tmp);
        Path verify = Files.createDirectories(tmp.resolve("runs").resolve(FixtureApp.NAME).resolve(Step.VERIFY.directory()));
        Path report = verify.resolve(VerifyStep.REPORT_JSON);
        Cli cli = new Cli(tmp.resolve("runs"));

        Files.writeString(report, "{\"application\":\"app\",\"builds\":[],\"started\":true,\"cases\":0,\"differentCases\":0,"
            + "\"differences\":[],\"scenarios\":[],\"endToEnd\":[]}");
        assertThat(cli.run("metrics", app.config()).out()).doesNotContain("Conversion rate");

        Files.writeString(report, "{\"application\":\"app\",\"builds\":[],\"started\":true,\"cases\":0,\"differentCases\":0,"
            + "\"differences\":[],\"scenarios\":[],\"endToEnd\":[],"
            + "\"conversion\":{\"rules\":10,\"proven\":6,\"failed\":0,\"tangled\":1,\"external\":1,\"unproven\":2}}");
        assertThat(cli.run("metrics", app.config()).out())
            .contains("Conversion rate: 60,0 % of the business rules converted with a proof of equivalence (6 of 10)")
            .contains("1 to untangle, 2 without a reference, 1 calling a remote service, 0 with a difference")
            .contains(ConversionScore.SERVICES_URL);
    }
}
