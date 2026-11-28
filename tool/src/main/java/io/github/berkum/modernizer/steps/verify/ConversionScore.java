package io.github.berkum.modernizer.steps.verify;

import io.github.berkum.modernizer.steps.characterize.CharacterizationReport;
import io.github.berkum.modernizer.steps.map.BusinessMap;
import io.github.berkum.modernizer.steps.map.Entanglement;
import io.github.berkum.modernizer.steps.map.Rule;

import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.run.Workspace;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Optional;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What share of the business rules the tool converted on its own, and what is left to finish.
 * Every rule of the inventory falls in exactly one bucket.
 *
 * @param rules    rules of the inventory
 * @param proven   exposed by the back-end, with every reference reproduced
 * @param failed   with a reference the back-end did not reproduce
 * @param tangled  mixed with the interface (direct or in a listener), without proof: to untangle
 * @param external calls a remote service: its behaviour depends on the service, a test double is needed
 * @param unproven extracted and exposed, without a reference: to characterize
 */
public record ConversionScore(int rules, int proven, int failed, int tangled, int external, int unproven) {

    /** Where the README offers help to finish a conversion. */
    public static final String SERVICES_URL = "https://github.com/berkum/swing-modernizer#finir-la-conversion";

    /**
     * @param map             the inventory
     * @param coverage        which rules the characterization covered
     * @param differentCases  ids of the reference cases the back-end did not reproduce ({@code rule#n})
     * @param failedScenarios scenarios the back-end did not reproduce
     * @param replayed        whether the back-end was built, started and the references replayed
     */
    public static ConversionScore of(BusinessMap map, CharacterizationReport coverage, Collection<String> differentCases,
                                     Collection<String> failedScenarios, boolean replayed) {
        Set<String> differentRules = differentCases.stream().map(id -> id.split("#", 2)[0]).collect(Collectors.toSet());
        Map<String, CharacterizationReport.RuleCoverage> covered = coverage.rules().stream()
            .filter(CharacterizationReport.RuleCoverage::covered)
            .collect(Collectors.toMap(CharacterizationReport.RuleCoverage::id, Function.identity()));
        Set<String> external = coverage.rules().stream().filter(CharacterizationReport.RuleCoverage::external)
            .map(CharacterizationReport.RuleCoverage::id).collect(Collectors.toSet());
        int proven = 0;
        int failed = 0;
        int tangled = 0;
        int calling = 0;
        for (Rule rule : map.rules()) {
            CharacterizationReport.RuleCoverage cover = covered.get(rule.id());
            if (external.contains(rule.id())) {
                // Part of its behaviour is a remote service's: not proven, even if other cases of it are
                calling++;
            } else if (cover != null) {
                boolean reproduced = replayed && !differentRules.contains(rule.id())
                    && failedScenarios.stream().noneMatch(s -> cover.executed().contains("scenario:" + s));
                if (reproduced) {
                    proven++;
                } else {
                    failed++;
                }
            } else if (rule.entanglement().level() >= Entanglement.DIRECT.level()) {
                tangled++;
            }
        }
        int rules = map.rules().size();
        return new ConversionScore(rules, proven, failed, tangled, calling, rules - proven - failed - tangled - calling);
    }

    /** The score of the last verification of the application, if there was one. */
    public static Optional<ConversionScore> lastOf(Workspace workspace) {
        Path report = workspace.stepDirectory(Step.VERIFY).resolve(VerifyStep.REPORT_JSON);
        return Files.isRegularFile(report)
            ? Optional.ofNullable(Json.read(report, VerificationReport.class).conversion())
            : Optional.empty();
    }

    /** The conversion rate: rules converted with a proof of equivalence, out of all the rules. */
    public String rate() {
        return VerificationReport.percent(proven, rules);
    }

    public String toMarkdown() {
        return "\n## Taux de conversion\n\n"
            + "**" + rate() + " des règles d'affaires converties automatiquement, avec preuve d'équivalence** ("
            + proven + " sur " + rules + ").\n\n"
            + "| Règles | Nombre | Part | Ce qu'il reste à faire |\n|---|---:|---:|---|\n"
            + row("converties et prouvées", proven, "rien")
            + row("à démêler de l'interface", tangled, "séparer la logique du code d'interface, puis la caractériser")
            + row("extraites, sans référence", unproven, "écrire des cas ou des scénarios de référence, puis vérifier")
            + row("dépendant d'un service distant", external, "remplacer le service par un double de test, puis caractériser")
            + row("avec un écart", failed, "analyser l'écart (voir plus haut)")
            + "\nPour finir la conversion avec nous : " + SERVICES_URL + "\n";
    }

    private String row(String label, int count, String todo) {
        return "| " + label + " | " + count + " | " + VerificationReport.percent(count, rules) + " | " + todo + " |\n";
    }

    /** The summary printed at the end of a command. */
    public String toText() {
        return String.format("Conversion rate: %s of the business rules converted with a proof of equivalence (%d of %d); "
                + "left: %d to untangle, %d without a reference, %d calling a remote service, %d with a difference.%n"
                + "To finish the conversion with us: %s%n",
            rate(), proven, rules, tangled, unproven, external, failed, SERVICES_URL);
    }
}
