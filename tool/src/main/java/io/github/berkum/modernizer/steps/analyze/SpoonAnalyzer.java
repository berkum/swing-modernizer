package io.github.berkum.modernizer.steps.analyze;

import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.metrics.StepCounters;
import io.github.berkum.modernizer.steps.analyze.facts.AnalysisFacts;
import io.github.berkum.modernizer.steps.analyze.facts.MethodFact;
import io.github.berkum.modernizer.steps.analyze.facts.TypeFact;
import spoon.Launcher;
import spoon.compiler.Environment;
import spoon.reflect.CtModel;
import spoon.reflect.code.BinaryOperatorKind;
import spoon.reflect.code.CtAssignment;
import spoon.reflect.code.CtBinaryOperator;
import spoon.reflect.code.CtCase;
import spoon.reflect.code.CtConditional;
import spoon.reflect.code.CtConstructorCall;
import spoon.reflect.code.CtDo;
import spoon.reflect.code.CtExpression;
import spoon.reflect.code.CtFor;
import spoon.reflect.code.CtIf;
import spoon.reflect.code.CtInvocation;
import spoon.reflect.code.CtLiteral;
import spoon.reflect.code.CtLocalVariable;
import spoon.reflect.code.CtOperatorAssignment;
import spoon.reflect.code.CtStatement;
import spoon.reflect.code.CtSwitch;
import spoon.reflect.code.CtThrow;
import spoon.reflect.code.CtUnaryOperator;
import spoon.reflect.code.CtVariableAccess;
import spoon.reflect.code.CtVariableWrite;
import spoon.reflect.code.CtWhile;
import spoon.reflect.code.UnaryOperatorKind;
import spoon.reflect.cu.SourcePosition;
import spoon.reflect.declaration.CtAnnotationType;
import spoon.reflect.declaration.CtElement;
import spoon.reflect.declaration.CtEnum;
import spoon.reflect.declaration.CtExecutable;
import spoon.reflect.declaration.CtInterface;
import spoon.reflect.declaration.CtMethod;
import spoon.reflect.declaration.CtRecord;
import spoon.reflect.declaration.CtType;
import spoon.reflect.declaration.CtTypeParameter;
import spoon.reflect.reference.CtArrayTypeReference;
import spoon.reflect.reference.CtExecutableReference;
import spoon.reflect.reference.CtLocalVariableReference;
import spoon.reflect.reference.CtTypeReference;
import spoon.reflect.visitor.filter.TypeFilter;

import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Step 1: builds a typed model of the application's sources with Spoon and records, per method,
 * the facts the mapping step classifies. Deterministic: the same sources give the same facts.
 * <p>What separates business logic from interface logic:
 * <ul>
 *   <li>a decision or a computation that reads the interface's state (a selected row, a width, a
 *       drawing coordinate, an event), directly or through a local variable assigned from it, is
 *       interface logic;</li>
 *   <li>a value the user typed or chose ({@code getText()}, {@code getValue()},
 *       {@code getSelectedItem()}, {@code isSelected()}...) is an input: decisions and computations
 *       on it are business logic;</li>
 *   <li>in interface code, a decision is business logic only if it involves the domain (a type of a
 *       business domain of the configuration) or an input, and what it controls calls the domain,
 *       reaches the data or computes; a computation, only if it involves the domain or an input;
 *       elsewhere, every decision and computation is;</li>
 *   <li>a comparison with {@code null} alone is a guard, not a decision.</li>
 * </ul>
 * <p>The tool never runs the analysed code: Spoon's class loader only sees the JDK.
 */
public final class SpoonAnalyzer {

    /** Toolkits that are always interface code; the configuration adds others. */
    public static final List<String> DEFAULT_UI_PACKAGES = List.of("javax.swing", "java.awt", "javafx");

    /** Methods of interface components that return what the user typed or chose. */
    public static final Set<String> INPUT_READS = Set.of(
        "getText", "getValue", "getSelectedItem", "getSelectedValue", "getSelectedValuesList",
        "getSelectedObjects", "getPassword", "getDate", "isSelected", "getSelectedIndex");

    static final Set<String> MODEL_TYPES = Set.of(
        "javax.swing.table.TableModel", "javax.swing.ListModel", "javax.swing.tree.TreeModel",
        "javax.swing.ComboBoxModel", "javax.swing.text.Document");

    /** Types that read or write files (a {@code java.io.File} alone is only a name). */
    static final Set<String> FILE_TYPES = Set.of(
        "java.io.FileInputStream", "java.io.FileOutputStream", "java.io.FileReader", "java.io.FileWriter",
        "java.io.RandomAccessFile", "java.nio.file.Files");

    static final Pattern SQL = Pattern.compile(
        "(?is)^\\s*(select\\s.+\\sfrom\\s|insert\\s+into\\s|update\\s+\\S+\\s+set\\s|delete\\s+from\\s"
            + "|create\\s+(table|index|view)\\s|alter\\s+table\\s|drop\\s+table\\s).*");
    static final Pattern TABLE = Pattern.compile(
        "(?i)\\b(?:from|join|into|update|table)\\s+([A-Za-z_][A-Za-z0-9_.]*)");
    static final Pattern LISTENER_REGISTRATION = Pattern.compile("add\\w*Listener");

    static final int MAX_CONDITIONS = 5;
    static final int MAX_TEXT = 160;

    private final ProjectConfig config;
    private final List<String> uiPackages;
    private final List<Glob> uiApplicationPackages;
    /** Where the business lives, from the domains of the configuration; empty: any non-interface type. */
    private final List<Glob> domainPackages;
    private final Map<String, CtType<?>> applicationTypes = new HashMap<>();
    private final Map<String, Boolean> uiTypeCache = new HashMap<>();
    private final Map<String, Boolean> toolkitTypeCache = new HashMap<>();
    private int unresolvedCalls;
    /** Local variables of the method being analysed, by what their value comes from. */
    private Set<CtLocalVariable<?>> uiLocals = identitySet();
    private Set<CtLocalVariable<?>> inputLocals = identitySet();

    public SpoonAnalyzer(ProjectConfig config) {
        this.config = config;
        this.uiPackages = Stream.concat(DEFAULT_UI_PACKAGES.stream(), config.analysis().uiPackages().stream())
            .distinct().sorted().toList();
        this.uiApplicationPackages = config.analysis().uiApplicationPackages().stream()
            .map(p -> new Glob(p.replace('.', '/'))).toList();
        this.domainPackages = config.domains().stream().flatMap(d -> d.packages().stream())
            .map(p -> new Glob(p.replace('.', '/'))).toList();
    }

    public AnalysisFacts analyze(List<Path> applicationFiles, StepCounters counters) {
        CtModel model = buildModel(config, applicationFiles);
        List<CtType<?>> types = model.getElements(new TypeFilter<CtType<?>>(CtType.class)).stream()
            .filter(type -> !(type instanceof CtTypeParameter))
            .filter(type -> type.getQualifiedName() != null)
            .toList();
        for (CtType<?> type : types) {
            applicationTypes.putIfAbsent(type.getQualifiedName(), type);
        }

        Map<String, MethodFact> methods = new LinkedHashMap<>();
        for (CtMethod<?> method : model.getElements(new TypeFilter<CtMethod<?>>(CtMethod.class))) {
            // Implicit methods (the accessors of a record, those of an enum) are not in the source
            if (method.getBody() != null && method.getDeclaringType() != null && !method.isImplicit()) {
                MethodFact fact = method(method);
                methods.putIfAbsent(fact.id(), fact);
            }
        }
        List<MethodFact> sortedMethods = methods.values().stream().sorted(Comparator.comparing(MethodFact::id)).toList();
        Map<String, Long> methodsPerType = new HashMap<>();
        sortedMethods.forEach(m -> methodsPerType.merge(m.type(), 1L, Long::sum));
        List<TypeFact> typeFacts = applicationTypes.values().stream()
            .map(type -> type(type, methodsPerType.getOrDefault(type.getQualifiedName(), 0L).intValue()))
            .sorted(Comparator.comparing(TypeFact::name))
            .toList();

        counters.count("types-analysed", typeFacts.size());
        counters.count("methods-analysed", sortedMethods.size());
        return new AnalysisFacts(config.analysis().sourceLevel(), uiPackages,
            summary(typeFacts, sortedMethods), typeFacts, sortedMethods);
    }

    /** The typed model of the given sources, read with the language level, encoding and libraries of the configuration. */
    public static CtModel buildModel(ProjectConfig config, List<Path> files) {
        Launcher launcher = new Launcher();
        files.forEach(file -> launcher.addInputResource(file.toString()));
        Environment environment = launcher.getEnvironment();
        environment.setNoClasspath(true);
        environment.setComplianceLevel(config.analysis().sourceLevel());
        environment.setEncoding(Charset.forName(config.analysis().encoding()));
        environment.setCommentEnabled(true);
        environment.setIgnoreDuplicateDeclarations(true);
        environment.setShouldCompile(false);
        environment.setLevel("OFF");
        List<Path> classpath = ClasspathResolver.resolve(config.baseDir(), config.classpath());
        environment.setSourceClasspath(classpath.stream().map(Path::toString).toArray(String[]::new));
        // The parser reads the libraries of the application from the classpath above, but Spoon must
        // never load one of their classes: that would run the application's code inside the tool.
        // Its class loader only sees the JDK.
        environment.setInputClassLoader(ClassLoader.getPlatformClassLoader());
        return launcher.buildModel();
    }

    // --- interface and domain types --------------------------------------------------------

    /**
     * Whether a reference designates interface code:
     * <ul>
     *   <li>a toolkit type, or a type that extends or implements one ({@link #isToolkit});</li>
     *   <li>a type of the application in a package the configuration declares as interface code;</li>
     *   <li>a type whose superclass is interface code.</li>
     * </ul>
     * Implementing an application interface of such a package is not enough: domain classes often
     * implement small display contracts (indicators, labels) without being interface code.
     */
    boolean isUi(CtTypeReference<?> reference) {
        String name = nameOf(reference);
        if (name == null) {
            return reference instanceof CtArrayTypeReference<?> array && isUi(array.getComponentType());
        }
        Boolean cached = uiTypeCache.get(name);
        if (cached != null) {
            return cached;
        }
        uiTypeCache.put(name, false); // guards against cycles while the answer is computed
        boolean ui = isToolkit(reference) || inUiApplicationPackage(name) || isUi(superclassOf(reference))
            || declaredInUiType(name);
        uiTypeCache.put(name, ui);
        return ui;
    }

    /** An anonymous or local class is part of the class that declares it. */
    private boolean declaredInUiType(String qualifiedName) {
        CtType<?> declaration = applicationTypes.get(qualifiedName);
        if (declaration == null || !(declaration.isAnonymous() || declaration.isLocalType())) {
            return false;
        }
        CtType<?> enclosing = declaration.getParent(CtType.class);
        return enclosing != null && isUi(enclosing.getReference());
    }

    /** A type of an interface toolkit, or one that extends or implements one, directly or not. */
    boolean isToolkit(CtTypeReference<?> reference) {
        String name = nameOf(reference);
        if (name == null) {
            return reference instanceof CtArrayTypeReference<?> array && isToolkit(array.getComponentType());
        }
        Boolean cached = toolkitTypeCache.get(name);
        if (cached != null) {
            return cached;
        }
        toolkitTypeCache.put(name, false);
        boolean toolkit = uiPackages.stream().anyMatch(p -> name.startsWith(p + "."))
            || isToolkit(superclassOf(reference)) || interfacesOf(reference).stream().anyMatch(this::isToolkit);
        toolkitTypeCache.put(name, toolkit);
        return toolkit;
    }

    private static String nameOf(CtTypeReference<?> reference) {
        if (reference == null || reference instanceof CtArrayTypeReference<?> || reference.isPrimitive()) {
            return null;
        }
        return reference.getQualifiedName();
    }

    private CtTypeReference<?> superclassOf(CtTypeReference<?> reference) {
        CtType<?> declaration = applicationTypes.get(reference.getQualifiedName());
        if (declaration != null) {
            return declaration.getSuperclass();
        }
        if (!isJdk(reference.getQualifiedName())) {
            return null;
        }
        try {
            return reference.getSuperclass();
        } catch (RuntimeException unresolvable) {
            return null;
        }
    }

    private Set<CtTypeReference<?>> interfacesOf(CtTypeReference<?> reference) {
        CtType<?> declaration = applicationTypes.get(reference.getQualifiedName());
        if (declaration != null) {
            return declaration.getSuperInterfaces();
        }
        if (!isJdk(reference.getQualifiedName())) {
            return Set.of();
        }
        try {
            return reference.getSuperInterfaces();
        } catch (RuntimeException unresolvable) {
            return Set.of();
        }
    }

    /**
     * A business type: a type of the application that is not interface code and belongs to one of
     * the domains of the configuration (any such type when the configuration declares no domain).
     * Utility and configuration classes ({@code Environment}, {@code Settings}...) are not.
     */
    boolean isDomain(CtTypeReference<?> reference) {
        if (reference instanceof CtArrayTypeReference<?> array) {
            return isDomain(array.getComponentType());
        }
        if (reference == null || reference.getQualifiedName() == null
            || !applicationTypes.containsKey(reference.getQualifiedName()) || isUi(reference)) {
            return false;
        }
        String path = reference.getQualifiedName().replace('.', '/');
        return domainPackages.isEmpty() || domainPackages.stream().anyMatch(g -> g.matches(path));
    }

    /**
     * The supertypes of a library type are only looked up for the JDK. Spoon reads them by
     * reflection, which loads the class: for a library of the application, that would run its static
     * initializers inside the tool. Library types count as interface code through their package.
     */
    static boolean isJdk(String qualifiedName) {
        return qualifiedName.startsWith("java.") || qualifiedName.startsWith("javax.");
    }

    private boolean inUiApplicationPackage(String qualifiedName) {
        String path = qualifiedName.replace('.', '/');
        return applicationTypes.containsKey(qualifiedName) && uiApplicationPackages.stream().anyMatch(g -> g.matches(path));
    }

    private boolean isModel(CtType<?> type) {
        return isSubtypeOfAny(type.getReference(), MODEL_TYPES, 0);
    }

    private boolean isSubtypeOfAny(CtTypeReference<?> reference, Set<String> names, int depth) {
        if (reference == null || depth > 20) {
            return false;
        }
        if (names.contains(reference.getQualifiedName())) {
            return true;
        }
        CtType<?> declaration = applicationTypes.get(reference.getQualifiedName());
        if (declaration == null && !isJdk(reference.getQualifiedName())) {
            return false;
        }
        try {
            CtTypeReference<?> superclass = declaration != null ? declaration.getSuperclass() : reference.getSuperclass();
            Set<CtTypeReference<?>> interfaces = declaration != null ? declaration.getSuperInterfaces()
                : reference.getSuperInterfaces();
            return isSubtypeOfAny(superclass, names, depth + 1)
                || interfaces.stream().anyMatch(i -> isSubtypeOfAny(i, names, depth + 1));
        } catch (RuntimeException unresolvable) {
            return false;
        }
    }

    // --- methods ---------------------------------------------------------------------------

    private MethodFact method(CtMethod<?> method) {
        CtType<?> owner = method.getDeclaringType();
        String id = owner.getQualifiedName() + "#" + method.getSignature();
        List<CtTypeReference<?>> references = own(method, method.getElements(new TypeFilter<>(CtTypeReference.class)));
        boolean usesUi = references.stream().anyMatch(this::isInterfaceReference)
            || own(method, method.getElements(new TypeFilter<CtVariableAccess<?>>(CtVariableAccess.class))).stream()
                .anyMatch(access -> isUi(safeType(access)));
        // Interface code: an interface class, or a method outside the domain that uses the interface.
        // A domain class that uses a Swing type (an undo manager, a tree model) keeps the rules of
        // the domain: its logic is business logic, coupled to the toolkit.
        boolean uiContext = isUi(owner.getReference()) || (usesUi && !isDomain(owner.getReference()));
        classifyLocals(method);

        Decisions decisions = decisions(method, uiContext);
        Set<String> calls = new TreeSet<>();
        boolean registersListeners = false;
        int inputReads = 0;
        for (CtInvocation<?> invocation : own(method, method.getElements(new TypeFilter<CtInvocation<?>>(CtInvocation.class)))) {
            CtExecutableReference<?> executable = invocation.getExecutable();
            registersListeners |= LISTENER_REGISTRATION.matcher(executable.getSimpleName()).matches();
            inputReads += isInputRead(invocation) ? 1 : 0;
            calledApplicationMethod(executable).ifPresent(calls::add);
        }

        List<String> sql = new ArrayList<>();
        Set<String> tables = new TreeSet<>();
        for (CtLiteral<?> literal : own(method, method.getElements(new TypeFilter<CtLiteral<?>>(CtLiteral.class)))) {
            if (literal.getValue() instanceof String text && SQL.matcher(text).matches()) {
                sql.add(shorten(text.strip()));
                Matcher table = TABLE.matcher(text);
                while (table.find()) {
                    tables.add(table.group(1).toLowerCase());
                }
            }
        }
        boolean jdbc = references.stream().anyMatch(SpoonAnalyzer::isJdbc);
        boolean fileAccess = references.stream().anyMatch(r -> FILE_TYPES.contains(r.getQualifiedName()));
        boolean listenerCallback = isUi(owner.getReference()) && method.getParameters().size() == 1
            && method.getParameters().getFirst().getType() != null
            && method.getParameters().getFirst().getType().getSimpleName().endsWith("Event");

        SourcePosition position = method.getPosition();
        return new MethodFact(id, owner.getQualifiedName(), method.getSimpleName(), file(position),
            position.isValidPosition() ? position.getLine() : 0,
            position.isValidPosition() ? position.getEndLine() : 0,
            position.isValidPosition() ? position.getSourceEnd() - position.getSourceStart() + 1 : 0,
            summary(method.getDocComment()), method.isStatic(),
            method.getParameters().stream().map(p -> erasure(p.getType())).toList(), erasure(method.getType()),
            enclosingMethod(owner), usesUi, uiContext, listenerCallback, registersListeners, inputReads,
            decisions.business, decisions.ui, arithmetic(method, uiContext), decisions.conditions, thrown(method),
            sql, List.copyOf(tables), jdbc, fileAccess, List.copyOf(calls));
    }

    private Optional<String> calledApplicationMethod(CtExecutableReference<?> executable) {
        CtTypeReference<?> declaringType = executable.getDeclaringType();
        if (declaringType == null) {
            unresolvedCalls++;
            return Optional.empty();
        }
        // Resolved only for the application's own types: for a library type, Spoon would build its
        // declaration by reflection
        if (!applicationTypes.containsKey(declaringType.getQualifiedName())) {
            return Optional.empty();
        }
        CtExecutable<?> declaration;
        try {
            declaration = executable.getExecutableDeclaration();
        } catch (RuntimeException unresolvable) {
            declaration = null;
        }
        if (declaration instanceof CtMethod<?> target && target.getDeclaringType() != null
            && applicationTypes.containsKey(target.getDeclaringType().getQualifiedName())) {
            return Optional.of(target.getDeclaringType().getQualifiedName() + "#" + target.getSignature());
        }
        return Optional.empty();
    }

    /** Decisions on business values, and decisions of the interface, counted apart. */
    private static final class Decisions {
        int business;
        int ui;
        final List<String> conditions = new ArrayList<>();
    }

    private Decisions decisions(CtMethod<?> method, boolean uiContext) {
        Decisions decisions = new Decisions();
        List<CtExpression<?>> conditions = new ArrayList<>();
        own(method, method.getElements(new TypeFilter<CtIf>(CtIf.class))).forEach(e -> conditions.add(e.getCondition()));
        own(method, method.getElements(new TypeFilter<CtConditional<?>>(CtConditional.class))).forEach(e -> conditions.add(e.getCondition()));
        own(method, method.getElements(new TypeFilter<CtWhile>(CtWhile.class))).forEach(e -> conditions.add(e.getLoopingExpression()));
        own(method, method.getElements(new TypeFilter<CtDo>(CtDo.class))).forEach(e -> conditions.add(e.getLoopingExpression()));
        own(method, method.getElements(new TypeFilter<CtFor>(CtFor.class))).forEach(e -> conditions.add(e.getExpression()));
        for (CtCase<?> branch : own(method, method.getElements(new TypeFilter<CtCase<?>>(CtCase.class)))) {
            if (!branch.getCaseExpressions().isEmpty() && branch.getParent() instanceof CtSwitch<?> parent) {
                conditions.add(parent.getSelector());
            }
        }
        for (CtExpression<?> condition : conditions) {
            if (condition == null || isNullCheck(condition)) {
                continue;
            }
            boolean business = !readsUi(condition)
                && (!uiContext || ((readsDomain(condition) || readsInput(condition)) && branchesDoBusiness(condition)));
            if (business) {
                decisions.business++;
                if (decisions.conditions.size() < MAX_CONDITIONS) {
                    decisions.conditions.add(shorten(condition.toString()));
                }
            } else {
                decisions.ui++;
            }
        }
        return decisions;
    }

    /**
     * Whether what a decision controls does something for the business: calls the domain, reaches
     * the data, or computes on business values. A decision of the interface code that only enables
     * a field, changes a label or picks a drawing colour is presentation.
     */
    private boolean branchesDoBusiness(CtExpression<?> condition) {
        CtElement parent = condition.getParent();
        List<CtElement> branches = new ArrayList<>();
        if (parent instanceof CtIf decision) {
            branches.add(decision.getThenStatement());
            branches.add(decision.getElseStatement());
        } else if (parent instanceof CtConditional<?> decision) {
            branches.add(decision.getThenExpression());
            branches.add(decision.getElseExpression());
        } else if (parent instanceof spoon.reflect.code.CtLoop loop) {
            branches.add(loop.getBody());
        } else if (parent instanceof CtSwitch<?> decision) {
            branches.addAll(decision.getCases());
        }
        return branches.stream().anyMatch(branch -> branch != null && doesBusiness(branch));
    }

    /** A JDBC type that does the work (connection, statement, result); declaring an exception is not using JDBC. */
    static boolean isJdbc(CtTypeReference<?> reference) {
        String name = reference.getQualifiedName();
        return name != null && (name.startsWith("java.sql.") || name.startsWith("javax.sql."))
            && !name.endsWith("Exception") && !name.endsWith("Warning");
    }

    private boolean doesBusiness(CtElement element) {
        return element.getElements(new TypeFilter<CtInvocation<?>>(CtInvocation.class)).stream()
                .anyMatch(invocation -> isDomain(invocation.getExecutable().getDeclaringType()))
            || element.getElements(new TypeFilter<CtLiteral<?>>(CtLiteral.class)).stream()
                .anyMatch(literal -> literal.getValue() instanceof String text && SQL.matcher(text).matches())
            || element.getElements(new TypeFilter<CtTypeReference<?>>(CtTypeReference.class)).stream()
                .anyMatch(reference -> isJdbc(reference) || FILE_TYPES.contains(reference.getQualifiedName()));
    }

    /** {@code x == null}, {@code x != null}, and their combinations with {@code &&}, {@code ||}, {@code !}. */
    static boolean isNullCheck(CtExpression<?> expression) {
        if (expression instanceof CtUnaryOperator<?> unary && unary.getKind() == UnaryOperatorKind.NOT) {
            return isNullCheck(unary.getOperand());
        }
        if (expression instanceof CtBinaryOperator<?> binary) {
            return switch (binary.getKind()) {
                case EQ, NE -> isNull(binary.getLeftHandOperand()) || isNull(binary.getRightHandOperand());
                case AND, OR -> isNullCheck(binary.getLeftHandOperand()) && isNullCheck(binary.getRightHandOperand());
                default -> false;
            };
        }
        return false;
    }

    private static boolean isNull(CtExpression<?> expression) {
        return expression instanceof CtLiteral<?> literal && literal.getValue() == null;
    }

    private int arithmetic(CtMethod<?> method, boolean uiContext) {
        int count = 0;
        for (CtBinaryOperator<?> operator : own(method, method.getElements(new TypeFilter<CtBinaryOperator<?>>(CtBinaryOperator.class)))) {
            if (isArithmetic(operator.getKind())
                && !(operator.getKind() == BinaryOperatorKind.PLUS && (isText(operator.getLeftHandOperand()) || isText(operator.getRightHandOperand())))
                && isBusinessComputation(operator, uiContext)) {
                count++;
            }
        }
        for (CtOperatorAssignment<?, ?> assignment : own(method, method.getElements(new TypeFilter<CtOperatorAssignment<?, ?>>(CtOperatorAssignment.class)))) {
            if (isArithmetic(assignment.getKind()) && !isText(assignment.getAssigned())
                && isBusinessComputation(assignment, uiContext)) {
                count++;
            }
        }
        return count;
    }

    /** Not layout or display arithmetic, and, in interface code, on domain values or inputs. */
    private boolean isBusinessComputation(CtElement operation, boolean uiContext) {
        CtStatement statement = operation instanceof CtStatement s ? s : operation.getParent(CtStatement.class);
        if (statement != null && readsUi(statement)) {
            return false;
        }
        return !uiContext || readsDomain(operation) || readsInput(operation);
    }

    private static boolean isArithmetic(BinaryOperatorKind kind) {
        return kind == BinaryOperatorKind.PLUS || kind == BinaryOperatorKind.MINUS || kind == BinaryOperatorKind.MUL
            || kind == BinaryOperatorKind.DIV || kind == BinaryOperatorKind.MOD;
    }

    private static boolean isText(CtExpression<?> expression) {
        if (expression instanceof CtLiteral<?> literal) {
            return literal.getValue() instanceof String || literal.getValue() instanceof Character;
        }
        CtTypeReference<?> type = safeType(expression);
        return type != null && "java.lang.String".equals(type.getQualifiedName());
    }

    /**
     * A reference to an interface type that designates the interface: not the class that declares a
     * field (a field is judged by its own type), nor the {@code this} of an interface class (reading
     * its {@code Connection} field is not reading the interface).
     */
    private boolean isInterfaceReference(CtTypeReference<?> reference) {
        if (!isUi(reference) || reference.getParent() instanceof spoon.reflect.reference.CtFieldReference<?>) {
            return false;
        }
        CtElement current = reference;
        while (current != null && current.isParentInitialized() && !(current instanceof CtStatement)) {
            if (current instanceof spoon.reflect.code.CtThisAccess<?>) {
                return false;
            }
            current = current.getParent();
        }
        return true;
    }

    /** Reads the interface's state: interface types or variables, outside the reading of an input. */
    private boolean readsUi(CtElement element) {
        return element.getElements(new TypeFilter<CtTypeReference<?>>(CtTypeReference.class)).stream()
                .anyMatch(reference -> isInterfaceReference(reference) && !insideInputRead(reference, element))
            || element.getElements(new TypeFilter<CtVariableAccess<?>>(CtVariableAccess.class)).stream()
                .anyMatch(access -> (isUi(safeType(access)) && !insideInputRead(access, element)) || isLocalOf(access, uiLocals));
    }

    /** Reads what the user typed or chose, directly or through a local variable. */
    private boolean readsInput(CtElement element) {
        return element.getElements(new TypeFilter<CtInvocation<?>>(CtInvocation.class)).stream().anyMatch(this::isInputRead)
            || element.getElements(new TypeFilter<CtVariableAccess<?>>(CtVariableAccess.class)).stream()
                .anyMatch(access -> isLocalOf(access, inputLocals));
    }

    /** Involves the domain: a type of the application that is not interface code, or a call on one. */
    private boolean readsDomain(CtElement element) {
        return element.getElements(new TypeFilter<CtTypeReference<?>>(CtTypeReference.class)).stream().anyMatch(this::isDomain)
            || element.getElements(new TypeFilter<CtVariableAccess<?>>(CtVariableAccess.class)).stream()
                .anyMatch(access -> isDomain(safeType(access)));
    }

    private boolean isInputRead(CtInvocation<?> invocation) {
        CtExecutableReference<?> executable = invocation.getExecutable();
        return INPUT_READS.contains(executable.getSimpleName()) && isUi(executable.getDeclaringType());
    }

    /** Whether the element is part of the reading of an input, within {@code scope}. */
    private boolean insideInputRead(CtElement element, CtElement scope) {
        CtElement current = element;
        while (current != null && current != scope) {
            if (current instanceof CtInvocation<?> invocation && isInputRead(invocation)) {
                return true;
            }
            current = current.isParentInitialized() ? current.getParent() : null;
        }
        return current instanceof CtInvocation<?> invocation && isInputRead(invocation);
    }

    private static boolean isLocalOf(CtVariableAccess<?> access, Set<CtLocalVariable<?>> locals) {
        return access.getVariable() instanceof CtLocalVariableReference<?> local && locals.contains(local.getDeclaration());
    }

    /**
     * Sorts the local variables by where their value comes from: an input, the interface's state,
     * or neither. Followed within the method only, until no new variable is found.
     */
    private void classifyLocals(CtMethod<?> method) {
        uiLocals = identitySet();
        inputLocals = identitySet();
        List<CtLocalVariable<?>> locals = own(method, method.getElements(new TypeFilter<CtLocalVariable<?>>(CtLocalVariable.class)));
        List<CtAssignment<?, ?>> assignments = own(method, method.getElements(new TypeFilter<CtAssignment<?, ?>>(CtAssignment.class)));
        boolean found = true;
        while (found) {
            found = false;
            for (CtLocalVariable<?> local : locals) {
                found |= classifyLocal(local, local.getDefaultExpression());
            }
            for (CtAssignment<?, ?> assignment : assignments) {
                if (assignment.getAssigned() instanceof CtVariableWrite<?> write
                    && write.getVariable() instanceof CtLocalVariableReference<?> reference
                    && reference.getDeclaration() != null) {
                    found |= classifyLocal(reference.getDeclaration(), assignment.getAssignment());
                }
            }
        }
    }

    private boolean classifyLocal(CtLocalVariable<?> local, CtExpression<?> value) {
        if (value == null || uiLocals.contains(local) || inputLocals.contains(local)) {
            return false;
        }
        if (readsInput(value)) {
            return inputLocals.add(local);
        }
        if (readsUi(value)) {
            return uiLocals.add(local);
        }
        return false;
    }

    private List<String> thrown(CtMethod<?> method) {
        List<String> thrown = new ArrayList<>();
        for (CtThrow statement : own(method, method.getElements(new TypeFilter<CtThrow>(CtThrow.class)))) {
            CtExpression<?> expression = statement.getThrownExpression();
            if (expression instanceof CtConstructorCall<?> call && call.getType() != null) {
                String message = call.getArguments().stream()
                    .filter(a -> a instanceof CtLiteral<?> l && l.getValue() instanceof String)
                    .map(a -> ": " + shorten((String) ((CtLiteral<?>) a).getValue()))
                    .findFirst().orElse("");
                thrown.add(call.getType().getSimpleName() + message);
            } else {
                thrown.add(shorten(String.valueOf(expression)));
            }
        }
        return thrown;
    }

    // --- helpers ---------------------------------------------------------------------------

    /** The erased qualified name of a type: {@code java.util.List}, {@code int[]}, {@code java.lang.Object} for a type variable. */
    static String erasure(CtTypeReference<?> type) {
        if (type == null) {
            return "java.lang.Object";
        }
        if (type instanceof CtArrayTypeReference<?> array) {
            return erasure(array.getComponentType()) + "[]";
        }
        if (type instanceof spoon.reflect.reference.CtTypeParameterReference parameter) {
            CtTypeReference<?> bound = parameter.getBoundingType();
            return bound == null || bound == parameter ? "java.lang.Object" : erasure(bound);
        }
        return type.getQualifiedName();
    }

    /** A concrete class, top-level or static nested, with a constructor without parameter. */
    private static boolean instantiable(CtType<?> type) {
        if (!(type instanceof spoon.reflect.declaration.CtClass<?> clazz) || type instanceof CtEnum<?>
            || type instanceof CtRecord || clazz.isAbstract() || clazz.isAnonymous() || clazz.isLocalType()) {
            return false;
        }
        if (!clazz.isTopLevel() && !clazz.isStatic()) {
            return false;
        }
        return clazz.getConstructors().stream().anyMatch(c -> c.getParameters().isEmpty());
    }

    /** The method that declares an anonymous or local class; null for a member or top-level type. */
    private static String enclosingMethod(CtType<?> type) {
        if (!type.isAnonymous() && !type.isLocalType()) {
            return null;
        }
        CtExecutable<?> executable = type.getParent(CtExecutable.class);
        return executable == null ? null : executable.getSimpleName();
    }

    private static <T> Set<T> identitySet() {
        return Collections.newSetFromMap(new IdentityHashMap<>());
    }

    /** The elements that belong to the method itself, not to a class declared inside it. */
    private static <E extends CtElement> List<E> own(CtMethod<?> method, List<E> elements) {
        CtType<?> owner = method.getDeclaringType();
        return elements.stream().filter(e -> e.getParent(CtType.class) == owner).toList();
    }

    private static CtTypeReference<?> safeType(CtExpression<?> expression) {
        try {
            return expression == null ? null : expression.getType();
        } catch (RuntimeException unresolvable) {
            return null;
        }
    }

    private static CtTypeReference<?> safeType(CtVariableAccess<?> access) {
        try {
            return access.getVariable() == null ? null : access.getVariable().getType();
        } catch (RuntimeException unresolvable) {
            return null;
        }
    }

    private String file(SourcePosition position) {
        if (!position.isValidPosition() || position.getFile() == null) {
            return "";
        }
        return config.baseDir().relativize(position.getFile().toPath().toAbsolutePath().normalize())
            .toString().replace('\\', '/');
    }

    static String summary(String javadoc) {
        if (javadoc == null || javadoc.isBlank()) {
            return null;
        }
        String text = javadoc.replaceAll("(?s)\\{@\\w+\\s+([^}]*)}", "$1")
            .replaceAll("<[^>]+>", "")
            .lines().map(String::strip).filter(l -> !l.startsWith("@"))
            .reduce((a, b) -> a + " " + b).orElse("").strip();
        if (text.isEmpty()) {
            return null;
        }
        int end = text.indexOf(". ");
        return shorten(end >= 0 ? text.substring(0, end + 1) : text);
    }

    static String shorten(String text) {
        String oneLine = text.replaceAll("\\s+", " ").strip();
        return oneLine.length() <= MAX_TEXT ? oneLine : oneLine.substring(0, MAX_TEXT - 1) + "…";
    }

    private TypeFact type(CtType<?> type, int methods) {
        String kind = type instanceof CtAnnotationType<?> ? "annotation"
            : type instanceof CtInterface<?> ? "interface"
            : type instanceof CtEnum<?> ? "enum"
            : type instanceof CtRecord ? "record"
            : "class";
        CtTypeReference<?> superclass = type.getSuperclass();
        List<String> interfaces = type.getSuperInterfaces().stream()
            .map(CtTypeReference::getQualifiedName).sorted().toList();
        SourcePosition position = type.getPosition();
        return new TypeFact(type.getQualifiedName(), file(position), position.isValidPosition() ? position.getLine() : 0,
            kind, superclass == null ? null : superclass.getQualifiedName(), interfaces,
            isUi(type.getReference()), isModel(type), methods, instantiable(type));
    }

    private AnalysisFacts.Summary summary(List<TypeFact> types, List<MethodFact> methods) {
        return new AnalysisFacts.Summary(
            types.size(),
            (int) types.stream().filter(TypeFact::ui).count(),
            (int) types.stream().filter(TypeFact::model).count(),
            methods.size(),
            (int) methods.stream().filter(MethodFact::usesUi).count(),
            (int) methods.stream().filter(MethodFact::listenerCallback).count(),
            (int) methods.stream().filter(MethodFact::hasLogic).count(),
            methods.stream().filter(MethodFact::hasLogic).mapToLong(MethodFact::bytes).sum(),
            methods.stream().mapToInt(m -> m.sql().size()).sum(),
            (int) methods.stream().filter(MethodFact::jdbc).count(),
            (int) methods.stream().filter(MethodFact::fileAccess).count(),
            unresolvedCalls);
    }
}
