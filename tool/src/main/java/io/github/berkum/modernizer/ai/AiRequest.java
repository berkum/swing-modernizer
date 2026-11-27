package io.github.berkum.modernizer.ai;

/**
 * @param purpose         what the call is for, recorded in the metrics (e.g. {@code classify-class})
 * @param system          instructions
 * @param prompt          the user message
 * @param maxOutputTokens upper bound on the response length
 */
public record AiRequest(String purpose, String system, String prompt, long maxOutputTokens) {}
