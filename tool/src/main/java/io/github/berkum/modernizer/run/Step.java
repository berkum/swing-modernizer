package io.github.berkum.modernizer.run;

import java.util.Arrays;
import java.util.Optional;

/** The steps of the pipeline, in order. Each one writes its outputs to its own directory. */
public enum Step {
    ANALYZE("01-analyze", false),
    MAP("02-map", true),
    CHARACTERIZE("03-characterize", true),
    EXTRACT("04-extract", true),
    GENERATE("05-generate", true),
    VERIFY("06-verify", false);

    private final String directory;
    private final boolean usesAi;

    Step(String directory, boolean usesAi) {
        this.directory = directory;
        this.usesAi = usesAi;
    }

    public String directory() {
        return directory;
    }

    /** A step that calls a model runs only under an approved estimate. */
    public boolean usesAi() {
        return usesAi;
    }

    /** The step whose outputs this one reads, if any. */
    public Optional<Step> previous() {
        return ordinal() == 0 ? Optional.empty() : Optional.of(values()[ordinal() - 1]);
    }

    public String id() {
        return name().toLowerCase();
    }

    public static Step[] aiSteps() {
        return Arrays.stream(values()).filter(Step::usesAi).toArray(Step[]::new);
    }
}
