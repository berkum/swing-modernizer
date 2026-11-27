package io.github.berkum.modernizer.ai;

import io.github.berkum.modernizer.metrics.AiTotals;

/**
 * What an approval allows to spend, and what has been spent under it before this run.
 *
 * @param approvalId identifier of the approval
 * @param maxTokens  all tokens of all calls together
 * @param maxUsd     estimated cost
 * @param spent      consumed under this approval by earlier runs
 */
public record Budget(String approvalId, long maxTokens, double maxUsd, AiTotals spent) {

    /** True once the limit is reached: nothing is left for another call. */
    public boolean isSpentWith(AiTotals additional) {
        AiTotals total = spent.plus(additional);
        return total.totalTokens() >= maxTokens || total.costUsd() >= maxUsd;
    }
}
