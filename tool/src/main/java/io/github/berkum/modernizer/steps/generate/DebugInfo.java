package io.github.berkum.modernizer.steps.generate;

import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.steps.analyze.ClasspathResolver;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * How the original classes were compiled, as far as it shows in what the code does: the names of
 * local variables and parameters appear in the messages of {@link NullPointerException}s only when
 * the class files carry their local variable table. The generated back-end is compiled the same way.
 *
 * @param localVariables whether the classes carry their local variable names ({@code -g})
 */
public record DebugInfo(boolean localVariables) {

    static final byte[] LOCAL_VARIABLE_TABLE = "LocalVariableTable".getBytes(StandardCharsets.UTF_8);
    /** Classes looked at: enough to see how the build compiled, without reading all of them. */
    static final int SAMPLE = 200;

    /** What javac of javac's default (lines and source file, no variable names) does: with no classes to look at. */
    static final DebugInfo JAVAC_DEFAULT = new DebugInfo(false);

    public static DebugInfo of(ProjectConfig config) {
        if (config.runtime() == null) {
            return JAVAC_DEFAULT;
        }
        List<byte[]> classes = new ArrayList<>();
        for (Path location : ClasspathResolver.resolve(config.baseDir(), config.runtime().classes())) {
            collect(location, classes);
        }
        return new DebugInfo(classes.stream().anyMatch(content -> contains(content, LOCAL_VARIABLE_TABLE)));
    }

    /** The javac options that give the same. */
    public List<String> compilerArgs() {
        return List.of(localVariables ? "-g" : "-g:source,lines");
    }

    private static void collect(Path location, List<byte[]> classes) {
        try {
            if (Files.isDirectory(location)) {
                try (Stream<Path> walk = Files.walk(location)) {
                    for (Path file : walk.filter(f -> f.toString().endsWith(".class")).sorted().limit(SAMPLE).toList()) {
                        classes.add(Files.readAllBytes(file));
                    }
                }
            } else if (Files.isRegularFile(location) && location.toString().endsWith(".jar")) {
                try (ZipFile jar = new ZipFile(location.toFile())) {
                    List<? extends ZipEntry> entries = jar.stream().filter(e -> e.getName().endsWith(".class"))
                        .sorted(java.util.Comparator.comparing(ZipEntry::getName)).limit(SAMPLE).toList();
                    for (ZipEntry entry : entries) {
                        try (InputStream in = jar.getInputStream(entry)) {
                            classes.add(in.readAllBytes());
                        }
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static boolean contains(byte[] content, byte[] word) {
        outer:
        for (int i = 0; i + word.length <= content.length; i++) {
            for (int j = 0; j < word.length; j++) {
                if (content[i + j] != word[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }
}
