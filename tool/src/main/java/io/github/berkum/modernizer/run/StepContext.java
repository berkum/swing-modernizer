package io.github.berkum.modernizer.run;

import io.github.berkum.modernizer.ai.AiGateway;
import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.metrics.StepCounters;

import java.nio.file.Path;
import java.util.function.Supplier;

/**
 * What a step works with: its configuration, its output directory, the counters of the metrics
 * and, for an AI step, the metered gateway to the model (created only when first asked for).
 */
public record StepContext(
    Step step,
    ProjectConfig config,
    Workspace workspace,
    StepCounters counters,
    Supplier<AiGateway> ai) {

    public Path outputDirectory() {
        return workspace.stepDirectory(step);
    }
}
