package io.github.berkum.modernizer.runner;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Runs characterization cases on the original code: one JSON object per line in, one per line out,
 * each result written as soon as it is known. A case that never returns ends the process: the tool
 * starts a new one after it.
 * <p>Usage: {@code Runner <cases.jsonl> <results.jsonl> <first case index> <timeout ms>}
 */
public final class Runner {

    /** Exit code when a case exceeded its timeout. */
    public static final int EXIT_TIMEOUT = 3;

    private Runner() {}

    public static void main(String[] args) throws Exception {
        // The application's traces go nowhere: only the results file matters
        PrintStream silent = new PrintStream(OutputStream.nullOutputStream());
        System.setOut(silent);
        System.setErr(silent);
        System.exit(runAll(Paths.get(args[0]), Paths.get(args[1]), Integer.parseInt(args[2]), Long.parseLong(args[3])));
    }

    /**
     * Runs the cases from the given position on, appending each result to the results file.
     *
     * @return 0 when every case ran, {@link #EXIT_TIMEOUT} after a case that did not return in time
     */
    public static int runAll(Path casesFile, Path results, int first, long timeout) throws IOException, InterruptedException {
        NetworkIsolation.install();
        List<String> cases = Files.readAllLines(casesFile, StandardCharsets.UTF_8);
        try (BufferedWriter writer = Files.newBufferedWriter(results, StandardCharsets.UTF_8,
            StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            for (int i = first; i < cases.size(); i++) {
                if (cases.get(i).isBlank()) {
                    continue;
                }
                Map<String, Object> result = run(cases.get(i), timeout);
                writer.write(MiniJson.write(result));
                writer.newLine();
                writer.flush();
                if ("timeout".equals(result.get("outcome"))) {
                    return EXIT_TIMEOUT;
                }
            }
        }
        return 0;
    }

    /** Runs one case, in a thread of its own so that it can be abandoned. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> run(String line, long timeout) throws InterruptedException {
        Map<String, Object> testCase = (Map<String, Object>) MiniJson.parse(line);
        AtomicReference<Map<String, Object>> result = new AtomicReference<>();
        Thread worker = new Thread(() -> result.set(invoke(testCase)), "characterization-case");
        worker.setDaemon(true);
        worker.start();
        worker.join(timeout);
        if (result.get() == null) {
            Map<String, Object> timedOut = new LinkedHashMap<>();
            timedOut.put("id", testCase.get("id"));
            timedOut.put("outcome", "timeout");
            return timedOut;
        }
        return result.get();
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> invoke(Map<String, Object> testCase) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", testCase.get("id"));
        NetworkIsolation.reset();
        try {
            ClassLoader loader = Thread.currentThread().getContextClassLoader();
            Class<?> type = Class.forName((String) testCase.get("type"), true, loader);
            List<String> parameterNames = (List<String>) testCase.get("parameters");
            Class<?>[] parameters = new Class<?>[parameterNames.size()];
            for (int i = 0; i < parameters.length; i++) {
                parameters[i] = Values.typeOf(parameterNames.get(i), loader);
            }
            Method method = type.getDeclaredMethod((String) testCase.get("method"), parameters);
            method.setAccessible(true);
            List<Object> jsonArgs = (List<Object>) testCase.get("args");
            Object[] arguments = new Object[parameters.length];
            for (int i = 0; i < parameters.length; i++) {
                arguments[i] = Values.argument(jsonArgs.get(i), parameters[i]);
            }
            Object receiver = Modifier.isStatic(method.getModifiers()) ? null : Values.instantiate(type);
            try {
                Object value = method.invoke(receiver, arguments);
                result.put("outcome", "returned");
                result.put("value", method.getReturnType() == void.class ? null : Values.json(value));
            } catch (InvocationTargetException thrown) {
                result.put("outcome", "threw");
                result.put("exception", exception(thrown.getCause()));
            }
            if (receiver != null) {
                result.put("receiver", Values.json(receiver));
            }
            result.put("arguments", argumentsAfter(arguments));
            if (NetworkIsolation.attempted()) {
                // Its result depends on a remote service: not a reference the new back-end could reproduce
                result.put("network", true);
            }
        } catch (Throwable unsupported) {
            // The case cannot run: missing class, no constructor without parameter, failing static initializer...
            result.clear();
            result.put("id", testCase.get("id"));
            result.put("outcome", "unsupported");
            result.put("exception", exception(unsupported));
        }
        return result;
    }

    /** Arguments after the call: a method may change the objects it receives. */
    private static List<Object> argumentsAfter(Object[] arguments) {
        List<Object> after = new ArrayList<>();
        for (Object argument : arguments) {
            after.add(Values.json(argument));
        }
        return after;
    }

    /** The number in {@code Thread[#1866,name,...]} (Java 19 and later): a counter of the JVM's threads. */
    static final java.util.regex.Pattern THREAD_ID = java.util.regex.Pattern.compile("Thread\\[#\\d+,");

    private static Map<String, Object> exception(Throwable thrown) {
        Map<String, Object> exception = new LinkedHashMap<>();
        exception.put("type", thrown.getClass().getName());
        exception.put("message", environmentFree(thrown.getMessage()));
        return exception;
    }

    /**
     * A message without the identities of the environment: the id of a thread counts the threads the JVM
     * started before, which depends on how the program is run, not on the rules (like the class loaders
     * and threads that {@link Values} writes by their nature).
     */
    static String environmentFree(String message) {
        return message == null ? null : THREAD_ID.matcher(message).replaceAll("Thread[#*,");
    }
}
