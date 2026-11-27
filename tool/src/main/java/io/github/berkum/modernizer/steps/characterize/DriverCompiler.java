package io.github.berkum.modernizer.steps.characterize;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Compiles the sources of a scenario driver against the compiled application. Compiling reads the
 * application's classes; it does not run them.
 */
public final class DriverCompiler {

    static final String MSG_NO_COMPILER = "The tool runs on a JRE without compiler: run it with a JDK";
    static final String MSG_FAILED = "The driver in %s does not compile:%n%s";
    static final String MSG_NO_SOURCES = "No Java source in the driver directory %s";

    private DriverCompiler() {}

    public static Path compile(Path sources, List<Path> classpath, int release, Path output) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new ModernizerException(ExitCode.FAILURE, MSG_NO_COMPILER);
        }
        List<String> files;
        try (Stream<Path> walk = Files.walk(sources)) {
            files = walk.filter(f -> f.toString().endsWith(".java")).map(Path::toString).sorted().toList();
            Files.createDirectories(output);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (files.isEmpty()) {
            throw new ModernizerException(ExitCode.USAGE, String.format(MSG_NO_SOURCES, sources));
        }
        List<String> arguments = new ArrayList<>(List.of("-d", output.toString(), "--release", String.valueOf(release),
            "-encoding", "UTF-8", "-nowarn", "-proc:none",
            "-cp", classpath.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator))));
        arguments.addAll(files);
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        int status = compiler.run(null, errors, errors, arguments.toArray(String[]::new));
        if (status != 0) {
            throw new ModernizerException(ExitCode.FAILURE,
                String.format(MSG_FAILED, sources, errors.toString(StandardCharsets.UTF_8)));
        }
        return output;
    }
}
