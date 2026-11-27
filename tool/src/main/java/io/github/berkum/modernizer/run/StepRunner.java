package io.github.berkum.modernizer.run;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;
import io.github.berkum.modernizer.ToolVersion;
import io.github.berkum.modernizer.ai.AiGateway;
import io.github.berkum.modernizer.ai.Budget;
import io.github.berkum.modernizer.ai.MeteredAiGateway;
import io.github.berkum.modernizer.ai.Pricing;
import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.estimate.ApprovalGate;
import io.github.berkum.modernizer.metrics.AiTotals;
import io.github.berkum.modernizer.metrics.MetricEvent;
import io.github.berkum.modernizer.metrics.MetricsJournal;
import io.github.berkum.modernizer.metrics.StepCounters;

import java.io.PrintWriter;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Runs a step the same way every time: it checks the step's inputs, skips it when it is up to date,
 * requires an approved estimate before a step the model will assist (AI enabled), writes the
 * manifest and appends the metrics.
 */
public final class StepRunner {

    static final String MSG_PREVIOUS_STEP = "Step '%s' reads the outputs of '%s', which has not succeeded: run it first";
    static final String MSG_UP_TO_DATE = "%s: up to date (inputs unchanged since the last successful run)";
    static final String MSG_DONE = "%s: done in %d ms, outputs in %s";

    private final Workspace workspace;
    private final MetricsJournal journal;
    private final Function<ProjectConfig, AiGateway> gatewayFactory;
    private final Pricing pricing;
    private final Clock clock;
    private final String invocation;
    private final PrintWriter out;

    public StepRunner(Workspace workspace, Function<ProjectConfig, AiGateway> gatewayFactory, Pricing pricing,
                      Clock clock, String invocation, PrintWriter out) {
        this.workspace = workspace;
        this.journal = new MetricsJournal(workspace.metricsFile());
        this.gatewayFactory = gatewayFactory;
        this.pricing = pricing;
        this.clock = clock;
        this.invocation = invocation;
        this.out = out;
    }

    public void run(Step step, StepAction action, boolean force) {
        Instant start = clock.instant();
        requirePreviousStep(step, start);
        String fingerprint = Fingerprint.of(step, workspace.config(), workspace);
        if (!force && workspace.manifest(step).filter(m -> m.succeededWith(fingerprint)).isPresent()) {
            record(step, MetricEvent.SKIPPED, start, new StepCounters(), null);
            out.println(String.format(MSG_UP_TO_DATE, step.id()));
            return;
        }
        boolean assisted = step.aiAssistable() && workspace.config().ai().enabled();
        Budget budget = assisted ? approvedBudget(step, start) : null;
        StepCounters counters = new StepCounters();
        StepContext context = new StepContext(step, workspace.config(), workspace, counters, !assisted ? null
            : () -> new MeteredAiGateway(gatewayFactory.apply(workspace.config()), budget, counters, pricing));
        try {
            List<String> outputs = action.run(context);
            finish(step, fingerprint, StepManifest.Status.SUCCEEDED, start, outputs, counters, budget);
            out.println(String.format(MSG_DONE, step.id(), clock.millis() - start.toEpochMilli(),
                workspace.stepDirectory(step)));
        } catch (NotImplementedException e) {
            finish(step, fingerprint, StepManifest.Status.NOT_IMPLEMENTED, start, List.of(), counters, budget);
            throw e;
        } catch (Exception e) {
            finish(step, fingerprint, StepManifest.Status.FAILED, start, List.of(), counters, budget);
            throw e instanceof RuntimeException runtime ? runtime : new IllegalStateException(e);
        }
    }

    private void requirePreviousStep(Step step, Instant start) {
        step.previous().ifPresent(previous -> {
            boolean succeeded = workspace.manifest(previous)
                .filter(m -> m.status() == StepManifest.Status.SUCCEEDED)
                .isPresent();
            if (!succeeded) {
                record(step, MetricEvent.REFUSED, start, new StepCounters(), null);
                throw new ModernizerException(ExitCode.MISSING_INPUT,
                    String.format(MSG_PREVIOUS_STEP, step.id(), previous.id()));
            }
        });
    }

    private Budget approvedBudget(Step step, Instant start) {
        try {
            return ApprovalGate.require(workspace, step, journal);
        } catch (ModernizerException refusal) {
            record(step, MetricEvent.REFUSED, start, new StepCounters(), null);
            throw refusal;
        }
    }

    private void finish(Step step, String fingerprint, StepManifest.Status status, Instant start,
                        List<String> outputs, StepCounters counters, Budget budget) {
        workspace.writeManifest(step, new StepManifest(step.id(), ToolVersion.current(), fingerprint, status,
            start.toString(), clock.instant().toString(), outputs));
        record(step, outcome(status), start, counters, budget == null ? null : budget.approvalId());
    }

    private static String outcome(StepManifest.Status status) {
        return switch (status) {
            case SUCCEEDED -> MetricEvent.SUCCEEDED;
            case NOT_IMPLEMENTED -> MetricEvent.NOT_IMPLEMENTED;
            case FAILED -> MetricEvent.FAILED;
        };
    }

    private void record(Step step, String outcome, Instant start, StepCounters counters, String approvalId) {
        recordCommand(step.id(), outcome, start, counters.deterministic(), counters.aiTotals(), approvalId);
    }

    /** Appends the metrics of a command that is not a step (estimate, approve). */
    public void recordCommand(String command, String outcome, Instant start, Map<String, Long> deterministic,
                              AiTotals ai, String approvalId) {
        Instant end = clock.instant();
        journal.append(new MetricEvent(end.toString(), invocation, workspace.config().name(), command, outcome,
            ToolVersion.current(), end.toEpochMilli() - start.toEpochMilli(), deterministic, ai, approvalId));
    }
}
