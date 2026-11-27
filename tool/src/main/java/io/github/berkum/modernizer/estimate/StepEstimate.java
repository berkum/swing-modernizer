package io.github.berkum.modernizer.estimate;

/**
 * The planned consumption of one AI step.
 *
 * @param step         identifier of the step
 * @param estimable    false when the step's size depends on outputs that do not exist yet
 * @param basis        how the figures were obtained, or why they cannot be yet
 * @param calls        planned calls to the model
 * @param inputTokens  planned input tokens, all calls together
 * @param outputTokens planned output tokens, all calls together
 * @param costUsd      cost of these tokens without cache (an upper bound)
 */
public record StepEstimate(
    String step,
    boolean estimable,
    String basis,
    long calls,
    long inputTokens,
    long outputTokens,
    double costUsd) {

    public long totalTokens() {
        return inputTokens + outputTokens;
    }
}
