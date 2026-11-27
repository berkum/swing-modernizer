package io.github.berkum.modernizer.cli;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ai.Pricing;
import io.github.berkum.modernizer.estimate.Estimate;
import io.github.berkum.modernizer.estimate.Estimator;
import io.github.berkum.modernizer.estimate.StepEstimate;
import io.github.berkum.modernizer.metrics.AiTotals;
import io.github.berkum.modernizer.metrics.MetricEvent;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Workspace;
import picocli.CommandLine.Command;

import java.io.PrintWriter;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.Callable;

/** Sizes the optional AI assistance before any step runs. Calls no model. */
@Command(name = "estimate", description = "Estimate the tokens and cost of the AI assistance (zero when AI is disabled)")
public final class EstimateCommand extends CommonOptions implements Callable<Integer> {

    static final String ROW = "%-14s %10s %14s %14s %12s  %s";

    @Override
    public Integer call() {
        Instant start = Instant.now();
        Workspace workspace = workspace();
        Estimate estimate = new Estimator(Pricing.load()).estimate(workspace);
        Json.write(workspace.estimateFile(), estimate);
        print(estimate, spec.commandLine().getOut());
        runner(workspace).recordCommand("estimate", MetricEvent.SUCCEEDED, start, Map.of(), AiTotals.NONE, null);
        return ExitCode.SUCCESS;
    }

    static void print(Estimate estimate, PrintWriter out) {
        out.println("Estimate for " + estimate.application() + " (" + estimate.model() + ")");
        out.println(String.format(ROW, "step", "calls", "input tokens", "output tokens", "cost (USD)", "basis"));
        for (StepEstimate step : estimate.steps()) {
            out.println(step.estimable()
                ? String.format(ROW, step.step(), step.calls(), step.inputTokens(), step.outputTokens(),
                    String.format("%.2f", step.costUsd()), step.basis())
                : String.format(ROW, step.step(), "-", "-", "-", "-", step.basis()));
        }
        out.println(String.format("Total of the estimable steps: %d tokens, %.2f USD (without cache)",
            estimate.totalTokens(), estimate.totalCostUsd()));
        out.println("Method: " + estimate.method());
        out.println(estimate.aiEnabled()
            ? "Nothing has been spent. Run 'modernize approve' to allow the AI assistance within this estimate."
            : "No approval is needed: no step will call a model.");
    }
}
