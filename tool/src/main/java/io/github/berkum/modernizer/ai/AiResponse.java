package io.github.berkum.modernizer.ai;

/** The text answered by the model and what the call consumed. */
public record AiResponse(String text, AiUsage usage) {}
