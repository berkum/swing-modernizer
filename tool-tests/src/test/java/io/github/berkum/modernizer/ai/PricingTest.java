package io.github.berkum.modernizer.ai;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;
import io.github.berkum.modernizer.ai.Pricing.ModelPrices;
import io.github.berkum.modernizer.config.ConfigLoader;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class PricingTest {

    private final Pricing pricing = Pricing.load();

    @Test
    void resource_statesItsSourceAndAssumptions_andPricesTheDefaultModel() {
        assertThat(pricing.source()).isNotBlank();
        assertThat(pricing.assumptions()).isNotEmpty();
        ModelPrices prices = pricing.of(ConfigLoader.DEFAULT_MODEL);
        assertThat(prices.output()).isGreaterThan(prices.input());
        assertThat(prices.cacheRead()).isLessThan(prices.input());
    }

    @Test
    void costOfACall_addsEveryKindOfTokenAtItsPricePerMillion() {
        ModelPrices prices = pricing.of(ConfigLoader.DEFAULT_MODEL);
        AiUsage usage = new AiUsage(ConfigLoader.DEFAULT_MODEL, 1_000, 2_000, 3_000, 4_000);

        double expected = (1_000 * prices.input() + 2_000 * prices.output() + 3_000 * prices.cacheWrite()
            + 4_000 * prices.cacheRead()) / 1_000_000;
        assertThat(pricing.cost(usage)).isCloseTo(expected, within(1e-12));
        assertThat(pricing.cost(ConfigLoader.DEFAULT_MODEL, 1_000, 2_000))
            .isCloseTo((1_000 * prices.input() + 2_000 * prices.output()) / 1_000_000, within(1e-12));
    }

    @Test
    void unknownModel_isRefusedSayingWhereToAddItsPrice() {
        assertThatThrownBy(() -> pricing.of("unknown-model"))
            .isInstanceOfSatisfying(ModernizerException.class, e -> {
                assertThat(e.exitCode()).isEqualTo(ExitCode.USAGE);
                assertThat(e.getMessage()).isEqualTo(String.format(Pricing.MSG_UNKNOWN_MODEL, "unknown-model", Pricing.RESOURCE));
            });
    }
}
