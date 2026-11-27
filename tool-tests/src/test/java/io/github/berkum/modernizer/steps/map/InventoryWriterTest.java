package io.github.berkum.modernizer.steps.map;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InventoryWriterTest {

    private static Rule rule(int calls, int decisions, int computations, List<String> validations) {
        return new Rule("orders-0001", "orders", "app.domain.Order#total()", "src/Order.java:1-9",
            "Total | with pipe", "javadoc", Category.DOMAIN, Entanglement.NONE, decisions, computations,
            List.of("quantity >= 10"), validations, List.of("orders"), List.of("jdbc", "sql"),
            java.util.stream.IntStream.range(0, calls).mapToObj(i -> "app.domain.Order#m" + i + "()").toList(), 2);
    }

    private static BusinessMap map(List<Rule> rules, List<BusinessMap.DomainSummary> domains) {
        Map<Category, Integer> perCategory = new EnumMap<>(Category.class);
        for (Category c : Category.values()) {
            perCategory.put(c, 1);
        }
        Map<Entanglement, Integer> perEntanglement = new EnumMap<>(Entanglement.class);
        for (Entanglement e : Entanglement.values()) {
            perEntanglement.put(e, 0);
        }
        return new BusinessMap("app", "MIT", " ", new BusinessMap.Summary(5, perCategory, rules.size(),
            perEntanglement, 0, rules.size(), 0, 0), domains, rules, Map.of());
    }

    @Test
    void domainWithoutRule_saysSo_andAnEmptyAttributionIsLeftOut() {
        String md = InventoryWriter.markdown(map(List.of(), List.of(new BusinessMap.DomainSummary("orders", true, 0, 0))));

        assertThat(md).contains("## orders\n\nAucune règle.").doesNotContain("> \n").contains("(—)");
    }

    @Test
    void rowOfARule_escapesPipes_andListsItsSignalsAndDependencies() {
        Rule rule = rule(4, 2, 1, List.of("IllegalArgumentException: bad"));
        String md = InventoryWriter.markdown(map(List.of(rule), List.of(new BusinessMap.DomainSummary("orders", true, 1, 0))));

        assertThat(md).contains("| orders-0001 | Total \\| with pipe | `Order.total`<br>src/Order.java:1-9 |")
            .contains("2 décisions · 1 calcul · lève IllegalArgumentException: bad · données : jdbc, sql<br>si `quantity >= 10`")
            .contains("tables : orders · appelle Order.m0, Order.m1, Order.m2… · 2 appelants")
            .contains("| 0 — aucun (domaine) |");
    }

    @Test
    void signals_useTheSingular_forOne() {
        assertThat(InventoryWriter.signals(rule(0, 1, 2, List.of()))).startsWith("1 décision · 2 calculs");
        assertThat(InventoryWriter.dependencies(rule(1, 0, 0, List.of()))).isEqualTo("tables : orders · appelle Order.m0 · 2 appelants");
    }

    @Test
    void everyCategory_saysWhatItBecomes() {
        for (Category category : Category.values()) {
            assertThat(InventoryWriter.fate(category)).isNotBlank();
        }
        assertThat(InventoryWriter.fate(Category.MIXED)).contains("IA");
    }

    @Test
    void percentages_areWrittenTheFrenchWay() {
        assertThat(InventoryWriter.percent(1, 3)).isEqualTo("33,3 %");
        assertThat(InventoryWriter.percent(0, 0)).isEqualTo("—");
        assertThat(InventoryWriter.cell(null)).isEmpty();
        assertThat(InventoryWriter.cell("a\nb")).isEqualTo("a b");
    }

    @Test
    void sampleHash_isStable() {
        assertThat(ValidationSample.sha256("x")).isEqualTo(ValidationSample.sha256("x")).hasSize(64);
    }

    @Test
    void anonymousClassDeclaredInAConstructor_isDescribedThroughTheConstructor() {
        var method = new io.github.berkum.modernizer.steps.analyze.facts.MethodFact("a.B$1#run()", "a.B$1", "runNow",
            "f", 1, 2, 3, null, false, List.of(), "void", Mapper.CONSTRUCTOR, false, false, false, false, 0, 1, 0, 0, List.of(), List.of(),
            List.of(), List.of(), false, false, List.of());

        assertThat(Mapper.describe(method)).isEqualTo("run now, dans le constructeur (B)");
    }
}
