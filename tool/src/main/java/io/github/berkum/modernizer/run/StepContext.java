package io.github.berkum.modernizer.run;

import io.github.berkum.modernizer.ai.AiGateway;
import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.metrics.StepCounters;

import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * What a step works with: its configuration, its output directory, the counters of the metrics
 * and, only when the configuration enables AI, the metered gateway to the model.
 */
public final class StepContext {

    private final Step step;
    private final ProjectConfig config;
    private final Workspace workspace;
    private final StepCounters counters;
    private final Supplier<AiGateway> ai;

    /** @param ai creates the metered gateway; null when AI is disabled */
    public StepContext(Step step, ProjectConfig config, Workspace workspace, StepCounters counters,
                       Supplier<AiGateway> ai) {
        this.step = step;
        this.config = config;
        this.workspace = workspace;
        this.counters = counters;
        this.ai = ai;
    }

    public Step step() {
        return step;
    }

    public ProjectConfig config() {
        return config;
    }

    public Workspace workspace() {
        return workspace;
    }

    public StepCounters counters() {
        return counters;
    }

    /**
     * The model, when the configuration enables AI. A step must produce its complete outputs
     * without it, and use it only to improve them.
     */
    public Optional<AiGateway> ai() {
        return ai == null ? Optional.empty() : Optional.of(ai.get());
    }

    public Path outputDirectory() {
        return workspace.stepDirectory(step);
    }
}
