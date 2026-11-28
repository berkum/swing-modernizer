package io.github.berkum.modernizer.run;

import io.github.berkum.modernizer.ToolVersion;
import io.github.berkum.modernizer.config.ProjectConfig;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

/**
 * SHA-256 of what a step reads: the tool (version and code), the configuration and either the source files
 * (first step) or the fingerprint of the previous step's outputs. Equal fingerprints mean the step
 * would produce the same outputs, so it does not need to run again.
 */
public final class Fingerprint {

    private final MessageDigest digest;

    private Fingerprint() {
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every Java platform", e);
        }
    }

    public static String of(Step step, ProjectConfig config, Workspace workspace) {
        Fingerprint fingerprint = new Fingerprint()
            .add(ToolVersion.current())
            .add(ToolVersion.codeFingerprint())
            .add(step.id())
            .add(Json.line(config.withoutBaseDir()));
        if (step.previous().isEmpty()) {
            for (Path root : config.sourceRoots()) {
                fingerprint.addTree(root);
            }
        } else {
            workspace.manifest(step.previous().get())
                .ifPresent(previous -> fingerprint.add(previous.inputFingerprint()).add(previous.status().name()));
        }
        // What runs the original code, and what the generated back-end takes from the configuration
        if (step == Step.CHARACTERIZE || step == Step.GENERATE) {
            for (ProjectConfig.Scenario scenario : config.characterization().scenarios()) {
                Path driver = config.baseDir().resolve(scenario.driverSources()).normalize();
                if (Files.isDirectory(driver)) {
                    fingerprint.addTree(driver);
                }
            }
        }
        if (step == Step.CHARACTERIZE && config.runtime() != null) {
            for (Path classes : io.github.berkum.modernizer.steps.analyze.ClasspathResolver.resolve(config.baseDir(), config.runtime().classes())) {
                if (Files.isDirectory(classes)) {
                    fingerprint.addTree(classes);
                } else {
                    fingerprint.addFile(classes);
                }
            }
        }
        return fingerprint.hex();
    }

    /** SHA-256 of a file tree: relative paths and contents, in a stable order. */
    public static String ofTree(Path root) {
        return new Fingerprint().addTree(root).hex();
    }

    private Fingerprint add(String value) {
        digest.update(value.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
        return this;
    }

    private Fingerprint addFile(Path file) {
        add(file.getFileName().toString());
        try {
            digest.update(Files.readAllBytes(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return this;
    }

    private Fingerprint addTree(Path root) {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(root)) {
            files = walk.filter(Files::isRegularFile).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        for (Path file : files) {
            add(root.relativize(file).toString().replace('\\', '/'));
            try {
                digest.update(Files.readAllBytes(file));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return this;
    }

    private String hex() {
        return HexFormat.of().formatHex(digest.digest());
    }
}
