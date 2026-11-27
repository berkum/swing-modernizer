package io.github.berkum.modernizer.metrics;

/** Calls to the model and what they consumed. All input kinds count as tokens of the budget. */
public record AiTotals(
    long calls,
    long inputTokens,
    long outputTokens,
    long cacheCreationInputTokens,
    long cacheReadInputTokens,
    double costUsd) {

    public static final AiTotals NONE = new AiTotals(0, 0, 0, 0, 0, 0);

    public long totalTokens() {
        return inputTokens + outputTokens + cacheCreationInputTokens + cacheReadInputTokens;
    }

    public AiTotals plus(AiTotals other) {
        return new AiTotals(calls + other.calls, inputTokens + other.inputTokens, outputTokens + other.outputTokens,
            cacheCreationInputTokens + other.cacheCreationInputTokens,
            cacheReadInputTokens + other.cacheReadInputTokens, costUsd + other.costUsd);
    }
}
