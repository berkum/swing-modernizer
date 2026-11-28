package io.github.berkum.modernizer.steps.characterize;

import java.util.List;
import java.util.Locale;

/**
 * What the characterization recorded: the reference outputs and which rules they cover.
 *
 * @param application name of the application
 * @param summary     totals
 * @param domains     coverage per domain, in the order of the inventory
 * @param scenarios   one entry per scenario run
 * @param rules       every rule of the inventory, covered or not, and by what
 * @param skipped     rules without generated cases, and why
 */
public record CharacterizationReport(
    String application,
    Summary summary,
    List<DomainCoverage> domains,
    List<ScenarioRun> scenarios,
    List<RuleCoverage> rules,
    List<CaseGenerator.Skipped> skipped) {

    /**
     * @param rules            rules of the inventory
     * @param rulesWithCases   rules that got generated cases
     * @param cases            generated cases
     * @param referenceCases   cases kept as reference: same result in both runs, returned or threw
     * @param unstableCases    cases whose two runs differ (time, randomness, identity): not kept
     * @param unrunnableCases  cases that could not run (class that does not initialise, timeout, crash)
     * @param externalCases    cases that tried to reach a remote host: their result is the service's, not kept
     * @param scenarioRuns     scenario inputs run
     * @param referenceScenarioRuns scenario inputs whose two runs gave the same output
     * @param rulesCovered     rules executed by a reference case or a scenario
     * @param priorityRules    rules of the priority domains
     * @param priorityRulesCovered of which covered
     */
    public record Summary(int rules, int rulesWithCases, int cases, int referenceCases, int unstableCases,
                          int unrunnableCases, int externalCases, int scenarioRuns, int referenceScenarioRuns, int rulesCovered,
                          int priorityRules, int priorityRulesCovered) {}

    public record DomainCoverage(String name, boolean priority, int rules, int covered) {}

    /**
     * @param scenario name of the scenario
     * @param input    input file, relative to the configuration file
     * @param output   reference file, relative to the step directory
     * @param stable   same output in both runs, and the driver ended normally
     * @param exitCode exit code of the driver's first run
     */
    public record ScenarioRun(String scenario, String input, String output, boolean stable, int exitCode) {}

    /**
     * @param id        rule id
     * @param domain    its domain
     * @param priority  whether the domain is a priority
     * @param cases     reference cases of the rule itself
     * @param executed  where it was executed: {@code cases} and/or {@code scenario:<name>}
     * @param external  one of its cases tried to reach a remote host: its behaviour depends on a service
     */
    public record RuleCoverage(String id, String domain, boolean priority, int cases, List<String> executed,
                               boolean external) {
        public boolean covered() {
            return cases > 0 || !executed.isEmpty();
        }
    }

    public String toMarkdown() {
        StringBuilder md = new StringBuilder("# Caractérisation — ").append(application).append("\n\n");
        md.append(String.format(Locale.ROOT, "**%d règles sur %d couvertes par au moins un cas de référence** (%s) ; "
                + "domaines prioritaires : **%d sur %d** (%s).%n%n",
            summary.rulesCovered(), summary.rules(), percent(summary.rulesCovered(), summary.rules()),
            summary.priorityRulesCovered(), summary.priorityRules(),
            percent(summary.priorityRulesCovered(), summary.priorityRules())));
        md.append("| | Nombre |\n|---|---:|\n")
            .append("| Cas générés | ").append(summary.cases()).append(" |\n")
            .append("| … gardés comme référence (même résultat aux deux exécutions) | ").append(summary.referenceCases()).append(" |\n")
            .append("| … instables (écartés) | ").append(summary.unstableCases()).append(" |\n")
            .append("| … non exécutables | ").append(summary.unrunnableCases()).append(" |\n")
            .append("| … dépendant d'un service distant (écartés) | ").append(summary.externalCases()).append(" |\n")
            .append("| Règles ayant des cas générés | ").append(summary.rulesWithCases()).append(" |\n")
            .append("| Exécutions de scénario | ").append(summary.scenarioRuns()).append(" |\n")
            .append("| … gardées comme référence | ").append(summary.referenceScenarioRuns()).append(" |\n");
        md.append("\n## Couverture par domaine\n\n| Domaine | Prioritaire | Règles | Couvertes | Taux |\n|---|---|---:|---:|---:|\n");
        for (DomainCoverage d : domains) {
            md.append("| ").append(d.name()).append(" | ").append(d.priority() ? "oui" : "").append(" | ")
                .append(d.rules()).append(" | ").append(d.covered()).append(" | ").append(percent(d.covered(), d.rules())).append(" |\n");
        }
        if (!scenarios.isEmpty()) {
            md.append("\n## Scénarios\n\n| Scénario | Entrée | Référence | Stable |\n|---|---|---|---|\n");
            for (ScenarioRun run : scenarios) {
                md.append("| ").append(run.scenario()).append(" | ").append(run.input()).append(" | ")
                    .append(run.output()).append(" | ").append(run.stable() ? "oui" : "non (code " + run.exitCode() + ")").append(" |\n");
            }
        }
        md.append("\n## Méthode\n\n")
            .append("- **Cas générés** : pour chaque règle exécutable seule (méthode statique, ou classe qui se construit sans paramètre), dont les paramètres prennent des valeurs simples et qui n'accède ni aux données ni à l'interface. Chaque valeur d'un jeu fixe, dont des valeurs limites, apparaît au moins une fois.\n")
            .append("- **Exécution** : sur le code compilé d'origine, dans une JVM séparée de l'outil, deux fois. Seuls les résultats identiques aux deux exécutions sont gardés comme référence. Un résultat est la valeur rendue ou l'exception levée, plus l'état de l'objet et des arguments après l'appel.\n")
            .append("- **Réseau** : pendant l'exécution, le code ne peut joindre que la machine locale. Un cas qui tente de joindre un hôte distant est écarté : son résultat dépend du service distant, pas du code.\n")
            .append("- **Scénarios** : cas d'usage complets joués par un pilote propre à l'application, déclaré dans sa configuration.\n")
            .append("- **Couverture** : une règle est couverte si sa méthode a été exécutée, mesure faite par JaCoCo lors d'une exécution à part. Les références viennent d'exécutions sans JaCoCo, dont l'instrumentation modifie certains messages d'erreur du code d'origine.\n")
            .append("- **Limites** : les cas générés partent d'objets construits sans paramètre ; ils figent le comportement sur ces états simples, pas sur des états métier riches. Les règles qui accèdent aux données ne sont couvertes que par les scénarios.\n");
        return md.toString();
    }

    static String percent(int part, int whole) {
        return whole == 0 ? "—" : String.format(Locale.ROOT, "%.1f %%", 100.0 * part / whole).replace('.', ',');
    }
}
