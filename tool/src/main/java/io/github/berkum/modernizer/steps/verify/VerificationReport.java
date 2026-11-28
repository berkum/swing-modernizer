package io.github.berkum.modernizer.steps.verify;

import java.util.List;
import java.util.Locale;

/**
 * The equivalence report: whether the generated back-end reproduces the reference outputs.
 *
 * @param application name of the application
 * @param builds      builds of the front-end and the back-end
 * @param started     whether the back-end started
 * @param cases       reference cases replayed through the API
 * @param differentCases of which with a different result
 * @param differences the first differences
 * @param scenarios   scenarios replayed through the API
 * @param endToEnd    checks of the front-end served by the back-end
 * @param conversion  share of the business rules converted with a proof, and what is left
 */
public record VerificationReport(String application, List<Check> builds, boolean started, int cases, int differentCases,
                                 List<Difference> differences, List<ScenarioCheck> scenarios, List<Check> endToEnd,
                                 ConversionScore conversion) {

    static final int MAX_DIFFERENCES = 50;
    static final int MAX_TEXT = 300;

    public record Check(String name, boolean passed, String detail) {}

    public record Difference(String caseId, String expected, String actual) {}

    public record ScenarioCheck(String scenario, String input, boolean equivalent, String difference) {}

    /** Everything built, started, and every reference reproduced. */
    public boolean equivalent() {
        return builds.stream().allMatch(Check::passed) && started && differentCases == 0
            && scenarios.stream().allMatch(ScenarioCheck::equivalent) && endToEnd.stream().allMatch(Check::passed);
    }

    static String shorten(String text) {
        return text.length() <= MAX_TEXT ? text : text.substring(0, MAX_TEXT) + "…";
    }

    public String toMarkdown() {
        StringBuilder md = new StringBuilder("# Rapport d'équivalence — ").append(application).append("\n\n");
        long scenariosOk = scenarios.stream().filter(ScenarioCheck::equivalent).count();
        md.append(equivalent() ? "**Équivalence prouvée** : " : "**Équivalence non atteinte** : ")
            .append(String.format(Locale.ROOT, "%d cas de référence sur %d reproduits (%s), %d scénarios sur %d.%n%n",
                cases - differentCases, cases, percent(cases - differentCases, cases), scenariosOk, scenarios.size()));
        md.append("## Construction et démarrage\n\n| Étape | Résultat |\n|---|---|\n");
        builds.forEach(b -> md.append("| ").append(b.name()).append(" | ").append(b.passed() ? "réussie" : "**échec**").append(" |\n"));
        md.append("| démarrage du back-end | ").append(started ? "réussi" : "**échec**").append(" |\n");
        builds.stream().filter(b -> !b.passed() && b.detail() != null)
            .forEach(b -> md.append("\n```\n").append(b.detail()).append("\n```\n"));
        if (!scenarios.isEmpty()) {
            md.append("\n## Scénarios\n\n| Scénario | Entrée | Équivalent |\n|---|---|---|\n");
            scenarios.forEach(s -> md.append("| ").append(s.scenario()).append(" | ").append(s.input()).append(" | ")
                .append(s.equivalent() ? "oui" : "**non** — " + s.difference()).append(" |\n"));
        }
        if (!endToEnd.isEmpty()) {
            md.append("\n## Front-end (de bout en bout)\n\n| Vérification | Résultat |\n|---|---|\n");
            endToEnd.forEach(c -> md.append("| ").append(c.name()).append(" | ").append(c.passed() ? "oui" : "**non**").append(" |\n"));
        }
        if (!differences.isEmpty()) {
            md.append("\n## Écarts\n\n| Cas | Attendu | Obtenu |\n|---|---|---|\n");
            differences.forEach(d -> md.append("| ").append(d.caseId()).append(" | `").append(d.expected().replace("|", "\\|"))
                .append("` | `").append(d.actual().replace("|", "\\|")).append("` |\n"));
        }
        md.append(conversion.toMarkdown());
        md.append("\n## Méthode\n\n")
            .append("- Le back-end généré est construit, démarré avec les options de la JVM de l'application, puis interrogé par HTTP.\n")
            .append("- Chaque cas de référence est rejoué par `POST /api/rules/{id}/invoke`, dans l'ordre où il a été enregistré sur le code d'origine. Le résultat doit être identique au caractère près, une fois écrit de la même façon.\n")
            .append("- Chaque scénario de référence est rejoué par `POST /api/scenarios/{nom}` avec son fichier d'entrée.\n")
            .append("- Le front-end est construit dans le back-end, qui le sert. On vérifie qu'il appelle l'API et porte l'attribution.\n");
        return md.toString();
    }

    static String percent(int part, int whole) {
        return whole == 0 ? "—" : String.format(Locale.ROOT, "%.1f %%", 100.0 * part / whole).replace('.', ',');
    }
}
