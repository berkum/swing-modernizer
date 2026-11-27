package io.github.berkum.modernizer.steps.map;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Writes {@code inventaire-regles.md}: the inventory of business rules for people. Holds no date,
 * so that unchanged sources give an identical file.
 */
public final class InventoryWriter {

    static final int MAX_LISTED = 3;

    private InventoryWriter() {}

    public static String markdown(BusinessMap map) {
        StringBuilder md = new StringBuilder();
        BusinessMap.Summary s = map.summary();
        md.append("# Inventaire des règles d'affaires — ").append(map.application()).append("\n\n");
        md.append("> Produit par `modernize map` à partir du code de ").append(map.application())
            .append(", distribué sous licence ").append(map.license()).append(".");
        if (map.attribution() != null && !map.attribution().isBlank()) {
            md.append("  \n> ").append(map.attribution().strip());
        }
        md.append("\n\n## Résumé\n\n");
        md.append(String.format(Locale.ROOT, "**%d règles, dont %d mêlées à l'interface** (%s), sur %d méthodes analysées.%n%n",
            s.rules(), s.rulesInterwovenWithUi(), percent(s.rulesInterwovenWithUi(), s.rules()), s.methods()));

        md.append("| Degré d'enchevêtrement | Règles |\n|---|---:|\n");
        for (Entanglement e : Entanglement.values()) {
            md.append("| ").append(e.level()).append(" — ").append(e.label()).append(" | ")
                .append(s.rulesPerEntanglement().get(e)).append(" |\n");
        }

        md.append("\n## Ce que le mode sans IA peut extraire\n\n");
        md.append(String.format(Locale.ROOT,
            "- Règles extractibles sans démêlage : **%d sur %d** (%s). Les autres mêlent logique et interface dans la même méthode.%n",
            s.rulesExtractable(), s.rules(), percent(s.rulesExtractable(), s.rules())));
        md.append(String.format(Locale.ROOT,
            "- Méthodes du code d'interface séparables sans jugement : **%d sur %d** (%s).%n%n",
            s.uiTouchingSeparable(), s.uiTouchingMethods(), percent(s.uiTouchingSeparable(), s.uiTouchingMethods())));
        md.append("| Catégorie | Méthodes | Ce qu'elle devient |\n|---|---:|---|\n");
        for (Category c : Category.values()) {
            md.append("| ").append(c.label()).append(" | ").append(s.perCategory().get(c)).append(" | ")
                .append(fate(c)).append(" |\n");
        }

        md.append("\n## Règles par domaine\n\n| Domaine | Prioritaire | Règles | Mêlées à l'interface |\n|---|---|---:|---:|\n");
        for (BusinessMap.DomainSummary d : map.domains()) {
            md.append("| [").append(d.name()).append("](#").append(d.name()).append(") | ")
                .append(d.priority() ? "oui" : "") .append(" | ").append(d.rules()).append(" | ")
                .append(d.mixed()).append(" |\n");
        }

        for (BusinessMap.DomainSummary d : map.domains()) {
            md.append("\n## ").append(d.name()).append("\n\n");
            List<Rule> rules = map.rules().stream().filter(r -> r.domain().equals(d.name())).toList();
            if (rules.isEmpty()) {
                md.append("Aucune règle.\n");
                continue;
            }
            md.append("| Id | Règle | Emplacement | Signaux | Dépendances | Enchevêtrement |\n|---|---|---|---|---|---|\n");
            rules.forEach(rule -> md.append(row(rule)));
        }

        md.append("\n## Méthode\n\n")
            .append("- **Règle** : méthode qui porte de la logique métier en propre. Cela comprend les décisions et les calculs sur des valeurs qui ne viennent pas de l'interface, les validations (exceptions levées) et les accès aux données (JDBC, SQL, fichiers).\n")
            .append("- **Logique d'interface** : une décision ou un calcul est de la logique d'interface s'il lit l'interface (une ligne sélectionnée, une coordonnée de dessin). C'est aussi le cas s'il lit une variable locale qui en est issue.\n")
            .append("- **Description** : première phrase de la Javadoc quand elle existe, sinon le nom de la méthode décomposé en mots. Les conditions citées sont celles du code.\n")
            .append("- **Limites** : l'analyse est statique et locale à chaque méthode. Elle ne suit pas les données d'une méthode à l'autre et ne voit pas le code chargé par réflexion ou par script.\n");
        return md.toString();
    }

    static String fate(Category category) {
        return switch (category) {
            case DOMAIN -> "passe tel quel dans le back-end";
            case MOVABLE -> "sort de sa classe d'interface vers le back-end";
            case DELEGATING -> "devient un appel à l'API";
            case UI -> "réécrite dans le front-end";
            case MIXED -> "à démêler : IA ou travail manuel";
        };
    }

    private static String row(Rule rule) {
        String method = rule.method();
        String shortMethod = method.substring(method.lastIndexOf('.', method.indexOf('#')) + 1, method.indexOf('('));
        return "| " + rule.id()
            + " | " + cell(rule.description())
            + " | `" + cell(shortMethod.replace('#', '.')) + "`<br>" + cell(rule.location())
            + " | " + cell(signals(rule))
            + " | " + cell(dependencies(rule))
            + " | " + rule.entanglement().level() + " — " + rule.entanglement().label() + " (" + rule.category().label() + ")"
            + " |\n";
    }

    static String signals(Rule rule) {
        StringBuilder text = new StringBuilder();
        append(text, rule.decisions() > 0, rule.decisions() + (rule.decisions() > 1 ? " décisions" : " décision"));
        append(text, rule.computations() > 0, rule.computations() + (rule.computations() > 1 ? " calculs" : " calcul"));
        append(text, !rule.validations().isEmpty(), "lève " + String.join(" ; ", rule.validations().stream().limit(MAX_LISTED).toList()));
        append(text, !rule.dataAccess().isEmpty(), "données : " + String.join(", ", rule.dataAccess()));
        if (!rule.conditions().isEmpty()) {
            text.append("<br>si ").append(rule.conditions().stream().limit(MAX_LISTED)
                .map(c -> "`" + c + "`").collect(Collectors.joining(", ")));
        }
        return text.toString();
    }

    static String dependencies(Rule rule) {
        StringBuilder text = new StringBuilder();
        append(text, !rule.tables().isEmpty(), "tables : " + String.join(", ", rule.tables()));
        append(text, !rule.calls().isEmpty(), "appelle " + rule.calls().stream().limit(MAX_LISTED)
            .map(InventoryWriter::shortName).collect(Collectors.joining(", "))
            + (rule.calls().size() > MAX_LISTED ? "…" : ""));
        append(text, rule.callers() > 0, rule.callers() + (rule.callers() > 1 ? " appelants" : " appelant"));
        return text.toString();
    }

    private static void append(StringBuilder text, boolean condition, String part) {
        if (condition) {
            if (!text.isEmpty()) {
                text.append(" · ");
            }
            text.append(part);
        }
    }

    static String shortName(String methodId) {
        String type = methodId.substring(0, methodId.indexOf('#'));
        String name = methodId.substring(methodId.indexOf('#') + 1, methodId.indexOf('('));
        return type.substring(type.lastIndexOf('.') + 1) + "." + name;
    }

    static String cell(String text) {
        return text == null ? "" : text.replace("|", "\\|").replace("\n", " ");
    }

    static String percent(int part, int whole) {
        return whole == 0 ? "—" : String.format(Locale.ROOT, "%.1f %%", 100.0 * part / whole).replace('.', ',');
    }
}
