package io.github.berkum.modernizer.steps.characterize;

import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.runner.MiniJson;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.run.StepAction;
import io.github.berkum.modernizer.run.StepContext;
import io.github.berkum.modernizer.steps.analyze.AnalyzeStep;
import io.github.berkum.modernizer.steps.analyze.ClasspathResolver;
import io.github.berkum.modernizer.steps.analyze.facts.AnalysisFacts;
import io.github.berkum.modernizer.steps.map.BusinessMap;
import io.github.berkum.modernizer.steps.map.MapStep;
import io.github.berkum.modernizer.steps.map.Rule;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Step 3: records how the original code behaves, as reference outputs the new back-end will have to
 * reproduce. Deterministic; with AI enabled, a later version will let the model propose cases for
 * the rules left uncovered.
 */
public final class CharacterizeStep implements StepAction {

    public static final String CASES_FILE = "cases.jsonl";
    public static final String GOLDEN_FILE = "golden.jsonl";
    public static final String UNSTABLE_FILE = "unstable.jsonl";
    /** Cases after which the runner's JVM ended (timeout, crash): the next cases ran in a fresh one. */
    public static final String RESTARTS_FILE = "restarts.json";
    /** Cases that tried to reach a remote host (see the runner's NetworkIsolation): never replayed. */
    public static final String EXTERNAL_FILE = "external.json";
    static final Set<String> ENDS_THE_JVM = Set.of("timeout", "crashed");
    public static final String REPORT_JSON = "characterization.json";
    public static final String REPORT_MARKDOWN = "characterization.md";
    public static final String SCENARIOS_DIR = "scenarios";
    /** Execution data, logs and compiled drivers: regenerated, not part of the outputs. */
    public static final String WORK_DIR = "work";
    public static final String EXECUTED_BY_CASES = "cases";
    public static final String EXECUTED_BY_SCENARIO = "scenario:";
    /** A scenario runs a whole use case: it gets this many times the time of a case. */
    static final int SCENARIO_TIMEOUT_FACTOR = 20;
    /** Coverage of the cases, recorded by the run under the agent. */
    static final String CASES_EXEC = "cases.exec";
    /** Coverage of a scenario: {@code <scenario name>.exec}. */
    static final String EXEC_SUFFIX = ".exec";

    static final Set<String> REFERENCE_OUTCOMES = Set.of("returned", "threw");

    @Override
    public List<String> run(StepContext context) throws IOException {
        ProjectConfig config = context.config();
        Path out = context.outputDirectory();
        Path work = out.resolve(WORK_DIR);
        Files.createDirectories(work);
        AnalysisFacts facts = Json.read(context.workspace().stepDirectory(Step.ANALYZE).resolve(AnalyzeStep.FACTS_FILE),
            AnalysisFacts.class);
        BusinessMap map = Json.read(context.workspace().stepDirectory(Step.MAP).resolve(MapStep.MAP_FILE), BusinessMap.class);
        Sandbox sandbox = new Sandbox(config, work);

        CaseGenerator.Generated generated = new CaseGenerator(config.characterization().maxCasesPerMethod()).generate(facts, map);
        Path casesFile = out.resolve(CASES_FILE);
        writeCases(casesFile, generated.cases());
        long timeout = config.characterization().timeoutMs();
        // One run under the coverage agent, which only says what was executed; the references come from two
        // runs without it, since the agent changes what the original code shows (see Sandbox#command)
        Files.deleteIfExists(work.resolve(CASES_EXEC));
        sandbox.runCases(casesFile, work.resolve("results-coverage.jsonl"), timeout, work.resolve(CASES_EXEC),
            work.resolve("cases.log"));
        List<Map<String, Object>> first = sandbox.runCases(casesFile, work.resolve("results-1.jsonl"), timeout,
            null, work.resolve("cases.log"));
        List<Map<String, Object>> second = sandbox.runCases(casesFile, work.resolve("results-2.jsonl"), timeout,
            null, work.resolve("cases.log"));

        List<String> golden = new ArrayList<>();
        List<String> unstable = new ArrayList<>();
        Map<String, Integer> referenceCasesPerRule = new HashMap<>();
        Set<String> externalRules = new java.util.TreeSet<>();
        List<String> externalCases = new ArrayList<>();
        int unrunnable = 0;
        int external = 0;
        for (int i = 0; i < generated.cases().size(); i++) {
            String a = MiniJson.write(first.get(i));
            String b = MiniJson.write(second.get(i));
            if (Boolean.TRUE.equals(first.get(i).get("network")) || Boolean.TRUE.equals(second.get(i).get("network"))) {
                // Tried to reach a remote host: its result is the service's, not the code's
                externalRules.add(generated.cases().get(i).rule());
                externalCases.add(generated.cases().get(i).id());
                external++;
            } else if (!a.equals(b)) {
                unstable.add(a);
            } else if (REFERENCE_OUTCOMES.contains(first.get(i).get("outcome"))) {
                golden.add(a);
                referenceCasesPerRule.merge(generated.cases().get(i).rule(), 1, Integer::sum);
            } else {
                unrunnable++;
            }
        }
        Files.write(out.resolve(GOLDEN_FILE), golden, StandardCharsets.UTF_8);
        Json.write(out.resolve(RESTARTS_FILE), first.stream()
            .filter(result -> ENDS_THE_JVM.contains(result.get("outcome"))).map(result -> result.get("id")).toList());
        Files.write(out.resolve(UNSTABLE_FILE), unstable, StandardCharsets.UTF_8);
        Json.write(out.resolve(EXTERNAL_FILE), externalCases);

        List<Path> applicationClasses = Sandbox.classesOf(config);
        Map<String, Set<String>> executedBy = new LinkedHashMap<>();
        executedBy.put(EXECUTED_BY_CASES, ExecutedMethods.of(List.of(work.resolve(CASES_EXEC)), applicationClasses));
        List<CharacterizationReport.ScenarioRun> scenarioRuns = new ArrayList<>();
        for (ProjectConfig.Scenario scenario : config.characterization().scenarios()) {
            Files.deleteIfExists(work.resolve(scenario.name() + EXEC_SUFFIX));
            scenarioRuns.addAll(runScenario(config, scenario, sandbox, out, work, timeout * SCENARIO_TIMEOUT_FACTOR));
            executedBy.put(EXECUTED_BY_SCENARIO + scenario.name(), ExecutedMethods.of(
                List.of(work.resolve(scenario.name() + EXEC_SUFFIX)), applicationClasses));
        }

        CharacterizationReport report = report(config, map, generated, golden.size(), unstable.size(), unrunnable,
            external, referenceCasesPerRule, externalRules, executedBy, scenarioRuns);
        Json.write(out.resolve(REPORT_JSON), report);
        Files.writeString(out.resolve(REPORT_MARKDOWN), report.toMarkdown(), StandardCharsets.UTF_8);
        context.counters().count("cases-generated", generated.cases().size());
        context.counters().count("cases-kept-as-reference", golden.size());
        context.counters().count("cases-external", external);
        context.counters().count("scenario-runs", scenarioRuns.size());
        context.counters().count("rules-covered", report.summary().rulesCovered());

        List<String> outputs = new ArrayList<>(List.of(CASES_FILE, GOLDEN_FILE, UNSTABLE_FILE, RESTARTS_FILE, EXTERNAL_FILE,
            REPORT_JSON, REPORT_MARKDOWN));
        scenarioRuns.forEach(run -> outputs.add(run.output()));
        return outputs;
    }

    private static void writeCases(Path file, List<CharacterizationCase> cases) throws IOException {
        List<String> lines = new ArrayList<>();
        for (CharacterizationCase c : cases) {
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("id", c.id());
            line.put("type", c.type());
            line.put("method", c.method());
            line.put("parameters", c.parameters());
            line.put("args", c.args());
            lines.add(Json.line(line));
        }
        Files.write(file, lines, StandardCharsets.UTF_8);
    }

    private static List<CharacterizationReport.ScenarioRun> runScenario(ProjectConfig config, ProjectConfig.Scenario scenario,
                                                                         Sandbox sandbox, Path out, Path work, long timeout)
        throws IOException {
        Path driver = DriverCompiler.compile(config.baseDir().resolve(scenario.driverSources()).normalize(),
            sandbox.classpath(), config.runtime().release(), work.resolve("drivers").resolve(scenario.name()));
        List<CharacterizationReport.ScenarioRun> runs = new ArrayList<>();
        Path log = work.resolve(scenario.name() + ".log");
        for (Path input : ClasspathResolver.resolve(config.baseDir(), scenario.inputs())) {
            // Coverage run first, then the two reference runs without the agent (as for the cases)
            sandbox.runMain(scenario.mainClass(), List.of(driver), List.of(input.toString()),
                timeout, work.resolve(scenario.name() + EXEC_SUFFIX), log);
            Sandbox.Output first = sandbox.runMain(scenario.mainClass(), List.of(driver), List.of(input.toString()),
                timeout, null, log);
            Sandbox.Output second = sandbox.runMain(scenario.mainClass(), List.of(driver), List.of(input.toString()),
                timeout, null, log);
            boolean stable = first.exitCode() == 0 && second.exitCode() == 0 && first.stdout().equals(second.stdout());
            String name = input.getFileName().toString().replaceAll("[^A-Za-z0-9._-]", "_") + ".json";
            String output = SCENARIOS_DIR + "/" + scenario.name() + "/" + name;
            Path target = out.resolve(output);
            Files.createDirectories(target.getParent());
            Files.writeString(target, first.stdout(), StandardCharsets.UTF_8);
            runs.add(new CharacterizationReport.ScenarioRun(scenario.name(),
                config.baseDir().relativize(input).toString().replace('\\', '/'), output, stable, first.exitCode()));
        }
        return runs;
    }

    private static CharacterizationReport report(ProjectConfig config, BusinessMap map, CaseGenerator.Generated generated,
                                                 int referenceCases, int unstableCases, int unrunnable, int externalCases,
                                                 Map<String, Integer> referenceCasesPerRule, Set<String> externalRules,
                                                 Map<String, Set<String>> executedBy,
                                                 List<CharacterizationReport.ScenarioRun> scenarioRuns) {
        Map<String, Boolean> priority = new HashMap<>();
        map.domains().forEach(d -> priority.put(d.name(), d.priority()));
        Set<String> stableScenarios = new java.util.HashSet<>();
        scenarioRuns.stream().filter(CharacterizationReport.ScenarioRun::stable)
            .forEach(run -> stableScenarios.add(EXECUTED_BY_SCENARIO + run.scenario()));
        List<CharacterizationReport.RuleCoverage> rules = new ArrayList<>();
        for (Rule rule : map.rules()) {
            List<String> executed = new ArrayList<>();
            executedBy.forEach((by, methods) -> {
                boolean reference = by.equals(EXECUTED_BY_CASES) ? referenceCases > 0 : stableScenarios.contains(by);
                if (reference && methods.contains(rule.method())) {
                    executed.add(by);
                }
            });
            rules.add(new CharacterizationReport.RuleCoverage(rule.id(), rule.domain(),
                priority.getOrDefault(rule.domain(), false), referenceCasesPerRule.getOrDefault(rule.id(), 0), executed,
                externalRules.contains(rule.id())));
        }
        List<CharacterizationReport.DomainCoverage> domains = map.domains().stream()
            .map(d -> new CharacterizationReport.DomainCoverage(d.name(), d.priority(),
                (int) rules.stream().filter(r -> r.domain().equals(d.name())).count(),
                (int) rules.stream().filter(r -> r.domain().equals(d.name()) && r.covered()).count()))
            .toList();
        int rulesWithCases = (int) generated.cases().stream().map(CharacterizationCase::rule).distinct().count();
        CharacterizationReport.Summary summary = new CharacterizationReport.Summary(rules.size(), rulesWithCases,
            generated.cases().size(), referenceCases, unstableCases, unrunnable, externalCases, scenarioRuns.size(),
            (int) scenarioRuns.stream().filter(CharacterizationReport.ScenarioRun::stable).count(),
            (int) rules.stream().filter(CharacterizationReport.RuleCoverage::covered).count(),
            (int) rules.stream().filter(CharacterizationReport.RuleCoverage::priority).count(),
            (int) rules.stream().filter(r -> r.priority() && r.covered()).count());
        return new CharacterizationReport(config.name(), summary, domains, scenarioRuns, rules, generated.skipped());
    }
}
