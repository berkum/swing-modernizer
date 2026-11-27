package io.github.berkum.modernizer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * A small Swing application written into a temporary directory: two source roots, a screen that
 * runs SQL, a listener, a DAO, a domain class and a vendored library that the configuration excludes.
 * The tests compute their expected values from {@link #FILES}.
 */
public final class FixtureApp {

    public static final String NAME = "fixture";
    public static final String LICENSE = "Apache-2.0";
    public static final String ATTRIBUTION = "Fixture application";
    public static final String EXCLUDE = "lib/**";

    /** A source file of the fixture. */
    public record SourceFile(String root, String path, String content, boolean excluded, boolean ui, boolean sql) {
        public long bytes() {
            return content.getBytes(StandardCharsets.UTF_8).length;
        }

        public long lines() {
            return content.lines().count();
        }
    }

    public static final List<SourceFile> FILES = List.of(
        new SourceFile("src", "app/ui/Screen.java",
            "package app.ui;\nimport javax.swing.JButton;\nimport java.sql.Connection;\npublic class Screen {}\n",
            false, true, true),
        new SourceFile("src", "app/ui/Listener.java",
            "package app.ui;\n\nimport java.awt.event.ActionListener;\npublic class Listener {}\n",
            false, true, false),
        new SourceFile("src", "app/dao/Dao.java",
            "package app.dao;\nimport javax.sql.DataSource;\npublic class Dao {}\n",
            false, false, true),
        new SourceFile("src", "lib/vendor/Library.java",
            "package lib.vendor;\nimport javax.swing.JPanel;\nimport java.sql.Statement;\npublic class Library {}\n",
            true, true, true),
        new SourceFile("more", "app/domain/Order.java",
            "package app.domain;\n/** Une commande. */\npublic class Order {\n    // é\n}\n",
            false, false, false));

    public static final List<String> ROOTS = List.of("src", "more");

    private final Path dir;

    private FixtureApp(Path dir) {
        this.dir = dir;
    }

    public static FixtureApp create(Path parent) {
        Path dir = parent.resolve("app");
        try {
            for (SourceFile file : FILES) {
                Path target = dir.resolve(file.root()).resolve(file.path());
                Files.createDirectories(target.getParent());
                Files.writeString(target, file.content(), StandardCharsets.UTF_8);
            }
            Files.createDirectories(dir.resolve("src/resources"));
            Files.writeString(dir.resolve("src/resources/notes.txt"), "not Java");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        FixtureApp app = new FixtureApp(dir);
        app.writeConfig(defaultConfig());
        return app;
    }

    public static String defaultConfig() {
        return """
            name: %s
            sourceRoots: [%s]
            excludes: ["%s"]
            license:
              spdx: %s
              attribution: %s
            """.formatted(NAME, String.join(", ", ROOTS), EXCLUDE, LICENSE, ATTRIBUTION);
    }

    /** The same application with the optional AI assistance turned on. */
    public static String aiEnabledConfig() {
        return defaultConfig() + "ai:\n  enabled: true\n";
    }

    public Path dir() {
        return dir;
    }

    public Path config() {
        return dir.resolve("modernize.yaml");
    }

    public void writeConfig(String yaml) {
        try {
            Files.writeString(config(), yaml);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Path source(SourceFile file) {
        return dir.resolve(file.root()).resolve(file.path());
    }

    /** Changes a source file, which changes the fingerprint of the analysis. */
    public void editSource(SourceFile file, String content) {
        try {
            Files.writeString(source(file), content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static List<SourceFile> applicationFiles() {
        return FILES.stream().filter(f -> !f.excluded()).toList();
    }

    public static List<SourceFile> excludedFiles() {
        return FILES.stream().filter(SourceFile::excluded).toList();
    }
}
