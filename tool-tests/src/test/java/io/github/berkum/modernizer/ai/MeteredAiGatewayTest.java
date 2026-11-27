package io.github.berkum.modernizer.ai;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;
import io.github.berkum.modernizer.config.ConfigLoader;
import io.github.berkum.modernizer.metrics.AiTotals;
import io.github.berkum.modernizer.metrics.StepCounters;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class MeteredAiGatewayTest {

    private static final AiUsage USAGE = new AiUsage(ConfigLoader.DEFAULT_MODEL, 100, 50, 10, 20);
    private static final AiRequest REQUEST = new AiRequest("classify", "system", "prompt", 1000);

    private final Pricing pricing = Pricing.load();
    private final List<AiRequest> received = new ArrayList<>();
    private final AiGateway model = request -> {
        received.add(request);
        return new AiResponse("answer", USAGE);
    };

    @Test
    void callWithinTheBudget_reachesTheModel_andIsRecordedWithItsCost() {
        StepCounters counters = new StepCounters();
        MeteredAiGateway gateway = new MeteredAiGateway(model, budget(1_000_000, 100), counters, pricing);

        AiResponse response = gateway.complete(REQUEST);

        assertThat(response.text()).isEqualTo("answer");
        assertThat(received).containsExactly(REQUEST);
        assertThat(counters.aiTotals()).isEqualTo(new AiTotals(1, USAGE.inputTokens(), USAGE.outputTokens(),
            USAGE.cacheCreationInputTokens(), USAGE.cacheReadInputTokens(), pricing.cost(USAGE)));
    }

    @Test
    void callOnceTheTokenBudgetIsSpent_isRefusedWithoutReachingTheModel() {
        long oneCall = new AiTotals(1, 100, 50, 10, 20, 0).totalTokens();
        StepCounters counters = new StepCounters();
        MeteredAiGateway gateway = new MeteredAiGateway(model, budget(oneCall - 1, 100), counters, pricing);

        gateway.complete(REQUEST);

        assertThatThrownBy(() -> gateway.complete(REQUEST))
            .isInstanceOfSatisfying(ModernizerException.class, e -> {
                assertThat(e.exitCode()).isEqualTo(ExitCode.APPROVAL_REQUIRED);
                assertThat(e.getMessage()).isEqualTo(String.format(MeteredAiGateway.MSG_BUDGET_SPENT,
                    oneCall - 1, 100.0, "approval-1"));
            });
        assertThat(received).hasSize(1);
    }

    @Test
    void costBudget_countsWhatEarlierRunsSpentUnderTheSameApproval() {
        double oneCallCost = pricing.cost(USAGE);
        Budget budget = new Budget("approval-1", Long.MAX_VALUE, oneCallCost * 1.5,
            new AiTotals(1, 0, 0, 0, 0, oneCallCost));
        MeteredAiGateway gateway = new MeteredAiGateway(model, budget, new StepCounters(), pricing);

        gateway.complete(REQUEST);

        assertThatThrownBy(() -> gateway.complete(REQUEST)).isInstanceOf(ModernizerException.class);
        assertThat(budget.isSpentWith(AiTotals.NONE)).isFalse();
        assertThat(budget.spent().costUsd()).isCloseTo(oneCallCost, within(1e-12));
    }

    private static Budget budget(long maxTokens, double maxUsd) {
        return new Budget("approval-1", maxTokens, maxUsd, AiTotals.NONE);
    }
}
