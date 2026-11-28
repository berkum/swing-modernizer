package io.github.berkum.modernizer.steps.characterize;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.FixtureApp;
import io.github.berkum.modernizer.ModernizerException;
import io.github.berkum.modernizer.config.ConfigLoader;
import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.steps.analyze.facts.TypeFact;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The pieces of the characterization, on their own. */
class CharacterizationUnitTest {

    @TempDir
    Path tmp;

    private static TypeFact type(String name, boolean ui, boolean instantiable) {
        return new TypeFact(name, "f", 1, "class", null, List.of(), ui, false, 0, instantiable);
    }

    @Test
    void valuesOfAParameter_dependOnItsType() {
        Map<String, TypeFact> types = Map.of(
            "a.Order", type("a.Order", false, true),
            "a.Shape", type("a.Shape", false, false),
            "a.Panel", type("a.Panel", true, true));

        assertThat(CaseGenerator.valuesOf("int", types)).contains(0L, -1L, 100L);
        assertThat(CaseGenerator.valuesOf("java.lang.Integer", types)).containsNull();
        assertThat(CaseGenerator.valuesOf("a.Order", types)).containsExactly(Map.of("new", "a.Order"), null);
        assertThat(CaseGenerator.valuesOf("a.Shape", types)).containsExactly((Object) null);
        assertThat(CaseGenerator.valuesOf("a.Panel", types)).containsExactly((Object) null);
        assertThat(CaseGenerator.valuesOf("java.util.List", types)).containsExactly((Object) null);
        assertThat(CaseGenerator.valuesOf("org.lib.Thing", types)).isEmpty();
        assertThat(CaseGenerator.valuesOf("int[]", types)).containsExactly(List.of(), List.of(0L, 1L), null);
        assertThat(CaseGenerator.valuesOf("java.util.List[]", types)).containsExactly(List.of(), null);
        assertThat(CaseGenerator.valuesOf("boolean", types)).isEqualTo(Arrays.asList(true, false));
    }

    @Test
    void argumentFileEntries_areQuotedWithTheirBackslashesEscaped() {
        assertThat(Sandbox.quote("C:\\a b\\\"c\"")).isEqualTo("\"C:\\\\a b\\\\\\\"c\\\"\"");
    }

    @Test
    void jdkWithoutJava_isAUsageError() {
        assertThatThrownBy(() -> Sandbox.javaExecutable(tmp))
            .isInstanceOfSatisfying(ModernizerException.class, e -> assertThat(e.exitCode()).isEqualTo(ExitCode.USAGE))
            .hasMessageContaining(tmp.toString());
    }

    @Test
    void executedMethodIds_areThoseOfTheAnalysis() {
        assertThat(ExecutedMethods.id("a/B$C", "m", "(I[Ljava/lang/String;J)V")).isEqualTo("a.B$C#m(int,java.lang.String[],long)");
        assertThat(ExecutedMethods.id("a/B", "n", "()Z")).isEqualTo("a.B#n()");
    }

    @Test
    void driverThatDoesNotCompile_orDirectoryWithoutSources_isRefused() throws Exception {
        Path broken = Files.createDirectories(tmp.resolve("broken"));
        Files.writeString(broken.resolve("Bad.java"), "class Bad { int x = ; }");
        Path empty = Files.createDirectories(tmp.resolve("empty"));

        assertThatThrownBy(() -> DriverCompiler.compile(broken, List.of(), 21, tmp.resolve("out")))
            .isInstanceOfSatisfying(ModernizerException.class, e -> assertThat(e.exitCode()).isEqualTo(ExitCode.FAILURE))
            .hasMessageContaining("does not compile");
        assertThatThrownBy(() -> DriverCompiler.compile(empty, List.of(), 21, tmp.resolve("out")))
            .isInstanceOfSatisfying(ModernizerException.class, e -> assertThat(e.exitCode()).isEqualTo(ExitCode.USAGE));
    }

    @Test
    void reportMarkdown_marksTheUnstableScenarios_andTheDomainsWithoutRules() {
        CharacterizationReport report = new CharacterizationReport("app",
            new CharacterizationReport.Summary(0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0),
            List.of(new CharacterizationReport.DomainCoverage("orders", true, 0, 0)),
            List.of(new CharacterizationReport.ScenarioRun("s", "in.txt", "scenarios/s/in.txt.json", false, 2)),
            List.of(), List.of());

        assertThat(report.toMarkdown()).contains("| s | in.txt | scenarios/s/in.txt.json | non (code 2) |")
            .contains("| orders | oui | 0 | 0 | — |").contains("(—)");
    }

    @Test
    void runtimeAndCharacterization_areReadWithTheirDefaults_andValidated() throws Exception {
        FixtureApp app = FixtureApp.create(tmp);
        app.writeConfig(FixtureApp.defaultConfig() + "runtime:\n  classes: [build]\n");
        ProjectConfig config = ConfigLoader.load(app.config());
        assertThat(config.runtime()).isEqualTo(new ProjectConfig.Runtime(null, List.of("build"), List.of(), List.of(), 21));
        assertThat(config.characterization()).isEqualTo(new ProjectConfig.Characterization(
            ConfigLoader.DEFAULT_MAX_CASES_PER_METHOD, ConfigLoader.DEFAULT_CASE_TIMEOUT_MS, List.of()));

        app.writeConfig(FixtureApp.defaultConfig() + "runtime:\n  libraries: [lib]\n");
        assertThatThrownBy(() -> ConfigLoader.load(app.config())).hasMessageContaining("'runtime.classes' is required");
        app.writeConfig(FixtureApp.defaultConfig() + "characterization:\n  timeoutMs: 0\n");
        assertThatThrownBy(() -> ConfigLoader.load(app.config())).hasMessageContaining("must be greater than 0");
        app.writeConfig(FixtureApp.defaultConfig() + "characterization:\n  scenarios: [{name: s, mainClass: M}]\n");
        assertThatThrownBy(() -> ConfigLoader.load(app.config())).hasMessageContaining("every scenario needs");
        app.writeConfig(FixtureApp.defaultConfig() + "characterization:\n  scenarios: [null]\n");
        assertThatThrownBy(() -> ConfigLoader.load(app.config())).hasMessageContaining("every scenario needs");
        app.writeConfig(FixtureApp.defaultConfig().replace("analysis:", "analysis:\n  sourceLevel: 17")
            + "runtime:\n  classes: [build]\n");
        assertThat(ConfigLoader.load(app.config()).runtime().release()).isEqualTo(17);
        app.writeConfig("name: x\nsourceRoots: [src]\nlicense: {spdx: MIT}\nruntime:\n  classes: [b]\n  release: 11\n");
        assertThat(ConfigLoader.load(app.config()).runtime().release()).isEqualTo(11);
        app.writeConfig("name: x\nsourceRoots: [src]\nlicense: {spdx: MIT}\nruntime:\n  classes: [b]\n");
        assertThat(ConfigLoader.load(app.config()).runtime().release()).isEqualTo(ConfigLoader.DEFAULT_SOURCE_LEVEL);
    }
}
