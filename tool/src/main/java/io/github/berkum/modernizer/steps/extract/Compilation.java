package io.github.berkum.modernizer.steps.extract;

import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.steps.analyze.ClasspathResolver;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Compiles extracted sources with the {@code javac} of the application's JDK, against its libraries
 * only: proof that the code stands without the rest of the application.
 *
 * @param succeeded whether javac accepted every file
 * @param errors    the first lines of its errors
 */
public record Compilation(boolean succeeded, List<String> errors) {

    static final int MAX_ERROR_LINES = 40;
    static final long TIMEOUT_MINUTES = 15;

    public static Compilation compile(ProjectConfig config, Path sources, Path work) throws IOException {
        Path javaHome = config.runtime() != null && config.runtime().javaHome() != null
            ? config.baseDir().resolve(config.runtime().javaHome()).normalize()
            : Path.of(System.getProperty("java.home"));
        Path javac = javaHome.resolve("bin").resolve(Files.exists(javaHome.resolve("bin/javac.exe")) ? "javac.exe" : "javac");
        List<String> files;
        try (Stream<Path> walk = Files.walk(sources)) {
            files = walk.filter(f -> f.toString().endsWith(".java")).map(Path::toString).sorted().toList();
        }
        Path classes = work.resolve("classes");
        Files.createDirectories(classes);
        List<Path> libraries = config.runtime() == null ? List.of()
            : ClasspathResolver.resolve(config.baseDir(), config.runtime().libraries());
        int release = config.runtime() == null ? config.analysis().sourceLevel() : config.runtime().release();
        List<String> arguments = new ArrayList<>(List.of("-d", classes.toString(), "--release", String.valueOf(release),
            "-encoding", config.analysis().encoding(), "-nowarn", "-Xmaxerrs", "100",
            "-cp", libraries.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator))));
        arguments.addAll(files);
        Path argFile = work.resolve("javac.args");
        Files.write(argFile, arguments.stream().map(a -> "\"" + a.replace("\\", "\\\\") + "\"").toList(), StandardCharsets.UTF_8);
        Path log = work.resolve("javac.log");
        Process process = new ProcessBuilder(javac.toString(), "@" + argFile)
            .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            if (!process.waitFor(TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                return new Compilation(false, List.of("javac did not finish within " + TIMEOUT_MINUTES + " minutes"));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
        List<String> output = Files.readAllLines(log, StandardCharsets.UTF_8).stream()
            .filter(line -> !line.startsWith("Note:")).toList();
        return new Compilation(process.exitValue() == 0, output.stream().limit(MAX_ERROR_LINES).toList());
    }
}
