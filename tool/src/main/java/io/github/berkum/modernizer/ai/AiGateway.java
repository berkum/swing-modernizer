package io.github.berkum.modernizer.ai;

/**
 * Access to the model for the judgement tasks (classify, describe, untangle, name). The tool
 * calls it only through {@link MeteredAiGateway}, which records every call and enforces the budget.
 */
public interface AiGateway {

    AiResponse complete(AiRequest request);
}
