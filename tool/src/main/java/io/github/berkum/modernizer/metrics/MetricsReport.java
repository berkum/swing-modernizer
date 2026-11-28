package io.github.berkum.modernizer.metrics;

import io.github.berkum.modernizer.estimate.Estimate;
import io.github.berkum.modernizer.estimate.StepEstimate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The metrics of an application, aggregated per command from its journal, with each AI step's
 * estimate next to what it actually consumed.
 *
 * @param application name of the application
 * @param commands    per command, in the order they first ran
 * @param total       all commands together
 */
public record MetricsReport(String application, Map<String, CommandMetrics> commands, CommandMetrics total) {

    /**
     * @param runs          runs, whatever their outcome
     * @param outcomes      number of runs per outcome
     * @param durationMs    total wall-clock duration
     * @param deterministic deterministic operations, summed
     * @param ai            calls to the model, summed
     * @param estimate      the step's current estimate, if it is an AI step that was estimated
     */
    public record CommandMetrics(
        long runs,
        Map<String, Long> outcomes,
        long durationMs,
        Map<String, Long> deterministic,
        AiTotals ai,
        StepEstimate estimate) {

        static final CommandMetrics EMPTY = new CommandMetrics(0, Map.of(), 0, Map.of(), AiTotals.NONE, null);

        CommandMetrics plus(MetricEvent event) {
            return new CommandMetrics(runs + 1, merge(outcomes, Map.of(event.outcome(), 1L)),
                durationMs + event.durationMs(), merge(deterministic, event.deterministic()),
                ai.plus(event.ai()), estimate);
        }

        CommandMetrics withEstimate(StepEstimate stepEstimate) {
            return new CommandMetrics(runs, outcomes, durationMs, deterministic, ai, stepEstimate);
        }

        private static Map<String, Long> merge(Map<String, Long> a, Map<String, Long> b) {
            Map<String, Long> merged = new TreeMap<>(a);
            b.forEach((key, value) -> merged.merge(key, value, Long::sum));
            return merged;
        }
    }

    public static MetricsReport of(String application, List<MetricEvent> events, Estimate estimate) {
        Map<String, CommandMetrics> commands = new LinkedHashMap<>();
        CommandMetrics total = CommandMetrics.EMPTY;
        for (MetricEvent event : events) {
            commands.merge(event.command(), CommandMetrics.EMPTY.plus(event), (current, ignored) -> current.plus(event));
            total = total.plus(event);
        }
        if (estimate != null) {
            for (StepEstimate step : estimate.steps()) {
                commands.computeIfPresent(step.step(), (name, metrics) -> metrics.withEstimate(step));
            }
        }
        return new MetricsReport(application, commands, total);
    }

    /** The report as a Markdown table, for the case study. */
    public String toMarkdown() {
        StringBuilder md = new StringBuilder("# Metrics of ").append(application).append("\n\n")
            .append("| Command | Runs | Outcomes | Duration (s) | AI calls | Tokens | Cost (USD) | Estimated tokens | Estimated cost (USD) |\n")
            .append("|---|---:|---|---:|---:|---:|---:|---:|---:|\n");
        commands.forEach((name, metrics) -> row(md, name, metrics));
        row(md, "**total**", total);
        long deterministic = commands.values().stream().filter(m -> m.ai().calls() == 0).count();
        md.append(String.format("%nDeterministic share: %d of %d commands ran without calling a model (%.0f %%).%n",
            deterministic, commands.size(), commands.isEmpty() ? 100.0 : 100.0 * deterministic / commands.size()));
        return md.toString();
    }

    private static void row(StringBuilder md, String name, CommandMetrics metrics) {
        StepEstimate estimate = metrics.estimate();
        md.append(String.format("| %s | %d | %s | %.1f | %d | %d | %.2f | %s | %s |%n", name, metrics.runs(),
            metrics.outcomes(), metrics.durationMs() / 1000.0, metrics.ai().calls(), metrics.ai().totalTokens(),
            metrics.ai().costUsd(),
            estimate == null || !estimate.estimable() ? "-" : String.valueOf(estimate.totalTokens()),
            estimate == null || !estimate.estimable() ? "-" : String.format("%.2f", estimate.costUsd())));
    }
}
