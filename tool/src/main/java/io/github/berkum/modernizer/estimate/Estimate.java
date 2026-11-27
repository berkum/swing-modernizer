package io.github.berkum.modernizer.estimate;

import java.util.List;

/**
 * The tokens and cost the AI assistance is expected to consume, computed before any step runs.
 *
 * @param application        name of the application
 * @param aiEnabled          false when the configuration leaves the AI off: nothing is planned
 * @param analyzeFingerprint input fingerprint of the analysis the estimate is based on
 * @param model              model the figures are priced for
 * @param method             how the token counts were obtained
 * @param createdAt          ISO-8601 instant
 * @param steps              one entry per AI step, in pipeline order
 */
public record Estimate(
    String application,
    boolean aiEnabled,
    String analyzeFingerprint,
    String model,
    String method,
    String createdAt,
    List<StepEstimate> steps) {

    public List<StepEstimate> estimableSteps() {
        return steps.stream().filter(StepEstimate::estimable).toList();
    }

    public long totalTokens() {
        return estimableSteps().stream().mapToLong(StepEstimate::totalTokens).sum();
    }

    public double totalCostUsd() {
        return estimableSteps().stream().mapToDouble(StepEstimate::costUsd).sum();
    }
}
