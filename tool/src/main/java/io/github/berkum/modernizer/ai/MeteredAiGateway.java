package io.github.berkum.modernizer.ai;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;
import io.github.berkum.modernizer.metrics.StepCounters;

/**
 * Records the tokens and cost of every call into the step's counters, and refuses a call once the
 * approved budget is spent. A single call may overshoot the budget, by at most its own size: the
 * next call is refused.
 */
public final class MeteredAiGateway implements AiGateway {

    static final String MSG_BUDGET_SPENT =
        "The approved budget is spent (%d tokens, %.2f USD, approval %s): estimate and approve again to continue";

    private final AiGateway delegate;
    private final Budget budget;
    private final StepCounters counters;
    private final Pricing pricing;

    public MeteredAiGateway(AiGateway delegate, Budget budget, StepCounters counters, Pricing pricing) {
        this.delegate = delegate;
        this.budget = budget;
        this.counters = counters;
        this.pricing = pricing;
    }

    @Override
    public AiResponse complete(AiRequest request) {
        if (budget.isSpentWith(counters.aiTotals())) {
            throw new ModernizerException(ExitCode.APPROVAL_REQUIRED,
                String.format(MSG_BUDGET_SPENT, budget.maxTokens(), budget.maxUsd(), budget.approvalId()));
        }
        AiResponse response = delegate.complete(request);
        counters.recordAiCall(response.usage(), pricing.cost(response.usage()));
        return response;
    }
}
