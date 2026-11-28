package io.github.berkum.modernizer.config;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.FixtureApp;
import io.github.berkum.modernizer.ModernizerException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConfigLoaderTest {

    @TempDir
    Path tmp;

    @Test
    void validConfiguration_resolvesThePathsAgainstItsDirectory_andLeavesTheAiOff() {
        FixtureApp app = FixtureApp.create(tmp);

        ProjectConfig config = ConfigLoader.load(app.config());

        assertThat(config.name()).isEqualTo(FixtureApp.NAME);
        assertThat(config.baseDir()).isEqualTo(app.dir().toAbsolutePath().normalize());
        assertThat(config.sourceRoots())
            .containsExactlyElementsOf(FixtureApp.ROOTS.stream().map(r -> app.dir().resolve(r).toAbsolutePath().normalize()).toList());
        assertThat(config.excludes()).containsExactly(FixtureApp.EXCLUDE);
        assertThat(config.classpath()).isEmpty();
        assertThat(config.license()).isEqualTo(new ProjectConfig.License(FixtureApp.LICENSE, FixtureApp.ATTRIBUTION, null, null));
        assertThat(config.resourceRoots()).isEmpty();
        assertThat(config.generation()).isEqualTo(new ProjectConfig.Generation("modernized.fixture", List.of(), List.of()));
        assertThat(config.analysis()).isEqualTo(new ProjectConfig.Analysis(ConfigLoader.DEFAULT_SOURCE_LEVEL,
            ConfigLoader.DEFAULT_ENCODING, List.of(), List.of("app.view.**")));
        assertThat(config.domains()).containsExactly(
            new ProjectConfig.Domain(FixtureApp.DOMAIN_ORDERS, List.of("app.domain.**"), true),
            new ProjectConfig.Domain(FixtureApp.DOMAIN_DATA, List.of("app.dao.**"), false));
        assertThat(config.ai()).isEqualTo(new ProjectConfig.Ai(false, ConfigLoader.DEFAULT_MODEL,
            ConfigLoader.DEFAULT_BYTES_PER_TOKEN, ConfigLoader.DEFAULT_OUTPUT_TOKENS_PER_INPUT,
            ConfigLoader.DEFAULT_APPROVAL_MARGIN));
    }

    @Test
    void aiSettingsAndClasspath_areReadWhenGiven() {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig(FixtureApp.defaultConfig() + """
            classpath: ["lib/*.jar"]
            ai:
              enabled: true
              model: claude-sonnet-5-5
              bytesPerToken: 4.0
              outputTokensPerInput: 0.5
              approvalMargin: 0
            """);

        ProjectConfig config = ConfigLoader.load(app.config());

        assertThat(config.classpath()).containsExactly("lib/*.jar");
        assertThat(config.ai()).isEqualTo(new ProjectConfig.Ai(true, "claude-sonnet-5-5", 4.0, 0.5, 0.0));
    }

    @Test
    void portableForm_hasRootsRelativeToTheConfiguration_soItIsTheSameOnEveryMachine() {
        ProjectConfig here = ConfigLoader.load(FixtureApp.create(tmp.resolve("one")).config());
        ProjectConfig there = ConfigLoader.load(FixtureApp.create(tmp.resolve("two")).config());

        assertThat(here.withoutBaseDir().sourceRoots()).containsExactlyElementsOf(FixtureApp.ROOTS);
        assertThat(here.withoutBaseDir()).isEqualTo(there.withoutBaseDir());
    }

    @Test
    void missingFile_isRefusedNamingIt() {
        Path missing = tmp.resolve("missing.yaml");

        assertRefused(missing, String.format(ConfigLoader.MSG_NOT_FOUND, missing.toAbsolutePath().normalize()));
    }

    @Test
    void invalidYaml_isRefusedNamingTheFile() {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("name: [unclosed");

        assertThatThrownBy(() -> ConfigLoader.load(app.config()))
            .isInstanceOfSatisfying(ModernizerException.class, e -> {
                assertThat(e.exitCode()).isEqualTo(ExitCode.USAGE);
                assertThat(e.getMessage()).startsWith(String.format(ConfigLoader.MSG_UNREADABLE,
                    app.config().toAbsolutePath().normalize(), "").trim());
            });
    }

    @Test
    void emptyFile_isRefusedForItsName() {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("");

        assertRefused(app.config(), String.format(ConfigLoader.MSG_NAME, normalized(app), ConfigLoader.NAME.pattern()));
    }

    @ParameterizedTest(name = "name: {0}")
    @ValueSource(strings = {"Upper", "-leading-dash", "with space", "under_score"})
    void nameThatIsNotAPortableDirectoryName_isRefused(String name) {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig(FixtureApp.defaultConfig().replace("name: " + FixtureApp.NAME, "name: \"" + name + "\""));

        assertRefused(app.config(), String.format(ConfigLoader.MSG_NAME, normalized(app), ConfigLoader.NAME.pattern()));
    }

    @Test
    void configurationWithoutSourceRoot_isRefused() {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("name: fixture\nlicense: {spdx: MIT}\n");

        assertRefused(app.config(), String.format(ConfigLoader.MSG_NO_SOURCE_ROOT, normalized(app)));
    }

    @Test
    void sourceRootThatDoesNotExist_isRefusedNamingIt() {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("name: fixture\nsourceRoots: [nowhere]\nlicense: {spdx: MIT}\n");

        assertRefused(app.config(), String.format(ConfigLoader.MSG_MISSING_SOURCE_ROOT, normalized(app),
            app.dir().resolve("nowhere").toAbsolutePath().normalize()));
    }

    @ParameterizedTest(name = "license: {0}")
    @ValueSource(strings = {"", "license: {attribution: x}\n", "license: {spdx: \" \"}\n"})
    void configurationWithoutLicence_isRefused_becauseTheOutputsCarryIt(String license) {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("name: fixture\nsourceRoots: [src]\n" + license);

        assertRefused(app.config(), String.format(ConfigLoader.MSG_LICENSE, normalized(app)));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @org.junit.jupiter.params.provider.CsvSource({
        "bytesPerToken, 0",
        "bytesPerToken, -1",
        "outputTokensPerInput, 0",
        "approvalMargin, -0.1",
    })
    void aiSettingOutOfRange_isRefusedNamingIt(String field, String value) {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig(FixtureApp.defaultConfig() + "ai:\n  " + field + ": " + value + "\n");

        assertRefused(app.config(), String.format(ConfigLoader.MSG_POSITIVE, normalized(app), field));
    }

    @Test
    void analysisSettings_areReadWhenGiven_andTakeTheirDefaultsOtherwise() {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("""
            name: fixture
            sourceRoots: [src]
            license: {spdx: MIT}
            analysis:
              sourceLevel: 11
              encoding: ISO-8859-1
              uiPackages: [com.alee]
            """);

        ProjectConfig config = ConfigLoader.load(app.config());

        assertThat(config.analysis()).isEqualTo(new ProjectConfig.Analysis(11, "ISO-8859-1", List.of("com.alee"), List.of()));
        assertThat(config.domains()).isEmpty();
    }

    @ParameterizedTest(name = "sourceLevel: {0}")
    @ValueSource(ints = {ConfigLoader.MIN_SOURCE_LEVEL - 1, ConfigLoader.MAX_SOURCE_LEVEL + 1})
    void sourceLevelTheParserCannotRead_isRefused(int level) {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("name: fixture\nsourceRoots: [src]\nlicense: {spdx: MIT}\nanalysis: {sourceLevel: " + level + "}\n");

        assertRefused(app.config(), String.format(ConfigLoader.MSG_SOURCE_LEVEL, normalized(app),
            ConfigLoader.MIN_SOURCE_LEVEL, ConfigLoader.MAX_SOURCE_LEVEL));
    }

    @Test
    void unknownEncoding_isRefusedNamingIt() {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("name: fixture\nsourceRoots: [src]\nlicense: {spdx: MIT}\nanalysis: {encoding: NOPE-42}\n");

        assertRefused(app.config(), String.format(ConfigLoader.MSG_ENCODING, normalized(app), "NOPE-42"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"[{packages: [a.b]}]", "[{name: Bad, packages: [a.b]}]", "[{name: ok}]", "[null]"})
    void domainWithoutAValidNameOrWithoutPackages_isRefused(String domains) {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("name: fixture\nsourceRoots: [src]\nlicense: {spdx: MIT}\ndomains: " + domains + "\n");

        assertRefused(app.config(), String.format(ConfigLoader.MSG_DOMAIN, normalized(app), ConfigLoader.NAME.pattern()));
    }

    @Test
    void domainDeclaredTwice_isRefusedNamingIt() {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("name: fixture\nsourceRoots: [src]\nlicense: {spdx: MIT}\n"
            + "domains: [{name: sales, packages: [a.b]}, {name: sales, packages: [c.d]}]\n");

        assertRefused(app.config(), String.format(ConfigLoader.MSG_DUPLICATE_DOMAIN, normalized(app), "sales"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
        "{scenarios: [null]}",
        "{scenarios: [{driverSources: d, mainClass: M, inputs: [x]}]}",
        "{scenarios: [{name: Bad, driverSources: d, mainClass: M, inputs: [x]}]}",
        "{scenarios: [{name: ok, driverSources: d, inputs: [x]}]}",
        "{scenarios: [{name: ok, mainClass: M, inputs: [x]}]}",
        "{scenarios: [{name: ok, driverSources: d, mainClass: M}]}",
        "{scenarios: [{name: ok, driverSources: d, mainClass: M, inputs: []}]}"})
    void scenarioWithoutAValidNameDriverMainClassOrInputs_isRefused(String characterization) {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("name: fixture\nsourceRoots: [src]\nlicense: {spdx: MIT}\ncharacterization: " + characterization + "\n");

        assertRefused(app.config(), String.format(ConfigLoader.MSG_SCENARIO, normalized(app), ConfigLoader.NAME.pattern()));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"{maxCasesPerMethod: 0}", "{timeoutMs: 0}"})
    void characterizationLimitsThatAreNotPositive_areRefused(String characterization) {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("name: fixture\nsourceRoots: [src]\nlicense: {spdx: MIT}\ncharacterization: " + characterization + "\n");

        assertRefused(app.config(), String.format(ConfigLoader.MSG_CHARACTERIZATION, normalized(app)));
    }

    @Test
    void resourceRootThatDoesNotExist_isRefusedNamingIt() {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("name: fixture\nsourceRoots: [src]\nresourceRoots: [nowhere]\nlicense: {spdx: MIT}\n");

        assertRefused(app.config(), String.format(ConfigLoader.MSG_MISSING_SOURCE_ROOT, normalized(app),
            app.dir().resolve("nowhere").toAbsolutePath().normalize()));
    }

    @Test
    void generationSettings_areReadWhenGiven_andThePackageIsDerivedFromTheNameOtherwise() {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig("name: my-app\nsourceRoots: [src]\nresourceRoots: [src]\nlicense: {spdx: MIT}\n");
        assertThat(ConfigLoader.load(app.config()).generation().packageName()).isEqualTo("modernized.my_app");

        app.writeConfig("name: my-app\nsourceRoots: [src]\nlicense: {spdx: MIT}\n"
            + "generation: {packageName: com.acme.web, dependencies: [\"g:a:1\"], excludeLibraries: [\"x-*.jar\"]}\n");
        ProjectConfig.Generation generation = ConfigLoader.load(app.config()).generation();
        assertThat(generation.packageName()).isEqualTo("com.acme.web");
        assertThat(generation.dependencies()).containsExactly("g:a:1");
        assertThat(generation.excludeLibraries()).containsExactly("x-*.jar");
    }

    private static Path normalized(FixtureApp app) {
        return app.config().toAbsolutePath().normalize();
    }

    private static void assertRefused(Path config, String message) {
        assertThatThrownBy(() -> ConfigLoader.load(config))
            .isInstanceOfSatisfying(ModernizerException.class, e -> {
                assertThat(e.exitCode()).isEqualTo(ExitCode.USAGE);
                assertThat(e.getMessage()).isEqualTo(message);
            });
    }

    @Test
    void listsOfTheConfiguration_cannotBeModified() {
        ProjectConfig config = ConfigLoader.load(FixtureApp.create(tmp).config());

        assertThatThrownBy(() -> config.excludes().add("x")).isInstanceOf(UnsupportedOperationException.class);
        assertThat(List.copyOf(config.sourceRoots())).hasSize(FixtureApp.ROOTS.size());
    }
}
