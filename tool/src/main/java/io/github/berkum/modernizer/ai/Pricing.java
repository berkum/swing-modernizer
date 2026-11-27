package io.github.berkum.modernizer.ai;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;
import io.github.berkum.modernizer.run.Json;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

/**
 * Prices per million tokens, from the {@code pricing.json} resource. Costs computed with them are
 * API-equivalent estimates; the resource states its source and assumptions.
 */
public record Pricing(String source, List<String> assumptions, Map<String, ModelPrices> models) {

    public static final String RESOURCE = "/pricing.json";
    static final String MSG_UNKNOWN_MODEL = "No price is known for model '%s': add it to %s";

    /** USD per million tokens. */
    public record ModelPrices(double input, double output, double cacheWrite, double cacheRead) {}

    public static Pricing load() {
        try (InputStream in = Pricing.class.getResourceAsStream(RESOURCE)) {
            return Json.MAPPER.readValue(in, Pricing.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public ModelPrices of(String model) {
        ModelPrices prices = models.get(model);
        if (prices == null) {
            throw new ModernizerException(ExitCode.USAGE, String.format(MSG_UNKNOWN_MODEL, model, RESOURCE));
        }
        return prices;
    }

    public double cost(AiUsage usage) {
        ModelPrices prices = of(usage.model());
        return (usage.inputTokens() * prices.input()
            + usage.outputTokens() * prices.output()
            + usage.cacheCreationInputTokens() * prices.cacheWrite()
            + usage.cacheReadInputTokens() * prices.cacheRead()) / 1_000_000;
    }

    /** Cost of a planned call, without cache: the upper bound used by the estimates. */
    public double cost(String model, long inputTokens, long outputTokens) {
        return cost(new AiUsage(model, inputTokens, outputTokens, 0, 0));
    }
}
