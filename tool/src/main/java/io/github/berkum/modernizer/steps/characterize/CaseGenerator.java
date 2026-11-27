package io.github.berkum.modernizer.steps.characterize;

import io.github.berkum.modernizer.steps.analyze.facts.AnalysisFacts;
import io.github.berkum.modernizer.steps.analyze.facts.MethodFact;
import io.github.berkum.modernizer.steps.analyze.facts.TypeFact;
import io.github.berkum.modernizer.steps.map.BusinessMap;
import io.github.berkum.modernizer.steps.map.Category;
import io.github.berkum.modernizer.steps.map.Rule;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Generates the cases of the rules that can run on their own, deterministically: a rule method that
 * is static or belongs to a class with a constructor without parameter, whose parameters take
 * simple values, and that reaches neither the data nor the interface. Each value of each parameter
 * appears in at least one case.
 */
public final class CaseGenerator {

    public static final String SKIP_DATA = "reaches stored data (JDBC, SQL, files): run it through a scenario";
    public static final String SKIP_INTERFACE = "belongs to an interface class";
    public static final String SKIP_CONSTRUCTOR = "its class has no constructor without parameter";
    public static final String SKIP_PARAMETERS = "a parameter takes no value the generator can build";

    static final Map<String, List<Object>> VALUES = new HashMap<>();

    static {
        List<Object> ints = List.of(0L, 1L, -1L, 7L, 100L);
        List<Object> smalls = List.of(0L, 1L, -1L);
        List<Object> longs = List.of(0L, 1L, -1L, 3_600_000L, 86_400_000L);
        List<Object> decimals = List.of(0.0, 1.0, -1.0, 0.5, 100.0);
        VALUES.put("int", ints);
        VALUES.put("short", smalls);
        VALUES.put("byte", smalls);
        VALUES.put("long", longs);
        VALUES.put("double", decimals);
        VALUES.put("float", decimals);
        VALUES.put("boolean", List.of(true, false));
        VALUES.put("char", List.of("a", "0"));
        VALUES.put("java.lang.String", Arrays.asList("", "a", "Test 1", null));
        VALUES.put("java.lang.Integer", withNull(ints));
        VALUES.put("java.lang.Short", withNull(smalls));
        VALUES.put("java.lang.Byte", withNull(smalls));
        VALUES.put("java.lang.Long", withNull(longs));
        VALUES.put("java.lang.Double", withNull(decimals));
        VALUES.put("java.lang.Float", withNull(decimals));
        VALUES.put("java.lang.Boolean", withNull(List.of(true, false)));
        VALUES.put("java.lang.Character", withNull(List.of("a", "0")));
    }

    private static List<Object> withNull(List<Object> values) {
        List<Object> withNull = new ArrayList<>(values);
        withNull.add(null);
        return withNull;
    }

    /** A rule left without generated cases, and why. */
    public record Skipped(String rule, String method, String reason) {}

    /** The cases, and the rules that got none. */
    public record Generated(List<CharacterizationCase> cases, List<Skipped> skipped) {}

    private final int maxCasesPerMethod;

    public CaseGenerator(int maxCasesPerMethod) {
        this.maxCasesPerMethod = maxCasesPerMethod;
    }

    public Generated generate(AnalysisFacts facts, BusinessMap map) {
        Map<String, MethodFact> methods = facts.methods().stream()
            .collect(Collectors.toMap(MethodFact::id, Function.identity(), (a, b) -> a));
        Map<String, TypeFact> types = facts.types().stream()
            .collect(Collectors.toMap(TypeFact::name, Function.identity(), (a, b) -> a));
        List<CharacterizationCase> cases = new ArrayList<>();
        List<Skipped> skipped = new ArrayList<>();
        for (Rule rule : map.rules()) {
            MethodFact method = methods.get(rule.method());
            String reason = reasonToSkip(rule, method, types);
            if (reason != null) {
                skipped.add(new Skipped(rule.id(), rule.method(), reason));
                continue;
            }
            List<List<Object>> values = method.parameterTypes().stream().map(t -> valuesOf(t, types)).toList();
            if (values.stream().anyMatch(List::isEmpty)) {
                skipped.add(new Skipped(rule.id(), rule.method(), SKIP_PARAMETERS));
                continue;
            }
            cases.addAll(casesOf(rule, method, values));
        }
        return new Generated(cases, skipped);
    }

    static String reasonToSkip(Rule rule, MethodFact method, Map<String, TypeFact> types) {
        if (method.jdbc() || !method.sql().isEmpty() || method.fileAccess()) {
            return SKIP_DATA;
        }
        TypeFact type = types.get(method.type());
        if (rule.category() != Category.DOMAIN || type == null || type.ui()) {
            return SKIP_INTERFACE;
        }
        if (!method.staticMethod() && !type.instantiable()) {
            return SKIP_CONSTRUCTOR;
        }
        return null;
    }

    /** The values a parameter of the given type takes; empty when none can be built. */
    static List<Object> valuesOf(String type, Map<String, TypeFact> types) {
        if (VALUES.containsKey(type)) {
            return VALUES.get(type);
        }
        if (type.endsWith("[]")) {
            List<Object> elements = valuesOf(type.substring(0, type.length() - 2), types).stream()
                .filter(v -> v != null).toList();
            if (elements.isEmpty()) {
                return Arrays.asList(List.of(), null);
            }
            return Arrays.asList(List.of(), elements.subList(0, Math.min(2, elements.size())), null);
        }
        TypeFact application = types.get(type);
        if (application != null && application.instantiable() && !application.ui()) {
            Map<String, Object> created = new LinkedHashMap<>();
            created.put("new", type);
            return Arrays.asList(created, null);
        }
        if (application != null || type.startsWith("java.")) {
            // An interface, an abstract class, a class of the platform: only null can be built
            return Arrays.asList((Object) null);
        }
        return List.of();
    }

    private List<CharacterizationCase> casesOf(Rule rule, MethodFact method, List<List<Object>> values) {
        int count = values.isEmpty() ? 1
            : Math.min(maxCasesPerMethod, values.stream().mapToInt(List::size).max().orElse(1));
        List<CharacterizationCase> cases = new ArrayList<>();
        for (int k = 0; k < count; k++) {
            List<Object> args = new ArrayList<>();
            for (int i = 0; i < values.size(); i++) {
                List<Object> candidates = values.get(i);
                args.add(candidates.get((k + i) % candidates.size()));
            }
            cases.add(new CharacterizationCase(rule.id() + "#" + (k + 1), rule.id(), method.type(), method.name(),
                method.parameterTypes(), args));
        }
        return cases;
    }
}
