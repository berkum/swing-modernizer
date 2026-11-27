package io.github.berkum.modernizer.config;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;
import io.github.berkum.modernizer.config.ProjectConfig.Ai;
import io.github.berkum.modernizer.config.ProjectConfig.License;
import tools.jackson.core.JacksonException;
import tools.jackson.dataformat.yaml.YAMLMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

/** Reads and validates the YAML configuration of an application. */
public final class ConfigLoader {

    public static final String DEFAULT_MODEL = "claude-opus-5-5";
    /** A usual ratio for Java source; replaced by the token-counting API once calibrated. */
    public static final double DEFAULT_BYTES_PER_TOKEN = 3.5;
    public static final double DEFAULT_OUTPUT_TOKENS_PER_INPUT = 0.25;
    public static final double DEFAULT_APPROVAL_MARGIN = 0.2;

    static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9-]*");
    static final String MSG_NOT_FOUND = "Configuration file not found: %s";
    static final String MSG_UNREADABLE = "Configuration file %s cannot be read: %s";
    static final String MSG_NAME = "%s: 'name' is required and must match %s";
    static final String MSG_NO_SOURCE_ROOT = "%s: at least one entry is required in 'sourceRoots'";
    static final String MSG_MISSING_SOURCE_ROOT = "%s: source root %s does not exist";
    static final String MSG_LICENSE = "%s: 'license.spdx' is required: the outputs carry the licence of the application";
    static final String MSG_POSITIVE = "%s: 'ai.%s' must be greater than 0";

    /** The YAML form of the file; absent values take their default. */
    record File(String name, List<String> sourceRoots, List<String> excludes, List<String> classpath,
                FileLicense license, FileAi ai) {}

    record FileLicense(String spdx, String attribution) {}

    record FileAi(Boolean enabled, String model, Double bytesPerToken, Double outputTokensPerInput,
                  Double approvalMargin) {}

    private ConfigLoader() {}

    public static ProjectConfig load(Path configFile) {
        Path file = configFile.toAbsolutePath().normalize();
        if (!Files.isRegularFile(file)) {
            throw usage(MSG_NOT_FOUND, file);
        }
        String yaml;
        try {
            yaml = Files.readString(file);
        } catch (IOException e) {
            throw new ModernizerException(ExitCode.USAGE, String.format(MSG_UNREADABLE, file, e.getMessage()), e);
        }
        if (yaml.isBlank()) {
            return validate(file, new File(null, null, null, null, null, null));
        }
        try {
            return validate(file, YAMLMapper.builder().build().readValue(yaml, File.class));
        } catch (JacksonException e) {
            throw new ModernizerException(ExitCode.USAGE,
                String.format(MSG_UNREADABLE, file, e.getOriginalMessage()), e);
        }
    }

    private static ProjectConfig validate(Path file, File raw) {
        if (raw.name() == null || !NAME.matcher(raw.name()).matches()) {
            throw usage(MSG_NAME, file, NAME.pattern());
        }
        Path baseDir = file.getParent();
        List<Path> sourceRoots = orEmpty(raw.sourceRoots()).stream()
            .map(root -> baseDir.resolve(root).normalize())
            .toList();
        if (sourceRoots.isEmpty()) {
            throw usage(MSG_NO_SOURCE_ROOT, file);
        }
        for (Path root : sourceRoots) {
            if (!Files.isDirectory(root)) {
                throw usage(MSG_MISSING_SOURCE_ROOT, file, root);
            }
        }
        if (raw.license() == null || raw.license().spdx() == null || raw.license().spdx().isBlank()) {
            throw usage(MSG_LICENSE, file);
        }
        return new ProjectConfig(raw.name(), baseDir, sourceRoots, orEmpty(raw.excludes()),
            orEmpty(raw.classpath()), new License(raw.license().spdx(), raw.license().attribution()),
            ai(file, raw.ai()));
    }

    private static Ai ai(Path file, FileAi raw) {
        FileAi ai = raw == null ? new FileAi(null, null, null, null, null) : raw;
        double bytesPerToken = positive(file, "bytesPerToken", ai.bytesPerToken(), DEFAULT_BYTES_PER_TOKEN);
        double outputRatio = positive(file, "outputTokensPerInput", ai.outputTokensPerInput(),
            DEFAULT_OUTPUT_TOKENS_PER_INPUT);
        double margin = ai.approvalMargin() == null ? DEFAULT_APPROVAL_MARGIN : ai.approvalMargin();
        if (margin < 0) {
            throw usage(MSG_POSITIVE, file, "approvalMargin");
        }
        return new Ai(Boolean.TRUE.equals(ai.enabled()), ai.model() == null ? DEFAULT_MODEL : ai.model(),
            bytesPerToken, outputRatio, margin);
    }

    private static double positive(Path file, String field, Double value, double defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value <= 0) {
            throw usage(MSG_POSITIVE, file, field);
        }
        return value;
    }

    private static <T> List<T> orEmpty(List<T> values) {
        return values == null ? List.of() : List.copyOf(values);
    }

    private static ModernizerException usage(String format, Object... args) {
        return new ModernizerException(ExitCode.USAGE, String.format(format, args));
    }
}
