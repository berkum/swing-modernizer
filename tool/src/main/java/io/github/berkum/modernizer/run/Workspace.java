package io.github.berkum.modernizer.run;

import io.github.berkum.modernizer.config.ProjectConfig;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** The directory where the outputs of one application go: {@code <runs>/<application>}. */
public final class Workspace {

    public static final String METRICS_FILE = "metrics.jsonl";
    public static final String ESTIMATE_FILE = "estimate.json";
    public static final String APPROVAL_FILE = "approval.json";

    private final ProjectConfig config;
    private final Path root;

    public Workspace(ProjectConfig config, Path runsDirectory) {
        this.config = config;
        this.root = runsDirectory.toAbsolutePath().normalize().resolve(config.name());
    }

    public ProjectConfig config() {
        return config;
    }

    public Path root() {
        return root;
    }

    public Path stepDirectory(Step step) {
        return root.resolve(step.directory());
    }

    public Path metricsFile() {
        return root.resolve(METRICS_FILE);
    }

    public Path estimateFile() {
        return root.resolve(ESTIMATE_FILE);
    }

    public Path approvalFile() {
        return root.resolve(APPROVAL_FILE);
    }

    public Optional<StepManifest> manifest(Step step) {
        Path file = stepDirectory(step).resolve(StepManifest.FILE_NAME);
        return Files.isRegularFile(file) ? Optional.of(Json.read(file, StepManifest.class)) : Optional.empty();
    }

    public void writeManifest(Step step, StepManifest manifest) {
        Json.write(stepDirectory(step).resolve(StepManifest.FILE_NAME), manifest);
    }
}
