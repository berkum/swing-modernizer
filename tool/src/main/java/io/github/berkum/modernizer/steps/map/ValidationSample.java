package io.github.berkum.modernizer.steps.map;

import io.github.berkum.modernizer.steps.analyze.facts.MethodFact;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * A sample of the classification for a person to check by reading the code: stratified by category,
 * and drawn by hashing the method ids, so the same sources give the same sample.
 */
public final class ValidationSample {

    /** How many methods of each category are drawn. */
    public static final Map<Category, Integer> PER_CATEGORY = new EnumMap<>(Map.of(
        Category.DOMAIN, 10,
        Category.MOVABLE, 5,
        Category.MIXED, 10,
        Category.DELEGATING, 5,
        Category.UI, 5));

    /** One method to check. */
    public record Entry(Category category, String method, String location, String rule) {}

    private ValidationSample() {}

    public static List<Entry> draw(BusinessMap map, List<MethodFact> methods) {
        Map<String, String> ruleOf = new java.util.HashMap<>();
        map.rules().forEach(r -> ruleOf.put(r.method(), r.id()));
        List<Entry> sample = new ArrayList<>();
        for (Category category : Category.values()) {
            methods.stream()
                .filter(m -> map.classification().get(m.id()) == category)
                .sorted(Comparator.comparing((MethodFact m) -> sha256(m.id())).thenComparing(MethodFact::id))
                .limit(PER_CATEGORY.get(category))
                .forEach(m -> sample.add(new Entry(category, m.id(),
                    m.file() + ":" + m.startLine() + "-" + m.endLine(), ruleOf.get(m.id()))));
        }
        return sample;
    }

    public static String markdown(BusinessMap map, List<Entry> sample) {
        StringBuilder md = new StringBuilder("# Échantillon de validation — ").append(map.application()).append("\n\n")
            .append("Méthodes tirées au hasard, de façon reproductible, dans chaque catégorie. Lire le code de chacune, puis noter :\n")
            .append("- si la catégorie est juste ;\n")
            .append("- pour une règle, si son degré d'enchevêtrement et sa description sont justes.\n\n")
            .append("| # | Catégorie | Méthode | Emplacement | Règle | Catégorie juste ? | Enchevêtrement juste ? | Description utile ? | Remarque |\n")
            .append("|---:|---|---|---|---|---|---|---|---|\n");
        int n = 0;
        for (Entry entry : sample) {
            md.append("| ").append(++n).append(" | ").append(entry.category().label())
                .append(" | `").append(InventoryWriter.cell(entry.method())).append("` | ")
                .append(entry.location()).append(" | ").append(entry.rule() == null ? "" : entry.rule())
                .append(" |  |  |  |  |\n");
        }
        return md.toString();
    }

    static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every Java platform", e);
        }
    }
}
