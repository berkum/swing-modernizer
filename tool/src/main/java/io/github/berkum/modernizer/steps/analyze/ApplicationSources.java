package io.github.berkum.modernizer.steps.analyze;

import io.github.berkum.modernizer.config.ProjectConfig;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** The files of the application's own code: its sources and resources, without what the configuration excludes. */
public final class ApplicationSources {

    /** A file of the application, and where it sits under its root. */
    public record SourceFile(Path root, Path file) {
        /** Path under the root, with {@code /}: the package path of a source, the path of a resource. */
        public String relative() {
            return root.relativize(file).toString().replace('\\', '/');
        }
    }

    private ApplicationSources() {}

    /** The Java sources of the application's own code, in a stable order. */
    public static List<SourceFile> javaFiles(ProjectConfig config) {
        return files(config, config.sourceRoots(), true).stream().filter(f -> !vendored(config, f.relative())).toList();
    }

    /** The Java sources of the libraries copied into the source roots. */
    public static List<SourceFile> vendoredFiles(ProjectConfig config) {
        return files(config, config.sourceRoots(), true).stream().filter(f -> vendored(config, f.relative())).toList();
    }

    public static boolean vendored(ProjectConfig config, String relative) {
        return config.vendored().stream().anyMatch(glob -> new Glob(glob).matches(relative));
    }

    /** The other files of the source roots and of the resource roots: properties, images, XML... */
    public static List<SourceFile> resources(ProjectConfig config) {
        List<Path> roots = new ArrayList<>(config.sourceRoots());
        roots.addAll(config.resourceRoots());
        return files(config, roots, false);
    }

    public static boolean excluded(ProjectConfig config, String relative) {
        return config.excludes().stream().anyMatch(glob -> new Glob(glob).matches(relative));
    }

    private static List<SourceFile> files(ProjectConfig config, List<Path> roots, boolean java) {
        List<SourceFile> files = new ArrayList<>();
        for (Path root : roots) {
            try (Stream<Path> walk = Files.walk(root)) {
                walk.filter(Files::isRegularFile)
                    .filter(f -> f.toString().endsWith(".java") == java)
                    .sorted()
                    .map(f -> new SourceFile(root, f))
                    .filter(f -> !excluded(config, f.relative()))
                    .forEach(files::add);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return files;
    }
}
