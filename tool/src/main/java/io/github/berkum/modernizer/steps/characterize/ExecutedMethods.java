package io.github.berkum.modernizer.steps.characterize;

import org.jacoco.core.analysis.Analyzer;
import org.jacoco.core.analysis.CoverageBuilder;
import org.jacoco.core.analysis.IClassCoverage;
import org.jacoco.core.analysis.IMethodCoverage;
import org.jacoco.core.tools.ExecFileLoader;
import org.objectweb.asm.Type;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * The methods of the application that a run executed, read from JaCoCo's execution data, by the
 * same ids as the analysis ({@code a.B$C#m(int,java.lang.String)}). JaCoCo reads the class files;
 * it does not load them.
 */
public final class ExecutedMethods {

    private ExecutedMethods() {}

    public static Set<String> of(List<Path> execFiles, List<Path> applicationClasses) {
        ExecFileLoader loader = new ExecFileLoader();
        try {
            for (Path exec : execFiles) {
                if (Files.isRegularFile(exec)) {
                    loader.load(exec.toFile());
                }
            }
            CoverageBuilder builder = new CoverageBuilder();
            Analyzer analyzer = new Analyzer(loader.getExecutionDataStore(), builder);
            for (Path entry : applicationClasses) {
                analyzer.analyzeAll(entry.toFile());
            }
            Set<String> executed = new TreeSet<>();
            for (IClassCoverage type : builder.getClasses()) {
                for (IMethodCoverage method : type.getMethods()) {
                    if (method.getMethodCounter().getCoveredCount() > 0) {
                        executed.add(id(type.getName(), method.getName(), method.getDesc()));
                    }
                }
            }
            return executed;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** {@code a/B$C}, {@code m}, {@code (ILjava/lang/String;)V} → {@code a.B$C#m(int,java.lang.String)}. */
    static String id(String internalClassName, String method, String descriptor) {
        String parameters = Arrays.stream(Type.getArgumentTypes(descriptor))
            .map(Type::getClassName)
            .collect(Collectors.joining(","));
        return internalClassName.replace('/', '.') + "#" + method + "(" + parameters + ")";
    }
}
