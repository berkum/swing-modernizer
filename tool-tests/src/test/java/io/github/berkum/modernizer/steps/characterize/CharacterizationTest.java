package io.github.berkum.modernizer.steps.characterize;

import io.github.berkum.modernizer.Cli;
import io.github.berkum.modernizer.CompiledFixture;
import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.FixtureApp;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.runner.MiniJson;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** The characterization of the compiled fixture application, through the CLI. */
class CharacterizationTest {

    @TempDir
    static Path tmp;

    static Path step;
    static Cli.Result run;
    static CharacterizationReport report;
    static List<Map<String, Object>> golden;

    @BeforeAll
    @SuppressWarnings("unchecked")
    static void characterize() throws Exception {
        FixtureApp app = CompiledFixture.create(tmp);
        Cli cli = new Cli(tmp.resolve("runs"));
        cli.run("analyze", app.config());
        cli.run("map", app.config());
        run = cli.run("characterize", app.config());
        step = tmp.resolve("runs").resolve(FixtureApp.NAME).resolve(Step.CHARACTERIZE.directory());
        report = Json.read(step.resolve(CharacterizeStep.REPORT_JSON), CharacterizationReport.class);
        golden = Files.readAllLines(step.resolve(CharacterizeStep.GOLDEN_FILE)).stream()
            .map(line -> (Map<String, Object>) MiniJson.parse(line)).toList();
    }

    private static Map<String, Object> result(String id) {
        return golden.stream().filter(r -> id.equals(r.get("id"))).findFirst().orElseThrow();
    }

    private static String caseOf(String method) throws Exception {
        return Files.readAllLines(step.resolve(CharacterizeStep.CASES_FILE)).stream()
            .filter(line -> line.contains("\"method\":\"" + method + "\"")).findFirst().orElseThrow();
    }

    @Test
    void characterize_succeeds_andWritesItsOutputs() {
        assertThat(run.exitCode()).as(run.err()).isEqualTo(ExitCode.SUCCESS);
        assertThat(step.resolve(CharacterizeStep.REPORT_MARKDOWN)).content().contains("Caractérisation — " + FixtureApp.NAME);
        assertThat(report.summary().unstableCases()).isEqualTo(1);
        assertThat(step.resolve(CharacterizeStep.UNSTABLE_FILE)).content().contains("\"id\":\"" + ruleOf("app.domain.Edge#stamp()") + "#1\"");
    }

    private static String ruleOf(String method) {
        var map = Json.read(tmp.resolve("runs").resolve(FixtureApp.NAME).resolve(Step.MAP.directory())
            .resolve("inventaire-regles.json"), io.github.berkum.modernizer.steps.map.BusinessMap.class);
        return map.rules().stream().filter(r -> r.method().equals(method)).findFirst().orElseThrow().id();
    }

    @Test
    void caseThatEndsTheJvm_orNeverReturns_isNotKept_andTheNextCasesStillRun() throws Exception {
        List<String> results = Files.readAllLines(step.resolve(CharacterizeStep.WORK_DIR).resolve("results-1.jsonl"));
        String halt = ruleOf("app.domain.Edge#halt(int)");
        String pause = ruleOf("app.domain.Edge#pause(long)");

        assertThat(results).anyMatch(r -> r.contains("\"id\":\"" + halt + "#5\"") && r.contains("\"outcome\":\"crashed\""));
        assertThat(results).anyMatch(r -> r.contains("\"id\":\"" + pause + "#4\"") && r.contains("\"outcome\":\"timeout\""));
        assertThat(golden).anyMatch(r -> (halt + "#1").equals(r.get("id")));
        assertThat(golden).noneMatch(r -> (halt + "#5").equals(r.get("id")));
        // halt(100) ends the JVM; pause(1 hour) and pause(1 day) never return in time
        assertThat(report.summary().unrunnableCases()).isEqualTo(3);
        assertThat(results).hasSize(report.summary().cases());
    }

    @Test
    void rulesThatRunAlone_getCases_andTheOthersAreListedWithTheReason() {
        Map<String, CaseGenerator.Skipped> skipped = report.skipped().stream()
            .collect(Collectors.toMap(CaseGenerator.Skipped::method, Function.identity()));

        assertThat(skipped.get("app.dao.Dao#countOrders(java.lang.String)").reason()).isEqualTo(CaseGenerator.SKIP_DATA);
        assertThat(skipped.get("app.ui.Screen#totalOf(app.domain.Order)").reason()).isEqualTo(CaseGenerator.SKIP_INTERFACE);
        assertThat(skipped).doesNotContainKey("app.domain.Order#total()");
        assertThat(report.summary().rulesWithCases() + skipped.size()).isEqualTo(report.summary().rules());
    }

    @Test
    void referenceOfACase_isTheValueReturned_withTheStateOfTheObjectAfterTheCall() throws Exception {
        String totalCase = caseOf("total");
        String id = (String) ((Map<?, ?>) MiniJson.parse(totalCase)).get("id");

        Map<String, Object> total = result(id);
        assertThat(total.get("outcome")).isEqualTo("returned");
        assertThat(total.get("value")).isEqualTo(0.0);
        assertThat((Map<String, Object>) total.get("receiver")).containsEntry("class", "app.domain.Order");
    }

    @Test
    void referenceOfAValidation_isTheExceptionWithItsMessage() throws Exception {
        String id = (String) ((Map<?, ?>) MiniJson.parse(caseOf("confirm"))).get("id");

        Map<String, Object> confirm = result(id);
        assertThat(confirm.get("outcome")).isEqualTo("threw");
        assertThat((Map<String, Object>) confirm.get("exception"))
            .containsEntry("type", "java.lang.IllegalArgumentException")
            .containsEntry("message", "An order needs at least one item");
    }

    @Test
    void casesOfAMethodWithParameters_coverEveryValueOfTheirSet() throws Exception {
        List<String> sums = Files.readAllLines(step.resolve(CharacterizeStep.CASES_FILE)).stream()
            .filter(line -> line.contains("\"method\":\"sumUpTo\"")).toList();

        assertThat(sums).hasSize(5);
        assertThat(sums.getFirst()).contains("\"args\":[0]");
    }

    @Test
    void scenario_isRunWithItsDriver_andItsOutputKeptAsReference() throws Exception {
        assertThat(report.scenarios()).hasSize(1);
        CharacterizationReport.ScenarioRun scenario = report.scenarios().getFirst();
        assertThat(scenario.stable()).isTrue();
        assertThat(scenario.input()).isEqualTo("inputs/first.txt");
        assertThat(step.resolve(scenario.output())).content()
            .isEqualTo("{\"input\": \"first\", \"total\": 0.0, \"label\": \"item\"}");
    }

    @Test
    void coverage_countsTheRulesExecuted_byTheCasesOrTheScenario() {
        Map<String, CharacterizationReport.RuleCoverage> rules = report.rules().stream()
            .collect(Collectors.toMap(CharacterizationReport.RuleCoverage::id, Function.identity()));
        var map = Json.read(tmp.resolve("runs").resolve(FixtureApp.NAME).resolve(Step.MAP.directory())
            .resolve("inventaire-regles.json"), io.github.berkum.modernizer.steps.map.BusinessMap.class);
        String total = map.rules().stream().filter(r -> r.method().equals("app.domain.Order#total()")).findFirst().orElseThrow().id();
        String countOrders = map.rules().stream().filter(r -> r.method().startsWith("app.dao.Dao#countOrders")).findFirst().orElseThrow().id();

        assertThat(rules.get(total).executed()).contains(CharacterizeStep.EXECUTED_BY_CASES, CharacterizeStep.EXECUTED_BY_SCENARIO + CompiledFixture.SCENARIO);
        assertThat(rules.get(total).covered()).isTrue();
        assertThat(rules.get(countOrders).covered()).isFalse();
        assertThat(report.summary().rulesCovered()).isEqualTo(rules.values().stream().filter(CharacterizationReport.RuleCoverage::covered).count());
        assertThat(report.domains()).extracting(CharacterizationReport.DomainCoverage::name)
            .containsExactly(FixtureApp.DOMAIN_ORDERS, FixtureApp.DOMAIN_DATA, "other");
        assertThat(report.summary().priorityRules()).isEqualTo(report.domains().getFirst().rules());
    }

    @Test
    void sandbox_writesNothingInTheUsersHome_butInItsOwn() {
        assertThat(step.resolve(CharacterizeStep.WORK_DIR).resolve("home")).isDirectory();
    }
}
