package io.github.berkum.modernizer.steps.extract;

import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.run.StepAction;
import io.github.berkum.modernizer.run.StepContext;
import io.github.berkum.modernizer.steps.analyze.AnalyzeStep;
import io.github.berkum.modernizer.steps.analyze.ApplicationSources;
import io.github.berkum.modernizer.steps.analyze.SpoonAnalyzer;
import io.github.berkum.modernizer.steps.analyze.facts.AnalysisFacts;
import io.github.berkum.modernizer.steps.analyze.facts.TypeFact;
import spoon.reflect.CtModel;
import spoon.reflect.code.CtLiteral;
import spoon.reflect.declaration.CtType;
import spoon.reflect.reference.CtTypeReference;
import spoon.reflect.visitor.filter.TypeFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Step 4: moves the business code out of the application, as it is. It takes the classes that are
 * not interface code, then every class of the application they need, and copies their source files
 * unchanged (licence headers included) with the resources; then compiles them with the application's
 * JDK, without the rest of its code. The interface classes pulled in by a dependency are listed: they
 * are the coupling left to undo. Deterministic; restructuring the mixed methods is the part the
 * optional AI assistance would take on.
 */
public final class ExtractStep implements StepAction {

    public static final String JAVA_DIR = "src/main/java";
    public static final String RESOURCES_DIR = "src/main/resources";
    public static final String REPORT_JSON = "extraction.json";
    public static final String REPORT_MARKDOWN = "extraction.md";
    public static final String WORK_DIR = "work";
    static final String MANIFEST = "META-INF/MANIFEST.MF";
    static final List<String> TEXT_RESOURCES = List.of(".xml", ".properties", ".json", ".yaml", ".yml", ".conf", ".txt");
    static final java.util.regex.Pattern QUALIFIED_NAME =
        java.util.regex.Pattern.compile("[A-Za-z_][\\w]*(?:\\.[A-Za-z_][\\w]*)+(?:\\$[A-Za-z_][\\w]*)*");

    @Override
    public List<String> run(StepContext context) throws IOException {
        ProjectConfig config = context.config();
        Path out = context.outputDirectory();
        io.github.berkum.modernizer.run.Directories.recreate(out.resolve(JAVA_DIR));
        io.github.berkum.modernizer.run.Directories.recreate(out.resolve(RESOURCES_DIR));
        io.github.berkum.modernizer.run.Directories.recreate(out.resolve(WORK_DIR));
        AnalysisFacts facts = Json.read(context.workspace().stepDirectory(Step.ANALYZE).resolve(AnalyzeStep.FACTS_FILE),
            AnalysisFacts.class);
        Map<String, Boolean> ui = facts.types().stream().collect(Collectors.toMap(TypeFact::name, TypeFact::ui, (a, b) -> a));

        List<ApplicationSources.SourceFile> sources = ApplicationSources.javaFiles(config);
        List<ApplicationSources.SourceFile> libraries = ApplicationSources.vendoredFiles(config);
        // The libraries copied into the sources are part of the dependency graph: business code may need
        // them, and they may need classes of the application in turn
        List<ApplicationSources.SourceFile> all = new java.util.ArrayList<>(sources);
        all.addAll(libraries);
        CtModel model = SpoonAnalyzer.buildModel(config, all.stream().map(ApplicationSources.SourceFile::file).toList());
        Map<Path, ApplicationSources.SourceFile> byPath = all.stream()
            .collect(Collectors.toMap(s -> s.file().toAbsolutePath().normalize(), Function.identity(), (a, b) -> a));
        Set<Path> libraryPaths = libraries.stream().map(s -> s.file().toAbsolutePath().normalize()).collect(Collectors.toSet());

        // Every type of the application, nested ones included, by name → its top-level type
        Map<String, CtType<?>> topLevelOf = new HashMap<>();
        for (CtType<?> top : model.getAllTypes()) {
            topLevelOf.put(top.getQualifiedName(), top);
            for (CtType<?> nested : top.getElements(new TypeFilter<CtType<?>>(CtType.class))) {
                topLevelOf.putIfAbsent(nested.getQualifiedName(), top);
            }
        }

        Set<String> seeds = new TreeSet<>();
        Set<String> libraryTypes = new TreeSet<>();
        for (CtType<?> top : model.getAllTypes()) {
            if (isIn(top, libraryPaths)) {
                libraryTypes.add(top.getQualifiedName());
            } else if (!ui.getOrDefault(top.getQualifiedName(), false)) {
                seeds.add(top.getQualifiedName());
            }
        }
        Set<String> selected = new TreeSet<>(seeds);
        Deque<String> pending = new ArrayDeque<>(seeds);
        // Classes loaded by name (configuration files, Class.forName) are needed as much as the others
        for (ApplicationSources.SourceFile resource : ApplicationSources.resources(config)) {
            if (isText(resource.relative())) {
                for (String name : namedTypes(Files.readString(resource.file(), StandardCharsets.ISO_8859_1), topLevelOf)) {
                    if (selected.add(name)) {
                        pending.push(name);
                    }
                }
            }
        }
        while (!pending.isEmpty()) {
            CtType<?> type = topLevelOf.get(pending.pop());
            List<String> needs = new java.util.ArrayList<>();
            for (CtTypeReference<?> reference : type.getReferencedTypes()) {
                CtType<?> needed = reference.getQualifiedName() == null ? null : topLevelOf.get(reference.getQualifiedName());
                if (needed != null) {
                    needs.add(needed.getQualifiedName());
                }
            }
            for (CtLiteral<?> literal : type.getElements(new TypeFilter<CtLiteral<?>>(CtLiteral.class))) {
                if (literal.getValue() instanceof String text) {
                    needs.addAll(namedTypes(text, topLevelOf));
                }
            }
            for (String name : needs) {
                if (selected.add(name)) {
                    pending.push(name);
                }
            }
        }

        Set<String> files = new TreeSet<>();
        Set<String> libraryFiles = new TreeSet<>();
        for (String name : selected) {
            Path file = fileOf(topLevelOf.get(name));
            if (file != null) {
                ApplicationSources.SourceFile source = byPath.get(file);
                if (source != null) {
                    (libraryTypes.contains(name) ? libraryFiles : files).add(source.relative());
                    copy(source.file(), out.resolve(JAVA_DIR).resolve(source.relative()));
                }
            }
        }
        int resources = 0;
        for (ApplicationSources.SourceFile resource : ApplicationSources.resources(config)) {
            // The manifest of the original JAR is not a resource of the back-end
            if (!resource.relative().equalsIgnoreCase(MANIFEST)) {
                copy(resource.file(), out.resolve(RESOURCES_DIR).resolve(resource.relative()));
                resources++;
            }
        }

        List<String> pulledUi = selected.stream().filter(n -> !seeds.contains(n) && !libraryTypes.contains(n)).toList();
        Compilation compilation = Compilation.compile(config, out.resolve(JAVA_DIR), out.resolve(WORK_DIR));
        ExtractionReport report = new ExtractionReport(config.name(), sources.size(), files.size(), seeds.size(),
            pulledUi, libraryFiles.size(), resources, compilation.succeeded(), compilation.errors());
        Json.write(out.resolve(REPORT_JSON), report);
        Files.writeString(out.resolve(REPORT_MARKDOWN), report.toMarkdown(), StandardCharsets.UTF_8);
        context.counters().count("files-extracted", files.size());
        context.counters().count("resources-extracted", resources);
        return List.of(JAVA_DIR, RESOURCES_DIR, REPORT_JSON, REPORT_MARKDOWN);
    }

    static boolean isText(String file) {
        String name = file.toLowerCase(java.util.Locale.ROOT);
        return TEXT_RESOURCES.stream().anyMatch(name::endsWith);
    }

    /** The top-level types of the application whose qualified name (or a nested type's) appears in the text. */
    static Set<String> namedTypes(String text, Map<String, CtType<?>> topLevelOf) {
        Set<String> named = new TreeSet<>();
        java.util.regex.Matcher matcher = QUALIFIED_NAME.matcher(text);
        while (matcher.find()) {
            CtType<?> type = topLevelOf.get(matcher.group().replace('$', '.'));
            if (type != null) {
                named.add(type.getQualifiedName());
            }
        }
        return named;
    }

    private static boolean isIn(CtType<?> type, Set<Path> files) {
        return files.contains(fileOf(type));
    }

    /** The source file of a type, or null for one that has none (a type of the JDK, a generated one). */
    private static Path fileOf(CtType<?> type) {
        java.io.File file = type.getPosition().getFile();
        return file == null ? null : file.toPath().toAbsolutePath().normalize();
    }

    private static void copy(Path from, Path to) throws IOException {
        Files.createDirectories(to.getParent());
        Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
    }
}
