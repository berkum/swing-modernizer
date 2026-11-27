package io.github.berkum.modernizer.run;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.FixtureApp;
import io.github.berkum.modernizer.ModernizerException;
import io.github.berkum.modernizer.ai.AiGateway;
import io.github.berkum.modernizer.ai.AiRequest;
import io.github.berkum.modernizer.ai.AiResponse;
import io.github.berkum.modernizer.ai.AiUsage;
import io.github.berkum.modernizer.ai.Pricing;
import io.github.berkum.modernizer.config.ConfigLoader;
import io.github.berkum.modernizer.estimate.Approval;
import io.github.berkum.modernizer.estimate.ApprovalGate;
import io.github.berkum.modernizer.estimate.Estimator;
import io.github.berkum.modernizer.metrics.AiTotals;
import io.github.berkum.modernizer.metrics.MetricEvent;
import io.github.berkum.modernizer.metrics.MetricsJournal;
import io.github.berkum.modernizer.steps.analyze.AnalyzeStep;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The runner with a stand-in model: what an AI step consumes is metered and capped. */
class StepRunnerTest {

    private static final AiUsage USAGE = new AiUsage(ConfigLoader.DEFAULT_MODEL, 1_000, 200, 0, 0);
    private static final AiRequest REQUEST = new AiRequest("classify", "system", "prompt", 500);

    @TempDir
    Path tmp;

    private Workspace workspace;
    private final AtomicInteger calls = new AtomicInteger();
    private final AiGateway model = request -> {
        calls.incrementAndGet();
        return new AiResponse("ok", USAGE);
    };

    @BeforeEach
    void analyzedAndEstimatedWithAiEnabled() {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig(FixtureApp.aiEnabledConfig());
        workspace = new Workspace(ConfigLoader.load(app.config()), tmp.resolve("runs"));
        runner().run(Step.ANALYZE, new AnalyzeStep(), false);
        Json.write(workspace.estimateFile(), new Estimator(Pricing.load()).estimate(workspace));
    }

    @Test
    void withAiDisabled_anAssistableStepRunsWithoutApproval_andHasNoModelToCall() {
        FixtureApp app = FixtureApp.create(tmp.resolve("deterministic"));
        workspace = new Workspace(ConfigLoader.load(app.config()), tmp.resolve("deterministic-runs"));
        runner().run(Step.ANALYZE, new AnalyzeStep(), false);
        java.util.List<Boolean> modelAvailable = new java.util.ArrayList<>();

        runner().run(Step.MAP, context -> {
            modelAvailable.add(context.ai().isPresent());
            return List.of();
        }, false);

        assertThat(modelAvailable).containsExactly(false);
        assertThat(workspace.manifest(Step.MAP).orElseThrow().status()).isEqualTo(StepManifest.Status.SUCCEEDED);
        assertThat(events().getLast().approval()).isNull();
        assertThat(events().getLast().ai()).isEqualTo(AiTotals.NONE);
        assertThat(calls).hasValue(0);
    }

    private StepRunner runner() {
        return new StepRunner(workspace, config -> model, Pricing.load(), Clock.systemUTC(), "test",
            new PrintWriter(new StringWriter()));
    }

    private List<MetricEvent> events() {
        return new MetricsJournal(workspace.metricsFile()).events();
    }

    /** A mapping step that asks the model {@code n} times. */
    private static StepAction askingTheModel(int n) {
        return context -> {
            for (int i = 0; i < n; i++) {
                context.ai().orElseThrow().complete(REQUEST);
            }
            return List.of();
        };
    }

    @Test
    void aiStepUnderAnApproval_recordsItsCallsTokensAndCost_againstThatApproval() {
        Approval approval = ApprovalGate.approve(workspace, null, null);

        runner().run(Step.MAP, askingTheModel(2), false);

        MetricEvent event = events().getLast();
        assertThat(event.outcome()).isEqualTo(MetricEvent.SUCCEEDED);
        assertThat(event.approval()).isEqualTo(approval.id());
        double cost = Pricing.load().cost(USAGE);
        assertThat(event.ai()).isEqualTo(new AiTotals(2, 2 * USAGE.inputTokens(), 2 * USAGE.outputTokens(), 0, 0, 2 * cost));
        assertThat(new MetricsJournal(workspace.metricsFile()).spentUnder(approval.id())).isEqualTo(event.ai());
    }

    @Test
    void aiStepThatWouldExceedTheBudget_isStoppedAtTheNextCall_andRecordedAsFailed() {
        long oneCall = USAGE.inputTokens() + USAGE.outputTokens();
        ApprovalGate.approve(workspace, oneCall + 1, 100.0);

        assertThatThrownBy(() -> runner().run(Step.MAP, askingTheModel(3), false))
            .isInstanceOfSatisfying(ModernizerException.class,
                e -> assertThat(e.exitCode()).isEqualTo(ExitCode.APPROVAL_REQUIRED));

        assertThat(calls).hasValue(2);
        assertThat(workspace.manifest(Step.MAP).orElseThrow().status()).isEqualTo(StepManifest.Status.FAILED);
        assertThat(events().getLast().outcome()).isEqualTo(MetricEvent.FAILED);
        assertThat(events().getLast().ai().calls()).isEqualTo(2);
    }

    @Test
    void approvalWhoseBudgetEarlierRunsSpent_refusesTheStepBeforeItStarts() {
        long oneCall = USAGE.inputTokens() + USAGE.outputTokens();
        ApprovalGate.approve(workspace, oneCall, 100.0);
        runner().run(Step.MAP, askingTheModel(1), false);

        assertThatThrownBy(() -> runner().run(Step.MAP, askingTheModel(1), true))
            .isInstanceOfSatisfying(ModernizerException.class, e -> {
                assertThat(e.exitCode()).isEqualTo(ExitCode.APPROVAL_REQUIRED);
                assertThat(e.getMessage()).contains("is spent");
            });
        assertThat(calls).hasValue(1);
    }

    @Test
    void aiStepThatTheApprovalDoesNotCover_isRefused() {
        ApprovalGate.approve(workspace, null, null);
        workspace.writeManifest(Step.MAP, new StepManifest("map", "v", "f", StepManifest.Status.SUCCEEDED, "t", "t", List.of()));

        assertThatThrownBy(() -> runner().run(Step.CHARACTERIZE, askingTheModel(1), false))
            .isInstanceOfSatisfying(ModernizerException.class,
                e -> assertThat(e.getMessage()).contains("'characterize' is not covered by the approval"));
        assertThat(calls).hasValue(0);
    }

    @Test
    void stepThatFails_writesAFailedManifest_andLetsTheErrorThrough() {
        IOException failure = new IOException("disk full");

        assertThatThrownBy(() -> runner().run(Step.ANALYZE, context -> {
            throw failure;
        }, true)).hasCause(failure);

        assertThat(workspace.manifest(Step.ANALYZE).orElseThrow().status()).isEqualTo(StepManifest.Status.FAILED);
        assertThat(events().getLast().outcome()).isEqualTo(MetricEvent.FAILED);
    }

    @Test
    void uncheckedFailure_isLetThroughUnchanged() {
        IllegalStateException failure = new IllegalStateException("bug");

        assertThatThrownBy(() -> runner().run(Step.ANALYZE, context -> {
            throw failure;
        }, true)).isSameAs(failure);
    }
}
