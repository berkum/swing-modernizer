package io.github.berkum.modernizer.config;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;
import io.github.berkum.modernizer.config.ProjectConfig.Ai;
import io.github.berkum.modernizer.config.ProjectConfig.Analysis;
import io.github.berkum.modernizer.config.ProjectConfig.Domain;
import io.github.berkum.modernizer.config.ProjectConfig.License;
import tools.jackson.core.JacksonException;
import tools.jackson.dataformat.yaml.YAMLMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Reads and validates the YAML configuration of an application. */
public final class ConfigLoader {

    public static final String DEFAULT_MODEL = "claude-opus-5-5";
    /** A usual ratio for Java source; replaced by the token-counting API once calibrated. */
    public static final double DEFAULT_BYTES_PER_TOKEN = 3.5;
    public static final double DEFAULT_OUTPUT_TOKENS_PER_INPUT = 0.25;
    public static final double DEFAULT_APPROVAL_MARGIN = 0.2;
    public static final int DEFAULT_SOURCE_LEVEL = 21;
    public static final String DEFAULT_ENCODING = StandardCharsets.UTF_8.name();
    /** Lowest and highest language levels the parser reads. */
    public static final int MIN_SOURCE_LEVEL = 8;
    public static final int MAX_SOURCE_LEVEL = 21;
    public static final int DEFAULT_MAX_CASES_PER_METHOD = 12;
    public static final long DEFAULT_CASE_TIMEOUT_MS = 5_000;

    static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9-]*");
    static final String MSG_NOT_FOUND = "Configuration file not found: %s";
    static final String MSG_UNREADABLE = "Configuration file %s cannot be read: %s";
    static final String MSG_NAME = "%s: 'name' is required and must match %s";
    static final String MSG_NO_SOURCE_ROOT = "%s: at least one entry is required in 'sourceRoots'";
    static final String MSG_MISSING_SOURCE_ROOT = "%s: source root %s does not exist";
    static final String MSG_LICENSE = "%s: 'license.spdx' is required: the outputs carry the licence of the application";
    static final String MSG_POSITIVE = "%s: 'ai.%s' must be greater than 0";
    static final String MSG_SOURCE_LEVEL = "%s: 'analysis.sourceLevel' must be between %d and %d";
    static final String MSG_ENCODING = "%s: 'analysis.encoding' %s is not a character set known to Java";
    static final String MSG_DOMAIN = "%s: every domain needs a 'name' matching %s and at least one entry in 'packages'";
    static final String MSG_DUPLICATE_DOMAIN = "%s: domain '%s' is declared twice";
    static final String MSG_RUNTIME = "%s: 'runtime.classes' is required when 'runtime' is given: the compiled code to run";
    static final String MSG_SCENARIO = "%s: every scenario needs a 'name' matching %s, a 'mainClass', 'driverSources' and 'inputs'";
    static final String MSG_CHARACTERIZATION = "%s: 'characterization.maxCasesPerMethod' and 'timeoutMs' must be greater than 0";

    /** The YAML form of the file; absent values take their default. */
    record File(String name, List<String> sourceRoots, List<String> resourceRoots, List<String> excludes,
                List<String> vendored, List<String> classpath,
                FileLicense license, FileAnalysis analysis, List<FileDomain> domains, FileRuntime runtime,
                FileCharacterization characterization, FileGeneration generation, FileAi ai) {}

    record FileGeneration(String packageName, List<String> dependencies, List<String> excludeLibraries) {}

    record FileRuntime(String javaHome, List<String> classes, List<String> libraries, List<String> jvmArgs, Integer release) {}

    record FileCharacterization(Integer maxCasesPerMethod, Long timeoutMs, List<FileScenario> scenarios) {}

    record FileScenario(String name, String driverSources, String mainClass, List<String> inputs) {}

    record FileAnalysis(Integer sourceLevel, String encoding, List<String> uiPackages, List<String> uiApplicationPackages) {}

    record FileDomain(String name, List<String> packages, Boolean priority) {}

    record FileLicense(String spdx, String attribution, String logo, String url) {}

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
            return validate(file, new File(null, null, null, null, null, null, null, null, null, null, null, null, null));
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
        List<Path> resourceRoots = orEmpty(raw.resourceRoots()).stream()
            .map(root -> baseDir.resolve(root).normalize())
            .toList();
        for (Path root : resourceRoots) {
            if (!Files.isDirectory(root)) {
                throw usage(MSG_MISSING_SOURCE_ROOT, file, root);
            }
        }
        return new ProjectConfig(raw.name(), baseDir, sourceRoots, resourceRoots, orEmpty(raw.excludes()),
            orEmpty(raw.vendored()), orEmpty(raw.classpath()), new License(raw.license().spdx(), raw.license().attribution(),
                raw.license().logo(), raw.license().url()),
            analysis(file, raw.analysis()), domains(file, raw.domains()),
            runtime(file, raw.runtime(), raw.analysis()), characterization(file, raw.characterization()),
            generation(raw.name(), raw.generation()), ai(file, raw.ai()));
    }

    private static ProjectConfig.Generation generation(String name, FileGeneration raw) {
        FileGeneration g = raw == null ? new FileGeneration(null, null, null) : raw;
        String packageName = g.packageName() != null ? g.packageName() : "modernized." + name.replace('-', '_');
        return new ProjectConfig.Generation(packageName, orEmpty(g.dependencies()), orEmpty(g.excludeLibraries()));
    }

    private static ProjectConfig.Runtime runtime(Path file, FileRuntime raw, FileAnalysis analysis) {
        if (raw == null) {
            return null;
        }
        if (orEmpty(raw.classes()).isEmpty()) {
            throw usage(MSG_RUNTIME, file);
        }
        int release = raw.release() != null ? raw.release()
            : analysis != null && analysis.sourceLevel() != null ? analysis.sourceLevel() : DEFAULT_SOURCE_LEVEL;
        return new ProjectConfig.Runtime(raw.javaHome(), List.copyOf(raw.classes()), orEmpty(raw.libraries()),
            orEmpty(raw.jvmArgs()), release);
    }

    private static ProjectConfig.Characterization characterization(Path file, FileCharacterization raw) {
        FileCharacterization c = raw == null ? new FileCharacterization(null, null, null) : raw;
        int maxCases = c.maxCasesPerMethod() == null ? DEFAULT_MAX_CASES_PER_METHOD : c.maxCasesPerMethod();
        long timeout = c.timeoutMs() == null ? DEFAULT_CASE_TIMEOUT_MS : c.timeoutMs();
        if (maxCases <= 0 || timeout <= 0) {
            throw usage(MSG_CHARACTERIZATION, file);
        }
        List<ProjectConfig.Scenario> scenarios = new ArrayList<>();
        for (FileScenario s : c.scenarios() == null ? List.<FileScenario>of() : c.scenarios()) {
            if (s == null || s.name() == null || !NAME.matcher(s.name()).matches() || s.mainClass() == null
                || s.driverSources() == null || orEmpty(s.inputs()).isEmpty()) {
                throw usage(MSG_SCENARIO, file, NAME.pattern());
            }
            scenarios.add(new ProjectConfig.Scenario(s.name(), s.driverSources(), s.mainClass(), List.copyOf(s.inputs())));
        }
        return new ProjectConfig.Characterization(maxCases, timeout, List.copyOf(scenarios));
    }

    private static Analysis analysis(Path file, FileAnalysis raw) {
        FileAnalysis analysis = raw == null ? new FileAnalysis(null, null, null, null) : raw;
        int level = analysis.sourceLevel() == null ? DEFAULT_SOURCE_LEVEL : analysis.sourceLevel();
        if (level < MIN_SOURCE_LEVEL || level > MAX_SOURCE_LEVEL) {
            throw usage(MSG_SOURCE_LEVEL, file, MIN_SOURCE_LEVEL, MAX_SOURCE_LEVEL);
        }
        String encoding = analysis.encoding() == null ? DEFAULT_ENCODING : analysis.encoding();
        if (!Charset.isSupported(encoding)) {
            throw usage(MSG_ENCODING, file, encoding);
        }
        return new Analysis(level, encoding, orEmpty(analysis.uiPackages()), orEmpty(analysis.uiApplicationPackages()));
    }

    private static List<Domain> domains(Path file, List<FileDomain> raw) {
        List<Domain> domains = new ArrayList<>();
        Set<String> names = new HashSet<>();
        // Not orEmpty(): a YAML list may hold null entries, which are refused with a message below
        for (FileDomain domain : raw == null ? List.<FileDomain>of() : raw) {
            if (domain == null || domain.name() == null || !NAME.matcher(domain.name()).matches()
                || orEmpty(domain.packages()).isEmpty()) {
                throw usage(MSG_DOMAIN, file, NAME.pattern());
            }
            if (!names.add(domain.name())) {
                throw usage(MSG_DUPLICATE_DOMAIN, file, domain.name());
            }
            domains.add(new Domain(domain.name(), List.copyOf(domain.packages()), Boolean.TRUE.equals(domain.priority())));
        }
        return List.copyOf(domains);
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
