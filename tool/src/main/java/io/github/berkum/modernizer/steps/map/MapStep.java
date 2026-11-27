package io.github.berkum.modernizer.steps.map;

import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.run.StepAction;
import io.github.berkum.modernizer.run.StepContext;
import io.github.berkum.modernizer.steps.analyze.AnalyzeStep;
import io.github.berkum.modernizer.steps.analyze.facts.AnalysisFacts;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/**
 * Step 2: the business map of the application, from the facts of the analysis. Deterministic; with
 * AI enabled, a later version will let the model rewrite the descriptions and settle doubtful
 * classifications, within the approved estimate.
 */
public final class MapStep implements StepAction {

    public static final String MAP_FILE = "inventaire-regles.json";
    public static final String INVENTORY_FILE = "inventaire-regles.md";
    public static final String SAMPLE_FILE = "validation-sample.md";
    public static final String COUNTER_METHODS = "methods-classified";
    public static final String COUNTER_RULES = "rules-inventoried";

    @Override
    public List<String> run(StepContext context) throws IOException {
        AnalysisFacts facts = Json.read(
            context.workspace().stepDirectory(Step.ANALYZE).resolve(AnalyzeStep.FACTS_FILE), AnalysisFacts.class);
        BusinessMap map = new Mapper(context.config()).map(facts);
        context.counters().count(COUNTER_METHODS, map.summary().methods());
        context.counters().count(COUNTER_RULES, map.summary().rules());

        Json.write(context.outputDirectory().resolve(MAP_FILE), map);
        Files.writeString(context.outputDirectory().resolve(INVENTORY_FILE), InventoryWriter.markdown(map),
            StandardCharsets.UTF_8);
        Files.writeString(context.outputDirectory().resolve(SAMPLE_FILE),
            ValidationSample.markdown(map, ValidationSample.draw(map, facts.methods())), StandardCharsets.UTF_8);
        return List.of(MAP_FILE, INVENTORY_FILE, SAMPLE_FILE);
    }
}
