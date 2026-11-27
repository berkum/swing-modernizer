package io.github.berkum.modernizer.steps.analyze;

import io.github.berkum.modernizer.Cli;
import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.FixtureApp;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.steps.analyze.facts.AnalysisFacts;
import io.github.berkum.modernizer.steps.analyze.facts.MethodFact;
import io.github.berkum.modernizer.steps.analyze.facts.TypeFact;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** The facts the analysis records on the fixture application. */
class SpoonAnalyzerTest {

    @TempDir
    static Path tmp;

    static AnalysisFacts facts;
    static Map<String, MethodFact> methods;
    static Map<String, TypeFact> types;

    @BeforeAll
    static void analyze() {
        FixtureApp app = FixtureApp.create(tmp);
        assertThat(new Cli(tmp.resolve("runs")).run("analyze", app.config()).exitCode()).isEqualTo(ExitCode.SUCCESS);
        facts = Json.read(tmp.resolve("runs").resolve(FixtureApp.NAME).resolve(Step.ANALYZE.directory())
            .resolve(AnalyzeStep.FACTS_FILE), AnalysisFacts.class);
        methods = facts.methods().stream().collect(Collectors.toMap(MethodFact::id, Function.identity()));
        types = facts.types().stream().collect(Collectors.toMap(TypeFact::name, Function.identity()));
    }

    private static MethodFact method(String id) {
        assertThat(methods).containsKey(id);
        return methods.get(id);
    }

    @Test
    void methods_areThoseOfTheApplicationsOwnCode_sortedById_withoutTheExcludedOnes() {
        assertThat(methods.keySet()).containsExactlyInAnyOrderElementsOf(FixtureApp.METHODS.keySet());
        assertThat(facts.methods()).extracting(MethodFact::id).isSorted();
        assertThat(types).doesNotContainKey("lib.vendor.Library");
    }

    @Test
    void listenerThatReadsAnInput_decidesOnIt_computes_andWritesSql() {
        MethodFact listener = method("app.ui.Screen$1#actionPerformed(java.awt.event.ActionEvent)");

        assertThat(listener.usesUi()).isTrue();
        assertThat(listener.uiContext()).isTrue();
        assertThat(listener.listenerCallback()).isTrue();
        assertThat(listener.inputReads()).isEqualTo(1);
        assertThat(listener.decisions()).isEqualTo(1);
        assertThat(listener.conditions()).containsExactly("value > 100");
        assertThat(listener.arithmetic()).isEqualTo(1);
        assertThat(listener.sql()).containsExactly("UPDATE orders SET discount = 10", "UPDATE orders SET total =");
        assertThat(listener.tables()).containsExactly("orders");
        assertThat(listener.jdbc()).isTrue();
        assertThat(listener.thrown()).containsExactly("IllegalStateException: Cannot save the order");
        assertThat(listener.enclosingMethod()).isEqualTo("wire");
        assertThat(listener.file()).isEqualTo("src/app/ui/Screen.java");
        assertThat(listener.endLine()).isGreaterThan(listener.startLine());
        assertThat(listener.bytes()).isPositive();
    }

    @Test
    void methodThatRegistersAListener_isRecorded() {
        assertThat(method("app.ui.Screen#wire()").registersListeners()).isTrue();
        assertThat(method("app.ui.Screen#refreshTitle()").registersListeners()).isFalse();
    }

    @Test
    void decisionOnAValueComputedFromTheInterface_isInterfaceLogic_andSoIsTheComputation() {
        MethodFact layout = method("app.ui.Screen#layoutFields()");

        assertThat(layout.decisions()).isZero();
        assertThat(layout.uiDecisions()).isEqualTo(1);
        assertThat(layout.arithmetic()).isZero();
    }

    @Test
    void decisionOnAnInputThatOnlyDrivesTheInterface_isInterfaceLogic() {
        MethodFact toggle = method("app.ui.Screen#toggle()");

        assertThat(toggle.inputReads()).isEqualTo(1);
        assertThat(toggle.decisions()).isZero();
        assertThat(toggle.uiDecisions()).isEqualTo(1);
    }

    @Test
    void decisionOfTheInterfaceCode_onPlainValues_isInterfaceLogic() {
        assertThat(method("app.ui.OrderTableModel#getValueAt(int,int)").decisions()).isZero();
    }

    @Test
    void logicOnTheDomainInAnInterfaceClass_isBusinessLogic() {
        MethodFact totalOf = method("app.ui.Screen#totalOf(app.domain.Order)");

        assertThat(totalOf.usesUi()).isFalse();
        assertThat(totalOf.uiContext()).isTrue();
        assertThat(totalOf.decisions()).isEqualTo(1);
        assertThat(totalOf.arithmetic()).isEqualTo(1);
    }

    @Test
    void businessMethod_countsItsDecisionsAndComputations_andKeepsTheFirstSentenceOfItsJavadoc() {
        MethodFact total = method("app.domain.Order#total()");

        assertThat(total.usesUi()).isFalse();
        assertThat(total.uiContext()).isFalse();
        assertThat(total.decisions()).isEqualTo(1);
        assertThat(total.arithmetic()).isEqualTo(3);
        assertThat(total.summary()).isEqualTo("Total price of the order, with the bulk discount.");
        assertThat(total.hasLogic()).isTrue();
    }

    @Test
    void everyKindOfDecision_isCounted_butComparisonsWithNullAreGuards() {
        assertThat(method("app.domain.Order#label()").decisions()).isEqualTo(1);
        assertThat(method("app.domain.Order#category()").decisions()).isEqualTo(2);
        assertThat(method("app.domain.Order#sumUpTo(int)").decisions()).isEqualTo(3);
        assertThat(method("app.domain.Order#sumUpTo(int)").arithmetic()).isEqualTo(1);
        MethodFact attach = method("app.domain.Order#attach(java.lang.Object)");
        assertThat(attach.decisions()).isZero();
        assertThat(attach.uiDecisions()).isZero();
        assertThat(attach.hasLogic()).isFalse();
    }

    @Test
    void stringConcatenation_isNotAComputation() {
        MethodFact toString = method("app.domain.Order#toString()");

        assertThat(toString.arithmetic()).isZero();
        assertThat(toString.decisions()).isEqualTo(1);
    }

    @Test
    void validation_isTheExceptionThrownWithItsMessage() {
        MethodFact confirm = method("app.domain.Order#confirm()");

        assertThat(confirm.thrown()).containsExactly("IllegalArgumentException: An order needs at least one item");
        assertThat(confirm.hasLogic()).isTrue();
    }

    @Test
    void methodOfAnAnonymousClass_knowsTheMethodThatDeclaresIt() {
        MethodFact compare = method("app.domain.Order$1#compare(app.domain.Order,app.domain.Order)");

        assertThat(compare.enclosingMethod()).isEqualTo("byQuantity");
        assertThat(compare.arithmetic()).isEqualTo(1);
        assertThat(method("app.domain.Order#total()").enclosingMethod()).isNull();
    }

    @Test
    void dataAccess_isJdbcWithItsSqlAndTables_orFiles_butNotADeclaredSqlException() {
        MethodFact count = method("app.dao.Dao#countOrders(java.lang.String)");
        assertThat(count.jdbc()).isTrue();
        assertThat(count.sql()).containsExactly("SELECT COUNT(*) FROM orders WHERE customer = ?");
        assertThat(count.tables()).containsExactly("orders");

        assertThat(method("app.dao.Dao#close()").jdbc()).isFalse();
        assertThat(method("app.dao.Dao#close()").hasLogic()).isFalse();
        assertThat(method("app.domain.ReportWriter#export(java.lang.String)").fileAccess()).isTrue();
    }

    @Test
    void domainClassThatUsesASwingType_keepsTheRulesOfTheDomain() {
        MethodFact record = method("app.domain.OrderService#record(javax.swing.undo.UndoableEditSupport,app.domain.Order)");

        assertThat(record.usesUi()).isTrue();
        assertThat(record.uiContext()).isFalse();
        assertThat(record.decisions()).isEqualTo(1);
    }

    @Test
    void calls_areTheApplicationMethodsCalled() {
        assertThat(method("app.domain.OrderService#process(app.domain.Order)").calls())
            .containsExactly("app.domain.Notifier#notifyChanged()", "app.domain.Order#total()");
        assertThat(method("app.ui.Listener#actionPerformed(java.awt.event.ActionEvent)").calls())
            .containsExactly("app.domain.OrderService#confirm(app.domain.Order)");
    }

    @Test
    void interfaceTypes_areThoseThatDescendFromAToolkit_orThatTheConfigurationDeclares() {
        assertThat(types.get("app.ui.Screen").ui()).isTrue();
        assertThat(types.get("app.ui.Screen$1").ui()).isTrue();
        assertThat(types.get("app.ui.Listener").ui()).isTrue();
        assertThat(types.get("app.view.Chart").ui()).isTrue();
        assertThat(types.get("app.view.Labelled").ui()).isTrue();
        assertThat(types.get("app.view.Labelled").kind()).isEqualTo("interface");
        // Implementing a display contract of an interface package does not make a domain class interface code
        assertThat(types.get("app.domain.Order").ui()).isFalse();
        assertThat(types.get("app.domain.Order").interfaces()).containsExactly("app.view.Labelled");
        assertThat(types.get("app.domain.Notifier").ui()).isFalse();
    }

    @Test
    void swingDataModels_areRecognised() {
        TypeFact model = types.get("app.ui.OrderTableModel");

        assertThat(model.model()).isTrue();
        assertThat(model.superclass()).isEqualTo("javax.swing.table.AbstractTableModel");
        assertThat(model.methods()).isEqualTo(3);
        assertThat(types.get("app.ui.Screen").model()).isFalse();
    }

    @Test
    void summary_totalsTheFacts() {
        AnalysisFacts.Summary summary = facts.summary();

        assertThat(summary.methods()).isEqualTo(facts.methods().size());
        assertThat(summary.types()).isEqualTo(facts.types().size());
        assertThat(summary.uiTypes()).isEqualTo(facts.types().stream().filter(TypeFact::ui).count());
        assertThat(summary.models()).isEqualTo(1);
        assertThat(summary.uiMethods()).isEqualTo(facts.methods().stream().filter(MethodFact::usesUi).count());
        assertThat(summary.listenerCallbacks()).isEqualTo(facts.methods().stream().filter(MethodFact::listenerCallback).count());
        assertThat(summary.withLogic()).isEqualTo(facts.methods().stream().filter(MethodFact::hasLogic).count());
        assertThat(summary.withLogicBytes()).isEqualTo(facts.methods().stream().filter(MethodFact::hasLogic).mapToLong(MethodFact::bytes).sum());
        assertThat(summary.sqlStatements()).isEqualTo(facts.methods().stream().mapToInt(m -> m.sql().size()).sum());
        assertThat(summary.jdbcMethods()).isEqualTo(facts.methods().stream().filter(MethodFact::jdbc).count());
        assertThat(summary.fileMethods()).isEqualTo(facts.methods().stream().filter(MethodFact::fileAccess).count());
        assertThat(facts.uiPackages()).containsAll(SpoonAnalyzer.DEFAULT_UI_PACKAGES);
        assertThat(facts.sourceLevel()).isEqualTo(21);
    }

    @Test
    void arraysOfInterfaceOrDomainTypes_countAsTheirElements() {
        assertThat(method("app.ui.Form#count()").uiDecisions()).isEqualTo(1);
        assertThat(method("app.ui.Form#count()").usesUi()).isTrue();
        assertThat(method("app.ui.Form#any(app.domain.Order[])").decisions()).isEqualTo(1);
    }

    @Test
    void variablesReassignedFromAnInputOrFromTheInterface_areFollowed() {
        MethodFact read = method("app.ui.Form#read(javax.swing.JTextField)");

        assertThat(read.decisions()).isEqualTo(1);
        assertThat(read.uiDecisions()).isEqualTo(1);
        assertThat(read.conditions()).containsExactly("v.isEmpty()");
        assertThat(method("app.ui.Form#grow()").arithmetic()).isZero();
    }

    @Test
    void decisionsOfTheInterfaceCode_countWhenWhatTheyControlDoesBusiness() {
        assertThat(method("app.ui.Form#status(app.domain.Order)").decisions()).isEqualTo(1);
        assertThat(method("app.ui.Form#pick(javax.swing.JComboBox,app.domain.Order)").decisions()).isEqualTo(1);
        assertThat(method("app.ui.Form#scan(java.util.List)").decisions()).isZero();
        assertThat(method("app.ui.Form#scan(java.util.List)").uiDecisions()).isEqualTo(1);
        MethodFact save = method("app.ui.Form#save(javax.swing.JTextField,java.sql.Statement)");
        assertThat(save.decisions()).isEqualTo(2);
        assertThat(save.sql()).containsExactly("DELETE FROM orders");
        assertThat(save.fileAccess()).isTrue();
        assertThat(save.jdbc()).isTrue();
    }

    @Test
    void anonymousClassOfAnInterfaceClass_isInterfaceCode_evenWhenItImplementsAPlainInterface() {
        assertThat(types.get("app.ui.Form$1").ui()).isTrue();
        assertThat(types.get("app.ui.Form$1").interfaces()).containsExactly("java.lang.Runnable");
        assertThat(method("app.ui.Form$1#run()").enclosingMethod()).isEqualTo("later");
    }

    @Test
    void localClass_knowsTheMethodThatDeclaresIt() {
        assertThat(method("app.domain.Edge$1Counter#next(int)").enclosingMethod()).isEqualTo("local");
    }

    @Test
    void edgeCasesOfTheDomain_areCountedAsWritten() {
        assertThat(method("app.domain.Edge#rethrow(java.lang.RuntimeException)").thrown()).containsExactly("e");
        assertThat(method("app.domain.Edge#neg(boolean)").decisions()).isEqualTo(1);
        assertThat(method("app.domain.Edge#several(app.domain.Order)").decisions()).isEqualTo(1);
        assertThat(method("app.domain.Edge#name(java.lang.String,int)").arithmetic()).isZero();
        assertThat(method("app.domain.Edge#first(java.util.List)").decisions()).isEqualTo(1);
        assertThat(methods).doesNotContainKey("app.domain.Edge$Shape#area()");
    }

    @Test
    void kindsOfTypes_areRecorded() {
        assertThat(types.get("app.domain.Edge$Level").kind()).isEqualTo("enum");
        assertThat(types.get("app.domain.Edge$Range").kind()).isEqualTo("record");
        assertThat(types.get("app.domain.Edge$Marker").kind()).isEqualTo("annotation");
        assertThat(types.get("app.domain.Edge").kind()).isEqualTo("class");
    }

    @Test
    void withoutDomainsInTheConfiguration_anyTypeOfTheApplicationOutsideTheInterfaceIsTheDomain() {
        FixtureApp app = FixtureApp.create(tmp.resolve("no-domains"));
        app.writeConfig(FixtureApp.defaultConfig().substring(0, FixtureApp.defaultConfig().indexOf("domains:")));
        Path runs = tmp.resolve("no-domains-runs");
        assertThat(new Cli(runs).run("analyze", app.config()).exitCode()).isEqualTo(ExitCode.SUCCESS);
        AnalysisFacts withoutDomains = Json.read(runs.resolve(FixtureApp.NAME).resolve(Step.ANALYZE.directory())
            .resolve(AnalyzeStep.FACTS_FILE), AnalysisFacts.class);

        MethodFact status = withoutDomains.methods().stream()
            .filter(m -> m.id().equals("app.ui.Form#status(app.domain.Order)")).findFirst().orElseThrow();
        assertThat(status.decisions()).isEqualTo(1);
    }

    @Test
    void javadocSummary_isTheFirstSentence_withoutMarkupNorTags() {
        assertThat(SpoonAnalyzer.summary(null)).isNull();
        assertThat(SpoonAnalyzer.summary("  ")).isNull();
        assertThat(SpoonAnalyzer.summary("@return nothing")).isNull();
        assertThat(SpoonAnalyzer.summary("Computes the <b>total</b> of {@link Order}. Then more.\n@param x the x"))
            .isEqualTo("Computes the total of Order.");
        assertThat(SpoonAnalyzer.summary("No full stop here")).isEqualTo("No full stop here");
    }

    @Test
    void longTexts_areShortenedOnOneLine() {
        String shortened = SpoonAnalyzer.shorten("a\n  b " + "x".repeat(300));

        assertThat(shortened).startsWith("a b ").hasSize(SpoonAnalyzer.MAX_TEXT).endsWith("…");
        assertThat(SpoonAnalyzer.shorten(" short ")).isEqualTo("short");
    }
}
