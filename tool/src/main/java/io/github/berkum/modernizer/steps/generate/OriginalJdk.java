package io.github.berkum.modernizer.steps.generate;

import io.github.berkum.modernizer.config.ProjectConfig;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The JDK the original code ran on, and the options that make the back-end's JDK behave like it where
 * it shows in results: before Java 15, a {@link NullPointerException} has no detail message.
 *
 * @param version feature version of the JDK (8, 11, 21…)
 */
public record OriginalJdk(int version) {

    /** The file of the generated back-end that holds the options its JVM is started with. */
    public static final String JVM_OPTIONS = "jvm.options";
    static final int HELPFUL_NULL_POINTER_MESSAGES = 15;
    /**
     * Options that take the JIT's timing out of what the code shows, for the original's runs and the
     * back-end's alike. Without the first, a JVM throws a preallocated exception without message from code
     * the JIT made hot: the same call gives a message or none depending on what ran before.
     */
    public static final List<String> DETERMINISTIC_JVM_ARGS = List.of("-XX:-OmitStackTraceInFastThrow");
    static final Pattern JAVA_VERSION = Pattern.compile("JAVA_VERSION=\"(?:1\\.)?(\\d+)");

    public static OriginalJdk of(ProjectConfig config) {
        Path javaHome = config.runtime().javaHome() == null ? Path.of(System.getProperty("java.home"))
            : config.baseDir().resolve(config.runtime().javaHome()).normalize();
        Path release = javaHome.resolve("release");
        try {
            Matcher matcher = JAVA_VERSION.matcher(Files.isRegularFile(release)
                ? Files.readString(release, StandardCharsets.UTF_8) : "");
            return new OriginalJdk(matcher.find() ? Integer.parseInt(matcher.group(1)) : Runtime.version().feature());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The application's JVM options, and those that give the original JDK's behaviour. */
    public List<String> backEndJvmArgs(ProjectConfig config) {
        List<String> args = new ArrayList<>(config.runtime().jvmArgs());
        args.addAll(DETERMINISTIC_JVM_ARGS);
        if (version < HELPFUL_NULL_POINTER_MESSAGES) {
            args.add("-XX:-ShowCodeDetailsInExceptionMessages");
        }
        return args;
    }
}
