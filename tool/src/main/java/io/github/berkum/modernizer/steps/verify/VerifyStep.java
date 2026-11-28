package io.github.berkum.modernizer.steps.verify;

import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.run.StepAction;
import io.github.berkum.modernizer.run.StepContext;
import io.github.berkum.modernizer.runner.MiniJson;
import io.github.berkum.modernizer.steps.characterize.CharacterizationReport;
import io.github.berkum.modernizer.steps.characterize.CharacterizeStep;
import io.github.berkum.modernizer.steps.generate.GenerateStep;
import io.github.berkum.modernizer.steps.map.BusinessMap;
import io.github.berkum.modernizer.steps.map.MapStep;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Step 6: builds the generated projects, starts the back-end and replays every reference case and
 * scenario against it, over HTTP, in the order they were recorded; then checks that the front-end is
 * served with the attribution and calls the API. Deterministic.
 */
public final class VerifyStep implements StepAction {

    public static final String REPORT_JSON = "verification.json";
    public static final String REPORT_MARKDOWN = "verification.md";
    public static final String WORK_DIR = "work";
    /** Where the back-end is extracted to run (see {@link #extracted}). */
    static final String EXTRACTED_DIR = "backend";
    static final long BUILD_TIMEOUT_MINUTES = 20;
    static final long START_TIMEOUT_SECONDS = 180;
    /** A scenario gets this many times the time of a case, as in the characterization. */
    static final int SCENARIO_TIMEOUT_FACTOR = 20;
    static final boolean WINDOWS = System.getProperty("os.name").toLowerCase().contains("win");
    static final List<String> NPM = WINDOWS ? List.of("npm.cmd") : List.of("npm");
    static final List<String> GRADLEW = WINDOWS ? List.of("cmd.exe", "/c", "gradlew.bat") : List.of("gradlew");
    static final String JAVA = WINDOWS ? "java.exe" : "java";

    static List<String> command(List<String> program, String... args) {
        List<String> command = new ArrayList<>(program);
        command.addAll(List.of(args));
        return command;
    }

    @Override
    public List<String> run(StepContext context) throws Exception {
        ProjectConfig config = context.config();
        Path out = context.outputDirectory();
        Path work = out.resolve(WORK_DIR);
        Files.createDirectories(work);
        Path generated = context.workspace().stepDirectory(Step.GENERATE);
        Path backend = generated.resolve(GenerateStep.BACKEND);
        Path frontend = generated.resolve(GenerateStep.FRONTEND);
        Path characterization = context.workspace().stepDirectory(Step.CHARACTERIZE);

        List<VerificationReport.Check> builds = new ArrayList<>();
        builds.add(build("front-end : npm install", frontend, work.resolve("npm-install.log"),
            command(NPM, "install", "--no-audit", "--no-fund")));
        builds.add(build("front-end : npm run build", frontend, work.resolve("npm-build.log"), command(NPM, "run", "build")));
        builds.add(build("back-end : gradlew bootJar", backend, work.resolve("gradle.log"),
            command(GRADLEW.stream().map(part -> part.startsWith("gradlew") ? backend.resolve(part).toString() : part).toList(),
                "bootJar", "--console=plain")));
        if (builds.stream().anyMatch(check -> !check.passed())) {
            return finish(context, new VerificationReport(config.name(), builds, false, 0, 0, List.of(), List.of(), List.of(),
                score(context, characterization, List.of(), List.of(), false)));
        }

        Path jar = extracted(jarOf(backend), work);
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        List<VerificationReport.Difference> differences = new ArrayList<>();
        List<VerificationReport.Check> endToEnd = new ArrayList<>();
        int[] replayed = {0};
        // The cases ran one after the other in the original's JVM, which a timeout or a crash ended:
        // they are replayed in the same order on a server restarted at the same points
        boolean started = true;
        for (List<Map<String, Object>> segment : segments(characterization)) {
            started &= withServer(config, jar, work, http, base -> replayed[0] += replayCases(http, base, segment, config, differences));
        }
        started &= withServer(config, jar, work, http, base -> endToEnd.addAll(endToEnd(http, base, config)));
        // Each scenario input ran in a JVM of its own: each gets a fresh server
        List<VerificationReport.ScenarioCheck> scenarios = started ? replayScenarios(http, characterization, config, jar, work) : List.of();
        context.counters().count("cases-replayed", replayed[0]);
        context.counters().count("cases-different", differences.size());
        return finish(context, new VerificationReport(config.name(), builds, started, replayed[0], differences.size(),
            differences.stream().limit(VerificationReport.MAX_DIFFERENCES).toList(), scenarios, endToEnd,
            score(context, characterization, differences.stream().map(VerificationReport.Difference::caseId).toList(),
                scenarios.stream().filter(s -> !s.equivalent()).map(VerificationReport.ScenarioCheck::scenario).toList(), started)));
    }

    /** What is done with a running back-end. */
    @FunctionalInterface
    interface WithServer {
        void accept(String base) throws IOException, InterruptedException;
    }

    /** Starts a back-end, runs the work on it and stops it; false when it did not start. */
    private static boolean withServer(ProjectConfig config, Path jar, Path work, HttpClient http, WithServer work_)
        throws IOException, InterruptedException {
        int port = freePort();
        Process server = start(config, jar, port, work);
        try {
            String base = "http://localhost:" + port;
            if (!waitUntilUp(http, base, server)) {
                return false;
            }
            work_.accept(base);
            return true;
        } finally {
            server.destroy();
            if (!server.waitFor(20, TimeUnit.SECONDS)) {
                server.destroyForcibly();
            }
        }
    }

    private static ConversionScore score(StepContext context, Path characterization, List<String> differentCases,
                                         List<String> failedScenarios, boolean replayed) throws IOException {
        BusinessMap map = Json.read(context.workspace().stepDirectory(Step.MAP).resolve(MapStep.MAP_FILE), BusinessMap.class);
        CharacterizationReport coverage = Json.read(characterization.resolve(CharacterizeStep.REPORT_JSON), CharacterizationReport.class);
        return ConversionScore.of(map, coverage, differentCases, failedScenarios, replayed);
    }

    private static List<String> finish(StepContext context, VerificationReport report) throws IOException {
        Path out = context.outputDirectory();
        Json.write(out.resolve(REPORT_JSON), report);
        Files.writeString(out.resolve(REPORT_MARKDOWN), report.toMarkdown(), StandardCharsets.UTF_8);
        if (!report.equivalent()) {
            throw new io.github.berkum.modernizer.ModernizerException(io.github.berkum.modernizer.ExitCode.FAILURE,
                "The generated back-end does not reproduce every reference output: see " + out.resolve(REPORT_MARKDOWN));
        }
        return List.of(REPORT_JSON, REPORT_MARKDOWN);
    }

    // --- builds and server -----------------------------------------------------------------

    private static VerificationReport.Check build(String name, Path directory, Path log, List<String> command)
        throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder(command).directory(directory.toFile())
            .redirectErrorStream(true).redirectOutput(log.toFile());
        builder.environment().put("JAVA_HOME", System.getProperty("java.home"));
        Process process = builder.start();
        boolean ended = process.waitFor(BUILD_TIMEOUT_MINUTES, TimeUnit.MINUTES);
        if (!ended) {
            process.destroyForcibly();
        }
        boolean passed = ended && process.exitValue() == 0;
        return new VerificationReport.Check(name, passed, passed ? null : tail(log));
    }

    private static Path jarOf(Path backend) throws IOException {
        try (Stream<Path> jars = Files.list(backend.resolve("build/libs"))) {
            return jars.filter(j -> j.toString().endsWith(".jar") && !j.toString().endsWith("-plain.jar"))
                .findFirst().orElseThrow(() -> new IllegalStateException("No JAR built in " + backend));
        }
    }

    /**
     * The back-end in Spring Boot's extracted layout: the application JAR and its libraries as plain files
     * on disk, as the original application ran. In the uber JAR, the code and the libraries are nested
     * ({@code jar:nested:} URLs): old code that locates its own JAR file to read its resources
     * (OpenRocket's databases, for instance) fails there, and nowhere else.
     */
    static Path extracted(Path uberJar, Path work) throws IOException, InterruptedException {
        Path destination = work.resolve(EXTRACTED_DIR);
        deleteTree(destination);
        Path log = work.resolve("extract.log");
        Process process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", JAVA).toString(),
            "-Djarmode=tools", "-jar", uberJar.toString(), "extract", "--destination", destination.toString())
            .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        if (!process.waitFor(5, TimeUnit.MINUTES) || process.exitValue() != 0) {
            process.destroyForcibly();
            throw new IllegalStateException("Could not extract " + uberJar + ": see " + log);
        }
        // The JVM options of the generated back-end (backend/build/libs/<jar> → backend/jvm.options), next to it
        String options = io.github.berkum.modernizer.steps.generate.OriginalJdk.JVM_OPTIONS;
        Files.copy(uberJar.getParent().getParent().getParent().resolve(options), destination.resolve(options));
        return destination.resolve(uberJar.getFileName());
    }

    private static void deleteTree(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }

    static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static Process start(ProjectConfig config, Path jar, int port, Path work) throws IOException {
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", JAVA).toString());
        // The options the generation wrote for the back-end: those of the application, and its JDK's behaviour
        command.add("@" + jar.getParent().resolve(io.github.berkum.modernizer.steps.generate.OriginalJdk.JVM_OPTIONS));
        Path home = work.resolve("home");
        Files.createDirectories(home);
        command.add("-Duser.home=" + home);
        command.add("-jar");
        command.add(jar.toString());
        command.add("--server.port=" + port);
        return new ProcessBuilder(command).directory(work.toFile()).redirectErrorStream(true)
            .redirectOutput(work.resolve("server.log").toFile()).start();
    }

    private static boolean waitUntilUp(HttpClient http, String base, Process server) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(START_TIMEOUT_SECONDS);
        while (System.nanoTime() < deadline && server.isAlive()) {
            try {
                if (http.send(HttpRequest.newBuilder(URI.create(base + "/api/application")).build(),
                    HttpResponse.BodyHandlers.discarding()).statusCode() == 200) {
                    return true;
                }
            } catch (IOException notYet) {
                // the server is still starting
            }
            Thread.sleep(500);
        }
        return false;
    }

    // --- replay ----------------------------------------------------------------------------

    /**
     * The reference cases in their order, cut where the original's JVM ended: each segment holds the
     * case (with its arguments) and its reference result.
     */
    @SuppressWarnings("unchecked")
    static List<List<Map<String, Object>>> segments(Path characterization) throws IOException {
        Map<String, String> golden = new LinkedHashMap<>();
        for (String line : Files.readAllLines(characterization.resolve(CharacterizeStep.GOLDEN_FILE), StandardCharsets.UTF_8)) {
            if (!line.isBlank()) {
                golden.put((String) ((Map<String, Object>) MiniJson.parse(line)).get("id"), line);
            }
        }
        Path restartsFile = characterization.resolve(CharacterizeStep.RESTARTS_FILE);
        java.util.Set<Object> restarts = Files.isRegularFile(restartsFile)
            ? new java.util.HashSet<>((List<Object>) MiniJson.parse(Files.readString(restartsFile))) : java.util.Set.of();
        Path externalFile = characterization.resolve(CharacterizeStep.EXTERNAL_FILE);
        java.util.Set<Object> external = Files.isRegularFile(externalFile)
            ? new java.util.HashSet<>((List<Object>) MiniJson.parse(Files.readString(externalFile))) : java.util.Set.of();
        List<List<Map<String, Object>>> segments = new ArrayList<>();
        List<Map<String, Object>> current = new ArrayList<>();
        for (String line : Files.readAllLines(characterization.resolve(CharacterizeStep.CASES_FILE), StandardCharsets.UTF_8)) {
            if (line.isBlank()) {
                continue;
            }
            Map<String, Object> c = (Map<String, Object>) MiniJson.parse(line);
            String id = (String) c.get("id");
            // Every case runs, in the original order, since a case changes the state the next ones see (a static
            // initializer that failed, a cache, a singleton); only the reference cases are compared. Not run:
            // the cases without a reference that ended the original's JVM, and those that called a remote service.
            if (golden.containsKey(id) || !restarts.contains(id) && !external.contains(id)) {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("id", id);
                entry.put("args", c.get("args"));
                entry.put("expected", golden.get(id));
                current.add(entry);
            }
            if (restarts.contains(id) && !current.isEmpty()) {
                segments.add(current);
                current = new ArrayList<>();
            }
        }
        if (!current.isEmpty()) {
            segments.add(current);
        }
        return segments;
    }

    private static int replayCases(HttpClient http, String base, List<Map<String, Object>> segment, ProjectConfig config,
                                   List<VerificationReport.Difference> differences) throws IOException, InterruptedException {
        int replayed = 0;
        for (Map<String, Object> entry : segment) {
            String id = (String) entry.get("id");
            String expected = (String) entry.get("expected");
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("caseId", id);
            body.put("args", entry.get("args"));
            String rule = id.substring(0, id.lastIndexOf('#'));
            String actual;
            try {
                HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(base + "/api/rules/" + rule + "/invoke"))
                        .timeout(Duration.ofMillis(config.characterization().timeoutMs() * 2 + 10_000))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(MiniJson.write(body))).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                actual = response.statusCode() == 200 ? normalize(response.body()) : "HTTP " + response.statusCode();
            } catch (IOException | RuntimeException failed) {
                actual = failed.getClass().getSimpleName() + ": " + failed.getMessage();
            }
            if (expected == null) {
                // Not a reference: run for the state it leaves, as in the original's JVM
                continue;
            }
            if (!actual.equals(expected)) {
                differences.add(new VerificationReport.Difference(id, VerificationReport.shorten(expected), VerificationReport.shorten(actual)));
            }
            replayed++;
        }
        return replayed;
    }

    private static List<VerificationReport.ScenarioCheck> replayScenarios(HttpClient http, Path characterization,
                                                                          ProjectConfig config, Path jar, Path work)
        throws IOException, InterruptedException {
        CharacterizationReport report = Json.read(characterization.resolve(CharacterizeStep.REPORT_JSON), CharacterizationReport.class);
        List<VerificationReport.ScenarioCheck> checks = new ArrayList<>();
        for (CharacterizationReport.ScenarioRun run : report.scenarios()) {
            if (!run.stable()) {
                continue;
            }
            Path input = config.baseDir().resolve(run.input()).normalize();
            String expected = normalize(Files.readString(characterization.resolve(run.output()), StandardCharsets.UTF_8));
            String[] actual = {"the back-end did not start"};
            withServer(config, jar, work, http, base -> {
                String boundary = "modernize-" + UUID.randomUUID();
                try {
                    HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(base + "/api/scenarios/" + run.scenario()))
                            .timeout(Duration.ofMillis(config.characterization().timeoutMs() * SCENARIO_TIMEOUT_FACTOR))
                            .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                            .POST(HttpRequest.BodyPublishers.ofByteArray(multipart(boundary, input))).build(),
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                    actual[0] = response.statusCode() == 200 ? normalize(response.body()) : "HTTP " + response.statusCode();
                } catch (IOException | RuntimeException failed) {
                    actual[0] = failed.getClass().getSimpleName() + ": " + failed.getMessage();
                }
            });
            boolean same = expected.equals(actual[0]);
            checks.add(new VerificationReport.ScenarioCheck(run.scenario(), run.input(), same,
                same ? null : firstDifference(expected, actual[0])));
        }
        return checks;
    }

    private static byte[] multipart(String boundary, Path file) throws IOException {
        String head = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\""
            + file.getFileName() + "\"\r\nContent-Type: application/octet-stream\r\n\r\n";
        byte[] content = Files.readAllBytes(file);
        byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] headBytes = head.getBytes(StandardCharsets.UTF_8);
        byte[] body = new byte[headBytes.length + content.length + tail.length];
        System.arraycopy(headBytes, 0, body, 0, headBytes.length);
        System.arraycopy(content, 0, body, headBytes.length, content.length);
        System.arraycopy(tail, 0, body, headBytes.length + content.length, tail.length);
        return body;
    }

    private static List<VerificationReport.Check> endToEnd(HttpClient http, String base, ProjectConfig config)
        throws IOException, InterruptedException {
        List<VerificationReport.Check> checks = new ArrayList<>();
        String page = get(http, base + "/");
        checks.add(new VerificationReport.Check("la page du front-end est servie", containsAll(page, "id=\"root\""), null));
        String script = between(page, "src=\"", "\"", ".js");
        String bundle = script == null ? "" : get(http, base + script);
        checks.add(new VerificationReport.Check("le front-end appelle l'API des règles et des scénarios",
            containsAll(bundle, "/api/rules", "/api/scenarios"), null));
        checks.add(new VerificationReport.Check("le front-end affiche l'attribution et le menu Fichier",
            containsAll(bundle, "attribution", "Fichier"), null));
        checks.add(new VerificationReport.Check("l'API donne la licence et l'attribution de l'application d'origine",
            containsAll(get(http, base + "/api/application"), config.license().spdx()), null));
        if (config.license().logo() != null) {
            checks.add(new VerificationReport.Check("le logo d'attribution est servi", !get(http, base + "/logo.png").isEmpty(), null));
        }
        return checks;
    }

    // --- helpers ---------------------------------------------------------------------------

    /** The body of a successful answer, or nothing. */
    private static String get(HttpClient http, String url) throws IOException, InterruptedException {
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(url)).build(),
            HttpResponse.BodyHandlers.ofString(StandardCharsets.ISO_8859_1));
        return response.statusCode() == 200 ? response.body() : "";
    }

    static boolean containsAll(String text, String... words) {
        for (String word : words) {
            if (!text.contains(word)) {
                return false;
            }
        }
        return true;
    }

    /** The first {@code start…end} span of the text that contains {@code marker}. */
    static String between(String text, String start, String end, String marker) {
        int from = 0;
        while ((from = text.indexOf(start, from)) >= 0) {
            int to = text.indexOf(end, from + start.length());
            if (to < 0) {
                return null;
            }
            String value = text.substring(from + start.length(), to);
            if (value.contains(marker)) {
                return value;
            }
            from = to;
        }
        return null;
    }

    /** The same JSON written the same way: the reference outputs were written by the runner. */
    static String normalize(String json) {
        return MiniJson.write(MiniJson.parse(json.strip()));
    }

    static String firstDifference(String expected, String actual) {
        int i = 0;
        while (i < expected.length() && i < actual.length() && expected.charAt(i) == actual.charAt(i)) {
            i++;
        }
        int from = Math.max(0, i - 60);
        return "à la position " + i + " : attendu …" + expected.substring(from, Math.min(expected.length(), i + 60))
            + "… obtenu …" + actual.substring(from, Math.min(actual.length(), i + 60)) + "…";
    }

    private static String tail(Path log) throws IOException {
        List<String> lines = Files.readAllLines(log, StandardCharsets.UTF_8);
        return String.join("\n", lines.subList(Math.max(0, lines.size() - 15), lines.size()));
    }
}
