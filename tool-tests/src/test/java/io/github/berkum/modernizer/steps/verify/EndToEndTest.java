package io.github.berkum.modernizer.steps.verify;

import io.github.berkum.modernizer.Cli;
import io.github.berkum.modernizer.CompiledFixture;
import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.FixtureApp;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.runner.MiniJson;
import io.github.berkum.modernizer.steps.characterize.CharacterizationReport;
import io.github.berkum.modernizer.steps.characterize.CharacterizeStep;
import io.github.berkum.modernizer.steps.extract.ExtractStep;
import io.github.berkum.modernizer.steps.extract.ExtractionReport;
import io.github.berkum.modernizer.steps.generate.GenerateStep;
import io.github.berkum.modernizer.steps.map.BusinessMap;
import io.github.berkum.modernizer.steps.map.MapStep;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The whole pipeline on the compiled fixture: extraction, generation, then verification, which
 * really builds the front-end (npm) and the back-end (Gradle, Spring Boot) and replays the references.
 */
class EndToEndTest {

    @TempDir
    static Path tmp;

    static Path workspace;
    static Cli.Result extract;
    static Cli.Result generate;
    static Cli.Result verify;
    static VerificationReport verified;
    static String verifiedMarkdown;
    static Cli.Result tampered;
    static VerificationReport tamperedReport;
    static Cli.Result unbuildable;
    static VerificationReport unbuildableReport;

    @BeforeAll
    static void runThePipeline() {
        FixtureApp app = CompiledFixture.create(tmp);
        withWhatARealApplicationHas(app);
        Cli cli = new Cli(tmp.resolve("runs"));
        for (String step : List.of("analyze", "map", "characterize")) {
            assertThat(cli.run(step, app.config()).exitCode()).as(step).isEqualTo(ExitCode.SUCCESS);
        }
        extract = cli.run("extract", app.config());
        generate = cli.run("generate", app.config());
        verify = cli.run("verify", app.config());
        workspace = tmp.resolve("runs").resolve(FixtureApp.NAME);
        Path step = workspace.resolve(Step.VERIFY.directory());
        verified = Json.read(step.resolve(VerifyStep.REPORT_JSON), VerificationReport.class);
        verifiedMarkdown = read(step.resolve(VerifyStep.REPORT_MARKDOWN));

        // A reference that the back-end cannot reproduce, a JVM that ended after the first case, a
        // scenario output that differs: verification must see all three
        Path characterization = workspace.resolve(Step.CHARACTERIZE.directory());
        List<String> golden = lines(characterization.resolve(CharacterizeStep.GOLDEN_FILE));
        String first = golden.getFirst();
        golden.set(0, first.substring(0, first.length() - 1) + ",\"tampered\":true}");
        write(characterization.resolve(CharacterizeStep.GOLDEN_FILE), String.join("\n", golden));
        String firstId = (String) ((Map<?, ?>) MiniJson.parse(first)).get("id");
        // Added to the real ends of JVM (a case of the fixture calls System.exit: replayed, it would stop the back-end)
        String restarts = read(characterization.resolve(CharacterizeStep.RESTARTS_FILE)).trim();
        write(characterization.resolve(CharacterizeStep.RESTARTS_FILE),
            "[\"" + firstId + "\"" + (restarts.equals("[]") ? "]" : "," + restarts.substring(1)));
        CharacterizationReport characterized = Json.read(characterization.resolve(CharacterizeStep.REPORT_JSON),
            CharacterizationReport.class);
        write(characterization.resolve(characterized.scenarios().getFirst().output()), "{\"other\": 1}");
        tampered = cli.run("verify", app.config(), "--force");
        tamperedReport = Json.read(step.resolve(VerifyStep.REPORT_JSON), VerificationReport.class);

        // A front-end that does not build: nothing is started
        Path packageJson = workspace.resolve(Step.GENERATE.directory()).resolve(GenerateStep.FRONTEND).resolve("package.json");
        String generated = read(packageJson);
        write(packageJson, "{ broken");
        unbuildable = cli.run("verify", app.config(), "--force");
        unbuildableReport = Json.read(step.resolve(VerifyStep.REPORT_JSON), VerificationReport.class);
        write(packageJson, generated);
    }

    /**
     * What the applications of the corpus have and the bare fixture does not: a logo, classes in a JAR,
     * libraries (one left out of the back-end), a library copied into the sources, a JAR manifest.
     */
    static void withWhatARealApplicationHas(FixtureApp app) {
        Path dir = app.dir();
        try {
            Files.write(dir.resolve("logo.png"), new byte[] {(byte) 0x89, 'P', 'N', 'G'});
            jar(dir.resolve("build/classes"), dir.resolve("build/app.jar"));
            Files.createDirectories(dir.resolve("libs"));
            Path resources = Files.createDirectories(dir.resolve("build/lib-resources"));
            Files.writeString(resources.resolve("lib.properties"), "kept=true");
            jar(resources, dir.resolve("libs/helper.jar"));
            jar(resources, dir.resolve("libs/excluded-tool.jar"));
            jar(resources, dir.resolve("libs/slf4j-api-1.7.25.jar"));
            Files.writeString(dir.resolve("libs/README.txt"), "not a library");
            Files.createDirectories(dir.resolve("src/vendorlib"));
            Files.writeString(dir.resolve("src/vendorlib/Helper.java"), "package vendorlib;\npublic class Helper {}\n");
            Files.createDirectories(dir.resolve("src/META-INF"));
            Files.writeString(dir.resolve("src/META-INF/MANIFEST.MF"), "Manifest-Version: 1.0\n");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        app.writeConfig(CompiledFixture.runtimeConfig(FixtureApp.defaultConfig()
                .replace("license:\n", "license:\n  logo: logo.png\n  url: https://example.org\n")
                + "vendored: [\"vendorlib/**\"]\n")
            .replace("classes: [\"build/classes\"]", "classes: [\"build/app.jar\"]\n  libraries: [\"libs/*\"]")
            + "generation:\n  excludeLibraries: [\"excluded-*.jar\"]\n");
    }

    private static void jar(Path from, Path jar) throws java.io.IOException {
        try (java.util.jar.JarOutputStream out = new java.util.jar.JarOutputStream(Files.newOutputStream(jar));
             java.util.stream.Stream<Path> files = Files.walk(from)) {
            for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                out.putNextEntry(new java.util.jar.JarEntry(from.relativize(file).toString().replace('\\', '/')));
                Files.copy(file, out);
                out.closeEntry();
            }
        }
    }

    private static List<String> lines(Path file) {
        return new java.util.ArrayList<>(read(file).lines().filter(l -> !l.isBlank()).toList());
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static void write(Path file, String content) {
        try {
            Files.writeString(file, content);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @Test
    void extraction_takesTheBusinessCode_leavesTheScreens_andCompilesAlone() {
        assertThat(extract.exitCode()).as(extract.err()).isEqualTo(ExitCode.SUCCESS);
        Path step = workspace.resolve(Step.EXTRACT.directory());
        ExtractionReport report = Json.read(step.resolve(ExtractStep.REPORT_JSON), ExtractionReport.class);

        assertThat(report.compiles()).as(String.join("\n", report.compileErrors())).isTrue();
        assertThat(step.resolve(ExtractStep.JAVA_DIR).resolve("app/domain/Order.java")).exists();
        assertThat(step.resolve(ExtractStep.JAVA_DIR).resolve("app/dao/Dao.java")).exists();
        assertThat(step.resolve(ExtractStep.JAVA_DIR).resolve("app/ui/Screen.java")).doesNotExist();
        // Order implements Labelled, an interface type, and a configuration file names the Form view:
        // both come along, and are reported as coupling
        assertThat(report.interfaceTypesPulled()).containsExactly("app.ui.Form", "app.view.Labelled");
        assertThat(step.resolve(ExtractStep.JAVA_DIR).resolve("app/ui/Form.java")).exists();
        assertThat(report.applicationFiles()).isEqualTo(FixtureApp.applicationFiles().size());
        assertThat(step.resolve(ExtractStep.REPORT_MARKDOWN)).content().contains("app.view.Labelled");
    }

    @Test
    void generation_writesABackEndAroundTheExtractedCode_andAFrontEnd() throws Exception {
        assertThat(generate.exitCode()).as(generate.err()).isEqualTo(ExitCode.SUCCESS);
        Path step = workspace.resolve(Step.GENERATE.directory());
        Path backend = step.resolve(GenerateStep.BACKEND);
        BusinessMap map = Json.read(workspace.resolve(Step.MAP.directory()).resolve(MapStep.MAP_FILE), BusinessMap.class);

        assertThat(backend.resolve("build.gradle.kts")).content().contains("org.springframework.boot\") version \"4.1.2\"");
        assertThat(backend.resolve("src/main/java/modernized/fixture/RulesController.java")).exists();
        assertThat(backend.resolve("src/main/java/app/domain/Order.java")).exists();
        assertThat(backend.resolve("src/main/java/driver/Totals.java")).exists();
        assertThat(backend.resolve("libs").resolve(GenerateStep.RUNNER_JAR)).exists();
        assertThat(backend.resolve("gradlew.bat")).exists();
        assertThat(backend.resolve("libs/helper.jar")).exists();
        assertThat(backend.resolve("libs/excluded-tool.jar")).doesNotExist();
        assertThat(backend.resolve("libs/README.txt")).doesNotExist();
        assertThat(backend.resolve("libs/slf4j-api-1.7.25.jar")).doesNotExist();
        assertThat(step.resolve(GenerateStep.REPORT_MARKDOWN)).content().contains("Spring Boot les fournit").contains("slf4j-api-1.7.25.jar");
        assertThat(backend.resolve("src/main/resources/META-INF/MANIFEST.MF")).doesNotExist();
        assertThat(step.resolve(GenerateStep.FRONTEND).resolve("public/logo.png")).exists();
        List<?> rules = (List<?>) MiniJson.parse(Files.readString(backend.resolve("src/main/resources/modernizer/rules.json")));
        assertThat(rules).hasSize(map.rules().size());
        Map<?, ?> application = (Map<?, ?>) MiniJson.parse(Files.readString(backend.resolve("src/main/resources/modernizer/application.json")));
        assertThat(application.get("license")).isEqualTo(FixtureApp.LICENSE);
        assertThat(step.resolve(GenerateStep.FRONTEND).resolve("package.json")).content().contains("\"react\": \"19.1.10\"");
        assertThat(step.resolve(GenerateStep.FRONTEND).resolve("src/App.jsx")).content().contains("Fichier").contains("/api/rules");
        assertThat(step.resolve(GenerateStep.REPORT_MARKDOWN)).content().contains("POST /api/rules/{id}/invoke");
    }

    @Test
    void verification_buildsEverything_andTheBackEndReproducesEveryReference() throws Exception {
        VerificationReport report = verified;
        long references = lines(workspace.resolve(Step.CHARACTERIZE.directory()).resolve(CharacterizeStep.GOLDEN_FILE)).size();

        assertThat(verify.exitCode()).as(verifiedMarkdown).isEqualTo(ExitCode.SUCCESS);
        assertThat(report.equivalent()).isTrue();
        assertThat(report.cases()).isEqualTo(references);
        assertThat(report.differentCases()).isZero();
        assertThat(report.scenarios()).singleElement().satisfies(s -> assertThat(s.equivalent()).isTrue());
        assertThat(report.endToEnd()).isNotEmpty().allSatisfy(c -> assertThat(c.passed()).as(c.name()).isTrue());
        assertThat(verifiedMarkdown).contains("Équivalence prouvée").contains("## Taux de conversion");
    }

    @Test
    void verification_endsWithTheConversionRate_everyRuleInOneBucket() {
        ConversionScore score = verified.conversion();
        assertThat(score.proven()).isPositive();
        assertThat(score.failed()).isZero();
        assertThat(score.proven() + score.failed() + score.tangled() + score.external() + score.unproven()).isEqualTo(score.rules());
        assertThat(verify.out()).contains("Conversion rate: " + score.rate()).contains(ConversionScore.SERVICES_URL);

        assertThat(tamperedReport.conversion().failed()).isPositive();
        assertThat(tamperedReport.conversion().proven()).isLessThan(score.proven());
        assertThat(tampered.out()).contains("Conversion rate");
        assertThat(unbuildableReport.conversion().proven()).isZero();
        assertThat(unbuildableReport.conversion().failed()).isEqualTo(score.proven());
    }

    @Test
    void verification_reportsEveryDifference_andFails() {
        assertThat(tampered.exitCode()).isEqualTo(ExitCode.FAILURE);
        assertThat(tampered.err()).contains("does not reproduce every reference output");
        assertThat(tamperedReport.equivalent()).isFalse();
        assertThat(tamperedReport.cases()).isEqualTo(verified.cases());
        assertThat(tamperedReport.differentCases()).isEqualTo(1);
        assertThat(tamperedReport.differences()).singleElement().satisfies(d -> assertThat(d.expected()).contains("tampered"));
        assertThat(tamperedReport.scenarios()).singleElement().satisfies(s -> {
            assertThat(s.equivalent()).isFalse();
            assertThat(s.difference()).startsWith("à la position");
        });
    }

    @Test
    void verification_ofAFrontEndThatDoesNotBuild_startsNothing() {
        assertThat(unbuildable.exitCode()).isEqualTo(ExitCode.FAILURE);
        assertThat(unbuildableReport.started()).isFalse();
        assertThat(unbuildableReport.builds()).anySatisfy(b -> {
            assertThat(b.passed()).isFalse();
            assertThat(b.detail()).isNotBlank();
        });
    }
}
