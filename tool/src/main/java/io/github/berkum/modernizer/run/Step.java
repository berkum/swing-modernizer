package io.github.berkum.modernizer.run;

import java.util.Arrays;
import java.util.Optional;

/**
 * The steps of the pipeline, in order. Each one writes its outputs to its own directory. Every step
 * is deterministic; some can also be assisted by a model when the configuration enables AI.
 */
public enum Step {
    ANALYZE("01-analyze", false),
    MAP("02-map", true),
    CHARACTERIZE("03-characterize", true),
    EXTRACT("04-extract", true),
    GENERATE("05-generate", true),
    VERIFY("06-verify", false);

    private final String directory;
    private final boolean aiAssistable;

    Step(String directory, boolean aiAssistable) {
        this.directory = directory;
        this.aiAssistable = aiAssistable;
    }

    public String directory() {
        return directory;
    }

    /** A step the model can assist; with AI enabled, it runs only under an approved estimate. */
    public boolean aiAssistable() {
        return aiAssistable;
    }

    /** The step whose outputs this one reads, if any. */
    public Optional<Step> previous() {
        return ordinal() == 0 ? Optional.empty() : Optional.of(values()[ordinal() - 1]);
    }

    public String id() {
        return name().toLowerCase();
    }

    public static Step[] aiAssistableSteps() {
        return Arrays.stream(values()).filter(Step::aiAssistable).toArray(Step[]::new);
    }
}
