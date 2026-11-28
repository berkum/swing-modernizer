package io.github.berkum.modernizer.steps.generate;

import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.run.StepAction;
import io.github.berkum.modernizer.run.StepContext;
import io.github.berkum.modernizer.steps.analyze.AnalyzeStep;
import io.github.berkum.modernizer.steps.analyze.ClasspathResolver;
import io.github.berkum.modernizer.steps.analyze.Glob;
import io.github.berkum.modernizer.steps.analyze.facts.AnalysisFacts;
import io.github.berkum.modernizer.steps.analyze.facts.MethodFact;
import io.github.berkum.modernizer.steps.characterize.CharacterizationReport;
import io.github.berkum.modernizer.steps.characterize.CharacterizeStep;
import io.github.berkum.modernizer.steps.characterize.Sandbox;
import io.github.berkum.modernizer.steps.extract.ExtractStep;
import io.github.berkum.modernizer.steps.map.BusinessMap;
import io.github.berkum.modernizer.steps.map.MapStep;
import io.github.berkum.modernizer.steps.map.Rule;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Step 5: generates a Spring Boot back-end around the extracted code and a React front-end that uses
 * its API, from fixed templates. The back-end runs the rules through the runner that recorded the
 * reference outputs. Deterministic; with AI enabled, a later version will let the model name the API
 * after the business rather than after the code.
 */
public final class GenerateStep implements StepAction {

    public static final String BACKEND = "backend";
    public static final String FRONTEND = "frontend";
    public static final String REPORT_MARKDOWN = "generation.md";
    public static final String RUNNER_JAR = "modernizer-runner.jar";
    static final List<String> WRAPPER = List.of("gradlew", "gradlew.bat", "gradle/wrapper/gradle-wrapper.jar",
        "gradle/wrapper/gradle-wrapper.properties");
    static final String WRAPPER_RESOURCES = "/templates/gradle-wrapper/";
    /**
     * Libraries of the framework and of logging that Spring Boot brings in a current version: an older
     * copy from the application would hide it and stop the back-end from starting.
     */
    static final List<Glob> PROVIDED_BY_THE_BACK_END = Stream.of("spring-*.jar", "slf4j-*.jar", "logback-*.jar",
        "log4j-slf4j*.jar", "log4j-to-slf4j*.jar", "jul-to-slf4j*.jar", "commons-logging-*.jar",
        "jackson-annotations-*.jar").map(Glob::new).toList();

    @Override
    public List<String> run(StepContext context) throws IOException {
        ProjectConfig config = context.config();
        Path out = context.outputDirectory();
        Path backend = out.resolve(BACKEND);
        Path frontend = out.resolve(FRONTEND);
        // Written again from scratch; the build caches (build, .gradle, node_modules) are kept
        for (Path generated : List.of(backend.resolve("src"), backend.resolve("libs"), frontend.resolve("src"), frontend.resolve("public"))) {
            io.github.berkum.modernizer.run.Directories.recreate(generated);
        }
        String pkg = config.generation().packageName();
        Map<String, String> values = new LinkedHashMap<>();
        values.put("NAME", config.name());
        values.put("PACKAGE", pkg);
        values.put("LICENSE", config.license().spdx());
        values.put("ENCODING", config.analysis().encoding());
        values.put("TIMEOUT", String.valueOf(config.characterization().timeoutMs()));
        values.put("TITLE", config.name());
        values.put("COMPILER_ARGS", DebugInfo.of(config).compilerArgs().stream()
            .map(a -> "\"" + a + "\"").collect(Collectors.joining(", ")));
        values.put("DEPENDENCIES", config.generation().dependencies().stream()
            .map(d -> "    implementation(\"" + d + "\")\n    annotationProcessor(\"" + d + "\")\n").collect(Collectors.joining()));

        // --- back-end: the extracted code, unchanged, and the generated application around it ---
        Path extracted = context.workspace().stepDirectory(Step.EXTRACT);
        copyTree(extracted.resolve(ExtractStep.JAVA_DIR), backend.resolve("src/main/java"));
        copyTree(extracted.resolve(ExtractStep.RESOURCES_DIR), backend.resolve("src/main/resources"));
        for (ProjectConfig.Scenario scenario : config.characterization().scenarios()) {
            copyTree(config.baseDir().resolve(scenario.driverSources()).normalize(), backend.resolve("src/main/java"));
        }
        Libraries libraries = copyLibraries(config, backend.resolve("libs"));
        Files.copy(Sandbox.runnerJar(), backend.resolve("libs").resolve(RUNNER_JAR), StandardCopyOption.REPLACE_EXISTING);
        // The JVM of the back-end is started as the original's was, and behaves like its JDK
        write(backend.resolve(OriginalJdk.JVM_OPTIONS),
            String.join("\n", OriginalJdk.of(config).backEndJvmArgs(config).stream().map(GenerateStep::quoted).toList()) + "\n");
        write(backend.resolve("settings.gradle.kts"), Templates.fill(Templates.SETTINGS, values));
        write(backend.resolve("build.gradle.kts"), Templates.fill(Templates.BUILD, values));
        write(backend.resolve("src/main/resources/application.properties"), Templates.fill(Templates.APPLICATION_PROPERTIES, values));
        Path code = backend.resolve("src/main/java").resolve(pkg.replace('.', '/'));
        write(code.resolve("ModernizedApplication.java"), Templates.fill(Templates.APPLICATION, values));
        write(code.resolve("Catalog.java"), Templates.fill(Templates.CATALOG, values));
        write(code.resolve("RulesController.java"), Templates.fill(Templates.RULES_CONTROLLER, values));
        write(code.resolve("ScenariosController.java"), Templates.fill(Templates.SCENARIOS_CONTROLLER, values));
        write(code.resolve("WebConfig.java"), Templates.fill(Templates.CORS, values));
        for (String file : WRAPPER) {
            copyResource(WRAPPER_RESOURCES + file, backend.resolve(file));
        }
        backend.resolve("gradlew").toFile().setExecutable(true);

        List<Map<String, Object>> rules = catalog(context);
        Path modernizer = backend.resolve("src/main/resources/modernizer");
        Json.write(modernizer.resolve("rules.json"), rules);
        Json.write(modernizer.resolve("scenarios.json"), config.characterization().scenarios().stream()
            .map(s -> Map.<String, Object>of("name", s.name(), "mainClass", s.mainClass())).toList());
        Map<String, Object> application = new LinkedHashMap<>();
        application.put("name", config.name());
        application.put("license", config.license().spdx());
        application.put("attribution", config.license().attribution());
        application.put("url", config.license().url());
        application.put("logo", config.license().logo() == null ? null : "/logo.png");
        Json.write(modernizer.resolve("application.json"), application);

        // --- front-end ---
        write(frontend.resolve("package.json"), Templates.fill(Templates.PACKAGE_JSON, values));
        write(frontend.resolve("vite.config.js"), Templates.VITE_CONFIG);
        write(frontend.resolve("index.html"), Templates.fill(Templates.INDEX_HTML, values));
        write(frontend.resolve("src/main.jsx"), Templates.MAIN_JSX);
        write(frontend.resolve("src/App.jsx"), Templates.APP_JSX);
        write(frontend.resolve("src/app.css"), Templates.APP_CSS);
        if (config.license().logo() != null) {
            Path logo = frontend.resolve("public/logo.png");
            Files.createDirectories(logo.getParent());
            Files.copy(config.baseDir().resolve(config.license().logo()), logo, StandardCopyOption.REPLACE_EXISTING);
        }

        GenerationReport report = new GenerationReport(config.name(), pkg, rules.size(),
            config.characterization().scenarios().size(), libraries.copied(), libraries.provided(),
            config.license().logo() != null);
        Files.writeString(out.resolve(REPORT_MARKDOWN), report.toMarkdown(), StandardCharsets.UTF_8);
        context.counters().count("rules-exposed", rules.size());
        context.counters().count("libraries-copied", libraries.copied());
        context.counters().count("libraries-provided-by-the-back-end", libraries.provided().size());
        return List.of(BACKEND, FRONTEND, REPORT_MARKDOWN);
    }

    /** What the API says about each rule: the inventory, the signature, the reference cases. */
    private static List<Map<String, Object>> catalog(StepContext context) {
        AnalysisFacts facts = Json.read(context.workspace().stepDirectory(Step.ANALYZE).resolve(AnalyzeStep.FACTS_FILE),
            AnalysisFacts.class);
        BusinessMap map = Json.read(context.workspace().stepDirectory(Step.MAP).resolve(MapStep.MAP_FILE), BusinessMap.class);
        CharacterizationReport characterization = Json.read(context.workspace().stepDirectory(Step.CHARACTERIZE)
            .resolve(CharacterizeStep.REPORT_JSON), CharacterizationReport.class);
        Map<String, MethodFact> methods = facts.methods().stream()
            .collect(Collectors.toMap(MethodFact::id, Function.identity(), (a, b) -> a));
        Map<String, Integer> cases = characterization.rules().stream()
            .collect(Collectors.toMap(CharacterizationReport.RuleCoverage::id, CharacterizationReport.RuleCoverage::cases));
        List<Map<String, Object>> rules = new ArrayList<>();
        for (Rule rule : map.rules()) {
            MethodFact method = methods.get(rule.method());
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", rule.id());
            entry.put("domain", rule.domain());
            entry.put("description", rule.description());
            entry.put("method", rule.method());
            entry.put("type", method.type());
            entry.put("name", method.name());
            entry.put("parameters", method.parameterTypes());
            entry.put("static", method.staticMethod());
            entry.put("location", rule.location());
            entry.put("category", rule.category().label());
            entry.put("entanglement", rule.entanglement().level() + " — " + rule.entanglement().label());
            entry.put("referenceCases", cases.getOrDefault(rule.id(), 0));
            rules.add(entry);
        }
        return rules;
    }

    /** Libraries copied into the back-end, and those of the application that the back-end provides itself. */
    record Libraries(int copied, List<String> provided) {}

    private static Libraries copyLibraries(ProjectConfig config, Path libs) throws IOException {
        Files.createDirectories(libs);
        // The characterization, which comes before, requires a runtime
        List<Glob> excluded = config.generation().excludeLibraries().stream().map(Glob::new).toList();
        int copied = 0;
        List<String> provided = new ArrayList<>();
        for (Path library : ClasspathResolver.resolve(config.baseDir(), config.runtime().libraries())) {
            String name = library.getFileName().toString();
            if (!Files.isRegularFile(library) || !name.endsWith(".jar") || excluded.stream().anyMatch(g -> g.matches(name))) {
                continue;
            }
            if (PROVIDED_BY_THE_BACK_END.stream().anyMatch(g -> g.matches(name))) {
                provided.add(name);
            } else {
                Files.copy(library, libs.resolve(name), StandardCopyOption.REPLACE_EXISTING);
                copied++;
            }
        }
        return new Libraries(copied, provided.stream().sorted().toList());
    }

    private static void copyTree(Path from, Path to) throws IOException {
        if (!Files.isDirectory(from)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(from)) {
            for (Path file : walk.filter(Files::isRegularFile).sorted().toList()) {
                Path target = to.resolve(from.relativize(file).toString());
                Files.createDirectories(target.getParent());
                Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    /** An option as a Java argument file writes it. */
    static String quoted(String option) {
        return "\"" + option.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static void copyResource(String resource, Path target) throws IOException {
        try (InputStream in = java.util.Objects.requireNonNull(GenerateStep.class.getResourceAsStream(resource),
            "Missing template resource " + resource)) {
            Files.createDirectories(target.getParent());
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void write(Path file, String content) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
