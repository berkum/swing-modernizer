package io.github.berkum.modernizer.metrics;

import io.github.berkum.modernizer.ai.AiUsage;

import java.util.Map;
import java.util.TreeMap;

/**
 * What one run of a step did: counts of deterministic operations (files read, rules found...)
 * and the tokens and cost of its calls to the model.
 */
public final class StepCounters {

    private final Map<String, Long> deterministic = new TreeMap<>();
    private long aiCalls;
    private long inputTokens;
    private long outputTokens;
    private long cacheCreationInputTokens;
    private long cacheReadInputTokens;
    private double costUsd;

    public void count(String operation, long amount) {
        deterministic.merge(operation, amount, Long::sum);
    }

    public synchronized void recordAiCall(AiUsage usage, double cost) {
        aiCalls++;
        inputTokens += usage.inputTokens();
        outputTokens += usage.outputTokens();
        cacheCreationInputTokens += usage.cacheCreationInputTokens();
        cacheReadInputTokens += usage.cacheReadInputTokens();
        costUsd += cost;
    }

    public Map<String, Long> deterministic() {
        return Map.copyOf(deterministic);
    }

    public AiTotals aiTotals() {
        return new AiTotals(aiCalls, inputTokens, outputTokens, cacheCreationInputTokens, cacheReadInputTokens, costUsd);
    }
}
