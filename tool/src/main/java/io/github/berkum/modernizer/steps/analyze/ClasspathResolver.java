package io.github.berkum.modernizer.steps.analyze;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Stream;

/** Resolves the classpath entries of a configuration: plain paths or globs, relative to its directory. */
public final class ClasspathResolver {

    private ClasspathResolver() {}

    public static List<Path> resolve(Path baseDir, List<String> entries) {
        TreeSet<Path> files = new TreeSet<>();
        for (String entry : entries) {
            files.addAll(resolve(baseDir, entry));
        }
        return new ArrayList<>(files);
    }

    private static List<Path> resolve(Path baseDir, String entry) {
        String[] segments = entry.replace('\\', '/').split("/");
        int firstWildcard = 0;
        while (firstWildcard < segments.length && !hasWildcard(segments[firstWildcard])) {
            firstWildcard++;
        }
        Path base = baseDir;
        for (int i = 0; i < firstWildcard; i++) {
            base = base.resolve(segments[i]);
        }
        base = base.normalize();
        if (firstWildcard == segments.length) {
            return Files.exists(base) ? List.of(base) : List.of();
        }
        if (!Files.isDirectory(base)) {
            return List.of();
        }
        Glob glob = new Glob(String.join("/", java.util.Arrays.copyOfRange(segments, firstWildcard, segments.length)));
        Path root = base;
        try (Stream<Path> walk = Files.walk(root)) {
            return walk.filter(Files::isRegularFile)
                .filter(file -> glob.matches(root.relativize(file).toString().replace('\\', '/')))
                .sorted()
                .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static boolean hasWildcard(String segment) {
        return segment.contains("*") || segment.contains("?");
    }
}
