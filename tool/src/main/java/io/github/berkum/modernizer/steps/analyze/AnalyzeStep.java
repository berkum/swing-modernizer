package io.github.berkum.modernizer.steps.analyze;

import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.metrics.StepCounters;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.StepAction;
import io.github.berkum.modernizer.run.StepContext;
import io.github.berkum.modernizer.steps.analyze.SourceInventory.Root;
import io.github.berkum.modernizer.steps.analyze.SourceInventory.Size;
import io.github.berkum.modernizer.steps.analyze.facts.AnalysisFacts;

import java.io.IOException;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Step 1: counts the Java sources ({@value #INVENTORY_FILE}), then parses the application's own code
 * into a typed model and records the facts of every type and method ({@value #FACTS_FILE}).
 * Deterministic.
 */
public final class AnalyzeStep implements StepAction {

    public static final String INVENTORY_FILE = "inventory.json";
    public static final String FACTS_FILE = "facts.json";
    public static final String COUNTER_FILES = "java-files-read";
    public static final String COUNTER_LINES = "java-lines-read";

    static final Pattern UI_IMPORT = Pattern.compile("(?m)^\\s*import\\s+(?:static\\s+)?(?:javax\\.swing|java\\.awt)\\.");
    static final Pattern SQL_IMPORT = Pattern.compile("(?m)^\\s*import\\s+(?:static\\s+)?javax?\\.sql\\.");

    @Override
    public List<String> run(StepContext context) throws IOException {
        ProjectConfig config = context.config();
        List<Glob> excludes = java.util.stream.Stream.concat(config.excludes().stream(), config.vendored().stream())
            .map(Glob::new).toList();
        Tally tally = new Tally(context.counters());
        List<Root> roots = new ArrayList<>();
        for (Path root : config.sourceRoots()) {
            roots.add(tally.root(config.baseDir(), root, excludes));
        }
        Json.write(context.outputDirectory().resolve(INVENTORY_FILE), tally.inventory(roots));
        AnalysisFacts facts = new SpoonAnalyzer(config).analyze(tally.applicationFiles, context.counters());
        Json.write(context.outputDirectory().resolve(FACTS_FILE), facts);
        return List.of(INVENTORY_FILE, FACTS_FILE);
    }

    /** Running totals over all roots. */
    private static final class Tally {
        private final StepCounters counters;
        private final List<Path> applicationFiles = new ArrayList<>();
        private Size application = Size.ZERO;
        private Size excluded = Size.ZERO;
        private long ui;
        private long sql;
        private long uiAndSql;

        Tally(StepCounters counters) {
            this.counters = counters;
        }

        Root root(Path baseDir, Path root, List<Glob> excludes) throws IOException {
            Size rootApplication = Size.ZERO;
            Size rootExcluded = Size.ZERO;
            for (Path file : javaFiles(root)) {
                String relative = root.relativize(file).toString().replace('\\', '/');
                String source = read(file);
                Size size = new Size(1, lines(source), Files.size(file));
                counters.count(COUNTER_FILES, 1);
                counters.count(COUNTER_LINES, size.lines());
                if (excludes.stream().anyMatch(glob -> glob.matches(relative))) {
                    rootExcluded = rootExcluded.plus(size);
                } else {
                    rootApplication = rootApplication.plus(size);
                    applicationFiles.add(file);
                    classify(source);
                }
            }
            application = application.plus(rootApplication);
            excluded = excluded.plus(rootExcluded);
            return new Root(baseDir.relativize(root).toString().replace('\\', '/'), rootApplication, rootExcluded);
        }

        private void classify(String source) {
            boolean usesUi = UI_IMPORT.matcher(source).find();
            boolean usesSql = SQL_IMPORT.matcher(source).find();
            ui += usesUi ? 1 : 0;
            sql += usesSql ? 1 : 0;
            uiAndSql += usesUi && usesSql ? 1 : 0;
        }

        SourceInventory inventory(List<Root> roots) {
            return new SourceInventory(roots, application, excluded, ui, sql, uiAndSql);
        }
    }

    private static List<Path> javaFiles(Path root) throws IOException {
        try (Stream<Path> walk = Files.walk(root)) {
            return walk.filter(Files::isRegularFile).filter(f -> f.toString().endsWith(".java")).sorted().toList();
        }
    }

    /** Legacy code is not always UTF-8: fall back to ISO-8859-1, which decodes any byte. */
    private static String read(Path file) throws IOException {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (MalformedInputException e) {
            return Files.readString(file, StandardCharsets.ISO_8859_1);
        }
    }

    private static long lines(String source) {
        return source.isEmpty() ? 0 : source.lines().count();
    }
}
