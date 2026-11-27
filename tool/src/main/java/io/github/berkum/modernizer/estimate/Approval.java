package io.github.berkum.modernizer.estimate;

import java.util.List;

/**
 * The user's go-ahead to spend tokens: the AI steps run only within it.
 *
 * @param id                 identifier, recorded with every AI call made under it
 * @param application        name of the application
 * @param analyzeFingerprint the analysis the estimate was based on; a new analysis voids it
 * @param steps              the AI steps it covers (those estimable when it was given)
 * @param estimatedTokens    tokens of the estimate
 * @param estimatedUsd       cost of the estimate
 * @param maxTokens          tokens allowed, all calls together
 * @param maxUsd             cost allowed
 * @param approvedAt         ISO-8601 instant
 */
public record Approval(
    String id,
    String application,
    String analyzeFingerprint,
    List<String> steps,
    long estimatedTokens,
    double estimatedUsd,
    long maxTokens,
    double maxUsd,
    String approvedAt) {}
