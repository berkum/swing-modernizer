package io.github.berkum.modernizer.steps.characterize;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;
import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.runner.MiniJson;
import io.github.berkum.modernizer.runner.Runner;
import io.github.berkum.modernizer.steps.analyze.ClasspathResolver;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Runs the original code in a JVM of its own, with the JDK, class path and options of the
 * configuration and, for the runs that measure the coverage only, the JaCoCo agent that records what it
 * executes. The tool's own JVM never loads a class of the application.
 */
public final class Sandbox {

    static final String MSG_NO_RUNTIME =
        "'%s' has no 'runtime' in its configuration: the characterization needs the compiled application to run it";
    static final String MSG_NO_JAVA = "No java executable in %s";
    static final String MSG_NO_AGENT = "The JaCoCo agent is not on the tool's class path";
    /** Margin on top of the cases' time for a JVM to start and stop. */
    static final long START_MARGIN_MS = 60_000;

    private final Path java;
    private final List<Path> classpath;
    private final List<String> jvmArgs;
    private final Path agent;
    private final Path workDirectory;

    /**
     * @param workDirectory working directory of the sandbox JVMs; its {@code home} sub-directory is
     *                      their {@code user.home}, so that the application writes nothing in the user's profile
     */
    public Sandbox(ProjectConfig config, Path workDirectory) {
        ProjectConfig.Runtime runtime = config.runtime();
        if (runtime == null) {
            throw new ModernizerException(ExitCode.USAGE, String.format(MSG_NO_RUNTIME, config.name()));
        }
        this.java = javaExecutable(runtime.javaHome() == null ? Path.of(System.getProperty("java.home"))
            : config.baseDir().resolve(runtime.javaHome()).normalize());
        this.classpath = new ArrayList<>(classesOf(config));
        this.classpath.addAll(ClasspathResolver.resolve(config.baseDir(), runtime.libraries()));
        this.jvmArgs = runtime.jvmArgs();
        this.agent = agentJar();
        this.workDirectory = workDirectory;
    }

    /** The compiled code of the application, where the coverage is measured. */
    public static List<Path> classesOf(ProjectConfig config) {
        return ClasspathResolver.resolve(config.baseDir(), config.runtime().classes());
    }

    public List<Path> classpath() {
        return List.copyOf(classpath);
    }

    static Path javaExecutable(Path javaHome) {
        for (String name : List.of("java.exe", "java")) {
            Path candidate = javaHome.resolve("bin").resolve(name);
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        throw new ModernizerException(ExitCode.USAGE, String.format(MSG_NO_JAVA, javaHome));
    }

    static Path agentJar() {
        URL agent = Sandbox.class.getClassLoader().getResource("org/jacoco/agent/rt/RT.class");
        if (agent == null || !"jar".equals(agent.getProtocol())) {
            throw new ModernizerException(ExitCode.FAILURE, MSG_NO_AGENT);
        }
        String path = agent.getPath();
        return pathOf(path.substring(0, path.indexOf("!/")));
    }

    /** The runner's classes as a JAR: the generated back-end calls the rules through it too. */
    public static Path runnerJar() {
        Path location = runnerLocation();
        if (Files.isRegularFile(location)) {
            return location;
        }
        try {
            Path jar = Files.createTempFile("modernizer-runner", ".jar");
            try (java.util.jar.JarOutputStream out = new java.util.jar.JarOutputStream(Files.newOutputStream(jar));
                 Stream<Path> classes = Files.walk(location)) {
                for (Path file : classes.filter(Files::isRegularFile).sorted().toList()) {
                    out.putNextEntry(new java.util.jar.JarEntry(location.relativize(file).toString().replace('\\', '/')));
                    Files.copy(file, out);
                    out.closeEntry();
                }
            }
            return jar;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Path runnerLocation() {
        try {
            return Path.of(Runner.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Path pathOf(String url) {
        try {
            return Path.of(new URL(url).toURI());
        } catch (IOException | URISyntaxException e) {
            throw new IllegalStateException("Unreadable location " + url, e);
        }
    }

    /**
     * Runs every case, restarting the runner after a case that ended its JVM (a timeout, a call to
     * {@code System.exit}, a crash): such a case gets a result of its own and the next one goes on.
     *
     * @param exec where JaCoCo writes the coverage; {@code null} runs without the agent (reference runs)
     * @return the results, one per case, in the order of the cases
     */
    public List<Map<String, Object>> runCases(Path cases, Path results, long timeoutMs, Path exec, Path log) {
        List<String> lines = readLines(cases).stream().filter(l -> !l.isBlank()).toList();
        delete(results);
        int done = 0;
        while (done < lines.size()) {
            long budget = (lines.size() - done) * timeoutMs + START_MARGIN_MS;
            List<String> command = command(exec, List.of(runnerLocation()), Runner.class.getName(),
                List.of(cases.toString(), results.toString(), String.valueOf(done), String.valueOf(timeoutMs)));
            run(command, budget, log);
            int written = readLines(results).size();
            if (written < lines.size() && written == done) {
                // The case at this position ended the JVM before it could write its result
                appendResult(results, crashed(lines.get(done)));
                written++;
            }
            done = written;
        }
        return readLines(results).stream().map(Sandbox::parseResult).toList();
    }

    /** Runs a driver's main method; returns what it printed on its standard output. */
    public Output runMain(String mainClass, List<Path> extraClasspath, List<String> args, long timeoutMs, Path exec, Path log) {
        List<String> command = command(exec, extraClasspath, mainClass, args);
        Path stdout = log.resolveSibling(log.getFileName() + ".out");
        int exit = run(command, timeoutMs + START_MARGIN_MS, log, stdout);
        return new Output(exit, readString(stdout));
    }

    /** What a driver printed, and how its JVM ended. */
    public record Output(int exitCode, String stdout) {}

    private List<String> command(Path exec, List<Path> extraClasspath, String mainClass, List<String> args) {
        List<String> command = new ArrayList<>();
        command.add(java.toString());
        command.addAll(jvmArgs);
        command.addAll(io.github.berkum.modernizer.steps.generate.OriginalJdk.DETERMINISTIC_JVM_ARGS);
        command.add("-Duser.home=" + workDirectory.resolve("home"));
        if (exec != null) {
            // Coverage only: the agent adds locals to every method, which shows in the original's messages
            // ("<local5>" instead of "<local3>" in a NullPointerException): no reference comes from such a run
            command.add("-javaagent:" + agent + "=destfile=" + exec + ",append=true,dumponexit=true");
        }
        List<String> entries = new ArrayList<>();
        extraClasspath.forEach(p -> entries.add(p.toString()));
        classpath.forEach(p -> entries.add(p.toString()));
        command.add("-cp");
        command.add(String.join(File.pathSeparator, entries));
        command.add(mainClass);
        command.addAll(args);
        return command;
    }

    private int run(List<String> command, long timeoutMs, Path log) {
        return run(command, timeoutMs, log, log);
    }

    /** Runs a JVM through an argument file: long class paths exceed the command line limit of Windows. */
    private int run(List<String> command, long timeoutMs, Path log, Path stdout) {
        try {
            Path argFile = Files.createTempFile("modernize-jvm", ".args");
            List<String> quoted = command.subList(1, command.size()).stream().map(Sandbox::quote).toList();
            Files.write(argFile, quoted, StandardCharsets.UTF_8);
            ProcessBuilder builder = new ProcessBuilder(command.getFirst(), "@" + argFile);
            if (stdout.equals(log)) {
                builder.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()));
            } else {
                builder.redirectOutput(stdout.toFile()).redirectError(ProcessBuilder.Redirect.appendTo(log.toFile()));
            }
            Files.createDirectories(log.getParent());
            Files.createDirectories(workDirectory.resolve("home"));
            builder.directory(workDirectory.toFile());
            Process process = builder.start();
            boolean ended = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
            if (!ended) {
                process.destroyForcibly().waitFor();
            }
            Files.deleteIfExists(argFile);
            return ended ? process.exitValue() : Runner.EXIT_TIMEOUT;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** An argument of an argument file: quoted, with its backslashes and quotes escaped. */
    static String quote(String argument) {
        return "\"" + argument.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static Map<String, Object> crashed(String caseLine) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", ((Map<?, ?>) MiniJson.parse(caseLine)).get("id"));
        result.put("outcome", "crashed");
        return result;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseResult(String line) {
        return (Map<String, Object>) MiniJson.parse(line);
    }

    private static void appendResult(Path results, Map<String, Object> result) {
        try {
            Files.writeString(results, MiniJson.write(result) + System.lineSeparator(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<String> readLines(Path file) {
        if (!Files.isRegularFile(file)) {
            return List.of();
        }
        try (Stream<String> lines = Files.lines(file, StandardCharsets.UTF_8)) {
            return lines.filter(l -> !l.isBlank()).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String readString(Path file) {
        try {
            return Files.isRegularFile(file) ? Files.readString(file, StandardCharsets.UTF_8) : "";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
