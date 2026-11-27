package io.github.berkum.modernizer.steps.map;

import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.config.ProjectConfig.Domain;
import io.github.berkum.modernizer.steps.analyze.Glob;
import io.github.berkum.modernizer.steps.analyze.facts.AnalysisFacts;
import io.github.berkum.modernizer.steps.analyze.facts.MethodFact;
import io.github.berkum.modernizer.steps.analyze.facts.TypeFact;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Step 2, deterministic: classifies every method from the facts of the analysis and lists the
 * business rules. The rules of classification:
 * <ul>
 *   <li>a method that neither refers to the interface nor lives in an interface class is
 *       {@link Category#DOMAIN};</li>
 *   <li>a method of an interface class that does not refer to the interface is
 *       {@link Category#MOVABLE} if it holds logic;</li>
 *   <li>a method that refers to the interface is {@link Category#MIXED} if it holds logic of its own,
 *       {@link Category#DELEGATING} if it only calls business methods, {@link Category#UI} otherwise.</li>
 * </ul>
 * A rule is a method with business logic of its own: decisions or computations on values that do
 * not come from the interface, validations, or data access.
 */
public final class Mapper {

    public static final String OTHER_DOMAIN = "other";
    /** Name Spoon gives to constructors. */
    static final String CONSTRUCTOR = "<init>";
    public static final String DESCRIBED_BY_JAVADOC = "javadoc";
    public static final String DESCRIBED_BY_NAME = "name";
    static final int MAX_CALLS = 10;

    private final ProjectConfig config;
    private final Map<String, List<Glob>> domainGlobs = new LinkedHashMap<>();

    public Mapper(ProjectConfig config) {
        this.config = config;
        for (Domain domain : config.domains()) {
            domainGlobs.put(domain.name(), domain.packages().stream()
                .map(p -> new Glob(p.replace('.', '/')))
                .toList());
        }
    }

    public BusinessMap map(AnalysisFacts facts) {
        Map<String, MethodFact> methods = facts.methods().stream()
            .collect(Collectors.toMap(MethodFact::id, Function.identity(), (a, b) -> a, TreeMap::new));
        Map<String, Boolean> uiTypes = facts.types().stream()
            .collect(Collectors.toMap(TypeFact::name, TypeFact::ui, (a, b) -> a));
        Map<String, Integer> callers = new HashMap<>();
        methods.values().forEach(m -> m.calls().forEach(c -> callers.merge(c, 1, Integer::sum)));

        Map<String, Category> classification = new TreeMap<>();
        for (MethodFact method : methods.values()) {
            classification.put(method.id(), classify(method, methods, uiTypes));
        }

        Map<String, List<MethodFact>> ruleMethodsPerDomain = new LinkedHashMap<>();
        domainGlobs.keySet().forEach(name -> ruleMethodsPerDomain.put(name, new ArrayList<>()));
        ruleMethodsPerDomain.put(OTHER_DOMAIN, new ArrayList<>());
        for (MethodFact method : methods.values()) {
            if (isRule(method, classification.get(method.id()))) {
                ruleMethodsPerDomain.get(domainOf(method.type())).add(method);
            }
        }

        List<Rule> rules = new ArrayList<>();
        List<BusinessMap.DomainSummary> domains = new ArrayList<>();
        ruleMethodsPerDomain.forEach((domain, inDomain) -> {
            int number = 0;
            int mixed = 0;
            for (MethodFact method : inDomain) {
                Category category = classification.get(method.id());
                rules.add(rule(String.format("%s-%04d", domain, ++number), domain, method, category,
                    entanglement(method, category, methods), callers.getOrDefault(method.id(), 0)));
                mixed += category == Category.MIXED ? 1 : 0;
            }
            domains.add(new BusinessMap.DomainSummary(domain, isPriority(domain), inDomain.size(), mixed));
        });

        return new BusinessMap(config.name(), config.license().spdx(), config.license().attribution(),
            summary(classification, rules, methods, uiTypes), domains, rules, classification);
    }

    static Category classify(MethodFact method, Map<String, MethodFact> methods, Map<String, Boolean> uiTypes) {
        boolean inUiType = uiTypes.getOrDefault(method.type(), false);
        boolean callsBusiness = method.calls().stream()
            .map(methods::get)
            .anyMatch(callee -> callee != null && !callee.usesUi() && !uiTypes.getOrDefault(callee.type(), false));
        if (!method.usesUi() && !inUiType) {
            return Category.DOMAIN;
        }
        if (method.hasLogic()) {
            return method.usesUi() ? Category.MIXED : Category.MOVABLE;
        }
        return callsBusiness ? Category.DELEGATING : Category.UI;
    }

    /** Methods that serve the code itself, not the business: never rules, whatever their logic. */
    static final java.util.regex.Pattern TECHNICAL = java.util.regex.Pattern.compile(
        "toString|hashCode|equals|clone|finalize|dump\\w*|debug\\w*");

    static boolean isRule(MethodFact method, Category category) {
        return method.hasLogic() && category != Category.UI && category != Category.DELEGATING
            && !TECHNICAL.matcher(method.name()).matches();
    }

    static Entanglement entanglement(MethodFact method, Category category, Map<String, MethodFact> methods) {
        return switch (category) {
            case MIXED -> method.listenerCallback() ? Entanglement.LISTENER : Entanglement.DIRECT;
            case MOVABLE -> Entanglement.INDIRECT;
            default -> method.calls().stream().map(methods::get).anyMatch(c -> c != null && c.usesUi())
                ? Entanglement.INDIRECT : Entanglement.NONE;
        };
    }

    String domainOf(String typeName) {
        String path = typeName.replace('.', '/');
        return domainGlobs.entrySet().stream()
            .filter(entry -> entry.getValue().stream().anyMatch(glob -> glob.matches(path)))
            .map(Map.Entry::getKey)
            .findFirst()
            .orElse(OTHER_DOMAIN);
    }

    private boolean isPriority(String domain) {
        return config.domains().stream().anyMatch(d -> d.name().equals(domain) && d.priority());
    }

    private static Rule rule(String id, String domain, MethodFact method, Category category,
                             Entanglement entanglement, int callers) {
        boolean javadoc = method.summary() != null;
        List<String> dataAccess = new ArrayList<>();
        if (method.jdbc()) {
            dataAccess.add("jdbc");
        }
        if (!method.sql().isEmpty()) {
            dataAccess.add("sql");
        }
        if (method.fileAccess()) {
            dataAccess.add("files");
        }
        return new Rule(id, domain, method.id(),
            method.file() + ":" + method.startLine() + "-" + method.endLine(),
            javadoc ? method.summary() : describe(method),
            javadoc ? DESCRIBED_BY_JAVADOC : DESCRIBED_BY_NAME,
            category, entanglement, method.decisions(), method.arithmetic(), method.conditions(),
            method.thrown(), method.tables(), dataAccess,
            method.calls().stream().limit(MAX_CALLS).toList(), callers);
    }

    /** {@code calcStartAndFinish} of {@code TaskSchedule} → "calc start and finish (TaskSchedule)". */
    static String describe(MethodFact method) {
        String words = method.name()
            .replaceAll("([a-z0-9])([A-Z])", "$1 $2")
            .replaceAll("([A-Z]+)([A-Z][a-z])", "$1 $2")
            .replace('_', ' ')
            .toLowerCase(Locale.ROOT);
        String type = method.type().substring(method.type().lastIndexOf('.') + 1);
        if (method.enclosingMethod() != null) {
            // Outer$3 → Outer: the anonymous class is found through the method that declares it
            String outer = type.contains("$") ? type.substring(0, type.indexOf('$')) : type;
            String where = CONSTRUCTOR.equals(method.enclosingMethod()) ? "le constructeur" : method.enclosingMethod();
            return words + ", dans " + where + " (" + outer + ")";
        }
        return words + " (" + type + ")";
    }

    private static BusinessMap.Summary summary(Map<String, Category> classification, List<Rule> rules,
                                               Map<String, MethodFact> methods, Map<String, Boolean> uiTypes) {
        Map<Category, Integer> perCategory = new EnumMap<>(Category.class);
        for (Category category : Category.values()) {
            perCategory.put(category, 0);
        }
        classification.values().forEach(c -> perCategory.merge(c, 1, Integer::sum));
        Map<Entanglement, Integer> perEntanglement = new EnumMap<>(Entanglement.class);
        for (Entanglement entanglement : Entanglement.values()) {
            perEntanglement.put(entanglement, 0);
        }
        rules.forEach(r -> perEntanglement.merge(r.entanglement(), 1, Integer::sum));
        int interwoven = perEntanglement.get(Entanglement.DIRECT) + perEntanglement.get(Entanglement.LISTENER);
        int extractable = (int) rules.stream().filter(r -> r.category().extractableWithoutJudgement()).count();
        List<MethodFact> uiTouching = methods.values().stream()
            .filter(m -> m.usesUi() || uiTypes.getOrDefault(m.type(), false))
            .toList();
        int separable = (int) uiTouching.stream()
            .filter(m -> classification.get(m.id()).extractableWithoutJudgement())
            .count();
        return new BusinessMap.Summary(classification.size(), perCategory, rules.size(), perEntanglement,
            interwoven, extractable, uiTouching.size(), separable);
    }
}
