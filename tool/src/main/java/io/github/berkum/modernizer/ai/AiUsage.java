package io.github.berkum.modernizer.ai;

/** Tokens of one call, as reported by the API. */
public record AiUsage(
    String model,
    long inputTokens,
    long outputTokens,
    long cacheCreationInputTokens,
    long cacheReadInputTokens) {}
