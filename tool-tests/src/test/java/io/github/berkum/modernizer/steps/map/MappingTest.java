package io.github.berkum.modernizer.steps.map;

import io.github.berkum.modernizer.Cli;
import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.FixtureApp;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.run.StepManifest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** The mapping of the fixture application, through the CLI, against what {@link FixtureApp#METHODS} states. */
class MappingTest {

    @TempDir
    static Path tmp;

    static Path workspace;
    static BusinessMap map;
    static Cli.Result mapRun;

    @BeforeAll
    static void analyzeAndMap() {
        FixtureApp app = FixtureApp.create(tmp);
        Cli cli = new Cli(tmp.resolve("runs"));
        assertThat(cli.run("analyze", app.config()).exitCode()).isEqualTo(ExitCode.SUCCESS);
        mapRun = cli.run("map", app.config());
        workspace = tmp.resolve("runs").resolve(FixtureApp.NAME);
        map = Json.read(workspace.resolve(Step.MAP.directory()).resolve(MapStep.MAP_FILE), BusinessMap.class);
    }

    @Test
    void mapStep_succeeds_andWritesTheInventoryTheMapAndTheSample() {
        assertThat(mapRun.exitCode()).isEqualTo(ExitCode.SUCCESS);
        StepManifest manifest = Json.read(workspace.resolve(Step.MAP.directory()).resolve(StepManifest.FILE_NAME), StepManifest.class);
        assertThat(manifest.status()).isEqualTo(StepManifest.Status.SUCCEEDED);
        assertThat(manifest.outputs()).containsExactly(MapStep.MAP_FILE, MapStep.INVENTORY_FILE, MapStep.SAMPLE_FILE);
        manifest.outputs().forEach(output ->
            assertThat(workspace.resolve(Step.MAP.directory()).resolve(output)).isNotEmptyFile());
    }

    @Test
    void everyMethod_isClassifiedAsStated() {
        Map<String, Category> expected = new TreeMap<>(FixtureApp.METHODS.entrySet().stream()
            .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().category())));

        assertThat(map.classification()).containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    void rules_areTheMethodsWithBusinessLogic_inTheirDomain_withTheirEntanglement() {
        Map<String, Rule> rules = map.rules().stream().collect(Collectors.toMap(Rule::method, Function.identity()));

        assertThat(rules.keySet()).containsExactlyInAnyOrderElementsOf(FixtureApp.ruleMethods());
        FixtureApp.METHODS.forEach((method, expected) -> {
            if (rules.containsKey(method)) {
                Rule rule = rules.get(method);
                assertThat(rule.domain()).as(method).isEqualTo(expected.domain());
                assertThat(rule.entanglement()).as(method).isEqualTo(expected.entanglement());
                assertThat(rule.category()).as(method).isEqualTo(expected.category());
            }
        });
    }

    @Test
    void rules_areNumberedPerDomain_inTheOrderOfTheConfiguration() {
        assertThat(map.domains()).extracting(BusinessMap.DomainSummary::name)
            .containsExactly(FixtureApp.DOMAIN_ORDERS, FixtureApp.DOMAIN_DATA, Mapper.OTHER_DOMAIN);
        for (BusinessMap.DomainSummary domain : map.domains()) {
            var inDomain = map.rules().stream().filter(r -> r.domain().equals(domain.name())).toList();
            assertThat(domain.rules()).isEqualTo(inDomain.size());
            assertThat(domain.mixed()).isEqualTo(inDomain.stream().filter(r -> r.category() == Category.MIXED).count());
            for (int i = 0; i < inDomain.size(); i++) {
                assertThat(inDomain.get(i).id()).isEqualTo(String.format("%s-%04d", domain.name(), i + 1));
            }
            assertThat(inDomain).extracting(Rule::method).isSorted();
        }
        assertThat(map.domains().getFirst().priority()).isTrue();
        assertThat(map.domains().get(1).priority()).isFalse();
    }

    @Test
    void summary_countsWhatTheClassificationHolds() {
        BusinessMap.Summary summary = map.summary();
        Map<Category, Long> perCategory = FixtureApp.perCategory();

        assertThat(summary.methods()).isEqualTo(FixtureApp.METHODS.size());
        for (Category category : Category.values()) {
            assertThat((long) summary.perCategory().get(category)).as(category.name())
                .isEqualTo(perCategory.getOrDefault(category, 0L));
        }
        assertThat(summary.rules()).isEqualTo(FixtureApp.ruleMethods().size());
        assertThat(summary.rulesInterwovenWithUi()).isEqualTo(map.rules().stream()
            .filter(r -> r.entanglement() == Entanglement.DIRECT || r.entanglement() == Entanglement.LISTENER).count());
        assertThat(summary.rulesExtractable()).isEqualTo(map.rules().stream()
            .filter(r -> r.category() != Category.MIXED).count());
        assertThat(summary.rulesPerEntanglement().values().stream().mapToInt(Integer::intValue).sum()).isEqualTo(summary.rules());
        assertThat(summary.uiTouchingSeparable()).isLessThanOrEqualTo(summary.uiTouchingMethods());
    }

    @Test
    void ruleOfTheListener_listsItsCondition_itsSql_itsTable_andHowItReachesTheData() {
        Rule listener = rule("app.ui.Screen$1#actionPerformed(java.awt.event.ActionEvent)");

        assertThat(listener.conditions()).containsExactly("value > 100");
        assertThat(listener.tables()).containsExactly("orders");
        assertThat(listener.dataAccess()).containsExactly("jdbc", "sql");
        assertThat(listener.decisions()).isEqualTo(1);
        assertThat(listener.computations()).isEqualTo(1);
        assertThat(listener.description()).isEqualTo("action performed, dans wire (Screen)");
        assertThat(listener.describedBy()).isEqualTo(Mapper.DESCRIBED_BY_NAME);
        assertThat(listener.location()).startsWith("src/app/ui/Screen.java:");
    }

    @Test
    void ruleWithJavadoc_isDescribedByItsFirstSentence() {
        Rule total = rule("app.domain.Order#total()");

        assertThat(total.description()).isEqualTo("Total price of the order, with the bulk discount.");
        assertThat(total.describedBy()).isEqualTo(Mapper.DESCRIBED_BY_JAVADOC);
        assertThat(total.computations()).isEqualTo(3);
    }

    @Test
    void ruleOfAnAnonymousClass_isDescribedThroughTheMethodThatDeclaresIt() {
        assertThat(rule("app.domain.Order$1#compare(app.domain.Order,app.domain.Order)").description())
            .isEqualTo("compare, dans byQuantity (Order)");
    }

    @Test
    void ruleCallers_countTheApplicationMethodsThatCallIt() {
        // OrderService.confirm, Form.pick, Form.read and Form.any
        assertThat(rule("app.domain.Order#confirm()").callers()).isEqualTo(4);
        assertThat(rule("app.domain.OrderService#process(app.domain.Order)").calls())
            .containsExactly("app.domain.Notifier#notifyChanged()", "app.domain.Order#total()");
    }

    @Test
    void inventory_holdsTheAttributionTheSummaryAndEveryRule() throws Exception {
        String inventory = Files.readString(workspace.resolve(Step.MAP.directory()).resolve(MapStep.INVENTORY_FILE));

        assertThat(inventory).contains(FixtureApp.LICENSE).contains(FixtureApp.ATTRIBUTION)
            .contains("**" + map.summary().rules() + " règles, dont " + map.summary().rulesInterwovenWithUi() + " mêlées");
        map.rules().forEach(rule -> assertThat(inventory).contains("| " + rule.id() + " | "));
        assertThat(inventory).contains("## " + FixtureApp.DOMAIN_ORDERS).contains("## Méthode");
    }

    @Test
    void validationSample_drawsFromEveryCategory_withinTheLimits() throws Exception {
        String sample = Files.readString(workspace.resolve(Step.MAP.directory()).resolve(MapStep.SAMPLE_FILE));
        Map<Category, Long> perCategory = FixtureApp.perCategory();

        long rows = sample.lines().filter(line -> line.matches("\\| \\d+ \\|.*")).count();
        long expected = 0;
        for (Category category : Category.values()) {
            expected += Math.min(perCategory.getOrDefault(category, 0L), ValidationSample.PER_CATEGORY.get(category));
        }
        assertThat(rows).isEqualTo(expected);
    }

    private static Rule rule(String method) {
        return map.rules().stream().filter(r -> r.method().equals(method)).findFirst().orElseThrow();
    }
}
