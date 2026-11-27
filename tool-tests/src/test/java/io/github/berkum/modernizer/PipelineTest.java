package io.github.berkum.modernizer;

import io.github.berkum.modernizer.estimate.Approval;
import io.github.berkum.modernizer.estimate.Estimate;
import io.github.berkum.modernizer.estimate.Estimator;
import io.github.berkum.modernizer.estimate.StepEstimate;
import io.github.berkum.modernizer.metrics.MetricEvent;
import io.github.berkum.modernizer.metrics.MetricsJournal;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.run.StepManifest;
import io.github.berkum.modernizer.steps.analyze.AnalyzeStep;
import io.github.berkum.modernizer.steps.analyze.SourceInventory;
import io.github.berkum.modernizer.steps.analyze.SourceInventory.Size;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** The pipeline through the CLI, on the fixture application. */
class PipelineTest {

    @TempDir
    Path tmp;

    private FixtureApp app;
    private Cli cli;
    private Path workspace;

    @BeforeEach
    void setUp() {
        app = FixtureApp.create(tmp);
        cli = new Cli(tmp.resolve("runs"));
        workspace = tmp.resolve("runs").resolve(FixtureApp.NAME);
    }

    private static Size sizeOf(List<FixtureApp.SourceFile> files) {
        return files.stream().map(f -> new Size(1, f.lines(), f.bytes())).reduce(Size.ZERO, Size::plus);
    }

    private SourceInventory inventory() {
        return Json.read(workspace.resolve(Step.ANALYZE.directory()).resolve(AnalyzeStep.INVENTORY_FILE),
            SourceInventory.class);
    }

    private List<MetricEvent> events() {
        return new MetricsJournal(workspace.resolve("metrics.jsonl")).events();
    }

    @Test
    void analyze_countsTheApplicationApartFromTheExcludedCode_perSourceRoot() {
        Cli.Result result = cli.run("analyze", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.SUCCESS);
        SourceInventory inventory = inventory();
        assertThat(inventory.application()).isEqualTo(sizeOf(FixtureApp.applicationFiles()));
        assertThat(inventory.excluded()).isEqualTo(sizeOf(FixtureApp.excludedFiles()));
        for (String root : FixtureApp.ROOTS) {
            List<FixtureApp.SourceFile> inRoot = FixtureApp.FILES.stream().filter(f -> f.root().equals(root)).toList();
            assertThat(inventory.roots()).contains(new SourceInventory.Root(root,
                sizeOf(inRoot.stream().filter(f -> !f.excluded()).toList()),
                sizeOf(inRoot.stream().filter(FixtureApp.SourceFile::excluded).toList())));
        }
        List<FixtureApp.SourceFile> own = FixtureApp.applicationFiles();
        assertThat(inventory.ui()).isEqualTo(own.stream().filter(FixtureApp.SourceFile::ui).count());
        assertThat(inventory.sql()).isEqualTo(own.stream().filter(FixtureApp.SourceFile::sql).count());
        assertThat(inventory.uiAndSql()).isEqualTo(own.stream().filter(f -> f.ui() && f.sql()).count());
    }

    @Test
    void analyze_writesItsManifest_andAppendsItsMetrics() {
        cli.run("analyze", app.config());

        StepManifest manifest = Json.read(workspace.resolve(Step.ANALYZE.directory()).resolve(StepManifest.FILE_NAME),
            StepManifest.class);
        assertThat(manifest.status()).isEqualTo(StepManifest.Status.SUCCEEDED);
        assertThat(manifest.step()).isEqualTo(Step.ANALYZE.id());
        assertThat(manifest.inputFingerprint()).matches("[0-9a-f]{64}");
        assertThat(manifest.outputs()).containsExactly(AnalyzeStep.INVENTORY_FILE, AnalyzeStep.FACTS_FILE);
        assertThat(manifest.toolVersion()).isEqualTo(ToolVersion.current());

        MetricEvent event = events().getFirst();
        assertThat(event.command()).isEqualTo(Step.ANALYZE.id());
        assertThat(event.outcome()).isEqualTo(MetricEvent.SUCCEEDED);
        assertThat(event.application()).isEqualTo(FixtureApp.NAME);
        assertThat(event.durationMs()).isNotNegative();
        assertThat(event.ai().calls()).isZero();
        assertThat(event.deterministic()).containsEntry(AnalyzeStep.COUNTER_FILES, (long) FixtureApp.FILES.size())
            .containsEntry(AnalyzeStep.COUNTER_LINES, FixtureApp.FILES.stream().mapToLong(FixtureApp.SourceFile::lines).sum())
            .containsEntry("methods-analysed", (long) FixtureApp.METHODS.size());
    }

    @Test
    void analyzeTwiceOnUnchangedSources_skipsTheSecondRun_unlessForced() {
        cli.run("analyze", app.config());

        Cli.Result second = cli.run("analyze", app.config());
        Cli.Result forced = cli.run("analyze", app.config(), "--force");

        assertThat(second.exitCode()).isEqualTo(ExitCode.SUCCESS);
        assertThat(second.out()).contains("up to date");
        assertThat(forced.out()).contains("done in");
        assertThat(events()).extracting(MetricEvent::outcome)
            .containsExactly(MetricEvent.SUCCEEDED, MetricEvent.SKIPPED, MetricEvent.SUCCEEDED);
    }

    @Test
    void analyzeAfterASourceChanges_runsAgain() {
        cli.run("analyze", app.config());
        app.editSource(FixtureApp.FILES.getFirst(), "package app.ui;\npublic class Screen {}\n");

        assertThat(cli.run("analyze", app.config()).out()).contains("done in");
        assertThat(inventory().ui()).isEqualTo(FixtureApp.applicationFiles().stream().filter(FixtureApp.SourceFile::ui).count() - 1);
    }

    @Test
    void sourceThatIsNotUtf8_isStillCounted() throws Exception {
        Path latin1 = app.dir().resolve("more/app/domain/Legacy.java");
        String content = "package app.domain;\n// Écran\nclass Legacy {}\n";
        Files.write(latin1, content.getBytes(StandardCharsets.ISO_8859_1));

        cli.run("analyze", app.config());

        Size expected = sizeOf(FixtureApp.applicationFiles())
            .plus(new Size(1, content.lines().count(), content.getBytes(StandardCharsets.ISO_8859_1).length));
        assertThat(inventory().application()).isEqualTo(expected);
    }

    @Test
    void withAiEnabled_estimate_sizesTheMappingFromTheInventory_andMarksTheLaterStepsNotYetEstimable() {
        app.writeConfig(FixtureApp.aiEnabledConfig());
        cli.run("analyze", app.config());

        Cli.Result result = cli.run("estimate", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.SUCCESS);
        Estimate estimate = Json.read(workspace.resolve("estimate.json"), Estimate.class);
        var facts = Json.read(workspace.resolve(Step.ANALYZE.directory()).resolve(AnalyzeStep.FACTS_FILE),
            io.github.berkum.modernizer.steps.analyze.facts.AnalysisFacts.class).summary();
        long expectedInput = (long) Math.ceil(facts.withLogicBytes() / io.github.berkum.modernizer.config.ConfigLoader.DEFAULT_BYTES_PER_TOKEN)
            + facts.withLogic() * Estimator.INSTRUCTION_TOKENS_PER_CALL;
        StepEstimate map = estimate.steps().getFirst();
        assertThat(map.step()).isEqualTo(Step.MAP.id());
        assertThat(map.estimable()).isTrue();
        assertThat(map.calls()).isEqualTo(facts.withLogic()).isPositive();
        assertThat(map.inputTokens()).isEqualTo(expectedInput);
        assertThat(map.outputTokens()).isEqualTo((long) Math.ceil(
            expectedInput * io.github.berkum.modernizer.config.ConfigLoader.DEFAULT_OUTPUT_TOKENS_PER_INPUT));
        assertThat(estimate.steps()).extracting(StepEstimate::step)
            .containsExactly(java.util.Arrays.stream(Step.aiAssistableSteps()).map(Step::id).toArray(String[]::new));
        assertThat(estimate.steps().subList(1, estimate.steps().size())).allSatisfy(step -> {
            assertThat(step.estimable()).isFalse();
            assertThat(step.totalTokens()).isZero();
        });
        assertThat(result.out()).contains(String.valueOf(map.inputTokens())).contains("Nothing has been spent");
        assertThat(events().getLast().command()).isEqualTo("estimate");
    }

    @Test
    void estimateBeforeAnyAnalysis_isRefused() {
        Cli.Result result = cli.run("estimate", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.MISSING_INPUT);
        assertThat(result.err()).contains("modernize analyze");
    }

    @Test
    void withAiEnabled_assistedStepWithoutApproval_isRefusedBeforeDoingAnything() {
        app.writeConfig(FixtureApp.aiEnabledConfig());
        cli.run("analyze", app.config());
        cli.run("estimate", app.config());

        Cli.Result result = cli.run("map", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.APPROVAL_REQUIRED);
        assertThat(result.err()).contains("modernize approve");
        assertThat(Files.exists(workspace.resolve(Step.MAP.directory()))).isFalse();
        assertThat(events().getLast().outcome()).isEqualTo(MetricEvent.REFUSED);
    }

    @Test
    void approve_allowsTheEstimatePlusTheMargin_orTheLimitsGiven() {
        app.writeConfig(FixtureApp.aiEnabledConfig());
        cli.run("analyze", app.config());
        cli.run("estimate", app.config());
        Estimate estimate = Json.read(workspace.resolve("estimate.json"), Estimate.class);

        Cli.Result defaults = cli.run("approve", app.config());
        Approval withMargin = Json.read(workspace.resolve("approval.json"), Approval.class);
        cli.run("approve", app.config(), "--max-tokens", "1234", "--max-usd", "0.5");
        Approval explicit = Json.read(workspace.resolve("approval.json"), Approval.class);

        double factor = 1 + io.github.berkum.modernizer.config.ConfigLoader.DEFAULT_APPROVAL_MARGIN;
        assertThat(defaults.exitCode()).isEqualTo(ExitCode.SUCCESS);
        assertThat(withMargin.maxTokens()).isEqualTo((long) Math.ceil(estimate.totalTokens() * factor));
        assertThat(withMargin.maxUsd()).isEqualTo(estimate.totalCostUsd() * factor);
        assertThat(withMargin.estimatedTokens()).isEqualTo(estimate.totalTokens());
        assertThat(withMargin.steps()).containsExactly(Step.MAP.id());
        assertThat(withMargin.analyzeFingerprint()).isEqualTo(estimate.analyzeFingerprint());
        assertThat(explicit.maxTokens()).isEqualTo(1234);
        assertThat(explicit.maxUsd()).isEqualTo(0.5);
        assertThat(explicit.id()).isNotEqualTo(withMargin.id());
    }

    @Test
    void withAiEnabled_approvedMapRuns_underTheApproval() {
        app.writeConfig(FixtureApp.aiEnabledConfig());
        cli.run("analyze", app.config());
        cli.run("estimate", app.config());
        cli.run("approve", app.config());

        Cli.Result result = cli.run("map", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.SUCCESS);
        Approval approval = Json.read(workspace.resolve("approval.json"), Approval.class);
        assertThat(events().getLast()).satisfies(event -> {
            assertThat(event.command()).isEqualTo(Step.MAP.id());
            assertThat(event.outcome()).isEqualTo(MetricEvent.SUCCEEDED);
            assertThat(event.approval()).isEqualTo(approval.id());
            assertThat(event.deterministic()).containsEntry(
                io.github.berkum.modernizer.steps.map.MapStep.COUNTER_METHODS, (long) FixtureApp.METHODS.size());
        });
    }

    @Test
    void characterizeWithoutRuntime_isAUsageError_namingWhatIsMissing() {
        cli.run("analyze", app.config());
        cli.run("map", app.config());

        Cli.Result result = cli.run("characterize", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.USAGE);
        assertThat(result.err()).contains("has no 'runtime' in its configuration");
        assertThat(events().getLast().outcome()).isEqualTo(MetricEvent.FAILED);
    }

    @Test
    void stepNotWrittenYet_reportsItAndRecordsIt() {
        FixtureApp compiled = CompiledFixture.create(tmp.resolve("compiled"));
        Cli compiledCli = new Cli(tmp.resolve("compiled-runs"));
        compiledCli.run("analyze", compiled.config());
        compiledCli.run("map", compiled.config());
        compiledCli.run("characterize", compiled.config());

        Cli.Result result = compiledCli.run("extract", compiled.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.NOT_IMPLEMENTED);
        assertThat(result.err()).contains("'extract' is not implemented yet (planned for phase 3)");
        Path extract = tmp.resolve("compiled-runs").resolve(FixtureApp.NAME).resolve(Step.EXTRACT.directory());
        StepManifest manifest = Json.read(extract.resolve(StepManifest.FILE_NAME), StepManifest.class);
        assertThat(manifest.status()).isEqualTo(StepManifest.Status.NOT_IMPLEMENTED);
    }

    @Test
    void stepAfterAStepThatDidNotSucceed_isRefusedNamingIt() {
        Cli.Result result = cli.run("characterize", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.MISSING_INPUT);
        assertThat(result.err()).contains("'characterize' reads the outputs of 'map'");
    }

    @Test
    void everyLaterStep_isDeclaredInThePipeline_withThePhaseThatWritesIt() {
        for (String step : List.of("extract", "generate", "verify")) {
            Cli.Result result = cli.run(step, app.config());
            assertThat(result.exitCode()).as(step).isEqualTo(ExitCode.MISSING_INPUT);
        }
    }

    @Test
    void sourcesChangedAfterTheApproval_voidIt() {
        app.writeConfig(FixtureApp.aiEnabledConfig());
        cli.run("analyze", app.config());
        cli.run("estimate", app.config());
        cli.run("approve", app.config());
        app.editSource(FixtureApp.FILES.getFirst(), "package app.ui;\nclass Changed {}\n");
        cli.run("analyze", app.config());

        Cli.Result map = cli.run("map", app.config());
        Cli.Result approve = cli.run("approve", app.config());

        assertThat(map.exitCode()).isEqualTo(ExitCode.APPROVAL_REQUIRED);
        assertThat(map.err()).contains("earlier analysis");
        assertThat(approve.exitCode()).isEqualTo(ExitCode.APPROVAL_REQUIRED);
        assertThat(approve.err()).contains("run 'modernize estimate' again");
    }

    @Test
    void approveWithoutEstimate_isRefused() {
        cli.run("analyze", app.config());

        Cli.Result result = cli.run("approve", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.APPROVAL_REQUIRED);
        assertThat(result.err()).contains("run 'modernize estimate' first");
    }

    @Test
    void metrics_reportsEachCommandWithItsEstimate_asJsonAndMarkdown() throws Exception {
        app.writeConfig(FixtureApp.aiEnabledConfig());
        cli.run("analyze", app.config());
        cli.run("analyze", app.config());
        cli.run("estimate", app.config());
        cli.run("approve", app.config());
        cli.run("map", app.config());

        Cli.Result result = cli.run("metrics", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.SUCCESS);
        String markdown = Files.readString(workspace.resolve("metrics-report.md"));
        assertThat(result.out()).isEqualTo(markdown);
        Estimate estimate = Json.read(workspace.resolve("estimate.json"), Estimate.class);
        assertThat(markdown).contains("| analyze | 2 |").contains("| map | 1 |")
            .contains(String.valueOf(estimate.steps().getFirst().totalTokens()))
            .contains("| **total** | " + events().size() + " |");
        String json = Files.readString(workspace.resolve("metrics-report.json"));
        assertThat(Json.MAPPER.readTree(json).get("commands").propertyNames())
            .containsExactly("analyze", "estimate", "approve", "map");
        String outcomes = events().stream().map(MetricEvent::outcome).collect(Collectors.joining(","));
        assertThat(outcomes).isEqualTo("succeeded,skipped,succeeded,succeeded,succeeded");
    }

    @Test
    void byDefault_estimateIsZero_becauseEveryStepIsDeterministic() {
        cli.run("analyze", app.config());

        Cli.Result result = cli.run("estimate", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.SUCCESS);
        Estimate estimate = Json.read(workspace.resolve("estimate.json"), Estimate.class);
        assertThat(estimate.aiEnabled()).isFalse();
        assertThat(estimate.method()).isEqualTo(Estimator.METHOD_AI_DISABLED);
        assertThat(estimate.totalTokens()).isZero();
        assertThat(estimate.totalCostUsd()).isZero();
        assertThat(estimate.steps()).extracting(StepEstimate::step)
            .containsExactly(java.util.Arrays.stream(Step.aiAssistableSteps()).map(Step::id).toArray(String[]::new));
        assertThat(result.out()).contains("No approval is needed");
    }

    @Test
    void byDefault_approveIsPointless_andSaysSo() {
        cli.run("analyze", app.config());
        cli.run("estimate", app.config());

        Cli.Result result = cli.run("approve", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.USAGE);
        assertThat(result.err()).contains("AI is disabled").contains("nothing to approve");
        assertThat(Files.exists(workspace.resolve("approval.json"))).isFalse();
    }

    @Test
    void byDefault_assistableStepRunsWithoutEstimateNorApproval() {
        cli.run("analyze", app.config());

        Cli.Result result = cli.run("map", app.config());

        assertThat(result.exitCode()).isEqualTo(ExitCode.SUCCESS);
        assertThat(events().getLast()).satisfies(event -> {
            assertThat(event.outcome()).isEqualTo(MetricEvent.SUCCEEDED);
            assertThat(event.approval()).isNull();
            assertThat(event.ai()).isEqualTo(io.github.berkum.modernizer.metrics.AiTotals.NONE);
        });
    }
}
